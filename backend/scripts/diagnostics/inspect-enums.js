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
  for (const type of ['record_type', 'vaccination_status', 'attachment_owner_type']) {
    try {
      const r = await pool.query("SELECT unnest(enum_range(NULL::" + type + "))::text AS v");
      console.log(type + ':', r.rows.map((x) => x.v).join(', '));
    } catch (e) {
      console.log(type, 'ERROR', e.message);
    }
  }
  await pool.end();
})().catch((e) => { console.error(e); process.exit(1); });
