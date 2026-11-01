const router = require('express').Router();
const rateLimit = require('express-rate-limit');
const c = require('../controllers/authController');
const validate = require('../middlewares/validate');
const requireAuth = require('../middlewares/auth');
const s = require('../validators/authSchemas');

router.use(
  rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 50,
    standardHeaders: true,
    legacyHeaders: false,
    message: { success: false, error: { code: 'TOO_MANY_REQUESTS', message: 'Bạn thao tác quá nhanh, thử lại sau' } },
  })
);

router.post('/register', validate(s.register), c.register);
router.post('/login', validate(s.login), c.login);
router.post('/firebase', validate(s.firebase), c.firebase);
router.post('/otp/send', validate(s.otpSend), c.otpSend);
router.post('/otp/verify', validate(s.otpVerify), c.otpVerify);
router.post('/password/reset', validate(s.passwordReset), c.passwordReset);
router.post('/logout', requireAuth, c.logout);

module.exports = router;