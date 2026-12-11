const { activeBooking, calendarBooking, localStart, localNow } = require('../services/appointmentService');
const historical = "a.status IN ('COMPLETED', 'CANCELLED')";
const pool = require('../config/db');
const { assertClinicBookable } = require('../services/clinicBooking');
const AppError = require('../utils/AppError');
const { sendBookingConfirmationEmail } = require('../services/mail/mailService');

const SLOT_FULLY_BOOKED_MESSAGE = 'This time slot is fully booked. Please select another time.';
const DEFAULT_MAX_SLOTS_PER_HOUR = 3;

/**
 * Chuyển chuỗi thời gian HH:mm(:ss) sang số phút trong ngày
 */
function timeToMinutes(str) {
  if (!str) return 0;
  const parts = str.toString().trim().split(':');
  return parseInt(parts[0], 10) * 60 + parseInt(parts[1], 10);
}

/**
 * Kiểm tra ngày và giờ có nằm trong quá khứ không (theo giờ Việt Nam UTC+7)
 */
function validateNotPastTime(dateStr, timeStr) {
  let year, month, day;
  if (dateStr instanceof Date) {
    year = dateStr.getFullYear();
    month = dateStr.getMonth() + 1;
    day = dateStr.getDate();
  } else {
    const parts = String(dateStr).split('-').map(Number);
    year = parts[0];
    month = parts[1];
    day = parts[2];
  }

  const parts = String(timeStr).split(':');
  const hour = parseInt(parts[0], 10) || 0;
  const minute = parseInt(parts[1], 10) || 0;

  const pad = (n) => String(n).padStart(2, '0');
  const targetIso = `${year}-${pad(month)}-${pad(day)}T${pad(hour)}:${pad(minute)}:00+07:00`;
  const targetEpoch = new Date(targetIso).getTime();
  const nowEpoch = Date.now();

  if (targetEpoch < nowEpoch) {
    throw new AppError(400, 'Cannot book an appointment in the past. Please choose a future time.', 'INVALID_APPOINTMENT_TIME');
  }
}

/**
 * Kiểm tra giờ hẹn có khớp với giờ mở cửa & giờ nghỉ trưa của phòng khám
 */
async function validateClinicHours(clinicId, dateStr, timeStr) {
  let year, month, day;
  if (dateStr instanceof Date) {
    year = dateStr.getFullYear();
    month = dateStr.getMonth() + 1;
    day = dateStr.getDate();
  } else {
    const parts = String(dateStr).split('-').map(Number);
    year = parts[0];
    month = parts[1];
    day = parts[2];
  }
  // getDay(): 0 = Chủ nhật, 1 = Thứ 2, ..., 6 = Thứ 7
  const dayOfWeek = new Date(year, month - 1, day).getDay();

  const query = `
    SELECT day_of_week, open_time, close_time, break_start, break_end, is_closed
    FROM clinic_opening_hours
    WHERE clinic_id = $1 AND day_of_week = $2
  `;
  const { rows } = await pool.query(query, [clinicId, dayOfWeek]);

  if (rows.length === 0 || rows[0].is_closed) {
    throw new AppError(400, 'Clinic is closed on this day. Please choose another date.', 'CLINIC_CLOSED');
  }

  const hours = rows[0];
  const targetMin = timeToMinutes(timeStr);
  const openMin = timeToMinutes(hours.open_time);
  const closeMin = timeToMinutes(hours.close_time);

  if (targetMin < openMin || targetMin >= closeMin) {
    throw new AppError(
      400,
      `Selected time is outside clinic operating hours (${hours.open_time.slice(0, 5)} - ${hours.close_time.slice(0, 5)}).`,
      'CLINIC_CLOSED'
    );
  }

  if (hours.break_start && hours.break_end) {
    const breakStartMin = timeToMinutes(hours.break_start);
    const breakEndMin = timeToMinutes(hours.break_end);
    if (targetMin >= breakStartMin && targetMin < breakEndMin) {
      throw new AppError(
        400,
        `Clinic is on lunch break during this time (${hours.break_start.slice(0, 5)} - ${hours.break_end.slice(0, 5)}).`,
        'CLINIC_BREAK_TIME'
      );
    }
  }
}

/**
 * Đảm bảo khung giờ (theo giờ) còn chỗ trống theo sức chứa tối đa của phòng khám.
 * Ném AppError 409 nếu khung giờ đã đầy.
 */
async function ensureSlotAvailable(clinicId, appointmentDate, appointmentTime) {
  const clinicRes = await pool.query(
    'SELECT max_slots_per_hour FROM clinics WHERE id = $1',
    [clinicId]
  );
  if (clinicRes.rows.length === 0) {
    throw new AppError(404, 'Clinic not found', 'CLINIC_NOT_FOUND');
  }

  const maxSlots = Number(clinicRes.rows[0].max_slots_per_hour) || DEFAULT_MAX_SLOTS_PER_HOUR;

  const countRes = await pool.query(
    `SELECT COUNT(*)::int AS booked
     FROM appointments
     WHERE clinic_id = $1
       AND appointment_date = $2::date
       AND EXTRACT(HOUR FROM appointment_time::time) = EXTRACT(HOUR FROM $3::time)
       AND UPPER(status) <> 'CANCELLED'`,
    [clinicId, appointmentDate, appointmentTime]
  );

  const booked = Number(countRes.rows[0].booked) || 0;
  if (booked >= maxSlots) {
    throw new AppError(409, SLOT_FULLY_BOOKED_MESSAGE, 'SLOT_FULLY_BOOKED');
  }

  return maxSlots;
}

/**
 * Sinh mã đặt lịch ngẫu nhiên dạng #PT-XXXX
 */
async function generateBookingCode() {
  for (let attempt = 0; attempt < 10; attempt++) {
    const randomDigits = Math.floor(1000 + Math.random() * 9000);
    const code = `#PT-${randomDigits}`;
    const check = await pool.query('SELECT 1 FROM appointments WHERE booking_code = $1', [code]);
    if (check.rowCount === 0) {
      return code;
    }
  }
  return `#PT-${Date.now().toString().slice(-4)}`;
}

/**
 * Tính toán tiền hoàn lại và thông báo chính sách hủy lịch theo 3 mốc thời gian:
 * - Mốc 1 (hoursDiff >= 24h): Hoàn 100%
 * - Mốc 2 (2h <= hoursDiff < 24h): Khấu trừ 30%, hoàn 70%
 * - Mốc 3 (hoursDiff < 2h): Không hoàn tiền (0%)
 */
function calculateRefund(appointmentDate, appointmentTime, totalPrice) {
  let year, month, day;
  if (appointmentDate instanceof Date) {
    year = appointmentDate.getFullYear();
    month = appointmentDate.getMonth() + 1;
    day = appointmentDate.getDate();
  } else {
    const parts = String(appointmentDate || '').slice(0, 10).split('-').map(Number);
    year = parts[0];
    month = parts[1];
    day = parts[2];
  }

  const timeParts = String(appointmentTime || '00:00').slice(0, 5).split(':');
  const hour = parseInt(timeParts[0], 10) || 0;
  const minute = parseInt(timeParts[1], 10) || 0;

  const pad = (n) => String(n).padStart(2, '0');
  const targetIso = `${year}-${pad(month)}-${pad(day)}T${pad(hour)}:${pad(minute)}:00+07:00`;
  const targetEpoch = new Date(targetIso).getTime();
  const nowEpoch = Date.now();

  const diffMs = targetEpoch - nowEpoch;
  const hoursDiff = diffMs / (1000 * 60 * 60);
  const price = Number(totalPrice) || 0;

  if (hoursDiff >= 24) {
    return {
      tier: 1,
      hoursDiff: Math.round(hoursDiff * 10) / 10,
      refundRate: 1.0,
      refundAmount: price,
      cancellationFee: 0,
      refundMessage: 'Free cancellation if canceled 24h in advance.',
      policyMessage: 'Free cancellation if canceled 24h in advance.',
    };
  } else if (hoursDiff >= 2) {
    const refundAmount = Math.round(price * 0.7);
    return {
      tier: 2,
      hoursDiff: Math.round(hoursDiff * 10) / 10,
      refundRate: 0.7,
      refundAmount: refundAmount,
      cancellationFee: price - refundAmount,
      refundMessage: '30% cancellation fee applies within 24h.',
      policyMessage: '30% cancellation fee applies within 24h.',
    };
  } else {
    return {
      tier: 3,
      hoursDiff: Math.round(hoursDiff * 10) / 10,
      refundRate: 0.0,
      refundAmount: 0,
      cancellationFee: price,
      refundMessage: 'Non-refundable within 2h of appointment.',
      policyMessage: 'Non-refundable within 2h of appointment.',
    };
  }
}

function refundForAppointment(appointment) {
  const unpaid = appointment.payment_status === 'UNPAID';
  const refund = calculateRefund(appointment.appointment_date, appointment.appointment_time,
    unpaid ? 0 : appointment.total_price);
  if (unpaid) {
    refund.refundRate = 0;
    refund.refundMessage = refund.policyMessage = 'No payment was collected.';
  }
  return refund;
}

/**
 * Chuẩn hóa object lịch hẹn để trả về cả định dạng camelCase lẫn snake_case,
 * đồng thời trả về thông tin khách hàng, thanh toán và hoàn tiền
 */
function formatAppointment(row) {
  const timeFormatted = row.appointment_time ? row.appointment_time.slice(0, 5) : '';
  const date = row.appointment_date;
  const dateFormatted = date instanceof Date
    ? [date.getFullYear(), String(date.getMonth() + 1).padStart(2, '0'), String(date.getDate()).padStart(2, '0')].join('-')
    : String(date).slice(0, 10);
  const storedTime = row.appointment_time || '';
  const startsAt = row.starts_at_ms == null
    ? Date.parse(`${dateFormatted}T${storedTime}+07:00`)
    : Number(row.starts_at_ms);

  const customerName = row.customer_name || row.user_name || '';
  const customerEmail = row.customer_email || row.user_email || '';
  const totalPrice = Number(row.total_price) || 0;
  const paymentMethod = row.payment_method || 'Pay at Clinic';
  const paymentStatus = row.payment_status || (row.status === 'CANCELLED' ? (row.refund_amount > 0 ? 'REFUNDED' : 'NON_REFUNDABLE') : 'PAID');
  const refundAmount = Number(row.refund_amount) || 0;
  const refundMethod = row.refund_method || (row.status === 'CANCELLED' && paymentStatus !== 'UNPAID' ? paymentMethod : null);

  // Tính preview hoàn tiền nếu đang ở trạng thái CONFIRMED hoặc PENDING
  const refundCalc = refundForAppointment(row);
  const refundMessage = row.status === 'CANCELLED' && paymentStatus !== 'UNPAID'
    ? (row.refund_message || (refundAmount === totalPrice ? 'Free cancellation if canceled 24h in advance.' : (refundAmount > 0 ? '30% cancellation fee applies within 24h.' : 'Non-refundable within 2h of appointment.')))
    : refundCalc.refundMessage;

  return {
    id: row.id,
    booking_code: row.booking_code,
    bookingCode: row.booking_code,
    user_id: row.user_id,
    userId: row.user_id,

    customer_name: customerName,
    customerName: customerName,
    customer_email: customerEmail,
    customerEmail: customerEmail,

    pet_id: row.pet_id,
    petId: row.pet_id,
    pet_name: row.pet_name,
    petName: row.pet_name,
    pet_avatar_url: row.pet_avatar_url,
    petAvatarUrl: row.pet_avatar_url,
    pet_breed: row.pet_breed,
    petBreed: row.pet_breed,
    pet_health_id: row.pet_health_id,
    petHealthId: row.pet_health_id,

    clinic_id: row.clinic_id,
    clinicId: row.clinic_id,
    clinic_name: row.clinic_name,
    clinicName: row.clinic_name,
    clinic_address: row.clinic_address,
    clinicAddress: row.clinic_address,
    clinic_avatar_url: row.clinic_avatar_url,
    clinicAvatarUrl: row.clinic_avatar_url,
    clinic_phone_number: row.clinic_phone_number,
    clinicPhoneNumber: row.clinic_phone_number,

    service_id: row.service_id,
    serviceId: row.service_id,
    service_name: row.service_name,
    serviceName: row.service_name,
    service_duration_minutes: row.service_duration_minutes,
    serviceDurationMinutes: row.service_duration_minutes,

    starts_at_ms: startsAt,
    appointment_date: dateFormatted,
    appointmentDate: dateFormatted,
    appointment_time: timeFormatted,
    appointmentTime: timeFormatted,
    status: row.status,

    total_price: totalPrice,
    totalPrice: totalPrice,
    payment_method: paymentMethod,
    paymentMethod: paymentMethod,
    payment_status: paymentStatus,
    paymentStatus: paymentStatus,
    transaction_id: row.transaction_id || null,
    transactionId: row.transaction_id || null,

    refund_amount: refundAmount,
    refundAmount: refundAmount,
    refund_method: refundMethod,
    refundMethod: refundMethod,
    refund_message: refundMessage,
    refundMessage: refundMessage,
    refund_preview_amount: refundCalc.refundAmount,
    refundPreviewAmount: refundCalc.refundAmount,
    policy_message: refundCalc.policyMessage,
    policyMessage: refundCalc.policyMessage,

    cancel_reason: row.cancel_reason,
    cancelReason: row.cancel_reason,
    is_reviewed: Boolean(row.is_reviewed),
    isReviewed: Boolean(row.is_reviewed),
    created_at: row.created_at,
    createdAt: row.created_at,
    updated_at: row.updated_at,
    updatedAt: row.updated_at,
  };
}

/**
 * 1. POST /v1/appointments
 * Đặt lịch hẹn mới và ghi nhận phương thức thanh toán (Stripe "Credit Card" hoặc "Pay at Clinic")
 */
exports.createAppointment = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const body = req.body;

  const petId = body.petId || body.pet_id;
  const clinicId = body.clinicId || body.clinic_id;
  const serviceId = body.serviceId || body.service_id;
  const appointmentDate = body.appointmentDate || body.appointment_date;
  let appointmentTime = body.appointmentTime || body.appointment_time;
  const paymentMethod = body.paymentMethod || body.payment_method || 'Pay at Clinic';

  if (appointmentTime.length === 5) {
    // e.g. "09:30"
  } else if (appointmentTime.length > 5) {
    appointmentTime = appointmentTime.slice(0, 5);
  }

  // 1. Kiểm tra thú cưng thuộc về người dùng
  const petCheck = await pool.query(
    'SELECT id, name, breed, avatar_url, health_id FROM pets WHERE id = $1 AND user_id = $2 AND deleted_at IS NULL',
    [petId, userId]
  );
  if (!petCheck.rows[0]) {
    throw new AppError(404, 'Pet not found or you do not have permission to manage it', 'PET_NOT_FOUND');
  }

  // 2. Kiểm tra phòng khám tồn tại
  const clinicCheck = await pool.query(
    'SELECT id, name, address, avatar_url, phone_number FROM clinics WHERE id = $1',
    [clinicId]
  );
  if (!clinicCheck.rows[0]) {
    throw new AppError(404, 'Clinic not found', 'CLINIC_NOT_FOUND');
  }

  // 3. Kiểm tra dịch vụ tồn tại, thuộc phòng khám và vẫn đang được phép đặt
  const serviceCheck = await pool.query(
    `SELECT id, name, price, duration_minutes
     FROM clinic_services
     WHERE id = $1 AND clinic_id = $2 AND status = 'Active'`,
    [serviceId, clinicId]
  );
  if (!serviceCheck.rows[0]) {
    throw new AppError(404, 'Service not found or is no longer bookable at this clinic', 'SERVICE_NOT_FOUND');
  }
  const service = serviceCheck.rows[0];

  // 4. Kiểm tra ngày giờ không nằm trong quá khứ
  validateNotPastTime(appointmentDate, appointmentTime);

  // 5. Kiểm tra giờ mở cửa và giờ nghỉ trưa của phòng khám
  await validateClinicHours(clinicId, appointmentDate, appointmentTime);

  // 6. Sinh mã đặt hẹn
  const bookingCode = await generateBookingCode();

  // 7. Chốt chặn sức chứa: không cho đặt nếu khung giờ đã đầy
  await ensureSlotAvailable(clinicId, appointmentDate, appointmentTime);

  // 8. Áp dụng quy tắc sẵn sàng đặt lịch dùng chung (địa chỉ, SĐT, giờ mở cửa,
  // dịch vụ khả dụng và còn ít nhất một khung giờ trống trong tương lai).
  await assertClinicBookable(clinicId, { hasValidatedSlot: true });

  // 9. Lưu vào database với payment_status = 'PAID'
// Payment confirmation is handled by the verified payment callback.
  const insertQuery = `
    INSERT INTO appointments (
      booking_code,
      user_id,
      pet_id,
      clinic_id,
      service_id,
      appointment_date,
      appointment_time,
      status,
      total_price,
      payment_method,
      payment_status,
      refund_amount,
      refund_method
    ) VALUES ($1, $2, $3, $4, $5, $6, $7, 'PENDING', $8, $9, 'PENDING', 0, NULL)
    RETURNING id
  `;
  const insertRes = await pool.query(insertQuery, [
    bookingCode,
    userId,
    petId,
    clinicId,
    serviceId,
    appointmentDate,
    appointmentTime,
    service.price,
    paymentMethod,
  ]);

  const newId = insertRes.rows[0].id;
  const detailQuery = `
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
      false AS is_reviewed
    FROM appointments a
    JOIN users u ON a.user_id = u.id
    JOIN pets p ON a.pet_id = p.id
    JOIN clinics c ON a.clinic_id = c.id
    JOIN clinic_services cs ON a.service_id = cs.id
    WHERE a.id = $1
  `;
  const detailRes = await pool.query(detailQuery, [newId]);

  // Email xác nhận đặt lịch: fire-and-forget (không await) để không làm chậm
  // response trả về app. Lịch hẹn ở luồng này đã ở trạng thái CONFIRMED ngay khi
  // tạo nên gửi 1 lần tại đây; các lần gọi /payments/create sau đó trên cùng
  // lịch hẹn (đã PAID) sẽ không gửi lại.
  sendBookingConfirmationEmail(newId).catch((error) => {
    console.error('[BOOKING_MAIL] Failed to send booking confirmation:', error.message || error);
  });

  res.status(201).json({
    success: true,
    message: 'Appointment booked successfully',
    data: formatAppointment(detailRes.rows[0]),
  });
};

/**
 * 2. GET /v1/appointments/booked-slots
 * Trả về các khung giờ (theo giờ) đã kín lịch trong ngày của một phòng khám.
 * Query: clinicId, date (YYYY-MM-DD)
 */
exports.getBookedSlots = async (req, res) => {
  const clinicId = req.query.clinicId || req.query.clinic_id;
  const date = req.query.date;

  if (!clinicId || !date) {
    throw new AppError(400, 'clinicId and date are required', 'MISSING_QUERY_PARAMS');
  }
  if (!/^\d{4}-\d{2}-\d{2}$/.test(String(date))) {
    throw new AppError(400, 'Date must be in YYYY-MM-DD format', 'INVALID_DATE_FORMAT');
  }
  const uuidRegex = /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;
  if (!uuidRegex.test(String(clinicId))) {
    throw new AppError(400, 'Invalid clinic ID', 'INVALID_CLINIC_ID');
  }

  const clinicRes = await pool.query(
    'SELECT id, max_slots_per_hour FROM clinics WHERE id = $1',
    [clinicId]
  );
  if (clinicRes.rows.length === 0) {
    throw new AppError(404, 'Clinic not found', 'CLINIC_NOT_FOUND');
  }

  const maxSlotsPerHour =
    Number(clinicRes.rows[0].max_slots_per_hour) || DEFAULT_MAX_SLOTS_PER_HOUR;

  const { rows } = await pool.query(
    `SELECT EXTRACT(HOUR FROM appointment_time::time)::int AS hour, COUNT(*)::int AS booked
     FROM appointments
     WHERE clinic_id = $1
       AND appointment_date = $2::date
       AND UPPER(status) <> 'CANCELLED'
     GROUP BY EXTRACT(HOUR FROM appointment_time::time)
     HAVING COUNT(*) >= $3
     ORDER BY hour ASC`,
    [clinicId, date, maxSlotsPerHour]
  );

  const fullHours = rows.map((row) => Number(row.hour));

  res.json({
    success: true,
    data: {
      maxSlotsPerHour,
      fullHours,
    },
  });
};

/**
 * 3. GET /v1/appointments
 * Danh sách lịch hẹn (tab=upcoming hoặc tab=history)
 */
exports.listAppointments = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const { tab, petId, pet_id } = req.query;

  const targetPetId = petId || pet_id;
  const values = [userId];
  const conditions = ['a.user_id = $1'];

  if (targetPetId) {
    values.push(targetPetId);
    conditions.push(`a.pet_id = $${values.length}`);
  }

  let orderClause = `ORDER BY ${localStart} DESC, a.id`;
  if (tab) {
    conditions.push('p.user_id=a.user_id AND p.deleted_at IS NULL');
    if (tab === 'upcoming') conditions.push(activeBooking, `${localStart} > ${localNow}`);
    if (tab === 'history') conditions.push(`(${historical} OR (${activeBooking} AND ${localStart} <= ${localNow}))`);
    if (tab === 'timeline') conditions.push(`(${historical} OR (${activeBooking}))`);
    if (tab === 'schedule') {
      values.push(req.query.date);
      conditions.push(calendarBooking, `a.appointment_date = $${values.length}::date`);
    }
    if (tab === 'today') {
      conditions.push(calendarBooking,
        `a.appointment_date = ${localNow}::date`);
    }
    if (tab !== 'history') orderClause = `ORDER BY ${localStart} ASC, a.id`;
  }

  const query = `
    SELECT
      a.id,
      a.booking_code,
      a.user_id,
      u.full_name AS customer_name,
      u.email AS customer_email,
      a.pet_id,
      p.name AS pet_name,
      p.avatar_url AS pet_avatar_url,
      p.breed AS pet_breed,
      p.health_id AS pet_health_id,
      a.clinic_id,
      c.name AS clinic_name,
      c.address AS clinic_address,
      c.avatar_url AS clinic_avatar_url,
      c.phone_number AS clinic_phone_number,
      a.service_id,
      cs.name AS service_name,
      cs.duration_minutes AS service_duration_minutes,
      a.appointment_date::text,
      extract(epoch from ((${localStart}) AT TIME ZONE 'Asia/Ho_Chi_Minh')) * 1000 AS starts_at_ms,
      a.appointment_time,
      a.status,
      a.total_price::float AS total_price,
      a.payment_method,
      a.payment_status,
      a.refund_amount::float AS refund_amount,
      a.refund_method,
      a.cancel_reason,
      (cr.id IS NOT NULL) AS is_reviewed,
      a.created_at,
      a.updated_at
    FROM appointments a
    JOIN users u ON a.user_id = u.id
    JOIN pets p ON a.pet_id = p.id
    JOIN clinics c ON a.clinic_id = c.id
    JOIN clinic_services cs ON a.service_id = cs.id
    LEFT JOIN clinic_reviews cr ON cr.appointment_id = a.id
    WHERE ${conditions.join(' AND ')}
    ${orderClause}
  `;

  const { rows } = await pool.query(query, values);
  console.log(`[APPOINTMENT] Appointment list retrieved successfully. count=${rows.length}, userId=${userId}`);
  res.json({
    success: true,
    message: 'Retrieved appointments successfully',
    data: rows.map(formatAppointment),
  });
};

/**
 * 4. GET /v1/appointments/:appointmentId
 * Chi tiết lịch hẹn
 */
exports.getAppointment = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const { appointmentId } = req.params;

  const query = `
    SELECT
      a.*,
      u.full_name AS customer_name,
      u.email AS customer_email,
      (cr.id IS NOT NULL) AS is_reviewed,
      p.name AS pet_name,
      p.avatar_url AS pet_avatar_url,
      p.breed AS pet_breed,
      p.health_id AS pet_health_id,
      c.name AS clinic_name,
      c.address AS clinic_address,
      c.avatar_url AS clinic_avatar_url,
      c.phone_number AS clinic_phone_number,
      cs.name AS service_name,
      cs.duration_minutes AS service_duration_minutes
    FROM appointments a
    JOIN users u ON a.user_id = u.id
    JOIN pets p ON a.pet_id = p.id
    JOIN clinics c ON a.clinic_id = c.id
    JOIN clinic_services cs ON a.service_id = cs.id
    LEFT JOIN clinic_reviews cr ON cr.appointment_id = a.id
    WHERE a.id = $1 AND a.user_id = $2
  `;

  const { rows } = await pool.query(query, [appointmentId, userId]);
  if (!rows[0]) {
    throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
  }
  console.log(`[APPOINTMENT] Appointment retrieved successfully. appointmentId=${req.params.appointmentId}, userId=${req.userId}`);
  res.json({
    success: true,
    message: 'Retrieved appointment details successfully',
    data: formatAppointment(rows[0]),
  });
};

/**
 * 5. GET /v1/appointments/:appointmentId/cancel-preview
 * Xem trước số tiền hoàn lại và thông báo chính sách hủy lịch trước khi xác nhận
 */
exports.getCancelPreview = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const { appointmentId } = req.params;

  const query = `
    SELECT
      a.*,
      u.full_name AS customer_name,
      u.email AS customer_email,
      c.name AS clinic_name,
      cs.name AS service_name
    FROM appointments a
    JOIN users u ON a.user_id = u.id
    JOIN clinics c ON a.clinic_id = c.id
    JOIN clinic_services cs ON a.service_id = cs.id
    WHERE a.id = $1 AND a.user_id = $2
  `;
  const { rows } = await pool.query(query, [appointmentId, userId]);
  if (!rows[0]) {
    throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
  }

  const appt = rows[0];
  if (appt.status === 'CANCELLED') {
    throw new AppError(400, 'This appointment has already been cancelled', 'ALREADY_CANCELLED');
  }
  if (appt.status === 'COMPLETED') {
    throw new AppError(400, 'Completed appointments cannot be cancelled', 'CANNOT_CANCEL');
  }

  const refundCalc = refundForAppointment(appt);

  res.json({
    success: true,
    message: 'Appointment cancellation refund preview',
    data: {
      appointment_id: appt.id,
      appointmentId: appt.id,
      booking_code: appt.booking_code,
      bookingCode: appt.booking_code,
      customer_name: appt.customer_name,
      customerName: appt.customer_name,
      clinic_name: appt.clinic_name,
      clinicName: appt.clinic_name,
      service_name: appt.service_name,
      serviceName: appt.service_name,
      appointment_date: appt.appointment_date instanceof Date ? appt.appointment_date.toISOString().slice(0, 10) : String(appt.appointment_date).slice(0, 10),
      appointmentDate: appt.appointment_date instanceof Date ? appt.appointment_date.toISOString().slice(0, 10) : String(appt.appointment_date).slice(0, 10),
      appointment_time: appt.appointment_time ? appt.appointment_time.slice(0, 5) : '',
      appointmentTime: appt.appointment_time ? appt.appointment_time.slice(0, 5) : '',
      total_price: Number(appt.total_price),
      totalPrice: Number(appt.total_price),
      payment_method: appt.payment_method || 'Pay at Clinic',
      paymentMethod: appt.payment_method || 'Pay at Clinic',
      hours_diff: refundCalc.hoursDiff,
      hoursDiff: refundCalc.hoursDiff,
      tier: refundCalc.tier,
      refund_rate: refundCalc.refundRate,
      refundRate: refundCalc.refundRate,
      refund_amount: refundCalc.refundAmount,
      refundAmount: refundCalc.refundAmount,
      cancellation_fee: refundCalc.cancellationFee,
      cancellationFee: refundCalc.cancellationFee,
      refund_method: appt.payment_method || 'Pay at Clinic',
      refundMethod: appt.payment_method || 'Pay at Clinic',
      refund_message: refundCalc.refundMessage,
      refundMessage: refundCalc.refundMessage,
      policy_message: refundCalc.policyMessage,
      policyMessage: refundCalc.policyMessage,
    },
  });
};

/**
 * 6. PATCH /v1/appointments/:appointmentId/reschedule
 * Dời lịch hẹn
 */
exports.rescheduleAppointment = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const { appointmentId } = req.params;
  const body = req.body;

  const currentQuery = 'SELECT * FROM appointments WHERE id = $1 AND user_id = $2';
  const currentRes = await pool.query(currentQuery, [appointmentId, userId]);
  if (!currentRes.rows[0]) {
    throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
  }
  const appt = currentRes.rows[0];

  if (appt.status === 'CANCELLED') {
    throw new AppError(400, 'Cancelled appointments cannot be rescheduled', 'CANNOT_RESCHEDULE');
  }
  if (appt.status === 'COMPLETED') {
    throw new AppError(400, 'Completed appointments cannot be rescheduled', 'CANNOT_RESCHEDULE');
  }

  let newPetId = body.petId || body.pet_id || appt.pet_id;
  let newServiceId = body.serviceId || body.service_id || appt.service_id;
  const newDate = body.appointmentDate || body.appointment_date || appt.appointment_date;
  let newTime = body.appointmentTime || body.appointment_time || appt.appointment_time;
  if (newTime.length > 5) newTime = newTime.slice(0, 5);

  // Kiểm tra thú cưng mới nếu có đổi
  if (newPetId !== appt.pet_id) {
    const petCheck = await pool.query(
      'SELECT id FROM pets WHERE id = $1 AND user_id = $2 AND deleted_at IS NULL',
      [newPetId, userId]
    );
    if (!petCheck.rows[0]) {
      throw new AppError(404, 'Pet not found or you do not have permission to manage it', 'PET_NOT_FOUND');
    }
  }

  // Kiểm tra dịch vụ mới (hoặc dịch vụ hiện tại) vẫn thuộc phòng khám và còn
  // được phép đặt. Không cho dời lịch sang một dịch vụ đã bị tắt.
  const serviceCheck = await pool.query(
    `SELECT id, price
     FROM clinic_services
     WHERE id = $1 AND clinic_id = $2 AND status = 'Active'`,
    [newServiceId, appt.clinic_id]
  );
  if (!serviceCheck.rows[0]) {
    throw new AppError(404, 'Service not found or is no longer bookable at this clinic', 'SERVICE_NOT_FOUND');
  }
  const newPrice = newServiceId !== appt.service_id ? serviceCheck.rows[0].price : appt.total_price;

  // Kiểm tra thời gian mới không trong quá khứ
  validateNotPastTime(newDate, newTime);

  // Kiểm tra giờ mở cửa và giờ nghỉ trưa của phòng khám
  await validateClinicHours(appt.clinic_id, newDate, newTime);

  // Nếu đổi ngày/giờ, chốt chặn sức chứa của khung giờ mới.
  const originalDate = String(appt.appointment_date).slice(0, 10);
  const originalTime = String(appt.appointment_time).slice(0, 5);
  if (newDate !== originalDate || newTime !== originalTime) {
    await ensureSlotAvailable(appt.clinic_id, newDate, newTime);
  }

  // Cập nhật
  const updateQuery = `
    UPDATE appointments
    SET
      pet_id = $1,
      service_id = $2,
      appointment_date = $3,
      appointment_time = $4,
      total_price = $5,
      updated_at = NOW()
    WHERE id = $6
    RETURNING id
  `;
  await pool.query(updateQuery, [newPetId, newServiceId, newDate, newTime, newPrice, appointmentId]);

  const detailQuery = `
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
    WHERE a.id = $1
  `;
  const detailRes = await pool.query(detailQuery, [appointmentId]);

  res.json({
    success: true,
    message: 'Appointment rescheduled successfully',
    data: formatAppointment(detailRes.rows[0]),
  });
};

/**
 * 7. PATCH /v1/appointments/:appointmentId/cancel
 * Hủy lịch hẹn và tính toán hoàn tiền theo chính sách 3 mốc thời gian
 */
exports.cancelAppointment = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const { appointmentId } = req.params;
  const body = req.body || {};
  const cancelReason = body.cancelReason || body.cancel_reason || 'Cancelled by user';

  const currentQuery = 'SELECT * FROM appointments WHERE id = $1 AND user_id = $2';
  const currentRes = await pool.query(currentQuery, [appointmentId, userId]);
  if (!currentRes.rows[0]) {
    throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
  }
  const appt = currentRes.rows[0];

  if (appt.status === 'CANCELLED') {
    throw new AppError(400, 'This appointment has already been cancelled', 'ALREADY_CANCELLED');
  }
  if (appt.status === 'COMPLETED') {
    throw new AppError(400, 'Completed appointments cannot be cancelled', 'CANNOT_CANCEL');
  }

  // Tính toán số tiền hoàn và thông báo theo 3 mốc thời gian
  const refundCalc = refundForAppointment(appt);
  const refundAmount = refundCalc.refundAmount;
  const refundMethod = appt.payment_status === 'UNPAID' ? null : (appt.payment_method || 'Pay at Clinic');
  const paymentStatus = appt.payment_status === 'UNPAID' ? 'UNPAID' : (refundAmount > 0 ? 'REFUNDED' : 'NON_REFUNDABLE');

  const updateQuery = `
    UPDATE appointments
    SET
      status = 'CANCELLED',
      cancel_reason = $1,
      refund_amount = $2,
      refund_method = $3,
      payment_status = $4,
      updated_at = NOW()
    WHERE id = $5 AND status NOT IN ('CANCELLED', 'COMPLETED') AND payment_status = $6
    RETURNING id
  `;
  const update = await pool.query(updateQuery, [cancelReason, refundAmount, refundMethod, paymentStatus, appointmentId, appt.payment_status]);
  if (!update.rowCount) {
    throw new AppError(409, 'Appointment changed. Refresh before cancelling.', 'APPOINTMENT_CHANGED');
  }

  const detailQuery = `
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
    WHERE a.id = $1
  `;
  const detailRes = await pool.query(detailQuery, [appointmentId]);
  const row = detailRes.rows[0];
  row.refund_message = refundCalc.refundMessage;

  res.json({
    success: true,
    message: 'Appointment cancelled successfully',
    refund: {
      hoursDiff: refundCalc.hoursDiff,
      tier: refundCalc.tier,
      refundAmount: refundAmount,
      refund_amount: refundAmount,
      refundMethod: refundMethod,
      refund_method: refundMethod,
      refundMessage: refundCalc.refundMessage,
      refund_message: refundCalc.refundMessage,
      paymentStatus: paymentStatus,
      payment_status: paymentStatus,
    },
    data: formatAppointment(row),
  });
};

exports.formatAppointment = formatAppointment;
exports.calculateRefund = calculateRefund;
exports.ensureSlotAvailable = ensureSlotAvailable;
exports.validateNotPastTime = validateNotPastTime;
exports.validateClinicHours = validateClinicHours;
exports.SLOT_FULLY_BOOKED_MESSAGE = SLOT_FULLY_BOOKED_MESSAGE;

