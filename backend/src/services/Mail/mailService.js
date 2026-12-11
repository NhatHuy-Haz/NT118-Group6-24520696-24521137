const nodemailer = require('nodemailer');
const pool = require('../../config/db');
const AppError = require('../../utils/AppError');

function escapeHtml(value) {
  return String(value === undefined || value === null ? '' : value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function createTransporter({ label = 'MAIL', configErrorCode = 'OTP_MAIL_CONFIG' } = {}) {
  const missing = ['SMTP_HOST', 'SMTP_USER', 'SMTP_PASS'].filter(name => !process.env[name]?.trim());
  if (missing.length) {
    console.error(`[${label}] Missing mail configuration: ${missing.join(', ')}`);
    throw new AppError(503, 'Email delivery is not configured. Please contact support.', configErrorCode);
  }
  const port = Number(process.env.SMTP_PORT || 587);
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    console.error(`[${label}] Invalid mail configuration: SMTP_PORT`);
    throw new AppError(503, 'Email delivery is not configured. Please contact support.', configErrorCode);
  }
  return nodemailer.createTransport({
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
}

async function sendOtpMail(to, code) {
  let transporter = null;
  try {
    transporter = createTransporter({ label: 'OTP', configErrorCode: 'OTP_MAIL_CONFIG' });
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
    if (error instanceof AppError && error.code === 'OTP_MAIL_CONFIG') {
      throw error;
    }
    // Provider messages can contain addresses or credentials; log only diagnostic codes.
    const safeCode = /^[A-Z_]+$/.test(error.code || '') ? error.code : 'SMTP_REJECTED';
    const responseCode = Number.isInteger(error.responseCode) ? error.responseCode : 'none';
    console.error(`[OTP] Email provider failed: code=${safeCode}, responseCode=${responseCode}`);
    throw new AppError(503, 'Email provider could not accept the code. Please try again shortly.', 'OTP_MAIL_FAILED');
  } finally {
    if (transporter) transporter.close();
  }
}

/* ------------------------------------------------------------------ */
/* Booking confirmation email                                         */
/* ------------------------------------------------------------------ */

function formatAppointmentDate(value) {
  if (!value) return '-';
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  if (value instanceof Date) {
    return `${months[value.getMonth()]} ${String(value.getDate()).padStart(2, '0')}, ${value.getFullYear()}`;
  }
  const raw = String(value).slice(0, 10);
  const parts = raw.split('-').map(Number);
  if (parts.length === 3 && parts.every(Number.isFinite)) {
    return `${months[parts[1] - 1]} ${String(parts[2]).padStart(2, '0')}, ${parts[0]}`;
  }
  return raw;
}

function displayPaymentMethod(method) {
  const value = String(method || '').trim();
  const lower = value.toLowerCase();
  if (lower.includes('stripe') || lower.includes('card') || lower.includes('credit') || lower.includes('debit')) {
    return 'Credit Card';
  }
  if (lower.includes('clinic') || lower.includes('cash') || lower.includes('direct')) {
    return 'Pay at Clinic';
  }
  return value || 'Pay at Clinic';
}

function buildBookingConfirmationEmailHtml(data) {
  const detailRows = [
    ['Booking ID', data.bookingCode],
    ['Pet', data.petName],
    ['Service', data.serviceName],
    ['Clinic', data.clinicName],
    ['Address', data.clinicAddress],
    ['Date', data.dateLabel],
    ['Time', data.timeLabel],
    ['Payment Method', data.paymentMethodLabel],
    ['Total', data.totalLabel],
  ]
    .map(([label, value], index) => {
      const bg = index % 2 === 0 ? '#ffffff' : '#f8f9fc';
      return `<tr>
        <td style="padding:10px 14px;background:${bg};color:#5a5c69;font-size:14px;font-weight:600;width:150px;">${escapeHtml(label)}</td>
        <td style="padding:10px 14px;background:${bg};color:#2e3744;font-size:14px;">${escapeHtml(value || '-')}</td>
      </tr>`;
    })
    .join('');

  const paymentNote =
    data.paymentMethodLabel === 'Pay at Clinic'
      ? '<p style="margin:16px 0 0;color:#5a5c69;font-size:14px;line-height:1.6;">Payment will be collected upon your arrival at the clinic. We look forward to welcoming you and your pet!</p>'
      : String(data.paymentStatus || '').toUpperCase() === 'PAID'
        ? '<p style="margin:16px 0 0;color:#5a5c69;font-size:14px;line-height:1.6;">We have received your payment. We look forward to welcoming you and your pet!</p>'
        : '';

  return `<!DOCTYPE html>
<html lang="en">
<head><meta charset="utf-8"><title>Pettie - Booking Confirmed</title></head>
<body style="margin:0;padding:0;background:#f4f6fb;font-family:Arial,Helvetica,sans-serif;">
  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="background:#f4f6fb;padding:24px 12px;">
    <tr>
      <td align="center">
        <table role="presentation" width="600" cellspacing="0" cellpadding="0" style="max-width:600px;width:100%;background:#ffffff;border-radius:10px;overflow:hidden;">
          <tr>
            <td style="background:#4599ca;padding:22px 28px;color:#ffffff;text-align:center;">
              <div style="font-size:28px;font-weight:700;letter-spacing:2px;text-align:center;">PETTIE</div>
            </td>
          </tr>
          <tr>
            <td style="padding:28px;">
              <h1 style="margin:0 0 12px;font-size:22px;color:#2e3744;">Booking Confirmed</h1>
              <p style="margin:0 0 8px;color:#5a5c69;font-size:14px;line-height:1.6;">Hi ${escapeHtml(data.ownerName || 'there')},</p>
              <p style="margin:0 0 20px;color:#5a5c69;font-size:14px;line-height:1.6;">Your appointment for <strong style="color:#2e3744;">${escapeHtml(data.petName || 'your pet')}</strong> at <strong style="color:#2e3744;">${escapeHtml(data.clinicName || '')}</strong> is confirmed. Here are the details:</p>
              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="border:1px solid #e3e6f0;border-radius:8px;overflow:hidden;">
                ${detailRows}
              </table>
              ${paymentNote}
            </td>
          </tr>
          <tr>
            <td style="padding:16px 28px;background:#f8f9fc;color:#858796;font-size:12px;text-align:center;">
              Thank you for choosing Pettie!
            </td>
          </tr>
        </table>
      </td>
    </tr>
  </table>
</body>
</html>`;
}

/**
 * Gửi email xác nhận đặt lịch (subject: "Pettie - Booking Confirmed (#PT-XXXX)").
 * Tra cứu toàn bộ dữ liệu thật từ PostgreSQL theo appointmentId rồi điền vào
 * template HTML. Hàm này NÉM lỗi (AppError) nếu không gửi được — caller nên gọi
 * theo kiểu fire-and-forget (không await / bọc try-catch) để không làm chậm
 * response trả về client. Chống gửi trùng nằm ở caller: chỉ gọi khi trạng thái
 * lịch hẹn vừa chuyển sang CONFIRMED/PAID (update nguyên tử RETURNING id).
 */
async function sendBookingConfirmationEmail(appointmentId) {
  const { rows } = await pool.query(
    `SELECT a.booking_code, a.appointment_date, a.appointment_time,
            a.payment_method, a.payment_status, a.total_price::float AS total_price,
            u.full_name AS owner_name, u.email AS owner_email,
            p.name AS pet_name,
            c.name AS clinic_name, c.address AS clinic_address,
            cs.name AS service_name
     FROM appointments a
     JOIN users u ON u.id = a.user_id
     JOIN pets p ON p.id = a.pet_id
     JOIN clinics c ON c.id = a.clinic_id
     JOIN clinic_services cs ON cs.id = a.service_id
     WHERE a.id = $1`,
    [appointmentId]
  );
  const row = rows[0];
  if (!row) {
    throw new AppError(404, 'Appointment not found', 'APPOINTMENT_NOT_FOUND');
  }
  if (!row.owner_email) {
    throw new AppError(400, 'Recipient email is missing', 'BOOKING_MAIL_RECIPIENT_MISSING');
  }

  const data = {
    bookingCode: row.booking_code || String(appointmentId),
    ownerName: row.owner_name,
    clinicName: row.clinic_name,
    clinicAddress: row.clinic_address,
    petName: row.pet_name,
    serviceName: row.service_name,
    dateLabel: formatAppointmentDate(row.appointment_date),
    timeLabel: row.appointment_time ? String(row.appointment_time).slice(0, 5) : '-',
    paymentMethodLabel: displayPaymentMethod(row.payment_method),
    paymentStatus: row.payment_status,
    totalLabel: `$${(Number(row.total_price) || 0).toFixed(2)}`,
  };

  const html = buildBookingConfirmationEmailHtml(data);
  const text = [
    'Pettie - Booking Confirmed',
    '',
    `Hi ${data.ownerName || 'there'},`,
    `Your appointment for ${data.petName || 'your pet'} at ${data.clinicName || ''} is confirmed.`,
    '',
    `Booking ID: ${data.bookingCode}`,
    `Pet: ${data.petName || '-'}`,
    `Service: ${data.serviceName || '-'}`,
    `Clinic: ${data.clinicName || '-'}`,
    `Address: ${data.clinicAddress || '-'}`,
    `Date: ${data.dateLabel}`,
    `Time: ${data.timeLabel}`,
    `Payment Method: ${data.paymentMethodLabel}`,
    `Total: ${data.totalLabel}`,
  ].join('\n');

  const transporter = createTransporter({ label: 'BOOKING_MAIL', configErrorCode: 'BOOKING_MAIL_CONFIG' });
  try {
    const info = await transporter.sendMail({
      from: process.env.MAIL_FROM?.trim() || { name: 'Pettie', address: process.env.SMTP_USER },
      to: row.owner_email,
      subject: `Pettie - Booking Confirmed (${data.bookingCode})`,
      html,
      text,
    });
    const accepted = (info.accepted || []).some(
      address => String(address).toLowerCase() === String(row.owner_email).toLowerCase()
    );
    if (!accepted || (info.rejected || []).length > 0) {
      throw new Error('Recipient not accepted');
    }
    console.log(`[BOOKING_MAIL] Booking confirmation accepted for ${data.bookingCode}.`);
    return info;
  } catch (error) {
    if (error instanceof AppError) {
      throw error;
    }
    const safeCode = /^[A-Z_]+$/.test(error.code || '') ? error.code : 'SMTP_REJECTED';
    const responseCode = Number.isInteger(error.responseCode) ? error.responseCode : 'none';
    console.error(`[BOOKING_MAIL] Email provider failed: code=${safeCode}, responseCode=${responseCode}`);
    throw new AppError(503, 'Email provider could not accept the booking confirmation.', 'BOOKING_MAIL_FAILED');
  } finally {
    transporter.close();
  }
}

module.exports = { sendOtpMail, sendBookingConfirmationEmail, buildBookingConfirmationEmailHtml };
