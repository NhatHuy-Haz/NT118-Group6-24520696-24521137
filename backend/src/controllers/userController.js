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

  if (!rows[0]) throw new AppError(404, 'Không tìm thấy người dùng', 'USER_NOT_FOUND');
  res.json({ success: true, message: 'Lấy thông tin thành công', data: rows[0] });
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
    throw new AppError(400, 'Không có thông tin hợp lệ để cập nhật', 'VALIDATION_ERROR');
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

  if (!rows[0]) throw new AppError(404, 'Không tìm thấy người dùng', 'USER_NOT_FOUND');
  if (oldAvatar) removeAvatarFile(oldAvatar);         // (2) xóa ảnh cũ sau khi lưu thành công
  res.json({ success: true, message: 'Cập nhật thông tin thành công', data: rows[0] });
};

const fs = require('fs');
const path = require('path');

const AVATAR_PREFIX = '/uploads/avatars/';
const avatarDir = path.join(__dirname, '../../uploads/avatars'); // cùng thư mục với multer

// Chỉ xóa file nằm trong thư mục avatar của mình (avatar Google là link https nên bị bỏ qua)
function removeAvatarFile(avatarUrl) {
  if (!avatarUrl || !avatarUrl.startsWith(AVATAR_PREFIX)) return;
  fs.unlink(path.join(avatarDir, path.basename(avatarUrl)), () => {});
}

exports.deleteAvatar = async (req, res) => {
  const current = await pool.query('SELECT avatar_url FROM users WHERE id = $1', [req.userId]);
  if (!current.rows[0]) throw new AppError(404, 'Không tìm thấy người dùng', 'USER_NOT_FOUND');

  const { rows } = await pool.query(
    `UPDATE users SET avatar_url = NULL, updated_at = NOW()
     WHERE id = $1 RETURNING ${profileColumns}`,
    [req.userId]
  );

  removeAvatarFile(current.rows[0].avatar_url);
  res.json({ success: true, message: 'Đã xóa ảnh đại diện', data: rows[0] });
};