const router = require('express').Router();
const controller = require('../controllers/healthController');
const requireAuth = require('../middlewares/auth');
const AppError = require('../utils/AppErorr');
const schemas = require('../validators/healthSchemas');

router.use(requireAuth);

router.param('petId', (req, res, next, petId) => {
  if (!schemas.petId.safeParse(petId).success) {
    return next(new AppError(400, 'Invalid pet ID', 'INVALID_PET_ID'));
  }
  return next();
});

router.param('recordId', (req, res, next, recordId) => {
  if (!schemas.recordId.safeParse(recordId).success) {
    return next(new AppError(400, 'Invalid medical record ID', 'INVALID_MEDICAL_RECORD_ID'));
  }
  return next();
});

router.get('/pets/:petId/medical-history', controller.listMedicalHistory);
router.get('/pets/:petId/vaccinations', controller.listVaccinations);
router.get('/pets/:petId/qr-identity', controller.getQrIdentity);
router.get('/records/:recordId', controller.getRecordDetail);

module.exports = router;
