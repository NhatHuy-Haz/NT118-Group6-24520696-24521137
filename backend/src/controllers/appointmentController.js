const pool = require('../config/db');
const AppError = require('../utils/AppErorr');
const appointmentService = require('../services/appointmentService');

const getUserPets = async (userId, petId) => {
  const values = [userId];
  let petFilter = '';
  if (petId) {
    values.push(petId);
    petFilter = ` AND id = $${values.length}`;
  }
  const { rows } = await pool.query(
    `SELECT id, name
     FROM pets
     WHERE user_id = $1 AND deleted_at IS NULL${petFilter}
     ORDER BY lower(name), id`,
    values
  );
  if (petId && !rows[0]) {
    throw new AppError(404, 'Pet is not found', 'PET_NOT_FOUND');
  }
  return rows;
};

exports.listAppointments = async (req, res) => {
  const { from, to, pet_id: petId } = req.validatedQuery;
  const pets = await getUserPets(req.userId, petId);
  const appointments = appointmentService.getMockAppointments({ pets, from, to, petId });
  console.log(`[APPOINTMENT] Appointment list retrieved successfully. count=${appointments.length}, userId=${req.userId}`);
  res.json({
    success: true,
    message: 'Get list of appointments successfully',
    data: appointments,
  });
};

exports.getAppointment = async (req, res) => {
  const pets = await getUserPets(req.userId);
  const appointment = appointmentService
    .getMockAppointments({ pets })
    .find((item) => item.id === req.params.appointmentId);
  if (!appointment) {
    throw new AppError(404, 'Appointment is not found', 'APPOINTMENT_NOT_FOUND');
  }
  console.log(`[APPOINTMENT] Appointment retrieved successfully. appointmentId=${req.params.appointmentId}, userId=${req.userId}`);
  res.json({
    success: true,
    message: 'Get appointment information successfully',
    data: appointment,
  });
};
