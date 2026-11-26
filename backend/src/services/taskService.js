const pool = require('../config/db');

const toDateString = (value) =>
  value instanceof Date ? value.toISOString().slice(0, 10) : String(value).slice(0, 10);

const taskSelect = `
  SELECT t.id, t.user_id, t.title, t.notes, t.start_date, t.task_time,
         t.repeat_type, t.repeat_until, t.created_at, t.updated_at,
         COALESCE(
           jsonb_agg(
             jsonb_build_object('id', p.id, 'name', p.name, 'avatar_url', p.avatar_url)
             ORDER BY lower(p.name), p.id
           ) FILTER (WHERE p.id IS NOT NULL),
           '[]'::jsonb
         ) AS pets
  FROM tasks t
  LEFT JOIN task_pets tp ON tp.task_id = t.id
  LEFT JOIN pets p
    ON p.id = tp.pet_id AND p.user_id = t.user_id AND p.deleted_at IS NULL
`;

const runTransaction = async (operation) => {
  const client = await pool.connect();
  let transactionStarted = false;
  try {
    await client.query('BEGIN');
    transactionStarted = true;
    const result = await operation(client);
    await client.query('COMMIT');
    transactionStarted = false;
    return result;
  } catch (error) {
    if (transactionStarted) {
      try {
        await client.query('ROLLBACK');
      } catch (rollbackError) {
        console.error('[ERROR] Unable to roll back task transaction:', rollbackError);
      }
    }
    throw error;
  } finally {
    client.release();
  }
};

const ensureOwnedPets = async (client, userId, petIds) => {
  const { rows } = await client.query(
    `SELECT id
     FROM pets
     WHERE user_id = $1 AND deleted_at IS NULL AND id = ANY($2::uuid[])`,
    [userId, petIds]
  );
  if (rows.length !== petIds.length) return false;
  return true;
};

exports.listTasks = async ({ userId, from, to, petId = null, status = 'all' }) => {
  const { rows } = await pool.query(
    `WITH occurrences AS (
       SELECT t.id AS task_id, generated.occurrence_date::date AS occurrence_date
       FROM tasks t
       CROSS JOIN LATERAL generate_series(
         GREATEST(t.start_date, $2::date)::timestamp,
         LEAST($3::date, COALESCE(t.repeat_until, $3::date))::timestamp,
         INTERVAL '1 day'
       ) AS generated(occurrence_date)
       WHERE t.user_id = $1
         AND t.start_date <= $3::date
         AND (t.repeat_until IS NULL OR t.repeat_until >= $2::date)
         AND (
           t.repeat_type = 'daily'
           OR (t.repeat_type = 'once' AND generated.occurrence_date::date = t.start_date)
           OR (
             t.repeat_type = 'weekly'
             AND (generated.occurrence_date::date - t.start_date) % 7 = 0
           )
           OR (
             t.repeat_type::text = 'monthly'
             AND EXTRACT(DAY FROM generated.occurrence_date) = EXTRACT(DAY FROM t.start_date)
           )
         )
         AND EXISTS (
           SELECT 1
           FROM task_pets filter_tp
           JOIN pets filter_pet ON filter_pet.id = filter_tp.pet_id
           WHERE filter_tp.task_id = t.id
             AND filter_pet.user_id = t.user_id
             AND filter_pet.deleted_at IS NULL
             AND ($4::uuid IS NULL OR filter_tp.pet_id = $4::uuid)
         )
     )
     SELECT t.id, t.user_id, t.title, t.notes, t.start_date, t.task_time,
            t.repeat_type, t.repeat_until, t.created_at, t.updated_at,
            o.occurrence_date::text AS occurrence_date,
            c.completed_at,
            COALESCE(
              jsonb_agg(
                jsonb_build_object('id', p.id, 'name', p.name, 'avatar_url', p.avatar_url)
                ORDER BY lower(p.name), p.id
              ) FILTER (WHERE p.id IS NOT NULL),
              '[]'::jsonb
            ) AS pets
     FROM tasks t
     JOIN occurrences o ON o.task_id = t.id
     LEFT JOIN task_pets tp ON tp.task_id = t.id
     LEFT JOIN pets p
       ON p.id = tp.pet_id AND p.user_id = t.user_id AND p.deleted_at IS NULL
     LEFT JOIN task_completions c
       ON c.task_id = t.id AND c.occurrence_date = o.occurrence_date
     WHERE ($5 = 'all' OR ($5 = 'completed' AND c.id IS NOT NULL)
            OR ($5 = 'pending' AND c.id IS NULL))
     GROUP BY t.id, o.occurrence_date, c.id, c.completed_at
     ORDER BY o.occurrence_date, t.task_time, lower(t.title), t.id`,
    [userId, from, to, petId, status]
  );
  return rows.map((row) => ({ ...row, completed: row.completed_at !== null && row.completed_at !== undefined }));
};

exports.reminders = async (userId) => {
  const { rows } = await pool.query(
    `SELECT definitions.*, ARRAY(
       SELECT c.occurrence_date::text FROM task_completions c
       WHERE c.task_id = definitions.id AND c.occurrence_date >= clock.today
     ) AS completed_dates
     FROM (${taskSelect} WHERE t.user_id = $1 AND t.task_time IS NOT NULL
           GROUP BY t.id HAVING count(p.id) > 0) definitions
     CROSS JOIN (SELECT (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date AS today) clock
     WHERE (repeat_until IS NULL OR repeat_until >= clock.today)
       AND (repeat_type <> 'once' OR start_date >= clock.today)`, [userId]);
  return rows;
};

exports.getTask = async (userId, taskId) => {
  const { rows } = await pool.query(
    `${taskSelect}
     WHERE t.id = $1 AND t.user_id = $2
     GROUP BY t.id`,
    [taskId, userId]
  );
  return rows[0] || null;
};

exports.createTask = async (userId, task) => runTransaction(async (client) => {
  const hasOwnedPets = await ensureOwnedPets(client, userId, task.pet_ids);
  if (!hasOwnedPets) return { invalidPets: true };

  const { pet_ids: petIds, ...taskFields } = task;
  const { rows } = await client.query(
    `INSERT INTO tasks
       (user_id, title, notes, start_date, task_time, repeat_type, repeat_until)
     VALUES ($1, $2, $3, $4, $5, $6, $7)
     RETURNING id`,
    [
      userId,
      taskFields.title,
      taskFields.notes ?? null,
      taskFields.start_date,
      taskFields.task_time,
      taskFields.repeat_type,
      taskFields.repeat_until,
    ]
  );
  await client.query(
    `INSERT INTO task_pets (task_id, pet_id)
     SELECT $1, pet_id FROM unnest($2::uuid[]) AS pet_id`,
    [rows[0].id, petIds]
  );
  return { taskId: rows[0].id };
});

exports.updateTask = async (userId, taskId, updates) => runTransaction(async (client) => {
  const { rows: taskRows } = await client.query(
    `SELECT start_date, repeat_until
     FROM tasks
     WHERE id = $1 AND user_id = $2
     FOR UPDATE`,
    [taskId, userId]
  );
  if (!taskRows[0]) return { notFound: true };

  if (updates.pet_ids && !(await ensureOwnedPets(client, userId, updates.pet_ids))) {
    return { invalidPets: true };
  }

  const startDate = updates.start_date || toDateString(taskRows[0].start_date);
  const repeatUntil = updates.repeat_until === undefined
    ? taskRows[0].repeat_until
    : updates.repeat_until;
  if (repeatUntil && toDateString(repeatUntil) < startDate) {
    return { invalidRepeatUntil: true };
  }

  const fields = ['title', 'notes', 'start_date', 'task_time', 'repeat_type', 'repeat_until'];
  const values = [];
  const assignments = [];
  fields.forEach((field) => {
    if (updates[field] !== undefined) {
      values.push(updates[field]);
      assignments.push(`${field} = $${values.length}`);
    }
  });
  if (assignments.length > 0) {
    values.push(taskId, userId);
    await client.query(
      `UPDATE tasks
       SET ${assignments.join(', ')}, updated_at = NOW()
       WHERE id = $${values.length - 1} AND user_id = $${values.length}`,
      values
    );
  } else {
    await client.query(
      'UPDATE tasks SET updated_at = NOW() WHERE id = $1 AND user_id = $2',
      [taskId, userId]
    );
  }

  if (updates.pet_ids) {
    await client.query('DELETE FROM task_pets WHERE task_id = $1', [taskId]);
    await client.query(
      `INSERT INTO task_pets (task_id, pet_id)
       SELECT $1, pet_id FROM unnest($2::uuid[]) AS pet_id`,
      [taskId, updates.pet_ids]
    );
  }
  return { updated: true };
});

exports.deleteTask = async (userId, taskId) => {
  const { rows } = await pool.query(
    'DELETE FROM tasks WHERE id = $1 AND user_id = $2 RETURNING id',
    [taskId, userId]
  );
  return rows[0] || null;
};

exports.getCompletions = async (userId, taskId) => {
  const { rows: taskRows } = await pool.query(
    'SELECT id FROM tasks WHERE id = $1 AND user_id = $2',
    [taskId, userId]
  );
  if (!taskRows[0]) return null;
  const { rows } = await pool.query(
    `SELECT id, task_id, occurrence_date, completed_at
     FROM task_completions
     WHERE task_id = $1
     ORDER BY occurrence_date DESC`,
    [taskId]
  );
  return rows;
};

exports.completeTask = async (userId, taskId, date) => {
  const { rows: taskRows } = await pool.query(
    'SELECT id FROM tasks WHERE id = $1 AND user_id = $2',
    [taskId, userId]
  );
  if (!taskRows[0]) return { notFound: true };

  const { rows: occurrenceRows } = await pool.query(
    `SELECT id
     FROM tasks
     WHERE id = $1 AND user_id = $2
       AND start_date <= $3::date
       AND (repeat_until IS NULL OR repeat_until >= $3::date)
       AND (
         repeat_type = 'daily'
         OR (repeat_type = 'once' AND start_date = $3::date)
         OR (repeat_type = 'weekly' AND ($3::date - start_date) % 7 = 0)
         OR (repeat_type::text = 'monthly' AND EXTRACT(DAY FROM $3::date) = EXTRACT(DAY FROM start_date))
       )`,
    [taskId, userId, date]
  );
  if (!occurrenceRows[0]) return { notScheduled: true };

  const { rows } = await pool.query(
    `INSERT INTO task_completions (task_id, occurrence_date)
     VALUES ($1, $2)
     ON CONFLICT (task_id, occurrence_date) DO NOTHING
     RETURNING id, task_id, occurrence_date, completed_at`,
    [taskId, date]
  );
  if (rows[0]) return { completion: rows[0] };

  const { rows: existingRows } = await pool.query(
    `SELECT id, task_id, occurrence_date, completed_at
     FROM task_completions
     WHERE task_id = $1 AND occurrence_date = $2`,
    [taskId, date]
  );
  return { completion: existingRows[0] };
};

exports.uncompleteTask = async (userId, taskId, date) => {
  const { rows: taskRows } = await pool.query(
    'SELECT id FROM tasks WHERE id = $1 AND user_id = $2',
    [taskId, userId]
  );
  if (!taskRows[0]) return { notFound: true };
  await pool.query(
    'DELETE FROM task_completions WHERE task_id = $1 AND occurrence_date = $2',
    [taskId, date]
  );
  return { completed: false, occurrence_date: date };
};

exports.listOverdueTasks = async ({ userId, before, petId = null }) => {
  const { rows } = await pool.query(
    `WITH occurrences AS (
       SELECT
         t.id AS task_id,
         generated.occurrence_date::date AS occurrence_date
       FROM tasks t
       CROSS JOIN LATERAL generate_series(
         t.start_date::timestamp,
LEAST(
  ($2::date - INTERVAL '1 day')::date,
  COALESCE(t.repeat_until, ($2::date - INTERVAL '1 day')::date)
)::timestamp,
         INTERVAL '1 day'
       ) AS generated(occurrence_date)
       WHERE t.user_id = $1
         AND t.start_date < $2::date
         AND (t.repeat_until IS NULL OR t.repeat_until < $2::date OR t.repeat_until >= t.start_date)
         AND (
           t.repeat_type = 'daily'
           OR (
             t.repeat_type = 'once'
             AND generated.occurrence_date::date = t.start_date
           )
           OR (
             t.repeat_type = 'weekly'
             AND (generated.occurrence_date::date - t.start_date) % 7 = 0
           )
           OR (
             t.repeat_type::text = 'monthly'
             AND EXTRACT(DAY FROM generated.occurrence_date) = EXTRACT(DAY FROM t.start_date)
           )
         )
         AND EXISTS (
           SELECT 1
           FROM task_pets filter_tp
           JOIN pets filter_pet ON filter_pet.id = filter_tp.pet_id
           WHERE filter_tp.task_id = t.id
             AND filter_pet.user_id = t.user_id
             AND filter_pet.deleted_at IS NULL
             AND ($3::uuid IS NULL OR filter_tp.pet_id = $3::uuid)
         )
     )
     SELECT t.id, t.user_id, t.title, t.notes, t.start_date, t.task_time,
            t.repeat_type, t.repeat_until, t.created_at, t.updated_at,
            o.occurrence_date::text AS occurrence_date,
            COALESCE(
              jsonb_agg(
                jsonb_build_object('id', p.id, 'name', p.name, 'avatar_url', p.avatar_url)
                ORDER BY lower(p.name), p.id
              ) FILTER (WHERE p.id IS NOT NULL),
              '[]'::jsonb
            ) AS pets
     FROM tasks t
     JOIN occurrences o ON o.task_id = t.id
     LEFT JOIN task_pets tp ON tp.task_id = t.id
     LEFT JOIN pets p
       ON p.id = tp.pet_id AND p.user_id = t.user_id AND p.deleted_at IS NULL
     LEFT JOIN task_completions c
       ON c.task_id = t.id
       AND c.occurrence_date = o.occurrence_date
     WHERE c.id IS NULL
     GROUP BY t.id, o.occurrence_date
     ORDER BY o.occurrence_date, t.task_time, lower(t.title), t.id`,
    [userId, before, petId]
  );

  return rows.map((row) => ({
    ...row,
    completed: false,
  }));
};