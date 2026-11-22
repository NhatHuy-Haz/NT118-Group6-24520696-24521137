const router = require('express').Router();
const controller = require('../controllers/taskController');
const requireAuth = require('../middlewares/auth');
const validate = require('../middlewares/validate');
const validateQuery = require('../middlewares/validateQuery');
const AppError = require('../utils/AppErorr');
const schemas = require('../validators/taskSchemas');

router.use(requireAuth);
router.param('taskId', (req, res, next, taskId) => {
  if (!schemas.taskId.safeParse(taskId).success) {
    return next(new AppError(400, 'Mã công việc không hợp lệ', 'INVALID_TASK_ID'));
  }
  return next();
});
router.param('date', (req, res, next, date) => {
  if (!schemas.completionDate.safeParse(date).success) {
    return next(new AppError(400, 'Ngày không hợp lệ', 'INVALID_DATE'));
  }
  return next();
});

router.get('/tasks', validateQuery(schemas.taskListQuery), controller.listTasks);
router.post('/tasks', validate(schemas.createTask), controller.createTask);
router.get('/tasks/:taskId/completions', controller.getCompletions);
router.put('/tasks/:taskId/completions/:date', controller.completeTask);
router.delete('/tasks/:taskId/completions/:date', controller.uncompleteTask);
router.get('/tasks/reminders', controller.reminders);
router.get('/tasks/:taskId', controller.getTask);
router.patch('/tasks/:taskId', validate(schemas.updateTask), controller.updateTask);
router.delete('/tasks/:taskId', controller.deleteTask);

module.exports = router;
