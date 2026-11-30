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
    "SELECT t.typname FROM pg_type t JOIN pg_enum e ON t.oid=e.enumtypid GROUP BY t.typname"
  );
  console.log('ENUM TYPES:', r.rows.map((x) => x.typname).join(', '));
  for (const row of r.rows) {
    const v = await pool.query('SELECT unnest(enum_range(NULL::' + row.typname + '))::text AS v');
    console.log(row.typname + ':', v.rows.map((x) => x.v).join(', '));
  }
  await pool.end();
})().catch((e) => { console.error(e); process.exit(1); });
