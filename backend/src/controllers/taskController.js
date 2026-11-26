const AppError = require('../utils/AppErorr');
const taskService = require('../services/taskService');

const taskNotFound = () => new AppError(404, 'Task not found', 'TASK_NOT_FOUND');
const invalidPetIds = () =>
  new AppError(400, 'One or more pets are invalid', 'INVALID_PET_IDS');

exports.listTasks = async (req, res) => {
  const query = req.validatedQuery;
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
  res.json({ success: true, message: 'Task updated successfully', data: task });
};

exports.deleteTask = async (req, res) => {
  const task = await taskService.deleteTask(req.userId, req.params.taskId);
  if (!task) throw taskNotFound();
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
  res.json({
    success: true,
    message: 'Task completed successfully',
    data: { ...result.completion, completed: true },
  });
};

exports.uncompleteTask = async (req, res) => {
  const result = await taskService.uncompleteTask(
    req.userId,
    req.params.taskId,
    req.params.date
  );
  if (result.notFound) throw taskNotFound();
  res.json({
    success: true,
    message: 'Completion status removed',
    data: result,
  });
};
