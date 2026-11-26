const pool = require('../config/db');
const AppError = require('../utils/AppErorr');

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
  let oldAvatar = null;

  if (req.file) {
    data.avatar_url = `/uploads/avatars/${req.file.filename}`;
    const current = await pool.query('SELECT avatar_url FROM users WHERE id = $1', [req.userId]);
    oldAvatar = current.rows[0]?.avatar_url;          // (1) nhớ ảnh cũ
  }

  const fields = Object.keys(data).filter((field) => editableFields.has(field));
  if (fields.length === 0) {
    throw new AppError(400, 'Validation error', 'VALIDATION_ERROR');
  }

  const values = fields.map((field) => data[field]);
  const assignments = fields.map((field, index) => `${field} = $${index + 1}`);
  values.push(req.userId);

  const { rows } = await pool.query(
    `UPDATE users
     SET ${assignments.join(', ')}, updated_at = NOW()
     WHERE id = $${values.length}
     RETURNING ${profileColumns}`,
    values
  );

  if (!rows[0]) throw new AppError(404, 'User not found', 'USER_NOT_FOUND');
  if (oldAvatar) removeAvatarFile(oldAvatar);         // (2) xóa ảnh cũ sau khi lưu thành công
  console.log(`[USER] Profile updated successfully. userId=${req.userId}`);
  res.json({ success: true, message: 'Profile updated successfully ', data: rows[0] });
};
