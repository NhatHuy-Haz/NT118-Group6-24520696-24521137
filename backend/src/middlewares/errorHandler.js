const AppError = require('../utils/AppErorr');

const send = (res, status, code, message) =>
  res.status(status).json({ success: false, error: { code, message } });

const notFound = (req, res) => send(res, 404, 'NOT_FOUND', 'Không tìm thấy đường dẫn');

const errorHandler = (err, req, res, next) => {
  if (err instanceof AppError) return send(res, err.status, err.code || 'ERROR', err.message);
  if (err.type === 'entity.parse.failed') return send(res, 400, 'INVALID_JSON', 'JSON không hợp lệ');
  if (err.code === '23505') return send(res, 409, 'CONFLICT', 'Dữ liệu đã tồn tại');
  console.error(err);
  send(res, 500, 'INTERNAL_ERROR', 'Lỗi máy chủ');
};

module.exports = { errorHandler, notFound };