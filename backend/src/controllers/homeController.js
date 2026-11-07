const pool = require('../config/db');
const taskService = require('../services/taskService');
const appointmentService = require('../services/appointmentService');

const getToday = () => new Date().toISOString().slice(0, 10);

exports.getSummary = async (req, res) => {
  const date = req.validatedQuery.date || getToday();
  const petId = req.validatedQuery.pet_id || null;
  const { rows: pets } = await pool.query(
    `SELECT id, name, avatar_url
     FROM pets
     WHERE user_id = $1 AND deleted_at IS NULL
     ORDER BY lower(name), id`,
    [req.userId]
  );
  const tasks = await taskService.listTasks({
    userId: req.userId,
    from: date,
    to: date,
    petId,
  });
  
  const taskSummary = tasks.reduce((summary, task) => {
    summary.total += 1;
    if (task.completed) summary.completed += 1;
    else summary.remaining += 1;
    return summary;
  }, { total: 0, completed: 0, remaining: 0 });
  const upcomingAppointments = appointmentService.getMockAppointments({ pets, from: date, petId });

  const overdueTasks = await taskService.listOverdueTasks({
  userId: req.userId,
  before: date,
  petId,
});

  res.json({
    success: true,
message: 'Lấy tổng quan trang chủ thành công',
  data: {
    date,
    pets,
    task_summary: taskSummary,
    tasks,
    overdue_tasks: overdueTasks,
    upcoming_appointments: upcomingAppointments,
  },
  });
};
