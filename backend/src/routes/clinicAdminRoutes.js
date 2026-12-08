const router = require('express').Router();
const controller = require('../controllers/clinicAdminController');
const requireAuth = require('../middlewares/auth');
const clinicAdminAuth = require('../middlewares/clinicAdminAuth');
const {
  medicalUpload,
  clinicAvatarUpload,
} = require('../middlewares/clinicAdminUpload');

// Every clinic-admin endpoint requires a valid session belonging to a clinic admin.
router.use(requireAuth, clinicAdminAuth);

// Dashboard
router.get('/dashboard', controller.getDashboard);

// Appointments
router.get('/appointments', controller.listAppointments);
router.patch('/appointments/:appointmentId/status', controller.updateAppointmentStatus);

// Services
router.get('/services', controller.listServices);
router.post('/services', controller.createService);
router.patch('/services/:serviceId', controller.updateService);
router.delete('/services/:serviceId', controller.deleteService);

// Pet QR / Health ID lookup (protected by requireAuth + clinicAdminAuth above)
router.get('/pets/lookup', controller.lookupPetByCode);

// Medical records
router.get('/medical-records', controller.listMedicalRecords);
router.get('/medical-records/:recordId', controller.getMedicalRecord);
router.post('/medical-records', medicalUpload, controller.createMedicalRecord);
router.patch('/medical-records/:recordId', medicalUpload, controller.updateMedicalRecord);

// Clinic profile
router.get('/clinic', controller.getClinic);
router.patch('/clinic', controller.updateClinic);
router.post('/clinic/avatar', clinicAvatarUpload, controller.uploadClinicAvatar);
router.patch('/password', controller.changePassword);

module.exports = router;
