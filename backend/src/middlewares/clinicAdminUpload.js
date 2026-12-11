const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const multer = require('multer');
const AppError = require('../utils/AppError');

const HEALTH_DIR = path.join(__dirname, '../../uploads', 'health');
const CLINIC_DIR = path.join(__dirname, '../../uploads', 'clinics');
fs.mkdirSync(HEALTH_DIR, { recursive: true });
fs.mkdirSync(CLINIC_DIR, { recursive: true });

const HEALTH_TYPES = {
  'application/pdf': '.pdf',
  'image/jpeg': '.jpg',
  'image/png': '.png',
};

const AVATAR_TYPES = {
  'image/jpeg': '.jpg',
  'image/png': '.png',
  'image/webp': '.webp',
};

const makeStorage = (dir, types) =>
  multer.diskStorage({
    destination: (req, file, cb) => cb(null, dir),
    filename: (req, file, cb) => cb(null, `${crypto.randomUUID()}${types[file.mimetype]}`),
  });

const medicalUpload = multer({
  storage: makeStorage(HEALTH_DIR, HEALTH_TYPES),
  limits: { fileSize: 10 * 1024 * 1024, files: 9 },
  fileFilter: (req, file, cb) => {
    if (!HEALTH_TYPES[file.mimetype]) {
      return cb(new AppError(400, 'Only PDF, JPG and PNG files are allowed', 'INVALID_FILE_TYPE'));
    }
    if (file.fieldname === 'prescription_file' && file.mimetype !== 'application/pdf') {
      return cb(new AppError(400, 'Prescription must be a PDF file', 'INVALID_PRESCRIPTION_TYPE'));
    }
    return cb(null, true);
  },
}).fields([
  { name: 'test_results', maxCount: 8 },
  { name: 'prescription_file', maxCount: 1 },
]);

const clinicAvatarUpload = multer({
  storage: makeStorage(CLINIC_DIR, AVATAR_TYPES),
  limits: { fileSize: 2 * 1024 * 1024, files: 1 },
  fileFilter: (req, file, cb) => {
    if (!AVATAR_TYPES[file.mimetype]) {
      return cb(new AppError(400, 'Only JPG, PNG and WEBP images are allowed', 'INVALID_IMAGE_TYPE'));
    }
    return cb(null, true);
  },
}).fields([
  { name: 'avatar', maxCount: 1 },
  { name: 'image', maxCount: 1 },
  { name: 'file', maxCount: 1 },
]);

// Convert multer errors into the project's AppError shape.
const wrapUpload = (middleware) => (req, res, next) =>
  middleware(req, res, (err) => {
    if (!err) return next();
    if (err instanceof multer.MulterError) {
      return next(new AppError(400, err.message, 'UPLOAD_ERROR'));
    }
    return next(err);
  });

const flattenFiles = (req) => {
  if (Array.isArray(req.files)) return req.files;
  if (req.files && typeof req.files === 'object') {
    return Object.values(req.files).flat();
  }
  return req.file ? [req.file] : [];
};

const cleanupFiles = async (files) => {
  for (const file of files || []) {
    if (!file || !file.path) continue;
    try {
      await fs.promises.unlink(file.path);
    } catch (err) {
      if (err.code !== 'ENOENT') {
        console.error('[CLINIC ADMIN] Failed to remove uploaded file:', err.code);
      }
    }
  }
};

const removeClinicAvatar = async (avatarUrl) => {
  if (!avatarUrl || !avatarUrl.startsWith('/uploads/clinics/')) return;
  try {
    await fs.promises.unlink(path.join(CLINIC_DIR, path.basename(avatarUrl)));
  } catch (err) {
    if (err.code !== 'ENOENT') {
      console.error('[CLINIC ADMIN] Failed to remove clinic avatar:', err.code);
    }
  }
};

module.exports = {
  medicalUpload: wrapUpload(medicalUpload),
  clinicAvatarUpload: wrapUpload(clinicAvatarUpload),
  flattenFiles,
  cleanupFiles,
  removeClinicAvatar,
  HEALTH_DIR,
  CLINIC_DIR,
};
