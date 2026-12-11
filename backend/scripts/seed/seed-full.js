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

  const buddy = await pool.query(
    `SELECT id, name, species_id, gender::text AS gender, breed, weight_kg,
            date_of_birth::text AS date_of_birth, health_id
       FROM pets WHERE id = 'd1111111-1111-4111-8111-111111111111'`
  );
  const whisker = await pool.query(
    `SELECT id, name, species_id, gender::text AS gender, breed, weight_kg,
            date_of_birth::text AS date_of_birth, health_id
       FROM pets WHERE id = 'd2222222-2222-4222-8222-222222222222'`
  );

  const buddyCompleted = await pool.query(
    `SELECT count(*)::int AS n FROM appointments
      WHERE pet_id = 'd1111111-1111-4111-8111-111111111111' AND status = 'COMPLETED'`
  );
  const buddyRecords = await pool.query(
    `SELECT count(*)::int AS n FROM medical_records
      WHERE pet_id = 'd1111111-1111-4111-8111-111111111111'`
  );
  const attachments = await pool.query(
    'SELECT file_name, file_url, file_type FROM attachments ORDER BY file_name'
  );

  const missingFiles = [];
  for (const row of attachments.rows) {
    const local = path.join(HEALTH_DIR, row.file_name);
    if (!fs.existsSync(local)) missingFiles.push(row.file_name);
  }

  const statusCounts = await pool.query(
    `SELECT status, count(*)::int AS n FROM appointments
      WHERE user_id = $1 GROUP BY status ORDER BY status`,
    [user.id]
  );

  // ------------------------------------------------------------------
  // Report
  // ------------------------------------------------------------------
  console.log('\n============================================================');
  console.log('  PETTIE SAMPLE DATASET - SEED RESULT');
  console.log('============================================================');
  console.log(`Database : ${process.env.DB_NAME}`);
  console.log(`SQL file : ${SQL_FILE}`);
  console.log('\nTest accounts (password: 123456)');
  console.log('  - pvnhathuy202@gmail.com  (Phan Vu Nhat Huy)  [main]');
  console.log('  - huypvn@suctremmt.com    (Menu)              [review user]');
  console.log('  - pvnhathuy204@gmail.com  (Nhat Huy)          [review user]');
  console.log(`\nMain user id       : ${user.id}`);
  console.log(`Password verified  : ${passwordOk ? 'YES' : 'NO'}`);
  console.log(`auth_provider      : ${user.auth_provider}`);
  console.log(`email_verified_at  : ${user.email_verified_at ? 'set' : 'NULL'}`);

  console.log('\nPets');
  for (const pet of [...buddy.rows, ...whisker.rows]) {
    console.log(
      `  - ${pet.name} (${pet.health_id}) species=${pet.species_id} gender=${pet.gender} ` +
        `breed=${pet.breed} weight=${pet.weight_kg}kg dob=${pet.date_of_birth}`
    );
  }
  console.log(`Buddy COMPLETED appointments : ${buddyCompleted.rows[0].n}`);
  console.log(`Buddy medical records        : ${buddyRecords.rows[0].n}`);

  console.log('\nMain user appointments by status');
  for (const row of statusCounts.rows) {
    console.log(`  - ${row.status}: ${row.n}`);
  }

  console.log('\nAttachments');
  console.log(`  rows: ${attachments.rows.length}, missing files: ${missingFiles.length}`);
  for (const row of attachments.rows) {
    console.log(`  - ${row.file_name} (${row.file_type}) -> ${row.file_url}`);
  }

  console.log('\nRow counts');
  for (const table of REPORT_ORDER) {
    console.log(`  ${table.padEnd(24)} ${counts[table]}`);
  }

  console.log('\nHealth files');
  for (const row of generated) {
    console.log(`  - ${row.file} (${row.type}, ${row.bytes} bytes)`);
  }

  const expected = [...PDF_FILES, ...JPG_FILES].map((f) => f.name);
  const extra = fileReport.filter((r) => r.type === 'removed').map((r) => r.file);

  const problems = [];
  if (!passwordOk) problems.push('Password hash does not match 123456');
  if (buddyCompleted.rows[0].n < 3) problems.push('Buddy has fewer than 3 COMPLETED appointments');
  if (buddyRecords.rows[0].n !== 3) problems.push('Buddy does not have exactly 3 medical records');
  if (attachments.rows.length !== 12) problems.push('attachments table does not have 12 rows');
  if (missingFiles.length) problems.push(`Missing files: ${missingFiles.join(', ')}`);
  if (generated.length !== expected.length) problems.push('Generated file count is not 12');

  console.log('\n============================================================');
  if (problems.length) {
    console.log('RESULT: FAILED');
    problems.forEach((p) => console.log(`  - ${p}`));
    process.exitCode = 1;
  } else {
    console.log('RESULT: OK - database seeded and 12 attachment files verified.');
  }
  if (extra.length) {
    console.log(`Removed stale files: ${extra.join(', ')}`);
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
