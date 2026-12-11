const { Pool } = require('pg');
require('dotenv').config();

const pool = new Pool({
  host: process.env.DB_HOST,
  port: process.env.DB_PORT,
  database: process.env.DB_NAME,
  user: process.env.DB_USER,
  password: process.env.DB_PASSWORD,
});

(async () => {
  const users = await pool.query(
    `SELECT id, full_name, email, auth_provider, email_verified_at IS NOT NULL AS verified
       FROM users ORDER BY created_at`
  );
  console.log('USERS');
  users.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const pets = await pool.query(
    `SELECT p.id, p.name, s.name AS species, p.gender::text, p.breed, p.weight_kg,
            p.date_of_birth::text AS dob, p.health_id, u.email
       FROM pets p JOIN pet_species s ON s.id = p.species_id
       JOIN users u ON u.id = p.user_id ORDER BY p.created_at`
  );
  console.log('\nPETS');
  pets.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const buddyAppts = await pool.query(
    `SELECT a.id, a.booking_code, a.appointment_date::text AS date, a.status, c.name AS clinic
       FROM appointments a JOIN clinics c ON c.id = a.clinic_id
      WHERE a.pet_id = 'd1111111-1111-4111-8111-111111111111'
      ORDER BY a.appointment_date DESC`
  );
  console.log('\nBUDDY APPOINTMENTS');
  buddyAppts.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const records = await pool.query(
    `SELECT mr.id, mr.record_type::text, mr.visit_date::text AS visit, mr.appointment_id,
            c.name AS clinic, fd.diagnosis
       FROM medical_records mr
       LEFT JOIN clinics c ON c.id = mr.clinic_id
       LEFT JOIN final_diagnoses fd ON fd.record_id = mr.id
      WHERE mr.pet_id = 'd1111111-1111-4111-8111-111111111111'
      ORDER BY mr.visit_date DESC`
  );
  console.log('\nBUDDY MEDICAL RECORDS');
  records.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const reviews = await pool.query(
    `SELECT cr.id, cr.rating, cr.user_id, cr.clinic_id, a.status AS appt_status, a.user_id AS appt_user
       FROM clinic_reviews cr JOIN appointments a ON a.id = cr.appointment_id
      ORDER BY cr.created_at LIMIT 5`
  );
  console.log('\nREVIEW -> APPOINTMENT SAMPLE');
  reviews.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const mismatchedReviews = await pool.query(
    `SELECT count(*)::int AS n FROM clinic_reviews cr
       JOIN appointments a ON a.id = cr.appointment_id
      WHERE a.user_id <> cr.user_id OR a.clinic_id <> cr.clinic_id OR a.status <> 'COMPLETED'`
  );
  console.log('\nReview/appointment mismatches:', mismatchedReviews.rows[0].n);

  const orphanReviews = await pool.query(
    `SELECT count(*)::int AS n FROM clinic_reviews cr
      LEFT JOIN appointments a ON a.id = cr.appointment_id WHERE a.id IS NULL`
  );
  console.log('Reviews with missing appointment:', orphanReviews.rows[0].n);

  const clinicAgg = await pool.query(
    `SELECT clinic_id, count(*)::int AS reviews, round(avg(rating)::numeric, 1) AS avg_rating
       FROM clinic_reviews GROUP BY clinic_id ORDER BY clinic_id`
  );
  console.log('\nREVIEW AGGREGATES PER CLINIC');
  clinicAgg.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const seq = await pool.query("SELECT last_value FROM pet_health_id_seq");
  console.log('\npet_health_id_seq last_value:', seq.rows[0].last_value);

  await pool.end();
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
