const router = require('express').Router();
const { z } = require('zod');
const pool = require('../config/db');
const authenticate = require('../middlewares/auth');
const AppError = require('../utils/AppErorr');

router.use(authenticate);
router.use((req, res, next) => {
  res.set('Cache-Control', 'no-store');
  next();
});

// The grant is scoped to the signed-in account and this active pet.
const permitted = `FROM pets p JOIN vet_pet_access grant_row ON grant_row.pet_id = p.id
  JOIN users owner ON owner.id = p.user_id
  WHERE grant_row.vet_user_id = $1 AND p.health_id = $2 AND p.deleted_at IS NULL`;
const denied = () => new AppError(403, 'Record unavailable for this account', 'FORBIDDEN');

router.get('/:reference', async (req, res) => {
  const result = await pool.query(`SELECT p.name, p.health_id, p.breed, p.gender, p.date_of_birth,
    owner.full_name AS owner,
    (SELECT json_agg(json_build_object('date', visit_date, 'treatment', treatment, 'notes', notes)
      ORDER BY visit_date DESC) FROM medical_records WHERE pet_id = p.id) AS history,
    (SELECT json_agg(json_build_object('date', vaccination_date, 'vaccine', vaccine_name,
      'status', status, 'due', next_due_date) ORDER BY vaccination_date DESC)
      FROM vaccinations WHERE pet_id = p.id) AS vaccinations ${permitted}`,
    [req.userId, req.params.reference]);
  if (!result.rowCount) throw denied();
  res.json({ data: result.rows[0] });
});

const entry = z.object({
  kind: z.enum(['health', 'vaccination']),
  date: z.string().date(),
  description: z.string().trim().min(1).max(150)
}).strict();

router.post('/:reference', async (req, res) => {
  const parsed = entry.safeParse(req.body);
  if (!parsed.success) throw new AppError(400, 'Invalid record entry', 'INVALID_ENTRY');
  const { kind, date, description } = parsed.data;
  const insert = kind === 'health'
    ? 'INSERT INTO medical_records (pet_id, visit_date, treatment) SELECT p.id, $3::date, $4'
    : "INSERT INTO vaccinations (pet_id, vaccination_date, vaccine_name, status) SELECT p.id, $3::date, $4, 'Completed'";
  const saved = await pool.query(`${insert} ${permitted} RETURNING id`,
    [req.userId, req.params.reference, date, description]);
  if (!saved.rowCount) throw denied();
  res.status(201).json({ data: saved.rows[0] });
});
module.exports = router;
