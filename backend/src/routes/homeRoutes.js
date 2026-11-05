const router = require('express').Router();
const controller = require('../controllers/homeController');
const requireAuth = require('../middlewares/auth');
const validateQuery = require('../middlewares/validateQuery');
const schemas = require('../validators/taskSchemas');

router.get('/home/summary', requireAuth, validateQuery(schemas.homeQuery), controller.getSummary);

module.exports = router;
