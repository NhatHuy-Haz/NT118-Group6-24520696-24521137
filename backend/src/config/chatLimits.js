const TASK_WINDOW_DAYS = 7;
const rowLimits = Object.freeze({
  roster: 80,
  get_tasks_by_date: 80,
  get_recent_completions: 80,
  summarize_activities: 80,
  get_appointments: 10,
  get_vaccinations: 50,
  pet_allergies: 80,
  pet_lookup: 10,
});
module.exports = {
  TASK_WINDOW_DAYS,
  rowLimits,
  recordCharacters: 6000,
  fieldCharacters: 100,
  noteCharacters: 300,
};
