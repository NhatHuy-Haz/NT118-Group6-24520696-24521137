const nodemailer = require('nodemailer');

const smtpPort = Number(process.env.SMTP_PORT || 587);
if (!Number.isInteger(smtpPort) || smtpPort < 1 || smtpPort > 65535) {
  throw new Error('SMTP_PORT must be an integer between 1 and 65535');
}

const smtpConfigured = Boolean(process.env.SMTP_HOST && process.env.SMTP_USER && process.env.SMTP_PASS);
const transporter = smtpConfigured
  ? nodemailer.createTransport({
      host: process.env.SMTP_HOST,
      port: smtpPort,
      secure: smtpPort === 465,
      auth: { user: process.env.SMTP_USER, pass: process.env.SMTP_PASS },
    })
  : null;

async function sendOtpMail(to, code) {
  if (process.env.NODE_ENV !== 'production') {
    console.log(`[DEV] OTP đặt lại mật khẩu cho ${to}: ${code}`);
    if (!transporter) return;
  }
  if (!transporter) throw new Error('SMTP_HOST, SMTP_USER, and SMTP_PASS are required to send OTP emails');
  await transporter.sendMail({
    from: `"Pettie" <${process.env.SMTP_USER}>`,
    to,
    subject: 'Đặt lại mật khẩu Pettie',
    text: `Mã OTP của bạn là ${code}. Mã có hiệu lực trong 5 phút. Không chia sẻ mã này cho bất kỳ ai.`,
  });
}

module.exports = { sendOtpMail };