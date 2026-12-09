const { z } = require('zod');

const uuidRegex = /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;
const reviewId = z.string().regex(uuidRegex, 'Invalid review UUID format');
const clinicId = z.string().regex(uuidRegex, 'Invalid clinic UUID format');

const createReview = z
  .object({
    appointmentId: z.string().regex(uuidRegex, 'Invalid appointment UUID format').optional(),
    appointment_id: z.string().regex(uuidRegex, 'Invalid appointment UUID format').optional(),
    rating: z.coerce.number().int().min(1, 'Rating must be between 1 and 5').max(5, 'Rating must be between 1 and 5'),
    comment: z.string().trim().min(1, 'Enter a written review').max(2000, 'Comment must not exceed 2000 characters'),
    tags: z.union([z.array(z.string()), z.string()]).optional().nullable(),
  })
  .refine((data) => data.appointmentId || data.appointment_id, {
    message: 'appointmentId is required',
    path: ['appointmentId'],
  });

module.exports = {
  reviewId,
  clinicId,
  createReview,
};
