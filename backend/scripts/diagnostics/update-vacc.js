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
    "UPDATE vaccinations SET status='Completed', vaccination_date='2025-12-15', next_due_date='2026-12-15', updated_at=NOW() WHERE pet_id='525ca21c-f8c5-4e34-bc69-f2ea36f3e316' AND vaccine_name='Rabies Annual Vaccine' RETURNING id,vaccine_name,vaccination_date,status"
  );
  console.log(JSON.stringify(r.rows));
  await pool.end();
})().catch((e) => { console.error(e); process.exit(1); });
