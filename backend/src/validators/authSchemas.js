const { z } = require('zod');

const email = z.string().trim().toLowerCase().email('Email không hợp lệ').max(255);
const password = z
  .string()
  .min(8, 'Mật khẩu tối thiểu 8 ký tự')
  .max(72)
  .refine((value) => Buffer.byteLength(value, 'utf8') <= 72, 'Mật khẩu tối đa 72 byte');
const loginPassword = z
  .string()
  .min(1, 'Vui lòng nhập mật khẩu')
  .max(72)
  .refine((value) => Buffer.byteLength(value, 'utf8') <= 72, 'Mật khẩu tối đa 72 byte');
const code = z.string().regex(/^\d{6}$/, 'Mã OTP gồm 6 chữ số');

module.exports = {
register: z.object({
  full_name: z.string().trim().min(1, 'Vui lòng nhập họ tên').max(100),
  email,
  password,
  phone_number: z
    .string()
    .trim()
    .regex(/^\+?\d{8,15}$/, 'Số điện thoại không hợp lệ')
    .optional(),
  gender: z.enum(['MALE', 'FEMALE', 'OTHER']).optional(),
  date_of_birth: z.string().optional(),
}),
  otpSend: z.object({ email }),
  otpVerify: z.object({ email, code }),
  login: z.object({ email, password: loginPassword }),
  firebase: z.object({ id_token: z.string().min(1) }),
  passwordReset: z.object({ reset_token: z.string().min(1), new_password: password }),
};