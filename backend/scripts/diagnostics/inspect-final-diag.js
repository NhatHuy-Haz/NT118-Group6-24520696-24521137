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
  const r = await pool.query(
    "SELECT column_name,data_type,is_nullable FROM information_schema.columns WHERE table_name='final_diagnoses' ORDER BY ordinal_position"
  );
  console.log(r.rows.map((x) => `${x.column_name}:${x.data_type}${x.is_nullable === 'NO' ? ' NOTNULL' : ''}`).join(', '));
  // clinics
  const c = await pool.query("SELECT id,name,address FROM clinics LIMIT 5");
  console.log('CLINICS:', JSON.stringify(c.rows));
  const pets = await pool.query("SELECT id,name FROM pets WHERE name ILIKE '%Papat%' OR name ILIKE '%Lum%' OR name ILIKE '%Jiufen%'");
  console.log('PETS:', JSON.stringify(pets.rows));
  await pool.end();
})().catch((e) => { console.error(e); process.exit(1); });
