const crypto = require('crypto');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { OAuth2Client } = require('google-auth-library');
const pool = require('../../config/db');
const AppError = require('../../utils/AppErorr');
const { createAndSendOtp, verifyOtp } = require('../Mail/otpService');

const resetTokenError = () =>
  new AppError(400, 'Phiên đặt lại mật khẩu đã hết hạn', 'RESET_TOKEN_INVALID');

const toPublicUser = (user) => ({
  id: user.id,
  full_name: user.full_name,
  email: user.email,
  phone_number: user.phone_number,
  gender: user.gender,
  date_of_birth: user.date_of_birth,
  avatar_url: user.avatar_url,
  auth_provider: user.auth_provider,
  email_verified_at: user.email_verified_at,
});

const normalizeEmail = (email) => email.trim().toLowerCase();

const getJwtSecret = () => {
  if (!process.env.JWT_SECRET) throw new Error('JWT_SECRET is required');
  return process.env.JWT_SECRET;
};

const signAccessToken = (userId) =>
  jwt.sign({ sub: userId }, getJwtSecret(), { expiresIn: process.env.JWT_EXPIRES_IN || '7d' });

const getPasswordVersion = (passwordHash) =>
  crypto.createHmac('sha256', getJwtSecret()).update(passwordHash).digest('hex');

const signResetToken = (user) =>
  jwt.sign(
    { sub: user.id, typ: 'reset', pwdv: getPasswordVersion(user.password_hash) },
    getJwtSecret(),
    { expiresIn: '10m' }
  );

async function findUserByEmail(email) {
  const { rows } = await pool.query('SELECT * FROM users WHERE lower(email) = $1', [normalizeEmail(email)]);
  return rows[0];
}

// POST /auth/register -> đăng nhập luôn
async function register({ full_name, email, password, phone_number, gender, date_of_birth }) {
  email = normalizeEmail(email);
  if (await findUserByEmail(email)) {
    throw new AppError(409, 'Email đã được sử dụng', 'EMAIL_EXISTS');
  }
  // Trong authService.js
  const formattedGender = gender ? gender.toLowerCase() : null; // "male"
  const passwordHash = await bcrypt.hash(password, 10);
  const { rows } = await pool.query(
    `INSERT INTO users (full_name, email, password_hash, auth_provider, phone_number, gender,date_of_birth)
     VALUES ($1, $2, $3, 'email', $4, $5, $6) RETURNING *`,
    [full_name, email, passwordHash, phone_number || null, formattedGender, date_of_birth || null]
  );
  return { token: signAccessToken(rows[0].id), user: toPublicUser(rows[0]) };
}

// POST /auth/login
async function login({ email, password }) {
  const user = await findUserByEmail(email);
  const generic = new AppError(401, 'Email hoặc mật khẩu không đúng', 'INVALID_CREDENTIALS');

  if (!user || user.auth_provider !== 'email' || !user.password_hash) throw generic;
  if (!(await bcrypt.compare(password, user.password_hash))) throw generic;

  return { token: signAccessToken(user.id), user: toPublicUser(user) };
}

// POST /auth/otp/send (quên mật khẩu)
async function sendOtp({ email }) {
  email = normalizeEmail(email);
  const user = await findUserByEmail(email);
  if (user && user.auth_provider === 'email') {
    try {
      await createAndSendOtp(email);
    } catch (error) {
      if (error.code !== 'OTP_COOLDOWN') throw error;
    }
  }
  // Luôn trả thành công để không lộ email nào đã tồn tại
  return { email, otp_expires_in: 300, resend_after: 60 };
}

// POST /auth/otp/verify -> trả reset_token
async function verifyOtpCode({ email, code }) {
  email = normalizeEmail(email);
  const user = await findUserByEmail(email);
  if (!user || user.auth_provider !== 'email') {
    throw new AppError(400, 'Mã OTP không hợp lệ hoặc đã hết hạn', 'OTP_INVALID');
  }
  await verifyOtp(email, code);
  return { reset_token: signResetToken(user) };
}

// POST /auth/password/reset
async function resetPassword({ reset_token, new_password }) {
  let payload;
  try {
    payload = jwt.verify(reset_token, getJwtSecret());
  } catch {
    throw resetTokenError();
  }
  if (
    !payload ||
    typeof payload !== 'object' ||
    payload.typ !== 'reset' ||
    typeof payload.sub !== 'string' ||
    typeof payload.pwdv !== 'string' ||
    !/^[a-f\d]{64}$/i.test(payload.pwdv)
  ) {
    throw resetTokenError();
  }

  const { rows } = await pool.query(
    `SELECT id, password_hash FROM users
     WHERE id = $1 AND auth_provider = 'email'`,
    [payload.sub]
  );
  const user = rows[0];
  if (!user || !user.password_hash) throw resetTokenError();

  const expectedVersion = Buffer.from(getPasswordVersion(user.password_hash), 'hex');
  const tokenVersion = Buffer.from(payload.pwdv, 'hex');
  if (!crypto.timingSafeEqual(expectedVersion, tokenVersion)) throw resetTokenError();

  const hash = await bcrypt.hash(new_password, 10);
  const result = await pool.query(
    `UPDATE users SET password_hash = $1, updated_at = NOW()
     WHERE id = $2 AND password_hash = $3`,
    [hash, user.id, user.password_hash]
  );
  if (result.rowCount !== 1) throw resetTokenError();
}

const { initializeApp, getApps, applicationDefault } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');

if (!getApps().length) {
  initializeApp({ credential: applicationDefault() });
}

const PROVIDER_MAP = {
  'google.com': 'google',
  'facebook.com': 'facebook',
};

// POST /auth/firebase
async function loginWithFirebase({ id_token }) {
  if (!id_token) {
    throw new AppError(400, 'Thiếu id_token', 'ID_TOKEN_REQUIRED');
  }

  let decoded;
  try {
    decoded = await getAuth().verifyIdToken(id_token);
  } catch (err) {
    console.error('verifyIdToken failed:', err.message);
    throw new AppError(401, 'Firebase token không hợp lệ', 'FIREBASE_TOKEN_INVALID');
  }

  const provider = PROVIDER_MAP[decoded.firebase?.sign_in_provider];
  if (!provider) {
    throw new AppError(401, 'Phương thức đăng nhập không được hỗ trợ', 'PROVIDER_NOT_SUPPORTED');
  }
  if (!decoded.email) {
    throw new AppError(401, 'Tài khoản không cung cấp email', 'EMAIL_REQUIRED');
  }
  if (provider === 'google' && !decoded.email_verified) {
    throw new AppError(401, 'Email Google chưa được xác minh', 'FIREBASE_TOKEN_INVALID');
  }
  const email = normalizeEmail(decoded.email);

  const byProvider = await pool.query(
    `SELECT * FROM users WHERE auth_provider = $1 AND provider_user_id = $2`,
    [provider, decoded.uid]
  );
  let user = byProvider.rows[0];

  if (!user) {
    if (await findUserByEmail(email)) {
      throw new AppError(409, 'Email này đã đăng ký bằng phương thức khác', 'EMAIL_EXISTS');
    }
    const { rows } = await pool.query(
      `INSERT INTO users (full_name, email, auth_provider, provider_user_id, avatar_url, email_verified_at)
       VALUES ($1, $2, $3, $4, $5, NOW()) RETURNING *`,
      [
        (decoded.name || email.split('@')[0]).slice(0, 100),
        email,
        provider,
        decoded.uid,
        decoded.picture || null,
      ]
    );
    user = rows[0];
  }
  return { token: signAccessToken(user.id), user: toPublicUser(user) };
}

module.exports = { register, login, sendOtp, verifyOtpCode, resetPassword, loginWithFirebase };