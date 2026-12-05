const router = require('express').Router();
const controller = require('../controllers/paymentController');
const requireAuth = require('../middlewares/auth');

// Public: Stripe redirect + webhook. Giao dịch được xác thực bằng Stripe
// session/signature và metadata appointmentId lưu trong Stripe.
router.get('/stripe/success', controller.stripeSuccess);
router.get('/stripe/cancel', controller.stripeCancel);
router.post('/stripe/webhook', controller.stripeWebhook);

// Private: chỉ app gọi kèm JWT, browser không bao giờ mở trực tiếp các route này.
router.post('/create', requireAuth, controller.createPayment);
router.get('/status/:appointmentId', requireAuth, controller.getPaymentStatus);

module.exports = router;
