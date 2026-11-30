const { z } = require('zod');

module.exports = {
  updateProfile: z
    .object({
      full_name: z.string().trim().min(1, 'Full name is required').max(100, 'Full name must not exceed 100 characters'),
      phone_number: z.string().trim().max(20, 'Phone number must not exceed 20 characters').nullable(),
      gender: z.enum(['male', 'female', 'other']).nullable(),
      date_of_birth: z.iso.date().nullable(),
    })
    .partial()
    .strict()
};
