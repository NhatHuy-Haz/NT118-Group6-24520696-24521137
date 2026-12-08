const verifiedPayment = "a.payment_status='PAID' AND NULLIF(btrim(a.transaction_id),'') IS NOT NULL";
const paidBooking = `a.status='CONFIRMED' AND ${verifiedPayment}`;
const localStart = 'a.appointment_date + a.appointment_time::time';
const localNow = "(now() AT TIME ZONE 'Asia/Ho_Chi_Minh')";
const calendarBooking = `((${paidBooking}) OR (a.status='COMPLETED' AND ${verifiedPayment} AND ${localStart} <= ${localNow}))`;

async function appointments(userId, petId, date, db) {
  const { rowLimits, QUERY_TIMEOUT_MS } = require('../config/chatLimits');
  const period = date ? 'a.appointment_date=$3::date' : `${localStart} > ${localNow}`;
  const { rows } = await db.query({
    text: `SELECT p.name AS pet_name,s.name AS title,a.appointment_date::text,
      a.appointment_time,a.status,${localStart} < ${localNow} AS elapsed,
      c.name AS clinic_name,c.address AS clinic_address
      FROM appointments a JOIN pets p ON p.id=a.pet_id
      JOIN clinic_services s ON s.id=a.service_id JOIN clinics c ON c.id=a.clinic_id
      WHERE a.user_id=$1 AND p.user_id=$1 AND p.deleted_at IS NULL
      AND ($2::uuid IS NULL OR p.id=$2) AND ${date ? calendarBooking : paidBooking} AND ${period}
      ORDER BY ${localStart},a.id ${date ? '' : 'LIMIT ' + rowLimits.get_appointments}`,
    values: date ? [userId,petId,date] : [userId,petId],
    query_timeout: QUERY_TIMEOUT_MS,
  });
  return rows;
}
module.exports = { appointments, paidBooking, calendarBooking, localStart, localNow };
