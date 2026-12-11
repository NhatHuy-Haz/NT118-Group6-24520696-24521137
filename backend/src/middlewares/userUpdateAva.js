const multer = require('multer');
const path = require('path');
const crypto = require('crypto');
const fs = require('fs');
const AppError = require('../utils/AppError');

const dir = path.join(__dirname, '../../uploads/avatars');
fs.mkdirSync(dir, { recursive: true });

exports.removeAvatarFile = (avatarUrl) => {
  if (!avatarUrl || !avatarUrl.startsWith('/uploads/avatars/')) return;
  fs.unlink(path.join(dir, path.basename(avatarUrl)), (err) => {
    if (err && err.code !== 'ENOENT') console.error('[USER] Avatar cleanup failed:', err.code);
  });
};

const EXT = { 'image/jpeg': '.jpg', 'image/png': '.png' };

const upload = multer({
  storage: multer.diskStorage({
    destination: dir,
    filename: (req, file, cb) => cb(null, crypto.randomUUID() + EXT[file.mimetype]),
  }),
  limits: { fileSize: 2 * 1024 * 1024 }, // 2MB
  fileFilter: (req, file, cb) =>
    EXT[file.mimetype]
      ? cb(null, true)
      : cb(new AppError(400, 'only JPG or PNG', 'AVATAR_INVALID')),
});

// Bọc lại để lỗi của multer (ví dụ ảnh quá nặng) trả về dạng AppError
exports.single = (field) => (req, res, next) => {
  upload.single(field)(req, res, (err) => {
    if (!err) {
      if (req.file) res.once('finish', () => {
        if (res.statusCode >= 400 && !res.locals.avatarSaved) {
          exports.removeAvatarFile(`/uploads/avatars/${req.file.filename}`);
        }
      });
      return next();
    }
    if (err instanceof multer.MulterError) {
      const msg = err.code === 'LIMIT_FILE_SIZE' ? 'Max 2MB' : 'Uploads fail';
      return next(new AppError(400, msg, 'AVATAR_INVALID'));
    }
    next(err);
  });
};
