const AppError = require('../utils/AppErorr');

function requireBookingContact(clinic) {
  if (!clinic.address?.trim() || !clinic.phone_number?.trim()) {
    throw new AppError(409, 'This clinic is not ready to accept bookings yet.', 'CLINIC_NOT_READY');
  }
}

module.exports = { requireBookingContact };
