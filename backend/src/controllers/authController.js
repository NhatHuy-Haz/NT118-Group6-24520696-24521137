const auth = require('../services/authentication/authService');

const ok = (res, message, data) => res.json({ success: true, message, data });

exports.register = async (req, res) => {

  res.status(201).json({
    success: true,
    message: 'Registration successful',
    data: await auth.register(req.body),
  });
};
exports.login = async (req, res) => ok(res, 'Login successful', await auth.login(req.body));

exports.clinicRegister = async (req, res) => {
  res.status(201).json({
    success: true,
    message: 'Clinic registration successful',
    data: await auth.registerClinicAdmin(req.body),
  });
};
exports.clinicLogin = async (req, res) =>
  ok(res, 'Login successful', await auth.loginClinicAdmin(req.body));
exports.firebase = async (req, res) => ok(res, 'Login successful', await auth.loginWithFirebase(req.body));
exports.otpSend = async (req, res) => {
  console.log('[OTP] Send request received: purpose=password_reset');
  ok(res, 'Email provider accepted the code. Check your inbox and spam folder.', await auth.sendOtp(req.body));
};
exports.otpVerify = async (req, res) => ok(res, 'OTP verified successfully', await auth.verifyOtpCode(req.body));
exports.passwordReset = async (req, res) => {
  await auth.resetPassword(req.body);
  ok(res, 'Password reset successful');
};
exports.logout = (req, res) => {
  console.log(`[AUTH] User logout. userId=${req.userId || 'unknown'}`);
  res.status(204).end();
};