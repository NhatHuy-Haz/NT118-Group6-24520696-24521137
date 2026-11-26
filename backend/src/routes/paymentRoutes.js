const router = require('express').Router();
const controller = require('../controllers/paymentController');
const requireAuth = require('../middlewares/auth');

// Public webhooks & sandbox web gateway
router.post('/momo-ipn', controller.momoIpn);
router.post('/zalopay-callback', controller.zalopayCallback);
router.get('/sandbox-gateway', controller.renderSandboxGateway);
router.post('/sandbox-gateway/confirm', controller.confirmSandboxGateway);

// Private endpoints requiring JWT auth
router.post('/create', requireAuth, controller.createPayment);
router.get('/status/:appointmentId', requireAuth, controller.getPaymentStatus);

module.exports = router;
