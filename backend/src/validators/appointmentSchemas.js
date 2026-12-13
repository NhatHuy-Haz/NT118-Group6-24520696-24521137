const { z } = require('zod');

const uuidRegex = /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;
const appointmentId = z.string().regex(uuidRegex, 'Invalid appointment UUID format');

const createAppointment = z
  .object({
    petId: z.string().regex(uuidRegex, 'Invalid pet UUID format').optional(),
    pet_id: z.string().regex(uuidRegex, 'Invalid pet UUID format').optional(),
    clinicId: z.string().regex(uuidRegex, 'Invalid clinic UUID format').optional(),
    clinic_id: z.string().regex(uuidRegex, 'Invalid clinic UUID format').optional(),
    serviceId: z.string().regex(uuidRegex, 'Invalid service UUID format').optional(),
    service_id: z.string().regex(uuidRegex, 'Invalid service UUID format').optional(),
    appointmentDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'Date must be in YYYY-MM-DD format').optional(),
    appointment_date: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'Date must be in YYYY-MM-DD format').optional(),
    appointmentTime: z.string().regex(/^\d{1,2}:\d{2}(:\d{2})?$/, 'Time must be in HH:mm format').optional(),
    appointment_time: z.string().regex(/^\d{1,2}:\d{2}(:\d{2})?$/, 'Time must be in HH:mm format').optional(),
    paymentMethod: z.string().max(50).optional(),
    payment_method: z.string().max(50).optional(),
  })
  .refine((data) => data.petId || data.pet_id, {
    message: 'petId is required',
    path: ['petId'],
  })
  .refine((data) => data.clinicId || data.clinic_id, {
    message: 'clinicId is required',
    path: ['clinicId'],
  })
  .refine((data) => data.serviceId || data.service_id, {
    message: 'serviceId is required',
    path: ['serviceId'],
  })
  .refine((data) => data.appointmentDate || data.appointment_date, {
    message: 'appointmentDate is required',
    path: ['appointmentDate'],
  })
  .refine((data) => data.appointmentTime || data.appointment_time, {
    message: 'appointmentTime is required',
    path: ['appointmentTime'],
  });

const rescheduleAppointment = z
  .object({
    // Kept only so the validator can explicitly reject attempts to change them.
    petId: z.unknown().optional(),
    pet_id: z.unknown().optional(),
    serviceId: z.unknown().optional(),
    service_id: z.unknown().optional(),
    appointmentDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'Date must be in YYYY-MM-DD format').optional(),
    appointment_date: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'Date must be in YYYY-MM-DD format').optional(),
    appointmentTime: z.string().regex(/^\d{1,2}:\d{2}(:\d{2})?$/, 'Time must be in HH:mm format').optional(),
    appointment_time: z.string().regex(/^\d{1,2}:\d{2}(:\d{2})?$/, 'Time must be in HH:mm format').optional(),
  })
  .superRefine((data, ctx) => {
    if (data.petId !== undefined || data.pet_id !== undefined) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['petId'],
        message: 'Pet cannot be changed when rescheduling; only appointmentDate and appointmentTime are allowed',
      });
    }
    if (data.serviceId !== undefined || data.service_id !== undefined) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['serviceId'],
        message: 'Service cannot be changed when rescheduling; only appointmentDate and appointmentTime are allowed',
      });
    }
  })
  .refine((data) => data.appointmentDate || data.appointment_date, {
    message: 'appointmentDate is required',
    path: ['appointmentDate'],
  })
  .refine((data) => data.appointmentTime || data.appointment_time, {
    message: 'appointmentTime is required',
    path: ['appointmentTime'],
  });

const cancelAppointment = z.object({
  cancelReason: z.string().max(500).optional(),
  cancel_reason: z.string().max(500).optional(),
});

const listAppointmentsQuery = z.object({
  date: z.iso.date().optional(),
  tab: z.enum(['upcoming', 'history', 'timeline', 'today', 'schedule']).optional(),
  petId: z.string().regex(uuidRegex, 'Invalid pet UUID format').optional(),
  pet_id: z.string().regex(uuidRegex, 'Invalid pet UUID format').optional(),
}).refine(q => q.tab !== 'schedule' || q.date, {message: 'Schedule date is required', path: ['date']});

module.exports = {
  appointmentId,
  createAppointment,
  rescheduleAppointment,
  cancelAppointment,
  listAppointmentsQuery,
};
