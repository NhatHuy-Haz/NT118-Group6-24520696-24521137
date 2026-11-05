const jwt = require('jsonwebtoken');
const AppError = require('../utils/AppErorr');

module.exports = (req, res, next) => {
  const header = req.headers.authorization || '';
  const token = header.startsWith('Bearer ') ? header.slice(7) : null;
  if (!token) throw new AppError(401, 'Chưa đăng nhập', 'UNAUTHORIZED');

  let payload;
  try {
    payload = jwt.verify(token, process.env.JWT_SECRET);
  } catch {
    return next(new AppError(401, 'Token không hợp lệ hoặc đã hết hạn', 'TOKEN_INVALID'));
  }

  if (!payload || typeof payload !== 'object' || payload.typ || typeof payload.sub !== 'string') {
    return next(new AppError(401, 'Token không hợp lệ hoặc đã hết hạn', 'TOKEN_INVALID'));
  }
  req.userId = payload.sub;
  return next();
};