const router = require('express').Router();
const controller = require('../controllers/appointmentController');
const requireAuth = require('../middlewares/auth');
const validateQuery = require('../middlewares/validateQuery');
const schemas = require('../validators/taskSchemas');

router.use(requireAuth);
router.get(
  '/appointments',
  validateQuery(schemas.appointmentQuery),
  controller.listAppointments
);
router.get('/appointments/:appointmentId', controller.getAppointment);

module.exports = router;
