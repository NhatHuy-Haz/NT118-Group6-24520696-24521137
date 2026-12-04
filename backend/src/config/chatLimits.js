const TASK_WINDOW_DAYS = 7;
const QUERY_TIMEOUT_MS = 5000;
const REQUEST_TIMEOUT_MS = 20000;
const PROVIDER_ATTEMPT_TIMEOUT_MS = 10000;
const MAX_TOOL_ITERATIONS = 3;
const MAX_PROVIDER_RETRIES = 2;
const rowLimits = Object.freeze({
  roster: 80,
  get_pet_profile: 1,
  get_tasks_by_date: 80,
  get_recent_completions: 80,
  summarize_activities: 80,
  get_appointments: 10,
  get_vaccinations: 50,
  get_last_vet_visit: 1,
  pet_allergies: 80,
  pet_lookup: 10,
});
module.exports = {
  TASK_WINDOW_DAYS,
  QUERY_TIMEOUT_MS,
  REQUEST_TIMEOUT_MS,
  PROVIDER_ATTEMPT_TIMEOUT_MS,
  MAX_TOOL_ITERATIONS,
  MAX_PROVIDER_RETRIES,
  rowLimits,
  recordCharacters: 6000,
  fieldCharacters: 100,
  noteCharacters: 300,
};
