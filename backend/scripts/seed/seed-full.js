/**
 * Reset + seed the complete Pettie sample dataset.
 *
 * 1. TRUNCATE every data table with RESTART IDENTITY CASCADE
 *    (pet_species and service_categories are preserved).
 * 2. Reset pet_health_id_seq to 1.
 * 3. Execute database/pettie_db.sql (schema guards + full seed).
 * 4. Generate the 12 physical health attachment files.
 * 5. Print test credentials and per-table row counts.
 *
 * Usage: node scripts/seed/seed-full.js
 */

const fs = require('fs');
const path = require('path');
const bcrypt = require('bcryptjs');
const { Pool } = require('pg');
require('dotenv').config();

const { generateHealthFiles, HEALTH_DIR, PDF_FILES, JPG_FILES } = require('./generate-health-files');

const SQL_FILE = path.join(__dirname, '..', '..', '..', 'database', 'pettie_db.sql');

const DATA_TABLES = [
  'attachments',
  'vaccinations',
  'medications',
  'final_diagnoses',
  'examinations',
  'medical_records',
  'clinic_reviews',
  'appointments',
  'clinic_services',
  'clinic_opening_hours',
  'clinics',
  'task_completions',
  'task_pets',
  'tasks',
  'pet_allergies',
  'pets',
  'otps',
  'users',
];

const REPORT_ORDER = [
  'users',
  'pets',
  'pet_species',
  'pet_allergies',
  'tasks',
  'task_pets',
  'task_completions',
  'clinics',
  'clinic_opening_hours',
  'clinic_services',
  'service_categories',
  'appointments',
  'clinic_reviews',
  'medical_records',
  'examinations',
  'final_diagnoses',
  'medications',
  'attachments',
  'vaccinations',
  'otps',
];

const pool = new Pool({
  host: process.env.DB_HOST,
  port: process.env.DB_PORT,
  database: process.env.DB_NAME,
  user: process.env.DB_USER,
  password: process.env.DB_PASSWORD,
});

async function main() {
  if (!fs.existsSync(SQL_FILE)) {
    throw new Error(`SQL file not found: ${SQL_FILE}`);
  }

  const sql = fs.readFileSync(SQL_FILE, 'utf8');
  const client = await pool.connect();

  try {
    console.log(`[DB] Connected to ${process.env.DB_NAME}@${process.env.DB_HOST}:${process.env.DB_PORT}`);
    console.log('[DB] Truncating data tables with RESTART IDENTITY CASCADE...');

    await client.query('BEGIN');
    await client.query(`TRUNCATE TABLE ${DATA_TABLES.join(', ')} RESTART IDENTITY CASCADE`);
    await client.query('ALTER SEQUENCE IF EXISTS pet_health_id_seq RESTART WITH 1');
    console.log('[DB] Running database/pettie_db.sql ...');

    await client.query(sql);
    await client.query('COMMIT');
    console.log('[DB] Seed committed.');
  } catch (error) {
    await client.query('ROLLBACK').catch(() => {});
    throw error;
  } finally {
    client.release();
  }

  console.log('[FILES] Generating health attachment files...');
  const fileReport = generateHealthFiles();
  const generated = fileReport.filter((r) => r.type !== 'removed');
  console.log(`[FILES] ${generated.length} files ready in ${HEALTH_DIR}`);

  // ------------------------------------------------------------------
  // Verification
  // ------------------------------------------------------------------
  const counts = {};
  for (const table of REPORT_ORDER) {
    const { rows } = await pool.query(`SELECT count(*)::int AS n FROM "${table}"`);
    counts[table] = rows[0].n;
  }

  const mainUser = await pool.query(
    `SELECT id, full_name, email, password_hash, auth_provider, email_verified_at
       FROM users WHERE lower(email) = 'pvnhathuy202@gmail.com'`
  );
  if (!mainUser.rows[0]) throw new Error('Main user pvnhathuy202@gmail.com was not seeded');
  const user = mainUser.rows[0];
  const passwordOk = await bcrypt.compare('123456', user.password_hash);

  // ------------------------------------------------------------------
  // Verification
  // ------------------------------------------------------------------
  const counts = {};
  for (const table of REPORT_ORDER) {
    const { rows } = await pool.query(`SELECT count(*)::int AS n FROM "${table}"`);
    counts[table] = rows[0].n;
  }

  const mainUser = await pool.query(
    `SELECT id, full_name, email, password_hash, auth_provider, email_verified_at, role, clinic_id
       FROM users WHERE lower(email) = 'pvnhathuy202@gmail.com'`
  );
  if (!mainUser.rows[0]) throw new Error('Main user pvnhathuy202@gmail.com was not seeded');
  const user = mainUser.rows[0];
  const passwordOk = await bcrypt.compare('123456', user.password_hash);

  const adminUser = await pool.query(
    `SELECT id, full_name, email, role, clinic_id
       FROM users WHERE lower(email) = '24520696@gm.uit.edu.vn'`
  );
  const admin = adminUser.rows[0];
  const nonglam = await pool.query(`SELECT id, name FROM clinics WHERE name = 'Nong Lam Vet Hospital'`);

  const pets = await pool.query(
    `SELECT id, name, species_id, gender::text AS gender, breed, weight_kg,
            date_of_birth::text AS date_of_birth, health_id, last_vet_visit_date::text AS last_vet_visit_date
       FROM pets ORDER BY name`
  );
  const allergies = await pool.query(
    `SELECT p.name AS pet_name, pa.allergen
       FROM pet_allergies pa JOIN pets p ON p.id = pa.pet_id
      ORDER BY p.name, pa.allergen`
  );

  console.log('\n============================================================');
  console.log('  PETTIE SAMPLE DATASET - SEED RESULT');
  console.log('============================================================');
  console.log(`Database : ${process.env.DB_NAME}`);
  console.log(`SQL file : ${SQL_FILE}`);
  console.log('\nKept accounts (passwords preserved from existing hashes)');
  console.log('  - pvnhathuy202@gmail.com  (Phan Vu Nhat Huy)      [user]');
  console.log('  - 24520696@gm.uit.edu.vn  (Nong Lam Vet Hospital) [clinic_admin]');
  console.log(`\nMain user id       : ${user.id}`);
  console.log(`Password(123456)   : ${passwordOk ? 'YES' : 'NO'}`);
  console.log(`Main role/clinic   : ${user.role} / ${user.clinic_id}`);
  console.log(`Admin role/clinic  : ${admin ? admin.role : 'MISSING'} / ${admin ? admin.clinic_id : 'MISSING'}`);
  console.log(`Nong Lam clinic    : ${nonglam.rows[0] ? nonglam.rows[0].id : 'MISSING'}`);

  console.log('\nPets');
  for (const pet of pets.rows) {
    console.log(
      `  - ${pet.name} (${pet.health_id}) species=${pet.species_id} gender=${pet.gender} breed=${pet.breed} weight=${pet.weight_kg}kg dob=${pet.date_of_birth} last_vet_visit_date=${pet.last_vet_visit_date}`
    );
  }
  console.log('\nPet allergies');
  for (const a of allergies.rows) console.log(`  - ${a.pet_name}: ${a.allergen}`);

  console.log('\nRow counts');
  for (const table of REPORT_ORDER) {
    console.log(`  ${table.padEnd(24)} ${counts[table]}`);
  }

  const expectedCounts = {
    users: 2, pets: 2, pet_allergies: 3, clinics: 15, clinic_opening_hours: 105,
    clinic_services: 163, service_categories: 5, pet_species: 7,
    attachments: 0, examinations: 0, final_diagnoses: 0, medications: 0, medical_records: 0,
    clinic_reviews: 0, appointments: 0, task_completions: 0, task_pets: 0, tasks: 0, vaccinations: 0, otps: 0,
  };

  const problems = [];
  if (!passwordOk) problems.push('Main user password hash does not match 123456');
  if (!admin) problems.push('Admin user 24520696@gm.uit.edu.vn missing');
  if (admin && admin.role !== 'clinic_admin') problems.push('Admin role is not clinic_admin');
  if (admin && nonglam.rows[0] && admin.clinic_id !== nonglam.rows[0].id) problems.push('Admin clinic_id not linked to Nong Lam Vet Hospital');
  if (!nonglam.rows[0]) problems.push('Nong Lam Vet Hospital missing');
  for (const [k, v] of Object.entries(expectedCounts)) {
    if (counts[k] !== v) problems.push(`${k} expected ${v} got ${counts[k]}`);
  }

  console.log('\n============================================================');
  if (problems.length) {
    console.log('RESULT: FAILED');
    problems.forEach((p) => console.log(`  - ${p}`));
    process.exitCode = 1;
  } else {
    console.log('RESULT: OK - clean reseed verified (15 clinics, 163 services, 2 users, 2 pets).');
  }
  console.log('============================================================\n');
}

main()
  .catch((error) => {
    console.error('\n[ERROR] Seed failed:', error.message);
    if (error.detail) console.error('Detail:', error.detail);
    if (error.where) console.error('Where:', error.where);
    if (error.position) console.error('Position:', error.position);
    process.exitCode = 1;
  })
  .finally(async () => {
    await pool.end().catch(() => {});
  });
