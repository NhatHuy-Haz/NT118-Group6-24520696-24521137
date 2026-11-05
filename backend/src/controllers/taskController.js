const AppError = require('../utils/AppErorr');
const taskService = require('../services/taskService');

const taskNotFound = () => new AppError(404, 'Không tìm thấy công việc', 'TASK_NOT_FOUND');
const invalidPetIds = () =>
  new AppError(400, 'Một hoặc nhiều thú cưng không hợp lệ', 'INVALID_PET_IDS');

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
  res.json({ success: true, message: 'Lấy danh sách công việc thành công', data: tasks });
};

exports.createTask = async (req, res) => {
  const result = await taskService.createTask(req.userId, req.body);
  if (result.invalidPets) throw invalidPetIds();
  const task = await taskService.getTask(req.userId, result.taskId);
  res.status(201).json({
    success: true,
    message: 'Tạo công việc thành công',
    data: task,
  });
};

exports.getTask = async (req, res) => {
  const task = await taskService.getTask(req.userId, req.params.taskId);
  if (!task) throw taskNotFound();
  res.json({ success: true, message: 'Lấy thông tin công việc thành công', data: task });
};

exports.updateTask = async (req, res) => {
  const result = await taskService.updateTask(req.userId, req.params.taskId, req.body);
  if (result.notFound) throw taskNotFound();
  if (result.invalidPets) throw invalidPetIds();
  if (result.invalidRepeatUntil) {
    throw new AppError(400, 'repeat_until không được trước start_date', 'INVALID_REPEAT_UNTIL');
  }
  const task = await taskService.getTask(req.userId, req.params.taskId);
  res.json({ success: true, message: 'Cập nhật công việc thành công', data: task });
};

exports.deleteTask = async (req, res) => {
  const task = await taskService.deleteTask(req.userId, req.params.taskId);
  if (!task) throw taskNotFound();
  res.json({ success: true, message: 'Đã xóa công việc', data: task });
};

exports.getCompletions = async (req, res) => {
  const completions = await taskService.getCompletions(req.userId, req.params.taskId);
  if (!completions) throw taskNotFound();
  res.json({ success: true, message: 'Lấy lịch sử hoàn thành thành công', data: completions });
};

exports.completeTask = async (req, res) => {
  const result = await taskService.completeTask(
    req.userId,
    req.params.taskId,
    req.params.date
  );
  if (result.notFound) throw taskNotFound();
  if (result.notScheduled) {
    throw new AppError(400, 'Công việc không được lên lịch vào ngày này', 'TASK_NOT_SCHEDULED');
  }
  res.json({
    success: true,
    message: 'Đã hoàn thành công việc',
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
    message: 'Đã bỏ trạng thái hoàn thành',
    data: result,
  });
};
