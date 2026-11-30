const pool = require('../config/db');
const paymentService = require('../services/paymentSandboxService');
const { formatAppointment } = require('./appointmentController');
const AppError = require('../utils/AppErorr');

/**
 * Sinh mã lịch hẹn #PT-XXXX ngẫu nhiên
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
 * 1. Khởi tạo thanh toán Sandbox (MoMo / ZaloPay)
 * POST /v1/payments/create (JWT auth)
 */
exports.createPayment = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const {
    appointmentId,
    appointment_id,
    paymentMethod = 'MoMo Wallet',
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
  const targetPaymentMethod = paymentMethod || payment_method || 'MoMo Wallet';
  const targetPetId = petId || pet_id;
  const targetClinicId = clinicId || clinic_id;
  const targetServiceId = serviceId || service_id;
  const targetDate = appointmentDate || appointment_date;
  const targetTime = appointmentTime || appointment_time;

  let apptRow = null;
  let amount = 0;

  if (targetApptId) {
    // Trường hợp 1: Đã có sẵn appointmentId
    const apptQuery = `
      SELECT a.*, cs.price AS service_price, cs.name AS service_name, c.name AS clinic_name
      FROM appointments a
      JOIN clinic_services cs ON a.service_id = cs.id
      JOIN clinics c ON a.clinic_id = c.id
      WHERE a.id = $1 AND a.user_id = $2
    `;
    const { rows } = await pool.query(apptQuery, [targetApptId, userId]);
    if (rows.length === 0) {
      throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
    }
    apptRow = rows[0];
    amount = Number(apptRow.total_price) || Number(apptRow.service_price) || 50000;
  } else {
    // Trường hợp 2: Khởi tạo lịch hẹn mới ở trạng thái PENDING
    if (!targetPetId || !targetClinicId || !targetServiceId || !targetDate || !targetTime) {
      throw new AppError(400, 'Missing booking information', 'MISSING_BOOKING_FIELDS');
    }

    const ownedPet = await pool.query(
      'SELECT id FROM pets WHERE id = $1 AND user_id = $2 AND deleted_at IS NULL',
      [targetPetId, userId]
    );
    if (!ownedPet.rowCount) throw new AppError(404, 'Pet not found', 'PET_NOT_FOUND');

    const serviceQuery = 'SELECT id, price, name FROM clinic_services WHERE id = $1 AND clinic_id = $2';
    const { rows: serviceRows } = await pool.query(serviceQuery, [targetServiceId, targetClinicId]);
    if (serviceRows.length === 0) {
      throw new AppError(404, 'Service not found at this clinic', 'SERVICE_NOT_FOUND');
    }

    amount = Number(serviceRows[0].price);
    const bookingCode = await generateBookingCode();

    const insertQuery = `
      INSERT INTO appointments (
        booking_code, user_id, pet_id, clinic_id, service_id,
        appointment_date, appointment_time, status, total_price,
        payment_method, payment_status
      ) VALUES ($1, $2, $3, $4, $5, $6, $7, 'PENDING', $8, $9, 'PENDING')
      RETURNING *
    `;
    const { rows: newApptRows } = await pool.query(insertQuery, [
      bookingCode,
      userId,
      targetPetId,
      targetClinicId,
      targetServiceId,
      targetDate,
      targetTime,
      amount,
      targetPaymentMethod,
    ]);
    apptRow = newApptRows[0];
  }

  // Phân loại cổng thanh toán
  const isZaloPay = targetPaymentMethod.toLowerCase().includes('zalo');

  if (isZaloPay) {
    // ZaloPay Sandbox
    const vnPrefix = `${paymentService.getVietnamYYMMDD()}_`;
    const transID = Math.floor(100000 + Math.random() * 900000);
    const appTransId = `${vnPrefix}${transID}`;

    const zaloRes = await paymentService.createZalopayPayment({
      appTransId,
      amount,
      description: `Pettie - Appointment ${apptRow.booking_code}`,
      appUser: (req.user && req.user.email) || 'pettie_user',
      embedData: { appointmentId: apptRow.id, bookingCode: apptRow.booking_code }
    });

    const finalTransId = zaloRes.appTransId || appTransId;
    let paymentUrl = zaloRes.paymentUrl;

    // Lưu transaction_id vào database
    await pool.query(
      "UPDATE appointments SET payment_method = 'ZaloPay', transaction_id = $1, payment_status = 'PENDING', updated_at = NOW() WHERE id = $2",
      [finalTransId, apptRow.id]
    );

    // Kiểm tra xem có order_url hợp lệ (bắt đầu bằng http:// hoặc https://)
    const hasValidUrl = paymentUrl && (paymentUrl.startsWith('http://') || paymentUrl.startsWith('https://'));

    if (!zaloRes.success || !hasValidUrl) {
      // Tự động fallback sang Sandbox Checkout web nội bộ trên server
      const protocol = req.protocol || 'http';
      const host = req.get('host') || '48.193.45.184';
      paymentUrl = `${protocol}://${host}/v1/payments/sandbox-gateway?appointmentId=${apptRow.id}&method=ZaloPay`;
    }

    return res.status(200).json({
      success: true,
      message: zaloRes.message || 'ZaloPay Sandbox payment initialized successfully',
      data: {
        paymentMethod: 'ZaloPay',
        paymentUrl,
        orderUrl: paymentUrl,
        qrCode: zaloRes.qrCode,
        zpTransToken: zaloRes.zpTransToken,
        transactionId: finalTransId,
        appointmentId: apptRow.id,
        bookingCode: apptRow.booking_code,
        amount
      }
    });
  } else {
    // MoMo Wallet Sandbox
    const orderId = `MM_${Date.now()}`;
    const momoRes = await paymentService.createMomoPayment({
      orderId,
      amount,
      orderInfo: `Pettie - Appointment ${apptRow.booking_code}`,
      extraData: JSON.stringify({ appointmentId: apptRow.id, bookingCode: apptRow.booking_code })
    });

    let paymentUrl = momoRes.paymentUrl;
    const hasValidUrl = paymentUrl && (paymentUrl.startsWith('http://') || paymentUrl.startsWith('https://'));

    if (!momoRes.success || !hasValidUrl) {
      const protocol = req.protocol || 'http';
      const host = req.get('host') || '48.193.45.184';
      paymentUrl = `${protocol}://${host}/v1/payments/sandbox-gateway?appointmentId=${apptRow.id}&method=MoMo%20Wallet`;
    }

    // Lưu transaction_id vào database
    await pool.query(
      "UPDATE appointments SET payment_method = 'MoMo Wallet', transaction_id = $1, payment_status = 'PENDING', updated_at = NOW() WHERE id = $2",
      [orderId, apptRow.id]
    );

    return res.status(200).json({
      success: true,
      message: momoRes.message || 'MoMo Sandbox payment initialized successfully',
      data: {
        paymentMethod: 'MoMo Wallet',
        paymentUrl,
        payUrl: paymentUrl,
        qrCodeUrl: momoRes.qrCodeUrl,
        deeplink: momoRes.deeplink,
        transactionId: orderId,
        appointmentId: apptRow.id,
        bookingCode: apptRow.booking_code,
        amount
      }
    });
  }
};

/**
 * 2. MoMo IPN Webhook
 * POST /v1/payments/momo-ipn
 */
exports.momoIpn = async (req, res) => {
  const isValid = paymentService.verifyMomoIpn(req.body);
  if (!isValid) {
    return res.status(400).json({ resultCode: 99, message: 'Invalid signature' });
  }

  const { orderId, resultCode, transId } = req.body;
  if (resultCode === 0) {
    await pool.query(
      `UPDATE appointments
       SET payment_status = 'PAID', status = 'CONFIRMED', transaction_id = COALESCE($1, transaction_id), updated_at = NOW()
       WHERE transaction_id = $2 OR booking_code = $2 OR id::text = $2`,
      [String(transId || orderId), orderId]
    );
  }

  return res.status(204).send();
};

/**
 * 3. ZaloPay Callback Webhook
 * POST /v1/payments/zalopay-callback
 */
exports.zalopayCallback = async (req, res) => {
  const result = paymentService.verifyZalopayCallback(req.body);
  if (!result.isValid) {
    return res.json({ return_code: 2, return_message: 'Invalid signature or data' });
  }

  const { app_trans_id, zp_trans_id } = result.data;
  await pool.query(
    `UPDATE appointments
     SET payment_status = 'PAID', status = 'CONFIRMED', transaction_id = COALESCE($1, transaction_id), updated_at = NOW()
     WHERE transaction_id = $2 OR booking_code = $2`,
    [String(zp_trans_id || app_trans_id), app_trans_id]
  );

  return res.json({ return_code: 1, return_message: 'success' });
};

/**
 * 4. Truy vấn trạng thái giao dịch & cập nhật nếu đã thanh toán
 * GET /v1/payments/status/:appointmentId (JWT auth)
 */
exports.getPaymentStatus = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const { appointmentId } = req.params;

  const query = `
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
      cs.duration_minutes AS service_duration_minutes,
      (cr.id IS NOT NULL) AS is_reviewed
    FROM appointments a
    JOIN users u ON a.user_id = u.id
    JOIN pets p ON a.pet_id = p.id
    JOIN clinics c ON a.clinic_id = c.id
    JOIN clinic_services cs ON a.service_id = cs.id
    LEFT JOIN clinic_reviews cr ON cr.appointment_id = a.id
    WHERE (a.id::text = $1 OR a.booking_code = $1 OR a.transaction_id = $1)
      AND a.user_id = $2
  `;
  const { rows } = await pool.query(query, [appointmentId, userId]);
  if (rows.length === 0) {
    throw new AppError(404, 'Appointment details not found', 'APPOINTMENT_NOT_FOUND');
  }

  const row = rows[0];

  // Nếu trong database vẫn đang PENDING, chủ động gọi query sang MoMo/ZaloPay Sandbox
  if (row.payment_status === 'PENDING' && row.transaction_id) {
    const isZalo = (row.payment_method || '').toLowerCase().includes('zalo');
    if (isZalo) {
      const zaloCheck = await paymentService.queryZalopayPayment({ appTransId: row.transaction_id });
      if (zaloCheck.isPaid) {
        await pool.query(
          "UPDATE appointments SET payment_status = 'PAID', status = 'CONFIRMED', updated_at = NOW() WHERE id = $1",
          [row.id]
        );
        row.payment_status = 'PAID';
        row.status = 'CONFIRMED';
      }
    } else {
      const momoCheck = await paymentService.queryMomoPayment({ orderId: row.transaction_id });
      if (momoCheck.isPaid) {
        await pool.query(
          "UPDATE appointments SET payment_status = 'PAID', status = 'CONFIRMED', updated_at = NOW() WHERE id = $1",
          [row.id]
        );
        row.payment_status = 'PAID';
        row.status = 'CONFIRMED';
      }
    }
  }

  return res.status(200).json({
    success: true,
    message: 'Retrieved payment status successfully',
    data: formatAppointment(row)
  });
};

/**
 * 5. Giao diện Web Sandbox Checkout nội bộ (fallback khi cổng Sandbox đối tác không trả url hợp lệ)
 * GET /v1/payments/sandbox-gateway?appointmentId=...&method=...
 */
exports.renderSandboxGateway = async (req, res) => {
  const { appointmentId, method = 'ZaloPay' } = req.query;
  if (!appointmentId) {
    return res.status(400).send('<h3>Missing appointmentId</h3>');
  }

  const query = `
    SELECT
      a.*,
      u.full_name AS customer_name,
      u.email AS customer_email,
      p.name AS pet_name,
      c.name AS clinic_name,
      cs.name AS service_name
    FROM appointments a
    LEFT JOIN users u ON a.user_id = u.id
    LEFT JOIN pets p ON a.pet_id = p.id
    LEFT JOIN clinics c ON a.clinic_id = c.id
    LEFT JOIN clinic_services cs ON a.service_id = cs.id
    WHERE a.id::text = $1 OR a.booking_code = $1
  `;
  const { rows } = await pool.query(query, [appointmentId]);
  if (rows.length === 0) {
    return res.status(404).send('<h3>Appointment not found</h3>');
  }

  const appt = rows[0];
  const isPaid = appt.payment_status === 'PAID';
  const isZalo = method.toLowerCase().includes('zalo');
  const brandColor = isZalo ? '#0068FF' : '#D82D8B';
  const brandTitle = isZalo ? 'ZaloPay Sandbox Checkout' : 'MoMo Wallet Sandbox Checkout';
  const amountFormatted = Number(appt.total_price || 0).toLocaleString('en-US') + ' VND';

  const html = `
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>${brandTitle}</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif; }
    body { background-color: #f4f6f8; display: flex; justify-content: center; align-items: center; min-height: 100vh; padding: 16px; }
    .card { background: #ffffff; border-radius: 16px; box-shadow: 0 4px 20px rgba(0,0,0,0.08); max-width: 440px; width: 100%; overflow: hidden; }
    .header { background: ${brandColor}; color: white; padding: 24px 20px; text-align: center; }
    .header h2 { font-size: 20px; font-weight: 700; margin-bottom: 6px; }
    .header p { font-size: 13px; opacity: 0.9; }
    .body { padding: 24px 20px; }
    .row { display: flex; justify-content: space-between; padding: 10px 0; border-bottom: 1px solid #f0f0f0; font-size: 14px; }
    .row:last-child { border-bottom: none; }
    .label { color: #6b7280; }
    .value { font-weight: 600; color: #111827; text-align: right; }
    .amount-box { background: #f9fafb; border-radius: 12px; padding: 16px; margin: 16px 0; text-align: center; border: 1px dashed ${brandColor}; }
    .amount-label { font-size: 13px; color: #6b7280; margin-bottom: 4px; }
    .amount-val { font-size: 24px; font-weight: 700; color: ${brandColor}; }
    .btn { display: block; width: 100%; background: ${brandColor}; color: white; border: none; border-radius: 12px; padding: 14px; font-size: 15px; font-weight: 600; cursor: pointer; text-align: center; text-decoration: none; margin-top: 12px; transition: opacity 0.2s; }
    .btn:hover { opacity: 0.9; }
    .badge-paid { background: #E2F2E9; color: #15803D; padding: 12px; border-radius: 10px; text-align: center; font-weight: 600; font-size: 14px; margin-top: 12px; }
    .footer-note { font-size: 12px; color: #9ca3af; text-align: center; margin-top: 16px; }
  </style>
</head>
<body>
  <div class="card">
    <div class="header">
      <h2>${brandTitle}</h2>
      <p>Simulated online payment gateway for Pettie</p>
    </div>
    <div class="body">
      <div class="amount-box">
        <div class="amount-label">Amount to pay</div>
        <div class="amount-val">${amountFormatted}</div>
      </div>
      <div class="row">
        <span class="label">Booking code:</span>
        <span class="value">${appt.booking_code || appt.id}</span>
      </div>
      <div class="row">
        <span class="label">Customer:</span>
        <span class="value">${appt.customer_name || 'Pettie Customer'}</span>
      </div>
      <div class="row">
        <span class="label">Pet:</span>
        <span class="value">${appt.pet_name || 'Pet'}</span>
      </div>
      <div class="row">
        <span class="label">Clinic:</span>
        <span class="value">${appt.clinic_name || 'Veterinary Clinic'}</span>
      </div>
      <div class="row">
        <span class="label">Service:</span>
        <span class="value">${appt.service_name || 'Examination Service'}</span>
      </div>
      <div class="row">
        <span class="label">Method:</span>
        <span class="value">${method}</span>
      </div>

      ${isPaid ? `
        <div class="badge-paid">Payment successful</div>
        <p class="footer-note">The transaction has been recorded. Please return to the Pettie app to view your appointment.</p>
      ` : `
        <form method="POST" action="/v1/payments/sandbox-gateway/confirm">
          <input type="hidden" name="appointmentId" value="${appt.id}">
          <input type="hidden" name="method" value="${method}">
          <button type="submit" class="btn">Confirm payment successful</button>
        </form>
        <p class="footer-note">Click the button above to simulate completing the sandbox payment and automatically update the status.</p>
      `}
    </div>
  </div>
</body>
</html>
  `;

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  return res.send(html);
};

/**
 * 6. Xác nhận thanh toán Sandbox mô phỏng
 * POST /v1/payments/sandbox-gateway/confirm
 */
exports.confirmSandboxGateway = async (req, res) => {
  const appointmentId = req.body.appointmentId || req.query.appointmentId;
  const method = req.body.method || req.query.method || 'ZaloPay';

  if (!appointmentId) {
    return res.status(400).send('<h3>Missing appointmentId</h3>');
  }

  await pool.query(
    `UPDATE appointments
     SET payment_status = 'PAID', status = 'CONFIRMED', payment_method = COALESCE($1, payment_method), updated_at = NOW()
     WHERE id::text = $2 OR booking_code = $2`,
    [method, appointmentId]
  );

  const isZalo = method.toLowerCase().includes('zalo');
  const brandColor = isZalo ? '#0068FF' : '#D82D8B';

  const html = `
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Payment successful</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif; }
    body { background-color: #f4f6f8; display: flex; justify-content: center; align-items: center; min-height: 100vh; padding: 16px; }
    .card { background: #ffffff; border-radius: 16px; box-shadow: 0 4px 20px rgba(0,0,0,0.08); max-width: 440px; width: 100%; padding: 32px 24px; text-align: center; }
    .icon { width: 64px; height: 64px; border-radius: 50%; background: #E2F2E9; color: #15803D; font-size: 32px; display: inline-flex; align-items: center; justify-content: center; margin-bottom: 16px; }
    h2 { font-size: 20px; color: #111827; margin-bottom: 8px; font-weight: 700; }
    p { font-size: 14px; color: #6b7280; line-height: 1.5; margin-bottom: 20px; }
    .note { background: #f9fafb; border-radius: 10px; padding: 12px; font-size: 13px; color: #374151; margin-bottom: 20px; }
  </style>
</head>
<body>
  <div class="card">
    <div class="icon">✓</div>
    <h2>Payment successful!</h2>
    <p>The payment via <strong>${method} Sandbox</strong> has been confirmed successfully.</p>
    <div class="note">
      Your appointment status has been updated to <strong>CONFIRMED</strong> and <strong>PAID</strong>.
    </div>
    <p style="font-size: 13px; color: #9ca3af;">You can close this page and return to the Pettie app to check the details.</p>
  </div>
</body>
</html>
  `;

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  return res.send(html);
};
