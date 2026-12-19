const AppError = require('../utils/AppError');

const send = (res, status, code, message) =>
  res.status(status).json({ success: false, error: { code, message } });

const notFound = (req, res) => {
  console.warn(`[API] 404 Not Found: ${req.method} ${req.originalUrl}`);
  send(res, 404, 'NOT_FOUND', 'url not found');
};

const errorHandler = (err, req, res, next) => {
  if (err instanceof AppError) {
    console.warn(`[ERROR] ${err.code}: ${err.message} (HTTP ${err.status}) — ${req.method} ${req.originalUrl}`);
    return send(res, err.status, err.code || 'ERROR', err.message);
  }
  if (err.type === 'entity.parse.failed') {
    console.warn(`[ERROR] Invalid JSON body — ${req.method} ${req.originalUrl}`);
    return send(res, 400, 'INVALID_JSON', 'JSON not valid');
  }
  if (err.code === '23505') {
    console.warn(`[ERROR] Conflict (23505): Data already exists — ${req.method} ${req.originalUrl}`);
    return send(res, 409, 'CONFLICT', 'Data already exists');
  }
  console.error(`[ERROR] Unhandled error — ${req.method} ${req.originalUrl}:`, err);
  send(res, 500, 'INTERNAL_ERROR', 'Internal server error');
};

module.exports = { errorHandler, notFound };