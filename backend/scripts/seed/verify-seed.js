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
    `SELECT id, full_name, email, role, clinic_id, auth_provider, email_verified_at IS NOT NULL AS verified
       FROM users ORDER BY email`
  );
  console.log('USERS');
  users.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const pets = await pool.query(
    `SELECT p.id, p.name, s.name AS species, p.gender::text, p.breed, p.weight_kg,
            p.date_of_birth::text AS dob, p.health_id, p.last_vet_visit_date::text AS last_vet_visit_date, u.email
       FROM pets p JOIN pet_species s ON s.id = p.species_id
       JOIN users u ON u.id = p.user_id ORDER BY p.name`
  );
  console.log('\nPETS');
  pets.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const allergies = await pool.query(
    `SELECT p.name AS pet_name, pa.allergen FROM pet_allergies pa JOIN pets p ON p.id=pa.pet_id ORDER BY p.name, pa.allergen`
  );
  console.log('\nPET ALLERGIES');
  allergies.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const adminLink = await pool.query(
    `SELECT u.email, u.role, u.clinic_id, c.name AS clinic_name
       FROM users u LEFT JOIN clinics c ON c.id = u.clinic_id
      WHERE lower(u.email) = '24520696@gm.uit.edu.vn'`
  );
  console.log('\nADMIN LINK');
  adminLink.rows.forEach((r) => console.log(' ', JSON.stringify(r)));

  const tables = ['users','pets','pet_allergies','clinics','clinic_opening_hours','clinic_services','service_categories','pet_species',
    'attachments','examinations','final_diagnoses','medications','medical_records','clinic_reviews','appointments','task_completions','task_pets','tasks','vaccinations','otps'];
  console.log('\nCOUNTS');
  for (const t of tables) {
    const { rows } = await pool.query(`SELECT count(*)::int AS n FROM "${t}"`);
    console.log(`  ${t.padEnd(24)} ${rows[0].n}`);
  }

  const seq = await pool.query("SELECT last_value FROM pet_health_id_seq");
  console.log('\npet_health_id_seq last_value:', seq.rows[0].last_value);

  await pool.end();
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
