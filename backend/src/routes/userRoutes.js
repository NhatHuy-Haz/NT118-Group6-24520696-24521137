const router = require('express').Router();
const controller = require('../controllers/userController');
const requireAuth = require('../middlewares/auth');
const validate = require('../middlewares/validate');
const schemas = require('../validators/userSchemas');
const uploadAvatar = require('../middlewares/userUpdateAva');
const fs = require('fs'); 
// multipart chỉ gửi được chuỗi: chuỗi rỗng "" nghĩa là muốn xóa giá trị (đặt null)
const normalizeBody = (req, res, next) => {
  req.body = Object.fromEntries(
    Object.entries(req.body || {}).map(([k, v]) => [k, v === '' ? null : v])
  );
  next();
};

router.get('/me', requireAuth, controller.me);
router.patch(
  '/me',
  requireAuth,
  uploadAvatar.single('avatar'), // 1. multer nhận ảnh + tách phần chữ vào req.body
  normalizeBody,                 // 2. đổi "" thành null
  validate(schemas.updateProfile), // 3. zod kiểm tra phần chữ
  controller.updateMe            // 4. lưu DB
);
router.delete('/me/avatar', requireAuth, controller.deleteAvatar);
router.use((err, req, res, next) => {
  if (req.file) fs.unlink(req.file.path, () => {});
  next(err);   // vẫn chuyển lỗi cho middleware xử lý lỗi chung
});
module.exports = router;