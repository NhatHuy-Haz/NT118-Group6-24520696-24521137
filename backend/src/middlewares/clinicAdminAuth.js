const pool = require('../config/db');
const AppError = require('../utils/AppError');

/**
 * Clinic admin authorization.
 * Must run after requireAuth so req.userId is available.
 * Guarantees req.clinicId belongs to the authenticated clinic_admin account.
 */
module.exports = async (req, res, next) => {
  try {
    const { rows } = await pool.query(
      'SELECT id, role, clinic_id FROM users WHERE id = $1',
      [req.userId]
    );

    const user = rows[0];
    if (!user || user.role !== 'clinic_admin' || !user.clinic_id) {
      return next(new AppError(403, 'Clinic admin access required', 'FORBIDDEN'));
    }

    req.clinicId = user.clinic_id;
    req.clinicAdmin = user;
    return next();
  } catch (err) {
    return next(err);
  }
};
