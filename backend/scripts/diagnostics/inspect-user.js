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
  const r = await pool.query('SELECT id,email,full_name FROM users WHERE id=$1', ['3e2393c4-1cc4-415a-a48f-3cc0ba0ba89b']);
  console.log(JSON.stringify(r.rows));
  await pool.end();
})().catch((e) => { console.error(e); process.exit(1); });
