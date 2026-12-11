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
  const tables = await pool.query(
    "SELECT table_name FROM information_schema.tables WHERE table_schema='public' ORDER BY table_name"
  );
  console.log('TABLES:', tables.rows.map((r) => r.table_name).join(', '));

  const jiufen = await pool.query("SELECT id,name,user_id,species_id,breed FROM pets WHERE name ILIKE '%Jiufen%'");
  console.log('JIUFEN PETS:', JSON.stringify(jiufen.rows, null, 2));

  // schema of health-related tables
  for (const t of ['medical_records','vaccinations','examinations','diagnoses','medications','attachments']) {
    const cols = await pool.query(
      "SELECT column_name,data_type,is_nullable FROM information_schema.columns WHERE table_name=$1 ORDER BY ordinal_position",
      [t]
    );
    if (cols.rows.length) {
      console.log('---', t, '---');
      console.log(cols.rows.map((r) => `${r.column_name}:${r.data_type}${r.is_nullable === 'NO' ? ' NOTNULL' : ''}`).join(', '));
    }
  }
  await pool.end();
})().catch((e) => { console.error(e); process.exit(1); });
