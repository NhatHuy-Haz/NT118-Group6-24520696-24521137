const { z } = require('zod');

const email = z.string().trim().toLowerCase().email('Email is invalid').max(255);
const password = z
  .string()
  .min(8, 'Password must be at least 8 characters')
  .max(72)
  .refine((value) => Buffer.byteLength(value, 'utf8') <= 72, 'Password must be at most 72 bytes');
const loginPassword = z
  .string()
  .min(1, 'Please enter your password')
  .max(72)
  .refine((value) => Buffer.byteLength(value, 'utf8') <= 72, 'Password must be at most 72 bytes');
const code = z.string().regex(/^\d{6}$/, 'OTP code must be 6 digits');

module.exports = {
  register: z.object({
    full_name: z.string().trim().min(1, 'Please enter your name').max(100),
    email,
    password,
    phone_number: z
      .string()
      .trim()
      .regex(/^\+?\d{8,15}$/, 'Invalid phone number')
      .optional(),
    gender: z.enum(['MALE', 'FEMALE', 'OTHER']).optional(),
    date_of_birth: z.string().optional(),
  }),
  clinicRegister: z.object({
    clinicName: z.string().trim().min(1, 'Please enter the clinic name').max(255),
    email,
    password,
  }),
  clinicLogin: z.object({
    email,
    password: loginPassword,
  }),
  otpSend: z.object({ email }),
  otpVerify: z.object({ email, code }),
  login: z.object({ email, password: loginPassword }),
  firebase: z.object({ id_token: z.string().min(1) }),
  passwordReset: z.object({ reset_token: z.string().min(1), new_password: password }),
};