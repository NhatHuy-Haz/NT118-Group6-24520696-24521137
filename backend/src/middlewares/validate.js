module.exports = (schema) => (req, res, next) => {
  const result = schema.safeParse(req.body);
  if (!result.success) {
    return res.status(400).json({
      success: false,
      error: {
        code: 'VALIDATION_ERROR',
        message: result.error.issues[0].message,
        details: result.error.issues.map((i) => ({ field: i.path.join('.'), message: i.message })),
      },
    });
  }
  req.body = result.data;
  next();
};