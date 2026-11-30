const router = require('express').Router();
const controller = require('../controllers/clinicController');
const validateQuery = require('../middlewares/validateQuery');
const AppError = require('../utils/AppErorr');
const schemas = require('../validators/clinicSchemas');

// Validate param clinicId (UUID) tự động cho các route chứa :clinicId
router.param('clinicId', (req, res, next, clinicId) => {
  if (!schemas.clinicId.safeParse(clinicId).success) {
    return next(new AppError(400, 'Invalid clinic ID', 'INVALID_CLINIC_ID'));
  }
  return next();
});

// 1. Tìm kiếm / lọc danh sách phòng khám
router.get('/clinics', validateQuery(schemas.listClinicsQuery), controller.listClinics);

// 2. Chi tiết phòng khám kèm giờ mở cửa
router.get('/clinics/:clinicId', controller.getClinic);

// 3. Danh sách dịch vụ và bảng giá của phòng khám
router.get('/clinics/:clinicId/services', controller.listClinicServices);

// 4. Danh sách danh mục dịch vụ
router.get('/service-categories', controller.listCategories);

module.exports = router;
