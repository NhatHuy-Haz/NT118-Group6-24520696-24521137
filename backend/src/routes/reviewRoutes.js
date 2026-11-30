const router = require('express').Router();
const controller = require('../controllers/reviewController');
const requireAuth = require('../middlewares/auth');
const validate = require('../middlewares/validate');
const AppError = require('../utils/AppErorr');
const schemas = require('../validators/reviewSchemas');

// Validate param clinicId (UUID)
router.param('clinicId', (req, res, next, clinicId) => {
  if (!schemas.clinicId.safeParse(clinicId).success) {
    return next(new AppError(400, 'Invalid clinic ID', 'INVALID_CLINIC_ID'));
  }
  return next();
});

// 1. Tạo đánh giá phòng khám (yêu cầu JWT auth)
router.post('/reviews', requireAuth, validate(schemas.createReview), controller.createReview);

// 2. Lấy danh sách đánh giá của phòng khám (public / không bắt buộc auth)
router.get('/clinics/:clinicId/reviews', controller.getClinicReviews);

module.exports = router;
