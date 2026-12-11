/**
 * Validates that database/pettie_db.sql runs cleanly on a brand-new database
 * (not just on the existing one), then drops the scratch database.
 *
 * Usage: node scripts/test-fresh-sql.js
 */

const fs = require('fs');
const path = require('path');
const { Client } = require('pg');
require('dotenv').config();

const SQL_FILE = path.join(__dirname, '..', '..', '..', 'database', 'pettie_db.sql');
const SCRATCH_DB = 'pettie_seed_test';

const baseConfig = {
  host: process.env.DB_HOST,
  port: process.env.DB_PORT,
  user: process.env.DB_USER,
  password: process.env.DB_PASSWORD,
};

async function main() {
  const admin = new Client({ ...baseConfig, database: 'postgres' });
  await admin.connect();
  console.log('[FRESH] Connected to postgres');

  await admin.query(`DROP DATABASE IF EXISTS ${SCRATCH_DB} WITH (FORCE)`);
  await admin.query(`CREATE DATABASE ${SCRATCH_DB}`);
  console.log(`[FRESH] Created scratch database ${SCRATCH_DB}`);

  const client = new Client({ ...baseConfig, database: SCRATCH_DB });
  await client.connect();

  try {
    const sql = fs.readFileSync(SQL_FILE, 'utf8');
    await client.query(sql);
    console.log('[FRESH] pettie_db.sql executed without errors');

    const tables = [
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
    ];
    for (const table of tables) {
      const { rows } = await client.query(`SELECT count(*)::int AS n FROM "${table}"`);
      console.log(`  ${table.padEnd(24)} ${rows[0].n}`);
    }

    const buddy = await client.query(
      `SELECT count(*)::int AS n FROM appointments
        WHERE pet_id = 'd1111111-1111-4111-8111-111111111111' AND status = 'COMPLETED'`
    );
    const records = await client.query(
      `SELECT count(*)::int AS n FROM medical_records
        WHERE pet_id = 'd1111111-1111-4111-8111-111111111111'`
    );
    console.log(`Buddy COMPLETED appointments: ${buddy.rows[0].n}`);
    console.log(`Buddy medical records: ${records.rows[0].n}`);

    if (buddy.rows[0].n !== 3 || records.rows[0].n !== 3) {
      throw new Error('Buddy appointment/medical-record mapping is not 3/3');
    }
    console.log('[FRESH] OK');
  } finally {
    await client.end();
    await admin.query(`DROP DATABASE IF EXISTS ${SCRATCH_DB} WITH (FORCE)`);
    console.log(`[FRESH] Dropped scratch database ${SCRATCH_DB}`);
    await admin.end();
  }
}

main().catch((error) => {
  console.error('[FRESH] FAILED:', error.message);
  if (error.position) console.error('Position:', error.position);
  if (error.where) console.error('Where:', error.where);
  process.exitCode = 1;
});
