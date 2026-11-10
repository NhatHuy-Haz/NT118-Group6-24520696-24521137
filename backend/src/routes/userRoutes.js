const router = require('express').Router();
const controller = require('../controllers/userController');
const requireAuth = require('../middlewares/auth');
const validate = require('../middlewares/validate');
const schemas = require('../validators/userSchemas');
const uploadAvatar = require('../middlewares/userUpdateAva');
const fs = require('fs'); 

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
  uploadAvatar.single('avatar'), 
  normalizeBody,                 
  validate(schemas.updateProfile), 
  controller.updateMe            
);
router.use((err, req, res, next) => {
  if (req.file) fs.unlink(req.file.path, () => {});
  next(err);   
});
module.exports = router;