const AppError = require('../utils/AppErorr');
const taskService = require('../services/taskService');

const taskNotFound = () => new AppError(404, 'Task not found', 'TASK_NOT_FOUND');
const invalidPetIds = () =>
  new AppError(400, 'One or more pets are invalid', 'INVALID_PET_IDS');

exports.reminders = async (req, res) => {
  res.json({ success: true, data: await taskService.reminders(req.userId) });
};

exports.listTasks = async (req, res) => {
  const query = req.validatedQuery;
  if (query.status === 'overdue') {
    const before = query.date || query.to || new Date().toISOString().slice(0, 10);
    const tasks = await taskService.listOverdueTasks({
      userId: req.userId,
      before,
      petId: query.pet_id,
    });
    return res.json({ success: true, message: 'Retrieved task list successfully', data: tasks });
  }
  const from = query.date || query.from;
  const to = query.date || query.to;
  const tasks = await taskService.listTasks({
    userId: req.userId,
    from,
    to,
    petId: query.pet_id,
    status: query.status,
  });
  res.json({ success: true, message: 'Retrieved task list successfully', data: tasks });
};

exports.createTask = async (req, res) => {
  const result = await taskService.createTask(req.userId, req.body);
  if (result.invalidPets) throw invalidPetIds();
  const task = await taskService.getTask(req.userId, result.taskId);
  console.log(`[TASK] Task created successfully. taskId=${result.taskId}, userId=${req.userId}`);
  res.status(201).json({
    success: true,
    message: 'Task created successfully',
    data: task,
  });
};

exports.getTask = async (req, res) => {
  const task = await taskService.getTask(req.userId, req.params.taskId);
  if (!task) throw taskNotFound();
  res.json({ success: true, message: 'Retrieved task information successfully', data: task });
};

exports.updateTask = async (req, res) => {
  const result = await taskService.updateTask(req.userId, req.params.taskId, req.body);
  if (result.notFound) throw taskNotFound();
  if (result.invalidPets) throw invalidPetIds();
  if (result.invalidRepeatUntil) {
    throw new AppError(400, 'repeat_until cannot be before start_date', 'INVALID_REPEAT_UNTIL');
  }
  const task = await taskService.getTask(req.userId, req.params.taskId);
  console.log(`[TASK] Task updated successfully. taskId=${req.params.taskId}, userId=${req.userId}`);
  res.json({ success: true, message: 'Task updated successfully', data: task });
};

exports.deleteTask = async (req, res) => {
  const task = await taskService.deleteTask(req.userId, req.params.taskId);
  if (!task) throw taskNotFound();
  console.log(`[TASK] Task deleted successfully. taskId=${req.params.taskId}, userId=${req.userId}`);
  res.json({ success: true, message: 'Task deleted successfully', data: task });
};

exports.getCompletions = async (req, res) => {
  const completions = await taskService.getCompletions(req.userId, req.params.taskId);
  if (!completions) throw taskNotFound();
  res.json({ success: true, message: 'Retrieved completion history successfully', data: completions });
};

exports.completeTask = async (req, res) => {
  const result = await taskService.completeTask(
    req.userId,
    req.params.taskId,
    req.params.date
  );
  if (result.notFound) throw taskNotFound();
  if (result.notScheduled) {
    throw new AppError(400, 'Task is not scheduled for this date', 'TASK_NOT_SCHEDULED');
  }
  console.log(`[TASK] Task completion marked successfully. taskId=${req.params.taskId}, date=${req.params.date}, userId=${req.userId}`);
  res.json({
    success: true,
    message: 'Task completed successfully',
    data: {
      ...result.completion,
      id: req.params.taskId,
      task_id: req.params.taskId,
      occurrence_date: req.params.date,
      completed: true,
    },
  });
};

exports.uncompleteTask = async (req, res) => {
  const result = await taskService.uncompleteTask(
    req.userId,
    req.params.taskId,
    req.params.date
  );
  if (result.notFound) throw taskNotFound();
  console.log(`[TASK] Task completion unmarked successfully. taskId=${req.params.taskId}, date=${req.params.date}, userId=${req.userId}`);
  res.json({
    success: true,
<<<<<<< HEAD
    message: 'Completion status removed',
    data: result,
=======
    message: 'Đã bỏ trạng thái hoàn thành',
    data: {
      ...result,
      id: req.params.taskId,
      task_id: req.params.taskId,
      occurrence_date: req.params.date,
      completed: false,
    },
>>>>>>> 3ede55d53cf14f84dc5dad9cebeaad76e4820da7
  });
};
