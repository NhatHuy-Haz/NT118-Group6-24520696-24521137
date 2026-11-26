const crypto = require('crypto');
const pool = require('../../config/db');
const AppError = require('../../utils/AppErorr');
const { sendOtpMail } = require('./mailService');

const OTP_TTL_MINUTES = 5;
const MAX_ATTEMPTS = 5;
const RESEND_COOLDOWN_SEC = 60;

const hashCode = (email, code) =>
  crypto.createHmac('sha256', getOtpSecret()).update(`${email}:${code}`).digest('hex');

function getOtpSecret() {
  if (!process.env.OTP_SECRET) throw new Error('OTP_SECRET is required');
  return process.env.OTP_SECRET;
}

async function createAndSendOtp(email) {
  email = email.trim().toLowerCase();
  const client = await pool.connect();
  let otpId;
  let inTransaction = false;

  try {
    await client.query('BEGIN');
    inTransaction = true;
    await client.query(`SELECT pg_advisory_xact_lock(hashtext('pettie:otp'), hashtext($1))`, [email]);

    const last = await client.query(
      `SELECT created_at FROM otps WHERE lower(email) = $1 ORDER BY created_at DESC LIMIT 1`,
      [email]
    );
    if (last.rows[0] && Date.now() - last.rows[0].created_at.getTime() < RESEND_COOLDOWN_SEC * 1000) {
      throw new AppError(429, `Please wait ${RESEND_COOLDOWN_SEC} seconds before requesting a new code`, 'OTP_COOLDOWN');
    }

    // Vô hiệu hóa các mã cũ còn hiệu lực
    await client.query(`UPDATE otps SET is_used = true WHERE lower(email) = $1 AND is_used = false`, [email]);

    const code = crypto.randomInt(0, 1000000).toString().padStart(6, '0');
    const inserted = await client.query(
      `INSERT INTO otps (email, code_hash, expires_at)
       VALUES ($1, $2, NOW() + ($3 || ' minutes')::interval) RETURNING id`,
      [email, hashCode(email, code), String(OTP_TTL_MINUTES)]
    );
    otpId = inserted.rows[0].id;
    await client.query('COMMIT');
    inTransaction = false;

    try {
      await sendOtpMail(email, code);
    } catch (error) {
      await pool.query('UPDATE otps SET is_used = true WHERE id = $1 AND is_used = false', [otpId]);
      throw error;
    }
  } catch (error) {
    if (inTransaction) await client.query('ROLLBACK');
    throw error;
  } finally {
    client.release();
  }
}

async function verifyOtp(email, code) {
  email = email.trim().toLowerCase();
  const client = await pool.connect();
  let invalidCode = false;

  try {
    await client.query('BEGIN');
    const { rows } = await client.query(
      `SELECT * FROM otps WHERE lower(email) = $1 AND is_used = false
       ORDER BY created_at DESC LIMIT 1 FOR UPDATE`,
      [email]
    );
    const otp = rows[0];

    if (!otp || otp.expires_at < new Date()) {
      throw new AppError(400, 'OTP code is invalid or has expired', 'OTP_INVALID');
    }
    if (otp.attempt_count >= MAX_ATTEMPTS) {
      throw new AppError(429, 'You have entered the wrong code too many times, please request a new code', 'OTP_TOO_MANY_ATTEMPTS');
    }

    const expected = Buffer.from(otp.code_hash, 'hex');
    const actual = Buffer.from(hashCode(email, code), 'hex');
    const matches = expected.length === actual.length && crypto.timingSafeEqual(expected, actual);

    if (matches) {
      await client.query('UPDATE otps SET is_used = true WHERE id = $1', [otp.id]);
    } else {
      await client.query('UPDATE otps SET attempt_count = attempt_count + 1 WHERE id = $1', [otp.id]);
      invalidCode = true;
    }
    await client.query('COMMIT');
  } catch (error) {
    await client.query('ROLLBACK');
    throw error;
  } finally {
    client.release();
  }

  if (invalidCode) throw new AppError(400, 'OTP code is incorrect', 'OTP_INVALID');
}

module.exports = { createAndSendOtp, verifyOtp };