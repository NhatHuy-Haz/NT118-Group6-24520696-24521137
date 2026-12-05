let stripeClient = null;

/**
 * Secret key Stripe đang cấu hình (test mode: sk_test_...).
 */
function getStripeSecretKey() {
  return String(process.env.STRIPE_SECRET_KEY || '').trim();
}

/**
 * Kiểm tra backend đã cấu hình Stripe hay chưa.
 * Không log giá trị khóa để tránh lộ thông tin.
 */
function isStripeConfigured() {
  return getStripeSecretKey().length > 0;
}

/**
 * Khởi tạo (lazy) Stripe client dùng chung cho toàn bộ backend.
 */
function getStripe() {
  const secretKey = getStripeSecretKey();
  if (!secretKey) {
    throw new Error('STRIPE_SECRET_KEY is not configured');
  }
  if (!stripeClient) {
    const Stripe = require('stripe');
    stripeClient = new Stripe(secretKey);
  }
  return stripeClient;
}

/**
 * Đơn vị tiền tệ của dữ liệu trong DB.
 *
 * Database hiện lưu giá dịch vụ (clinic_services.price / appointments.total_price)
 * theo USD, nên mặc định là 'usd'. Nếu dữ liệu chuyển sang VND thì đặt
 * STRIPE_CURRENCY=vnd trong backend/.env (không cần sửa code).
 */
function getStripeCurrency() {
  return String(process.env.STRIPE_CURRENCY || 'usd').trim().toLowerCase();
}

/**
 * Chuyển số tiền trong DB sang đơn vị nhỏ nhất mà Stripe yêu cầu:
 * - Tiền tệ không có phần thập phân (VND, JPY, KRW...): truyền số nguyên.
 * - Tiền tệ có phần thập phân (USD, EUR...): nhân 100 để ra cents.
 */
function toStripeUnitAmount(amount, currency) {
  const value = Number(amount);
  if (!Number.isFinite(value) || value < 0) {
    throw new Error('Invalid payment amount');
  }

  const zeroDecimalCurrencies = [
    'bif', 'clp', 'djf', 'gnf', 'jpy', 'kmf', 'krw', 'mga',
    'pyg', 'rwf', 'ugx', 'vnd', 'vuv', 'xaf', 'xof', 'xpf',
  ];

  if (zeroDecimalCurrencies.includes(String(currency).toLowerCase())) {
    return Math.round(value);
  }
  return Math.round(value * 100);
}

module.exports = {
  getStripe,
  getStripeSecretKey,
  isStripeConfigured,
  getStripeCurrency,
  toStripeUnitAmount,
};
