const router = require('express').Router();
const controller = require('../controllers/appointmentController');
const requireAuth = require('../middlewares/auth');
const validate = require('../middlewares/validate');
const validateQuery = require('../middlewares/validateQuery');
const AppError = require('../utils/AppError');
const schemas = require('../validators/appointmentSchemas');

// 1. Kích hoạt Middleware xác thực người dùng cho toàn bộ router
router.use(requireAuth);

// 2. Validate param appointmentId (UUID)
router.param('appointmentId', (req, res, next, appointmentId) => {
  if (!schemas.appointmentId.safeParse(appointmentId).success) {
    return next(new AppError(400, 'Invalid appointment ID', 'INVALID_APPOINTMENT_ID'));
  }
  return next();
});

// 3. Các API quản lý lịch hẹn
// Đặt lịch hẹn mới
router.post('/appointments', validate(schemas.createAppointment), controller.createAppointment);

// Lấy danh sách lịch hẹn (tab=upcoming | history)
router.get('/appointments', validateQuery(schemas.listAppointmentsQuery), controller.listAppointments);

// Lấy các khung giờ đã kín lịch trong ngày (phải đứng TRƯỚC các route có :appointmentId)
router.get('/appointments/booked-slots', controller.getBookedSlots);

// Xem trước hoàn tiền khi hủy lịch
router.get('/appointments/:appointmentId/cancel-preview', controller.getCancelPreview);
router.get('/appointments/:appointmentId/refund-preview', controller.getCancelPreview);

// Chi tiết lịch hẹn
router.get('/appointments/:appointmentId', controller.getAppointment);

// Dời lịch hẹn
router.patch(
  '/appointments/:appointmentId/reschedule',
  validate(schemas.rescheduleAppointment),
  controller.rescheduleAppointment
);

// Hủy lịch hẹn
router.patch(
  '/appointments/:appointmentId/cancel',
  validate(schemas.cancelAppointment),
  controller.cancelAppointment
);

module.exports = router;
