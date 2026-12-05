const { rowLimits, QUERY_TIMEOUT_MS } = require('../config/chatLimits');
// Payment callbacks promote an appointment to CONFIRMED and its payment to PAID together.
const eligibleUpcoming = `a.status='CONFIRMED' AND a.payment_status='PAID'
  AND a.appointment_date+a.appointment_time::time >= (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')`;

async function upcoming(userId, petId, db = require('../config/db')) {
  const { rows } = await db.query({
    text: `SELECT p.name AS pet_name,s.name AS title,a.appointment_date::text,
      a.appointment_time,c.name AS clinic_name,c.address AS clinic_address
    FROM appointments a JOIN pets p ON p.id=a.pet_id
    JOIN clinic_services s ON s.id=a.service_id JOIN clinics c ON c.id=a.clinic_id
    WHERE a.user_id=$1 AND p.user_id=$1 AND p.deleted_at IS NULL
      AND ($2::uuid IS NULL OR p.id=$2) AND ${eligibleUpcoming}
    ORDER BY a.appointment_date,a.appointment_time::time,a.id LIMIT ${rowLimits.get_appointments}`,
    values: [userId, petId],
    query_timeout: QUERY_TIMEOUT_MS,
  });
  return rows;
}
module.exports = { eligibleUpcoming, upcoming };
