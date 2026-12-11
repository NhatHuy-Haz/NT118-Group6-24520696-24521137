const pool = require('../config/db');
const { assertClinicBookable } = require('../services/clinicBooking');
const { DEPLOYED_BACKEND_ORIGIN } = require('../../network.json');
const {
  formatAppointment,
  ensureSlotAvailable,
  validateNotPastTime,
  validateClinicHours,
} = require('./appointmentController');
const AppError = require('../utils/AppError');
const {
  getStripe,
  isStripeConfigured,
  getStripeCurrency,
  toStripeUnitAmount,
} = require('../services/stripeService');
const { sendBookingConfirmationEmail } = require('../services/mail/mailService');

/**
 * Gửi email xác nhận đặt lịch theo kiểu fire-and-forget: KHÔNG await để không
 * làm chậm response trả về app. Chỉ được gọi khi lịch hẹn vừa chuyển sang
 * trạng thái đã xác nhận (transition nguyên tử ở caller), tránh gửi trùng.
 */
function queueBookingConfirmationEmail(appointmentId) {
  if (!appointmentId) return;
  sendBookingConfirmationEmail(appointmentId).catch((error) => {
    console.error('[BOOKING_MAIL] Failed to send booking confirmation:', error.message || error);
  });
}

// Nhãn lưu trong DB, cũng là giá trị hiển thị trên màn hình Confirmation của app.
const STRIPE_PAYMENT_METHOD = 'Credit Card';
const CLINIC_PAYMENT_METHOD = 'Pay at Clinic';

// Deep link cố định của app Android (khai báo trong AndroidManifest.xml).
const DEEP_LINK_BASE = 'pettie://payment-result';

const APPOINTMENT_DETAIL_SELECT = `
  SELECT
    a.*,
    u.full_name AS customer_name,
    u.email AS customer_email,
    p.name AS pet_name,
    p.avatar_url AS pet_avatar_url,
    p.breed AS pet_breed,
    p.health_id AS pet_health_id,
    c.name AS clinic_name,
    c.address AS clinic_address,
    c.avatar_url AS clinic_avatar_url,
    c.phone_number AS clinic_phone_number,
    cs.name AS service_name,
    cs.price AS service_price,
    cs.duration_minutes AS service_duration_minutes,
    (cr.id IS NOT NULL) AS is_reviewed
  FROM appointments a
  JOIN users u ON a.user_id = u.id
  JOIN pets p ON a.pet_id = p.id
  JOIN clinics c ON a.clinic_id = c.id
  JOIN clinic_services cs ON a.service_id = cs.id
  LEFT JOIN clinic_reviews cr ON cr.appointment_id = a.id
`;

/**
 * Sinh mã lịch hẹn #PT-XXXX ngẫu nhiên.
 */
async function generateBookingCode() {
  while (true) {
    const randomDigits = Math.floor(1000 + Math.random() * 9000);
    const code = `#PT-${randomDigits}`;
    const { rows } = await pool.query('SELECT id FROM appointments WHERE booking_code = $1', [code]);
    if (rows.length === 0) {
      return code;
    }
  }
}

/**
 * Phân loại phương thức thanh toán app gửi lên.
 * App có thể gửi STRIPE / CARD / Credit / Debit Card hoặc CASH / DIRECT / PAY_AT_CLINIC.
 */
function resolvePaymentMode(rawMethod) {
  const method = String(rawMethod || '').trim().toLowerCase();
  if (!method) {
    throw new AppError(400, 'Payment method is required', 'MISSING_PAYMENT_METHOD');
  }
  if (method.includes('stripe') || method.includes('card') || method.includes('credit') || method.includes('debit')) {
    return 'stripe';
  }
  if (method.includes('clinic') || method.includes('cash') || method.includes('direct')) {
    return 'cash';
  }
  throw new AppError(400, 'Unsupported payment method', 'UNSUPPORTED_PAYMENT_METHOD');
}

function isStripeMethod(method) {
  const value = String(method || '').toLowerCase();
  return value.includes('stripe') || value.includes('credit') || value.includes('debit') || value.includes('card');
}

/**
 * Base URL công khai của backend, đọc từ backend/network.json.
 * Tuyệt đối không hardcode IP/host ở đây.
 */
function resolvePublicBaseUrl(req) {
  const configured = String(DEPLOYED_BACKEND_ORIGIN || '').trim();
  if (configured) {
    return configured.replace(/\/+$/, '');
  }
  // Fallback an toàn nếu network.json thiếu key (không hardcode địa chỉ).
  return `${req.protocol || 'http'}://${req.get('host')}`;
}

/**
 * Deep link đưa trình duyệt quay về app sau khi thanh toán.
 * pettie://payment-result?status=...&appointmentId=...&method=...
 */
function buildDeepLink(status, appointmentId, method) {
  const params = [
    `status=${encodeURIComponent(status)}`,
    `method=${encodeURIComponent(method || STRIPE_PAYMENT_METHOD)}`,
  ];
  if (appointmentId) {
    params.push(`appointmentId=${encodeURIComponent(appointmentId)}`);
  }
  return `${DEEP_LINK_BASE}?${params.join('&')}`;
}

async function loadAppointmentDetail(appointmentId) {
  const { rows } = await pool.query(`${APPOINTMENT_DETAIL_SELECT} WHERE a.id = $1`, [appointmentId]);
  return rows[0] || null;
}

async function findUserAppointment(appointmentId, userId) {
  const { rows } = await pool.query(
    `${APPOINTMENT_DETAIL_SELECT} WHERE a.id = $1 AND a.user_id = $2`,
    [appointmentId, userId]
  );
  return rows[0] || null;
}

/**
 * Cập nhật PAID một cách idempotent. Trả về row vừa cập nhật, hoặc null nếu
 * lịch hẹn đã PAID từ trước (tránh xử lý trùng giữa success_url và webhook).
 */
async function markAppointmentPaid(appointmentId, transactionId) {
  const { rows } = await pool.query(
    `UPDATE appointments
     SET payment_status = 'PAID',
         status = 'CONFIRMED',
         transaction_id = COALESCE($2, transaction_id),
         updated_at = NOW()
     WHERE id = $1
       AND status IN ('PENDING', 'CONFIRMED')
       AND payment_status = 'PENDING'
     RETURNING id`,
    [appointmentId, transactionId ? String(transactionId) : null]
  );
  return rows[0] || null;
}

/**
 * 1. Tạo thanh toán / đặt lịch.
 * POST /v1/payments/create (JWT auth)
 *
 * - STRIPE/CARD: tạo Stripe Checkout Session và trả checkoutUrl.
 * - CASH/DIRECT/PAY_AT_CLINIC: xác nhận lịch hẹn thanh toán trực tiếp.
 */
exports.createPayment = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const {
    appointmentId,
    appointment_id,
    paymentMethod,
    payment_method,
    petId,
    pet_id,
    clinicId,
    clinic_id,
    serviceId,
    service_id,
    appointmentDate,
    appointment_date,
    appointmentTime,
    appointment_time,
  } = req.body;

  const targetApptId = appointmentId || appointment_id;
  const targetPaymentMethod = paymentMethod || payment_method;
  const targetPetId = petId || pet_id;
  const targetClinicId = clinicId || clinic_id;
  const targetServiceId = serviceId || service_id;
  const targetDate = appointmentDate || appointment_date;
  const targetTime = appointmentTime || appointment_time;

  const paymentMode = resolvePaymentMode(targetPaymentMethod);

  let apptRow = null;
  const isNewAppointment = !targetApptId;

  if (targetApptId) {
    apptRow = await findUserAppointment(targetApptId, userId);
    if (!apptRow) {
      throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
    }
    if (['CANCELLED', 'COMPLETED'].includes(String(apptRow.status || '').toUpperCase())) {
      throw new AppError(400, 'This appointment can no longer be paid', 'APPOINTMENT_NOT_PAYABLE');
    }
  } else {
    if (!targetPetId || !targetClinicId || !targetServiceId || !targetDate || !targetTime) {
      throw new AppError(400, 'Missing booking information', 'MISSING_BOOKING_FIELDS');
    }

    const petCheck = await pool.query(
      'SELECT id FROM pets WHERE id = $1 AND user_id = $2 AND deleted_at IS NULL',
      [targetPetId, userId]
    );
    if (petCheck.rows.length === 0) {
      throw new AppError(404, 'Pet not found or you do not have permission to manage it', 'PET_NOT_FOUND');
    }

    const serviceQuery = `SELECT s.id, s.price, c.address, c.phone_number
      FROM clinic_services s JOIN clinics c ON c.id = s.clinic_id
      WHERE s.id = $1 AND s.clinic_id = $2 AND s.status = 'Active'`;
    const { rows: serviceRows } = await pool.query(serviceQuery, [targetServiceId, targetClinicId]);
    if (serviceRows.length === 0) {
      throw new AppError(404, 'Service not found or is no longer bookable at this clinic', 'SERVICE_NOT_FOUND');
    }

    const amount = Number(serviceRows[0].price);
    const bookingCode = await generateBookingCode();
    const isCash = paymentMode === 'cash';

    // Cùng một bộ quy tắc với POST /appointments: thời gian phải ở tương lai,
    // nằm trong giờ mở cửa (trừ giờ nghỉ), còn chỗ và phòng khám đang sẵn sàng.
    validateNotPastTime(targetDate, targetTime);
    await validateClinicHours(targetClinicId, targetDate, targetTime);

    // Chốt chặn sức chứa: không cho tạo lịch nếu khung giờ đã đầy
    await ensureSlotAvailable(targetClinicId, targetDate, targetTime);

    await assertClinicBookable(targetClinicId, { hasValidatedSlot: true });

    const insertQuery = `
      INSERT INTO appointments (
        booking_code, user_id, pet_id, clinic_id, service_id,
        appointment_date, appointment_time, status, total_price,
        payment_method, payment_status
      ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11)
      RETURNING id
    `;
    const { rows: newApptRows } = await pool.query(insertQuery, [
      bookingCode,
      userId,
      targetPetId,
      targetClinicId,
      targetServiceId,
      targetDate,
      targetTime,
      isCash ? 'CONFIRMED' : 'PENDING',
      amount,
      isCash ? CLINIC_PAYMENT_METHOD : STRIPE_PAYMENT_METHOD,
      isCash ? 'UNPAID' : 'PENDING',
    ]);
    apptRow = await loadAppointmentDetail(newApptRows[0].id);
  }

  const amount = Number(apptRow.total_price) || Number(apptRow.service_price) || 0;

  if (paymentMode === 'cash') {
    // Thanh toán trực tiếp: chốt lịch hẹn, không cần cổng thanh toán.
    let confirmationTransitioned = false;
    if (String(apptRow.payment_status || '').toUpperCase() !== 'PAID') {
      // Guard nguyên tử: chỉ tính là "vừa chuyển sang xác nhận trực tiếp" khi bản ghi
      // chưa ở đúng trạng thái CONFIRMED + Pay at Clinic + UNPAID. Lần gọi trùng lặp
      // (retry từ app) sẽ không UPDATE và không gửi lại email.
      const transitionResult = await pool.query(
        `UPDATE appointments
         SET payment_method = $1,
             payment_status = 'UNPAID',
             status = CASE WHEN UPPER(status) = 'PENDING' THEN 'CONFIRMED' ELSE status END,
             transaction_id = NULL,
             updated_at = NOW()
         WHERE id = $2
           AND NOT (UPPER(status) = 'CONFIRMED' AND payment_method = $1 AND UPPER(payment_status) = 'UNPAID')
         RETURNING id`,
        [CLINIC_PAYMENT_METHOD, apptRow.id]
      );
      confirmationTransitioned = transitionResult.rows.length > 0;
      apptRow = await loadAppointmentDetail(apptRow.id);
    }

    // Lịch hẹn vừa tạo mới ở trạng thái CONFIRMED (Pay at Clinic) hoặc vừa chuyển
    // từ PENDING/phương thức khác sang Pay at Clinic -> gửi email xác nhận 1 lần.
    if (isNewAppointment || confirmationTransitioned) {
      queueBookingConfirmationEmail(apptRow.id);
    }

    const formatted = formatAppointment(apptRow);
    return res.status(200).json({
      success: true,
      message: 'Appointment confirmed. Please pay at the clinic.',
      data: {
        paymentMethod: CLINIC_PAYMENT_METHOD,
        paymentStatus: formatted.paymentStatus,
        appointmentId: apptRow.id,
        bookingCode: apptRow.booking_code,
        amount,
        currency: getStripeCurrency(),
        appointment: formatted,
      },
    });
  }

  // Thanh toán online qua Stripe Checkout.
  if (String(apptRow.payment_status || '').toUpperCase() === 'PAID') {
    throw new AppError(409, 'This appointment has already been paid', 'APPOINTMENT_ALREADY_PAID');
  }
  if (!isStripeConfigured()) {
    throw new AppError(503, 'Online card payment is not configured. Please pay at the clinic.', 'STRIPE_NOT_CONFIGURED');
  }

  const currency = getStripeCurrency();
  const unitAmount = toStripeUnitAmount(amount, currency);
  if (unitAmount < 1) {
    throw new AppError(400, 'Invalid payment amount', 'INVALID_PAYMENT_AMOUNT');
  }

  const publicBaseUrl = resolvePublicBaseUrl(req);
  const successUrl = `${publicBaseUrl}/v1/payments/stripe/success?session_id={CHECKOUT_SESSION_ID}`;
  const cancelUrl = `${publicBaseUrl}/v1/payments/stripe/cancel?appointmentId=${encodeURIComponent(apptRow.id)}`;

  let session;
  try {
    session = await getStripe().checkout.sessions.create({
      locale: 'en',
      mode: 'payment',
      allowed_payment_method_types: ['card'],
      line_items: [
        {
          quantity: 1,
          price_data: {
            currency,
            unit_amount: unitAmount,
            product_data: {
              name: `Pettie - ${apptRow.service_name || 'Veterinary service'}`,
              description: `Appointment ${apptRow.booking_code || apptRow.id}`,
            },
          },
        },
      ],
      customer_email: apptRow.customer_email || undefined,
      client_reference_id: String(apptRow.id),
      metadata: {
        appointmentId: String(apptRow.id),
        bookingCode: String(apptRow.booking_code || ''),
      },
      success_url: successUrl,
      cancel_url: cancelUrl,
    });
  } catch (error) {
    console.error('[STRIPE] Failed to create checkout session:', error.message);
    throw new AppError(502, 'Unable to start online payment. Please try again.', 'STRIPE_CHECKOUT_FAILED');
  }

  await pool.query(
    `UPDATE appointments
     SET payment_method = $1,
         payment_status = 'PENDING',
         status = 'PENDING',
         transaction_id = $2,
         updated_at = NOW()
     WHERE id = $3`,
    [STRIPE_PAYMENT_METHOD, session.id, apptRow.id]
  );
  apptRow = await loadAppointmentDetail(apptRow.id);

  return res.status(200).json({
    success: true,
    message: 'Stripe Checkout Session created successfully',
    data: {
      paymentMethod: STRIPE_PAYMENT_METHOD,
      paymentStatus: 'PENDING',
      paymentUrl: session.url,
      checkoutUrl: session.url,
      payUrl: session.url,
      sessionId: session.id,
      transactionId: session.id,
      appointmentId: apptRow.id,
      bookingCode: apptRow.booking_code,
      amount,
      currency,
      appointment: formatAppointment(apptRow),
    },
  });
};

/**
 * 2. Stripe Checkout success redirect.
 * GET /v1/payments/stripe/success?session_id={CHECKOUT_SESSION_ID}
 *
 * Xác thực session với Stripe, cập nhật PAID (idempotent) rồi redirect
 * trình duyệt về Deep Link của app Android.
 */
exports.stripeSuccess = async (req, res) => {
  const sessionId = req.query.session_id;
  let appointmentId = req.query.appointmentId || null;

  try {
    if (!sessionId) {
      throw new Error('Missing Stripe session_id');
    }
    if (!isStripeConfigured()) {
      throw new Error('Stripe is not configured');
    }

    const session = await getStripe().checkout.sessions.retrieve(sessionId);
    if (session.metadata && session.metadata.appointmentId) {
      appointmentId = session.metadata.appointmentId;
    }

    if (session.payment_status === 'paid' && appointmentId) {
      // markAppointmentPaid cập nhật nguyên tử (payment_status IS DISTINCT FROM 'PAID');
      // chỉ khi vừa chuyển sang PAID/CONFIRMED thật mới gửi email, tránh trùng khi
      // người dùng tải lại trang redirect success này.
      const transitioned = await markAppointmentPaid(appointmentId, session.payment_intent || session.id);
      if (transitioned) queueBookingConfirmationEmail(appointmentId);
    }

    const status = session.payment_status === 'paid' ? 'success' : 'pending';
    return res.redirect(buildDeepLink(status, appointmentId, STRIPE_PAYMENT_METHOD));
  } catch (error) {
    console.error('[STRIPE] Success handler failed:', error.message);
    return res.redirect(buildDeepLink('error', appointmentId, STRIPE_PAYMENT_METHOD));
  }
};

/**
 * 3. Stripe Checkout cancel redirect.
 * GET /v1/payments/stripe/cancel?appointmentId=...
 */
exports.stripeCancel = async (req, res) => {
  const appointmentId = req.query.appointmentId || null;
  return res.redirect(buildDeepLink('cancelled', appointmentId, STRIPE_PAYMENT_METHOD));
};

/**
 * 4. Stripe Webhook (lớp dự phòng đồng bộ trạng thái PAID).
 * POST /v1/payments/stripe/webhook
 *
 * Route này nhận raw body (express.raw) trước express.json() trong server.js.
 */
exports.stripeWebhook = async (req, res) => {
  const webhookSecret = String(process.env.STRIPE_WEBHOOK_SECRET || '').trim();
  if (!isStripeConfigured() || !webhookSecret) {
    return res.status(503).json({
      success: false,
      message: 'Stripe webhook is not configured',
    });
  }

  const signature = req.headers['stripe-signature'];
  let event;
  try {
    const rawBody = Buffer.isBuffer(req.body) ? req.body : Buffer.from(JSON.stringify(req.body || {}));
    event = getStripe().webhooks.constructEvent(rawBody, signature, webhookSecret);
  } catch (error) {
    console.error('[STRIPE] Webhook signature verification failed:', error.message);
    return res.status(400).send(`Webhook Error: ${error.message}`);
  }

  try {
    if (
      event.type === 'checkout.session.completed' ||
      event.type === 'checkout.session.async_payment_succeeded'
    ) {
      const session = event.data.object;
      const appointmentId = session.metadata && session.metadata.appointmentId;
      if (session.payment_status === 'paid' && appointmentId) {
        // Chỉ gửi email khi webhook (hoặc redirect success) là nơi đầu tiên chuyển
        // lịch hẹn sang PAID/CONFIRMED; webhook gọi lặp sẽ nhận null và bỏ qua.
        const transitioned = await markAppointmentPaid(appointmentId, session.payment_intent || session.id);
        if (transitioned) queueBookingConfirmationEmail(appointmentId);
      }
    }
  } catch (error) {
    console.error('[STRIPE] Webhook processing failed:', error.message);
    return res.status(500).json({ success: false, message: 'Webhook processing failed' });
  }

  return res.json({ received: true });
};

/**
 * 5. Truy vấn trạng thái giao dịch & cập nhật nếu đã thanh toán.
 * GET /v1/payments/status/:appointmentId (JWT auth)
 */
exports.getPaymentStatus = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const { appointmentId } = req.params;

  const query = `
    ${APPOINTMENT_DETAIL_SELECT}
    WHERE (a.id::text = $1 OR a.booking_code = $1 OR a.transaction_id = $1)
      AND a.user_id = $2
  `;
  const { rows } = await pool.query(query, [appointmentId, userId]);
  if (rows.length === 0) {
    throw new AppError(404, 'Appointment details not found', 'APPOINTMENT_NOT_FOUND');
  }

  const row = rows[0];

  // Nếu app chưa nhận được deep link, chủ động hỏi Stripe khi còn PENDING.
  if (
    String(row.payment_status || '').toUpperCase() === 'PENDING' &&
    isStripeMethod(row.payment_method) &&
    row.transaction_id &&
    isStripeConfigured()
  ) {
    try {
      const session = await getStripe().checkout.sessions.retrieve(row.transaction_id);
      if (session && session.payment_status === 'paid') {
        await markAppointmentPaid(row.id, session.payment_intent || session.id);
        Object.assign(row, await findUserAppointment(row.id, userId));
        const transitioned = await markAppointmentPaid(row.id, session.payment_intent || session.id);
        if (transitioned) queueBookingConfirmationEmail(row.id);
        row.payment_status = 'PAID';
        row.status = 'CONFIRMED';
      }
    } catch (error) {
      console.error('[STRIPE] Status check failed:', error.message);
    }
  }

  return res.status(200).json({
    success: true,
    message: 'Retrieved payment status successfully',
    data: formatAppointment(row),
  });
};
