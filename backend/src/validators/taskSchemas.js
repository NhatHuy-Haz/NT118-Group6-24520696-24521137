const { z } = require('zod');

const date = z.iso.date();
const time = z.string().regex(
  /^(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,6})?)?$/,
  'Thời gian phải có định dạng HH:mm hoặc HH:mm:ss'
);
const petIds = z.array(z.uuid()).min(1, 'Task phải được gán cho ít nhất một thú cưng')
  .superRefine((ids, context) => {
    if (new Set(ids).size !== ids.length) {
      context.addIssue({ code: 'custom', message: 'Danh sách thú cưng không được trùng lặp' });
    }
  });

const taskFields = {
  title: z.string().trim().min(1, 'Tiêu đề không được để trống').max(150),
  notes: z.string().nullable().optional(),
  start_date: date,
  task_time: time,
  repeat_type: z.enum(['once', 'daily', 'weekly', 'monthly']),
  repeat_until: date.nullable().optional(),
};

const taskListQuery = z.object({
  date: date.optional(),
  from: date.optional(),
  to: date.optional(),
  pet_id: z.uuid().optional(),
  status: z.enum(['all', 'completed', 'pending', 'overdue']).default('all'),
}).strict().superRefine((query, context) => {
  if (query.status === 'overdue') {
    return;
  }
  if (query.date && (query.from || query.to)) {
    context.addIssue({
      code: 'custom',
      path: ['date'],
      message: 'date không được kết hợp với from hoặc to',
    });
  } else if (!query.date && (!query.from || !query.to)) {
    context.addIssue({
      code: 'custom',
      path: ['date'],
      message: 'Cần cung cấp date hoặc cả from và to',
    });
  } else if (query.from && query.to && query.from > query.to) {
    context.addIssue({ code: 'custom', path: ['from'], message: 'from phải nhỏ hơn hoặc bằng to' });
  }
});

const appointmentQuery = z.object({
  from: date,
  to: date,
  pet_id: z.uuid().optional(),
}).strict().superRefine(({ from, to }, context) => {
  if (from > to) {
    context.addIssue({ code: 'custom', path: ['from'], message: 'from phải nhỏ hơn hoặc bằng to' });
  }
});

const homeQuery = z.object({ date: date.optional(), pet_id: z.uuid().optional() }).strict();
const completionDate = z.iso.date();

module.exports = {
  createTask: z.object({ ...taskFields, pet_ids: petIds })
    .strict()
    .superRefine((task, context) => {
      if (task.repeat_until && task.repeat_until < task.start_date) {
        context.addIssue({
          code: 'custom',
          path: ['repeat_until'],
          message: 'repeat_until không được trước start_date',
        });
      }
    }),
  updateTask: z.object({
    title: taskFields.title.optional(),
    notes: taskFields.notes.optional(),
    start_date: taskFields.start_date.optional(),
    task_time: taskFields.task_time.optional(),
    repeat_type: taskFields.repeat_type.optional(),
    repeat_until: taskFields.repeat_until.optional(),
    pet_ids: petIds.optional(),
  }).strict().refine((body) => Object.keys(body).length > 0, 'Cần cung cấp ít nhất một trường để cập nhật'),
  taskListQuery,
  appointmentQuery,
  homeQuery,
  taskId: z.uuid(),
  completionDate,
};
