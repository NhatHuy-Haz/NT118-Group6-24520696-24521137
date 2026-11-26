const nodemailer = require('nodemailer');
const AppError = require('../../utils/AppErorr');

async function sendOtpMail(to, code) {
  const missing = ['SMTP_HOST', 'SMTP_USER', 'SMTP_PASS'].filter(name => !process.env[name]?.trim());
  if (missing.length) {
    console.error(`[OTP] Missing mail configuration: ${missing.join(', ')}`);
    throw new AppError(503, 'Email delivery is not configured. Please contact support.', 'OTP_MAIL_CONFIG');
  }
  const port = Number(process.env.SMTP_PORT || 587);
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    console.error('[OTP] Invalid mail configuration: SMTP_PORT');
    throw new AppError(503, 'Email delivery is not configured. Please contact support.', 'OTP_MAIL_CONFIG');
  }
  const transporter = nodemailer.createTransport({
    host: process.env.SMTP_HOST,
    port,
    secure: port === 465,
    auth: { user: process.env.SMTP_USER, pass: process.env.SMTP_PASS },
    connectionTimeout: 5000,
    greetingTimeout: 5000,
    socketTimeout: 10000,
    logger: false,
    debug: false,
  });
  try {
    const info = await transporter.sendMail({
      from: { name: 'Pettie', address: process.env.SMTP_USER },
      to,
      subject: 'Reset Password OTP',
      text: `Your OTP code is ${code}. This code is valid for 2 minutes. Do not share this code with anyone.`,
    });
    const accepted = (info.accepted || []).some(address => String(address).toLowerCase() === to.toLowerCase());
    if (!accepted || (info.rejected || []).length > 0) {
      throw new Error('Recipient not accepted');
    }
    console.log('[OTP] Email provider accepted recipient; inbox delivery is not confirmed.');
  } catch (error) {
    // Provider messages can contain addresses or credentials; log only diagnostic codes.
    const safeCode = /^[A-Z_]+$/.test(error.code || '') ? error.code : 'SMTP_REJECTED';
    const responseCode = Number.isInteger(error.responseCode) ? error.responseCode : 'none';
    console.error(`[OTP] Email provider failed: code=${safeCode}, responseCode=${responseCode}`);
    throw new AppError(503, 'Email provider could not accept the code. Please try again shortly.', 'OTP_MAIL_FAILED');
  } finally {
    transporter.close();
  }
}

module.exports = { sendOtpMail };
