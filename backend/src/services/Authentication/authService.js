const crypto = require('crypto');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { OAuth2Client } = require('google-auth-library');
const pool = require('../../config/db');
const AppError = require('../../utils/AppErorr');
const { createAndSendOtp, verifyOtp } = require('../Mail/otpService');

const resetTokenError = () =>
  new AppError(400, 'Password reset session has expired', 'RESET_TOKEN_INVALID');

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
  role: user.role || 'user',
  clinic_id: user.clinic_id || null,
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
    console.warn('[AUTH] Registration failed: Email already in use.');
    throw new AppError(409, 'Email has been used', 'EMAIL_EXISTS');
  }
  // Trong authService.js
  const formattedGender = gender ? gender.toLowerCase() : null; 
  const passwordHash = await bcrypt.hash(password, 10);
  const { rows } = await pool.query(
    `INSERT INTO users (full_name, email, password_hash, auth_provider, phone_number, gender,date_of_birth)
     VALUES ($1, $2, $3, 'email', $4, $5, $6) RETURNING *`,
    [full_name, email, passwordHash, phone_number || null, formattedGender, date_of_birth || null]
  );
  console.log(`[AUTH] User registered successfully. userId=${rows[0].id}`);
  return { token: signAccessToken(rows[0].id), user: toPublicUser(rows[0]) };
}

// POST /auth/login
async function login({ email, password }) {
  const user = await findUserByEmail(email);
  const generic = new AppError(401, 'Email or password is incorrect', 'INVALID_CREDENTIALS');

  if (!user || user.auth_provider !== 'email' || !user.password_hash) {
    console.warn('[AUTH] Login failed: Invalid credentials (user not found or wrong provider).');
    throw generic;
  }
  if (!(await bcrypt.compare(password, user.password_hash))) {
    console.warn('[AUTH] Login failed: Incorrect password.');
    throw generic;
  }

  console.log(`[AUTH] User login successful. userId=${user.id}`);
  return { token: signAccessToken(user.id), user: toPublicUser(user) };
}

// POST /auth/clinic/register
async function registerClinicAdmin({ clinicName, email, password }) {
  email = normalizeEmail(email);
  if (await findUserByEmail(email)) {
    console.warn('[AUTH] Clinic admin registration failed: Email already in use.');
    throw new AppError(409, 'Email has been used', 'EMAIL_EXISTS');
  }

  const passwordHash = await bcrypt.hash(password, 10);
  const client = await pool.connect();
  try {
    await client.query('BEGIN');

    const clinicRes = await client.query(
      `INSERT INTO clinics (name, address, phone_number, email, latitude, longitude)
       VALUES ($1, $2, $3, $4, $5, $6)
       RETURNING id, name`,
      [clinicName.trim(), 'Updating', null, email, 10.776889, 106.700806]
    );
    const clinic = clinicRes.rows[0];

    const userRes = await client.query(
      `INSERT INTO users (full_name, email, password_hash, auth_provider, role, clinic_id, email_verified_at)
       VALUES ($1, $2, $3, 'email', 'clinic_admin', $4, NOW())
       RETURNING *`,
      [clinicName.trim(), email, passwordHash, clinic.id]
    );

    await client.query('COMMIT');
    const user = userRes.rows[0];
    console.log(`[AUTH] Clinic admin registered. userId=${user.id} clinicId=${clinic.id}`);
    return {
      token: signAccessToken(user.id),
      user: toPublicUser(user),
      clinic: { id: clinic.id, name: clinic.name },
    };
  } catch (err) {
    await client.query('ROLLBACK');
    throw err;
  } finally {
    client.release();
  }
}

// POST /auth/clinic/login
async function loginClinicAdmin({ email, password }) {
  const user = await findUserByEmail(email);
  const generic = new AppError(401, 'Email or password is incorrect', 'INVALID_CREDENTIALS');

  if (!user || user.auth_provider !== 'email' || !user.password_hash) {
    console.warn('[AUTH] Clinic admin login failed: Invalid credentials.');
    throw generic;
  }
  if (!(await bcrypt.compare(password, user.password_hash))) {
    console.warn('[AUTH] Clinic admin login failed: Incorrect password.');
    throw generic;
  }
  if (user.role !== 'clinic_admin') {
    console.warn(`[AUTH] Clinic admin login rejected: role=${user.role || 'user'} userId=${user.id}`);
    throw new AppError(403, 'This account is not a clinic admin account. Please use the Pettie mobile app.', 'CLINIC_ADMIN_REQUIRED');
  }

  const clinicRes = await pool.query(
    'SELECT id, name FROM clinics WHERE id = $1',
    [user.clinic_id]
  );
  const clinic = clinicRes.rows[0] || null;
  if (!user.clinic_id || !clinic) {
    throw new AppError(403, 'Clinic admin account is not linked to a clinic. Please contact support.', 'CLINIC_NOT_LINKED');
  }

  console.log(`[AUTH] Clinic admin login successful. userId=${user.id} clinicId=${clinic.id}`);
  return {
    token: signAccessToken(user.id),
    user: toPublicUser(user),
    clinic: { id: clinic.id, name: clinic.name },
    // convenient flat fields for web admin
    userId: user.id,
    role: user.role,
    clinicId: clinic.id,
    clinicName: clinic.name,
  };
}

// POST /auth/otp/send (quên mật khẩu)
async function sendOtp({ email }) {
  email = normalizeEmail(email);
  const user = await findUserByEmail(email);
  if (!user || user.auth_provider !== 'email' || !user.password_hash) {
    console.warn('[OTP] Request cannot issue a password-reset code.');
    throw new AppError(400, 'Unable to send a reset code for this email. Check the address or use your original sign-in method.', 'OTP_UNAVAILABLE');
  }
  return createAndSendOtp(email);
}

// POST /auth/otp/verify -> trả reset_token
async function verifyOtpCode({ email, code }) {
  email = normalizeEmail(email);
  const user = await findUserByEmail(email);
  if (!user || user.auth_provider !== 'email') {
    console.warn('[AUTH] OTP verification failed: User not found or wrong auth provider.');
    throw new AppError(400, 'OTP code is invalid or has expired', 'OTP_INVALID');
  }
  await verifyOtp(email, code);
  console.log(`[AUTH] OTP verification successful. userId=${user.id}`);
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
  console.log(`[AUTH] Password reset successful. userId=${payload.sub}`);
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
    throw new AppError(400, 'id_token is required', 'ID_TOKEN_REQUIRED');
  }

  let decoded;
  try {
    decoded = await getAuth().verifyIdToken(id_token);
  } catch (err) {
    console.error('[AUTH] Firebase token verification failed:', err.message);
    throw new AppError(401, 'Firebase token is invalid', 'FIREBASE_TOKEN_INVALID');
  }

  const provider = PROVIDER_MAP[decoded.firebase?.sign_in_provider];
  if (!provider) {
    console.warn(`[AUTH] Firebase login failed: Unsupported provider '${decoded.firebase?.sign_in_provider}'.`);
    throw new AppError(401, 'Provider is not supported', 'PROVIDER_NOT_SUPPORTED');
  }
  if (!decoded.email) {
    console.warn('[AUTH] Firebase login failed: Account does not provide an email.');
    throw new AppError(401, 'Account does not provide an email', 'EMAIL_REQUIRED');
  }
  if (provider === 'google' && !decoded.email_verified) {
    console.warn('[AUTH] Firebase login failed: Google email is not verified.');
    throw new AppError(401, 'Google email has not been verified', 'FIREBASE_TOKEN_INVALID');
  }
  const email = normalizeEmail(decoded.email);

  const byProvider = await pool.query(
    `SELECT * FROM users WHERE auth_provider = $1 AND provider_user_id = $2`,
    [provider, decoded.uid]
  );
  let user = byProvider.rows[0];

  if (!user) {
    if (await findUserByEmail(email)) {
      console.warn('[AUTH] Firebase login failed: Email already in use by a different account.');
      throw new AppError(409, 'Email has been used', 'EMAIL_EXISTS');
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
    console.log(`[AUTH] New user registered via Firebase (${provider}). userId=${user.id}`);
  } else {
    console.log(`[AUTH] User login successful via Firebase (${provider}). userId=${user.id}`);
  }
  return { token: signAccessToken(user.id), user: toPublicUser(user) };
}

module.exports = {
  register,
  login,
  registerClinicAdmin,
  loginClinicAdmin,
  sendOtp,
  verifyOtpCode,
  resetPassword,
  loginWithFirebase,
};