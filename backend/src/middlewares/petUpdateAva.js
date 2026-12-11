const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const multer = require('multer');
const AppError = require('../utils/AppError');

const PET_UPLOAD_DIR = path.join(__dirname, '../../uploads', 'pets');
fs.mkdirSync(PET_UPLOAD_DIR, { recursive: true });

const ALLOWED_TYPES = {
  'image/jpeg': '.jpg',
  'image/png': '.png',
  'image/webp': '.webp',
};

const upload = multer({
  storage: multer.diskStorage({
    destination: (req, file, cb) => cb(null, PET_UPLOAD_DIR),
    // Tên file ngẫu nhiên, đuôi lấy từ mimetype (không tin originalname)
    filename: (req, file, cb) =>
      cb(null, `${crypto.randomUUID()}${ALLOWED_TYPES[file.mimetype]}`),
  }),
  fileFilter: (req, file, cb) => {
    if (!ALLOWED_TYPES[file.mimetype]) {
      return cb(new AppError(400, 'Only JPG, PNG, and WEBP images are allowed', 'INVALID_IMAGE_TYPE'));
    }
    cb(null, true);
  },
  limits: { fileSize: 2 * 1024 * 1024, files: 1 }, // 5MB
});

const toAvatarUrl = (filename) => `/uploads/pets/${filename}`;

const removeFile = (filePath) => {
  fs.unlink(filePath, (err) => {
    if (err && err.code !== 'ENOENT') console.error('Cannot delete file:', err);
  });
};

// Xóa ảnh cũ dựa trên avatar_url lưu trong DB (chỉ xóa ảnh do server lưu)
const removeAvatarByUrl = (avatarUrl) => {
  if (!avatarUrl || !avatarUrl.startsWith('/uploads/pets/')) return;
  removeFile(path.join(PET_UPLOAD_DIR, path.basename(avatarUrl)));
};

// field name phía client gửi: "avatar"
const uploadPetAvatar = (req, res, next) => {
  upload.single('avatar')(req, res, (err) => {
    if (err) {
      if (err.code === 'LIMIT_FILE_SIZE') {
        return next(new AppError(400, 'Image size must not exceed 2MB', 'FILE_TOO_LARGE'));
      }
      if (err instanceof multer.MulterError) {
        return next(new AppError(400, 'Invalid image upload', 'INVALID_UPLOAD'));
      }
      return next(err);
    }
    // Nếu request lỗi sau đó (validate fail, DB lỗi...) thì xóa file vừa upload
    if (req.file) {
      res.on('finish', () => {
        if (res.statusCode >= 400 && !res.locals.avatarSaved) removeFile(req.file.path);
      });
    }
    next();
  });
};

module.exports = { uploadPetAvatar, toAvatarUrl, removeAvatarByUrl };