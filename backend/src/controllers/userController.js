const pool = require('../config/db');
const AppError = require('../utils/AppErorr');

exports.me = async (req, res) => {
  const { rows } = await pool.query(
    `SELECT id, full_name, email, phone_number, gender, date_of_birth,
            avatar_url, auth_provider, email_verified_at
     FROM users WHERE id = $1`,
    [req.userId]
  );

  if (!rows[0]) throw new AppError(404, 'Không tìm thấy người dùng', 'USER_NOT_FOUND');
  res.json({ success: true, message: 'Lấy thông tin thành công', data: rows[0] });
};
