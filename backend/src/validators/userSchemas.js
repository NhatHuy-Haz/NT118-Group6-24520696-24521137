const { z } = require('zod');

module.exports = {
  updateProfile: z
    .object({
      full_name: z.string().trim().min(1, 'Họ tên không được để trống').max(100, 'Họ tên tối đa 100 ký tự'),
      phone_number: z.string().trim().max(20, 'Số điện thoại tối đa 20 ký tự').nullable(),
      gender: z.enum(['male', 'female', 'other']).nullable(),
      date_of_birth: z.iso.date().nullable(),
    })
    .partial()
    .strict()
};
