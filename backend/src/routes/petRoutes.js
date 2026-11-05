const router = require('express').Router();
const controller = require('../controllers/petController');
const requireAuth = require('../middlewares/auth');
const validate = require('../middlewares/validate');
const AppError = require('../utils/AppErorr');
const schemas = require('../validators/petSchemas');
const { uploadPetAvatar } = require('../middlewares/petUpdateAva'); // Middleware upload file

// 1. Kích hoạt Middleware xác thực tài khoản cho TẤT CẢ các route bên dưới
router.use(requireAuth);

// 2. Validate param petId (UUID) tự động cho tất cả các route có chứa :petId
router.param('petId', (req, res, next, petId) => {
  if (!schemas.petId.safeParse(petId).success) {
    return next(new AppError(400, 'Mã thú cưng không hợp lệ', 'INVALID_PET_ID'));
  }
  return next();
});

// 3. Danh sách các Route

// Loài thú cưng
router.get('/pet-species', controller.listSpecies);

// Quản lý thú cưng (Lưu ý: Multer uploadPetAvatar đứng TRƯỚC validate)
router.get('/pets', controller.listPets);
router.post('/pets', uploadPetAvatar, validate(schemas.createPet), controller.createPet);

router.get('/pets/:petId', controller.getPet);
router.patch('/pets/:petId', uploadPetAvatar, validate(schemas.updatePet), controller.updatePet);
router.delete('/pets/:petId', controller.deletePet);

// Dị ứng & Mã QR
router.get('/pets/:petId/allergies', controller.getAllergies);
router.put('/pets/:petId/allergies', validate(schemas.replaceAllergies), controller.replaceAllergies);
router.get('/pets/:petId/qr', controller.getQrInfo);

module.exports = router;