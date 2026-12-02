const { test } = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const fs = require('node:fs');
const Module = require('node:module');
const { TEST_HOST } = require('../network.json');

// Load actual service code with isolated dependencies; never contact a real recipient.
function load(relativePath, replacements) {
  const filename = path.resolve(__dirname, relativePath);
  const loaded = new Module(filename, module);
  loaded.filename = filename;
  loaded.paths = Module._nodeModulePaths(path.dirname(filename));
  loaded.require = id => Object.hasOwn(replacements, id)
    ? replacements[id] : Module.prototype.require.call(loaded, id);
  loaded._compile(fs.readFileSync(filename, 'utf8'), filename);
  return loaded.exports;
}

test('mail requires configuration in development and checks provider recipient acceptance', async () => {
  const saved = { ...process.env };
  let sends = 0;
  let closes = 0;
  let rejection = false;
  const mail = load('../src/services/Mail/mailService.js', {
    nodemailer: { createTransport: options => {
      assert.equal(options.secure, false);
      return {
        sendMail: async message => {
          sends++;
          assert.match(message.text, /2 minutes/);
          if (rejection) throw Object.assign(new Error('private provider details'), { code: 'EAUTH', responseCode: 535 });
          return { accepted: sends === 1 ? [] : [message.to], rejected: [] };
        },
        close: () => { closes++; },
      };
    } },
  });
  try {
    process.env.NODE_ENV = 'development';
    delete process.env.SMTP_HOST;
    await assert.rejects(mail.sendOtpMail('recipient@example.invalid', '123456'), { code: 'OTP_MAIL_CONFIG' });
    assert.equal(sends, 0);
    process.env.SMTP_HOST = 'smtp.example.invalid';
    process.env.SMTP_USER = 'sender@example.invalid';
    process.env.SMTP_PASS = 'test-only';
    process.env.SMTP_PORT = '587';
    await assert.rejects(mail.sendOtpMail('recipient@example.invalid', '123456'), { code: 'OTP_MAIL_FAILED' });
    await mail.sendOtpMail('recipient@example.invalid', '123456');
    rejection = true;
    await assert.rejects(mail.sendOtpMail('recipient@example.invalid', '123456'), { code: 'OTP_MAIL_FAILED' });
    assert.equal(sends, 3);
    assert.equal(closes, 3);
  } finally {
    for (const key of Object.keys(process.env)) if (!(key in saved)) delete process.env[key];
    Object.assign(process.env, saved);
  }
});

test('missing OTP secret fails without acquiring a database connection', async () => {
  const saved = process.env.OTP_SECRET;
  delete process.env.OTP_SECRET;
  const otp = load('../src/services/Mail/otpService.js', {
    '../../config/db': { connect: () => { throw new Error('must not connect'); } },
    './mailService': { sendOtpMail: () => { throw new Error('must not send'); } },
  });
  try {
    await assert.rejects(otp.createAndSendOtp('recipient@example.invalid'), { code: 'OTP_CONFIG' });
  } finally {
    if (saved === undefined) delete process.env.OTP_SECRET;
    else process.env.OTP_SECRET = saved;
  }
});

test('real PostgreSQL + HTTP password-reset flow (mock email provider)', {
  skip: process.env.OTP_TEST_DATABASE !== '1',
}, async () => {
  require('dotenv').config({ path: path.resolve(__dirname, '../.env'), quiet: true });
  const { Pool } = require('pg');
  const pool = new Pool({
    host: process.env.DB_HOST, port: process.env.DB_PORT || 5432,
    database: process.env.DB_NAME, user: process.env.DB_USER, password: process.env.DB_PASSWORD,
    connectionTimeoutMillis: 5000,
  });
  const crypto = require('node:crypto');
  const email = `otp-test-${crypto.randomUUID()}@example.invalid`;
  const password = crypto.randomBytes(16).toString('hex');
  const newPassword = crypto.randomBytes(16).toString('hex');
  const deliveries = [];
  let failMail = false;
  const otp = load('../src/services/Mail/otpService.js', {
    '../../config/db': pool,
    './mailService': { sendOtpMail: async (recipient, code) => {
      if (failMail) throw new Error('simulated provider outage');
      deliveries.push({ recipient, code });
    } },
  });
  const auth = load('../src/services/Authentication/authService.js', {
    '../../config/db': pool, '../Mail/otpService': otp,
  });
  const controller = load('../src/controllers/authController.js', {
    '../services/Authentication/authService': auth,
  });
  const router = load('../src/routes/authRoutes.js', { '../controllers/authController': controller });
  const express = require('express');
  const app = express();
  app.use(express.json());
  app.use('/v1/auth', router);
  app.use(require('../src/middlewares/errorHandler').errorHandler);
  const server = await new Promise(resolve => { const s = app.listen(0, TEST_HOST, () => resolve(s)); });
  const post = async (endpoint, body) => {
    const response = await fetch(`http://${TEST_HOST}:${server.address().port}/v1/auth/${endpoint}`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
    });
    return { status: response.status, body: await response.json() };
  };
  const rows = async () => (await pool.query('SELECT * FROM otps WHERE email = $1 ORDER BY created_at DESC, id DESC', [email])).rows;
  const allowResend = () => pool.query("UPDATE otps SET created_at = clock_timestamp() - INTERVAL '61 seconds' WHERE email = $1", [email]);
  try {
    const registration = await post('register', { email, password, full_name: 'OTP regression fixture' });
    assert.equal(registration.status, 201);
    assert.equal(deliveries.length, 0, 'registration currently has no OTP requirement');

    const first = await post('otp/send', { email: ` ${email.toUpperCase()} ` });
    assert.equal(first.status, 200);
    assert.equal(first.body.data.otp_expires_in, 120);
    assert.equal(first.body.data.resend_after, 60);
    assert.equal(Date.parse(first.body.data.expires_at) - Date.parse(first.body.data.issued_at), 120000);
    assert.equal(first.body.data.delivery_status, 'provider_accepted');
    assert.equal(first.body.data.code, undefined);
    assert.equal(deliveries.length, 1, 'exactly one email per issuance');
    assert.equal(deliveries[0].recipient, email);
    assert.notEqual((await rows())[0].code_hash, deliveries[0].code);

    assert.equal((await post('otp/send', { email })).status, 429);
    assert.equal(deliveries.length, 1);
    await allowResend();
    failMail = true;
    assert.equal((await post('otp/send', { email })).status, 503);
    assert.equal((await rows()).length, 1, 'failed resend leaves no new row or cooldown');
    assert.equal((await rows())[0].is_used, false, 'previous code remains usable');
    failMail = false;
    assert.equal((await post('otp/send', { email })).status, 200);
    assert.equal(deliveries.length, 2);
    assert.notEqual(deliveries[0].code, deliveries[1].code);
    assert.equal((await rows()).filter(row => !row.is_used).length, 1);
    assert.equal((await post('otp/verify', { email, code: deliveries[0].code })).status, 400);
    const verified = await post('otp/verify', { email, code: deliveries[1].code });
    assert.equal(verified.status, 200);
    assert.equal((await post('otp/verify', { email, code: deliveries[1].code })).status, 400);
    assert.equal((await post('password/reset', { reset_token: verified.body.data.reset_token, new_password: newPassword })).status, 200);
    assert.equal((await post('login', { email, password: newPassword })).status, 200);
    assert.equal((await post('password/reset', { reset_token: verified.body.data.reset_token, new_password: password })).status, 400);

    await allowResend();
    assert.equal((await post('otp/send', { email })).status, 200);
    await pool.query('UPDATE otps SET expires_at = clock_timestamp() WHERE email = $1', [email]);
    assert.equal((await post('otp/verify', { email, code: deliveries[2].code })).status, 400);

    await allowResend();
    const simultaneous = await Promise.all([post('otp/send', { email }), post('otp/send', { email })]);
    assert.deepEqual(simultaneous.map(result => result.status).sort(), [200, 429]);
    assert.equal(deliveries.length, 4);
    const lastCode = deliveries[3].code;
    const wrongCode = lastCode === '000000' ? '000001' : '000000';
    for (let i = 0; i < 5; i++) assert.equal((await post('otp/verify', { email, code: wrongCode })).status, 400);
    assert.equal((await post('otp/verify', { email, code: lastCode })).status, 429);

    await pool.query('DELETE FROM otps WHERE email = $1', [email]);
    failMail = true;
    assert.equal((await post('otp/send', { email })).status, 503, 'initial provider failure is not reported as success');
    assert.equal((await rows()).length, 0);
    assert.equal((await post('otp/send', { email: 'not-registered@example.invalid' })).status, 400);
  } finally {
    await new Promise(resolve => server.close(resolve));
    await pool.query('DELETE FROM otps WHERE email = $1', [email]);
    await pool.query('DELETE FROM users WHERE email = $1', [email]);
    await pool.end();
  }
});
