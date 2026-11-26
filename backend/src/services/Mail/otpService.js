const crypto = require('crypto');
const pool = require('../../config/db');
const AppError = require('../../utils/AppErorr');
const { sendOtpMail } = require('./mailService');

const MAX_ATTEMPTS = 5;
const RESEND_COOLDOWN_SEC = 60;

const hashCode = (email, code) =>
  crypto.createHmac('sha256', getOtpSecret()).update(`${email}:${code}`).digest('hex');

function getOtpSecret() {
  if (!process.env.OTP_SECRET?.trim()) {
    console.error('[OTP] Missing configuration: OTP_SECRET');
    throw new AppError(503, 'Code verification is not configured. Please contact support.', 'OTP_CONFIG');
  }
  return process.env.OTP_SECRET;
}

async function createAndSendOtp(email) {
  email = email.trim().toLowerCase();
  let client;
  let inTransaction = false;

  try {
    getOtpSecret();
    client = await pool.connect();
    await client.query('BEGIN');
    inTransaction = true;
    await client.query(`SELECT pg_advisory_xact_lock(hashtext('pettie:otp'), hashtext($1))`, [email]);
    const last = await client.query(
      `SELECT created_at, code_hash FROM otps WHERE lower(email) = $1 ORDER BY created_at DESC, id DESC LIMIT 1`,
      [email]
    );
    if (last.rows[0] && Date.now() - last.rows[0].created_at.getTime() < RESEND_COOLDOWN_SEC * 1000) {
<<<<<<< HEAD
      throw new AppError(429, `Please wait ${RESEND_COOLDOWN_SEC} seconds before requesting a new code`, 'OTP_COOLDOWN');
=======
      throw new AppError(429, 'Please wait 60 seconds before requesting another code.', 'OTP_COOLDOWN');
>>>>>>> 3ede55d53cf14f84dc5dad9cebeaad76e4820da7
    }

    let code, codeHash;
    do {
      code = crypto.randomInt(0, 1000000).toString().padStart(6, '0');
      codeHash = hashCode(email, code);
    } while (last.rows[0] && codeHash === last.rows[0].code_hash);

    const inserted = await client.query(
      `INSERT INTO otps (email, code_hash, created_at, expires_at)
       VALUES ($1, $2, clock_timestamp(), clock_timestamp() + INTERVAL '120 seconds') RETURNING id`,
      [email, codeHash]
    );
    const otpId = inserted.rows[0].id;
    console.log('[OTP] Persistence staged; awaiting email provider.');
    // Keep the old code and cooldown unchanged if the provider rejects the new email.
    // Send/verify share this lock, so no request can consume an obsolete code mid-replacement.
    await sendOtpMail(email, code);
    await client.query(
      `UPDATE otps SET is_used = true WHERE lower(email) = $1 AND id <> $2 AND is_used = false`,
      [email, otpId]
    );
    const issued = await client.query(
      `WITH issuance AS (SELECT clock_timestamp() AS issued_at)
       UPDATE otps SET created_at = issuance.issued_at,
                       expires_at = issuance.issued_at + INTERVAL '120 seconds'
       FROM issuance WHERE id = $1 RETURNING created_at, expires_at`,
      [otpId]
    );
    await client.query('COMMIT');
    inTransaction = false;
    console.log('[OTP] Issuance committed; validity=120s.');
    return {
      email,
      otp_expires_in: 120,
      resend_after: RESEND_COOLDOWN_SEC,
      issued_at: issued.rows[0].created_at,
      expires_at: issued.rows[0].expires_at,
      delivery_status: 'provider_accepted',
    };
  } catch (error) {
    if (inTransaction) {
      try { await client.query('ROLLBACK'); }
      catch { console.error('[OTP] Rollback failed.'); }
    }
    if (error instanceof AppError) throw error;
    console.error('[OTP] Issuance failed; no success response returned.');
    throw new AppError(503, 'Unable to issue a code. Please try again shortly.', 'OTP_ISSUE_FAILED');
  } finally {
    if (client) client.release();
  }
}

async function verifyOtp(email, code) {
  email = email.trim().toLowerCase();
  const client = await pool.connect();
  let invalidCode = false;

  try {
    await client.query('BEGIN');
    await client.query(`SELECT pg_advisory_xact_lock(hashtext('pettie:otp'), hashtext($1))`, [email]);
    const { rows } = await client.query(
      `SELECT *, expires_at > clock_timestamp() AS is_valid FROM otps WHERE lower(email) = $1
       ORDER BY created_at DESC, id DESC LIMIT 1 FOR UPDATE`,
      [email]
    );
    const otp = rows[0];

    if (!otp || otp.is_used || !otp.is_valid) {
      console.warn('[OTP] Verification rejected: missing, used, or expired.');
      throw new AppError(400, 'OTP code is invalid or has expired', 'OTP_INVALID');
    }
    if (otp.attempt_count >= MAX_ATTEMPTS) {
      console.warn('[AUTH] OTP verification failed: Too many incorrect attempts.');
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

  if (invalidCode) {
    console.warn('[OTP] Verification rejected: incorrect code.');
    throw new AppError(400, 'OTP code is incorrect', 'OTP_INVALID');
  }
  console.log('[AUTH] OTP code verified successfully.');
}

module.exports = { createAndSendOtp, verifyOtp };