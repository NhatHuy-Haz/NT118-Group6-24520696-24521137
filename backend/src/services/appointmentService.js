const verifiedPayment = "a.payment_status='PAID' AND NULLIF(btrim(a.transaction_id),'') IS NOT NULL";
// Chỉ dùng cho mục đích doanh thu / hoá đơn: đã xác nhận VÀ đã thanh toán có mã giao dịch.
const paidBooking = `a.status='CONFIRMED' AND ${verifiedPayment}`;
// Lịch hẹn đang hiệu lực, KHÔNG phụ thuộc phương thức hay trạng thái thanh toán:
//  - CONFIRMED: đã chốt (Stripe "Credit Card" PAID hoặc "Pay at Clinic" UNPAID).
//  - PENDING: đang trong phiên thanh toán; chỉ tính trong 1 giờ đầu để các phiên
//    thanh toán bị bỏ dở (Stripe chưa hoàn tất) không tồn đọng trong tab Upcoming.
const activeBooking = `(a.status='CONFIRMED' OR (a.status='PENDING' AND a.created_at > now() - interval '1 hour'))`;
const localStart = 'a.appointment_date + a.appointment_time::time';
const localNow = "(now() AT TIME ZONE 'Asia/Ho_Chi_Minh')";
const calendarBooking = `((${activeBooking}) OR (a.status='COMPLETED' AND ${localStart} <= ${localNow}))`;

async function appointments(userId, petId, date, db) {
  const { rowLimits, QUERY_TIMEOUT_MS } = require('../config/chat/chatLimits');
  const period = date ? 'a.appointment_date=$3::date' : `${localStart} > ${localNow}`;
  const { rows } = await db.query({
    text: `SELECT p.name AS pet_name,s.name AS title,a.appointment_date::text,
      a.appointment_time,a.status,${localStart} < ${localNow} AS elapsed,
      c.name AS clinic_name,c.address AS clinic_address
      FROM appointments a JOIN pets p ON p.id=a.pet_id
      JOIN clinic_services s ON s.id=a.service_id JOIN clinics c ON c.id=a.clinic_id
      WHERE a.user_id=$1 AND p.user_id=$1 AND p.deleted_at IS NULL
      AND ($2::uuid IS NULL OR p.id=$2) AND ${date ? calendarBooking : activeBooking} AND ${period}
      ORDER BY ${localStart},a.id ${date ? '' : 'LIMIT ' + rowLimits.get_appointments}`,
    values: date ? [userId,petId,date] : [userId,petId],
    query_timeout: QUERY_TIMEOUT_MS,
  });
  return rows;
}
module.exports = { appointments, paidBooking, activeBooking, calendarBooking, localStart, localNow };
