const auth = require('../services/Authentication/authService');

const ok = (res, message, data) => res.json({ success: true, message, data });

exports.register = async (req, res) => {

  res.status(201).json({
    success: true,
    message: 'Registration successful',
    data: await auth.register(req.body),
  });
};
exports.login = async (req, res) => ok(res, 'Login successful', await auth.login(req.body));
exports.firebase = async (req, res) => ok(res, 'Login successful', await auth.loginWithFirebase(req.body));
exports.otpSend = async (req, res) =>
  ok(res, 'If the email exists, an OTP code has been sent', await auth.sendOtp(req.body));
exports.otpVerify = async (req, res) => ok(res, 'OTP verified successfully', await auth.verifyOtpCode(req.body));
exports.passwordReset = async (req, res) => {
  await auth.resetPassword(req.body);
  ok(res, 'Password reset successful');
};
exports.logout = (req, res) => res.status(204).end();