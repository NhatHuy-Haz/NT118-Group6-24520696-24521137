const auth = require('../services/Authentication/authService');

const ok = (res, message, data) => res.json({ success: true, message, data });

exports.register = async (req, res) => {

  res.status(201).json({
    success: true,
    message: 'Đăng ký thành công',
    data: await auth.register(req.body),
  });
};
exports.login = async (req, res) => ok(res, 'Đăng nhập thành công', await auth.login(req.body));
exports.firebase = async (req, res) => ok(res, 'Đăng nhập thành công', await auth.loginWithFirebase(req.body));
exports.otpSend = async (req, res) => {
    const data = await auth.sendOtp(req.body);

    ok(res, 'Nếu email tồn tại, mã OTP đã được gửi', data);
};
exports.otpVerify = async (req, res) => ok(res, 'OTP hợp lệ', await auth.verifyOtpCode(req.body));
exports.passwordReset = async (req, res) => {
  await auth.resetPassword(req.body);
  ok(res, 'Đặt lại mật khẩu thành công');
};
exports.logout = (req, res) => res.status(204).end();