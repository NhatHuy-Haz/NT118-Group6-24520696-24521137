const pool = require('../config/db');
const AppError = require('../utils/AppError');
const { toAvatarUrl, removeAvatarByUrl } = require('../middlewares/petUpdateAva');
const petColumns = `id, species_id, name, breed, gender, date_of_birth::text AS date_of_birth, weight_kg,
                    avatar_url, health_id, last_vet_visit_date, created_at, updated_at`;

// DATE columns retain calendar precision. Re-read current records after edits/deletions.
const { visitDate } = require('../services/petVisit');
const effectiveVisit = `${visitDate}::text AS effective_last_vet_visit_date`;

const toPetResponse = (pet) => ({
  ...pet,
  gender: pet.gender ? pet.gender.toUpperCase() : null,
});

const ensurePetOwned = async (client, petId, userId) => {
  const { rows } = await client.query(
    `SELECT avatar_url FROM pets
     WHERE id = $1 AND user_id = $2 AND deleted_at IS NULL
     FOR UPDATE`,
    [petId, userId]
  );
  if (!rows[0]) throw new AppError(404, 'Pet not found', 'PET_NOT_FOUND');
  return rows[0];
};

const ensureSpeciesExists = async (client, speciesId) => {
  const { rows } = await client.query('SELECT 1 FROM pet_species WHERE id = $1', [speciesId]);
  if (!rows[0]) throw new AppError(400, 'Species not found', 'INVALID_SPECIES');
};


exports.listSpecies = async (req, res) => {
  const { rows } = await pool.query(
    'SELECT id, code, name FROM pet_species ORDER BY id'
  );
  res.json({ success: true, message: 'Retrieved species list successfully', data: rows });
};

exports.listPets = async (req, res) => {
  const { rows } = await pool.query(
    `SELECT ${petColumns}, ${effectiveVisit}
     FROM pets
     WHERE user_id = $1 AND deleted_at IS NULL
     ORDER BY created_at DESC`,
    [req.userId]
  );
  res.json({
    success: true,
    message: 'Retrieved pet list successfully',
    data: rows.map(toPetResponse),
  });
};

exports.createPet = async (req, res) => {
  const {
    species_id,
    name,
    breed = null,
    gender = null,
    date_of_birth = null,
    weight_kg = null,
    avatar_url = null,
    last_vet_visit_date = null,
  } = req.body;

  // ...giữ nguyên destructuring req.body
const finalAvatarUrl = req.file ? toAvatarUrl(req.file.filename) : avatar_url;
const normalizedGender = gender?.toLowerCase();
const { rows } = await pool.query(
  `INSERT INTO pets
     (user_id, species_id, name, breed, gender, date_of_birth, weight_kg, avatar_url, last_vet_visit_date)
   VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9)
   RETURNING ${petColumns}, ${effectiveVisit}`,
  [
    req.userId, species_id, name, breed,
    normalizedGender,                  // bỏ toLowerCase vì enum trong DB là chữ hoa
    date_of_birth, weight_kg,
    finalAvatarUrl,
    last_vet_visit_date,
  ]
);
  res.status(201).json({
    success: true,
    message: 'Pet created successfully',
    data: toPetResponse(rows[0]),
  });
  console.log(`[PET] Pet created successfully. petId=${rows[0].id}, userId=${req.userId}`);
};

exports.getPet = async (req, res) => {
  const { rows } = await pool.query(
    `SELECT ${petColumns}, ${effectiveVisit}
     FROM pets
     WHERE id = $1 AND user_id = $2 AND deleted_at IS NULL`,
    [req.params.petId, req.userId]
  );
  if (!rows[0]) throw new AppError(404, 'Pet not found', 'PET_NOT_FOUND');
  res.json({
    success: true,
    message: 'Retrieved pet information successfully',
    data: toPetResponse(rows[0]),
  });
};

exports.updatePet = async (req, res) => {
  const { allergies, ...body } = req.body;
  if (req.file) body.avatar_url = toAvatarUrl(req.file.filename);

  const fields = Object.keys(body);
  const values = fields.map((field) => {
    const value = body[field];
    return field === 'gender' && value ? value.toLowerCase() : value;
  });
  const assignments = fields.map((field, index) => `${field} = $${index + 1}`);
  assignments.push('updated_at = NOW()');
  values.push(req.params.petId, req.userId);

  const client = await pool.connect();
  let previousAvatar;
  let updatedPet;
  try {
    await client.query('BEGIN');
    const oldPet = await ensurePetOwned(client, req.params.petId, req.userId);
    previousAvatar = oldPet.avatar_url;
    if (body.species_id !== undefined) {
      await ensureSpeciesExists(client, body.species_id);
    }

    const { rows } = await client.query(
      `UPDATE pets
       SET ${assignments.join(', ')}
       WHERE id = $${values.length - 1} AND user_id = $${values.length}
         AND deleted_at IS NULL
       RETURNING ${petColumns}, ${effectiveVisit}`,
      values
    );
    if (!rows[0]) throw new AppError(404, 'Pet not found', 'PET_NOT_FOUND');

    if (allergies !== undefined) await writeAllergies(client, req.params.petId, allergies);
    updatedPet = rows[0];
    await client.query('COMMIT');
  } catch (error) {
    await client.query('ROLLBACK');
    throw error;
  } finally {
    client.release();
  }
  res.locals.avatarSaved = Boolean(req.file);
  if (req.file) removeAvatarByUrl(previousAvatar);

  console.log(`[PET] Pet updated successfully. petId=${req.params.petId}, userId=${req.userId}`);
  res.json({
    success: true,
    message: 'Pet updated successfully',
    data: toPetResponse(updatedPet),
  });
};

exports.deletePet = async (req, res) => {
  const { rows } = await pool.query(
    `UPDATE pets
     SET deleted_at = NOW(), updated_at = NOW()
     WHERE id = $1 AND user_id = $2 AND deleted_at IS NULL
     RETURNING id`,
    [req.params.petId, req.userId]
  );
  if (!rows[0]) throw new AppError(404, 'Pet not found', 'PET_NOT_FOUND');
  console.log(`[PET] Pet deleted successfully. petId=${rows[0].id}, userId=${req.userId}`);
  res.json({ success: true, message: 'Pet deleted successfully', data: { id: rows[0].id } });
};

exports.getAllergies = async (req, res) => {
  await ensurePetOwned(pool, req.params.petId, req.userId);
  const { rows } = await pool.query(
    `SELECT id, allergen
     FROM pet_allergies
     WHERE pet_id = $1
     ORDER BY lower(allergen), allergen`,
    [req.params.petId]
  );
  res.json({
    success: true,
    message: 'Retrieved allergy list successfully',
    data: rows,
  });
};

async function writeAllergies(client, petId, allergies) {
  await client.query('DELETE FROM pet_allergies WHERE pet_id = $1', [petId]);

  const { rows } = await client.query(
    `INSERT INTO pet_allergies (pet_id, allergen)
     SELECT $1, allergen
     FROM unnest($2::text[]) AS items(allergen)
     RETURNING id, allergen`,
    [petId, allergies]
  );
  return rows;
}

exports.replaceAllergies = async (req, res) => {
  const client = await pool.connect();
  let transactionStarted = false;
  try {
    await client.query('BEGIN');
    transactionStarted = true;
    await ensurePetOwned(client, req.params.petId, req.userId);
    const rows = await writeAllergies(client, req.params.petId, req.body.allergies);
    await client.query('COMMIT');
    transactionStarted = false;
    console.log(`[PET] Allergy list updated successfully. petId=${req.params.petId}, userId=${req.userId}`);
    res.json({
      success: true,
      message: 'Allergy list updated successfully',
      data: rows,
    });
  } catch (error) {
    if (transactionStarted) {
      try {
        await client.query('ROLLBACK');
      } catch (rollbackError) {
        console.error('[ERROR] Error occurred while rolling back transaction:', rollbackError);
      }
    }
    throw error;
  } finally {
    client.release();
  }
};

exports.getQrInfo = async (req, res) => {
  const { rows } = await pool.query(
    `SELECT id, name, health_id, qr_token
     FROM pets
     WHERE id = $1 AND user_id = $2 AND deleted_at IS NULL`,
    [req.params.petId, req.userId]
  );
  if (!rows[0]) throw new AppError(404, 'Pet not found', 'PET_NOT_FOUND');
  res.json({
    success: true,
    message: 'Retrieved QR information successfully',
    data: rows[0],
  });
};
