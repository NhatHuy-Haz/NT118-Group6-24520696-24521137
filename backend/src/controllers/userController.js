const pool = require('../config/db');
const AppError = require('../utils/AppErorr');
const { removeAvatarFile } = require('../middlewares/userUpdateAva');

const profileColumns = `id, full_name, email, phone_number, gender, date_of_birth,
                        avatar_url, auth_provider, email_verified_at`;
const editableFields = new Set(['full_name', 'phone_number', 'gender', 'date_of_birth', 'avatar_url']);

exports.me = async (req, res) => {
  const { rows } = await pool.query(
    `SELECT ${profileColumns} FROM users WHERE id = $1`,
    [req.userId]
  );

  if (!rows[0]) throw new AppError(404, 'User not found', 'USER_NOT_FOUND');
  console.log(`[USER] Profile retrieved successfully. userId=${req.userId}`);
  res.json({ success: true, message: 'Profile retrieved successfully', data: rows[0] });
};

exports.updateMe = async (req, res) => {
  const data = { ...req.body };

  if (req.file) {
    data.avatar_url = `/uploads/avatars/${req.file.filename}`;
  }

  const fields = Object.keys(data).filter((field) => editableFields.has(field));
  if (fields.length === 0) {
    throw new AppError(400, 'Validation error', 'VALIDATION_ERROR');
  }

  const values = fields.map((field) => data[field]);
  const assignments = fields.map((field, index) => `${field} = $${index + 1}`);
  values.push(req.userId);

  const { rows } = await pool.query(
    `WITH previous AS (
       SELECT id AS user_id, avatar_url AS old_avatar FROM users WHERE id = $${values.length} FOR UPDATE
     )
     UPDATE users
     SET ${assignments.join(', ')}, updated_at = NOW()
     FROM previous
     WHERE users.id = previous.user_id
     RETURNING ${profileColumns}, previous.old_avatar`,
    values
  );

  if (!rows[0]) throw new AppError(404, 'User not found', 'USER_NOT_FOUND');
  const { old_avatar, ...profile } = rows[0];
  if (req.file) {
    res.locals.avatarSaved = true;
    removeAvatarFile(old_avatar);
  }
  console.log(`[USER] Profile updated successfully. userId=${req.userId}`);
  res.json({ success: true, message: 'Profile updated successfully ', data: profile });
};
