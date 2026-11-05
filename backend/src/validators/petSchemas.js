const { z } = require('zod');

// Multipart không gửi được null: "" được hiểu là null
const emptyToNull = (schema, optional) =>
  z.preprocess(
    (value) => (value === '' ? null : value),
    optional ? schema.optional() : schema
  );

const buildPetFields = (optional) => ({
  breed: emptyToNull(z.string().trim().max(100).nullable(), optional),
  gender: emptyToNull(z.enum(['MALE', 'FEMALE', 'OTHER']).nullable(), optional),
  date_of_birth: emptyToNull(z.iso.date().nullable(), optional),
  weight_kg: emptyToNull(z.coerce.number().positive().max(999.99).nullable(), optional),
  last_vet_visit_date: emptyToNull(z.iso.date().nullable(), optional),
});

// species_id / name: không dùng emptyToNull, "" phải bị từ chối
const speciesId = z.coerce.number().int().min(1).max(32767);
const petName = z.string().trim().min(1, 'Tên thú cưng không được để trống').max(100);

module.exports = {
  createPet: z
    .object({
      species_id: speciesId,
      name: petName,
      ...buildPetFields(true),
    })
    .strict(),

  updatePet: z
    .object({
      species_id: speciesId.optional(),
      name: petName.optional(),
      ...buildPetFields(true),
    })
    .strict(),

  replaceAllergies: z
    .object({
      allergies: z.array(z.string().trim().min(1).max(100)),
    })
    .strict()
    .superRefine(({ allergies }, context) => {
      const seen = new Set();
      allergies.forEach((allergen, index) => {
        const normalized = allergen.toLowerCase();
        if (seen.has(normalized)) {
          context.addIssue({
            code: 'custom',
            path: ['allergies', index],
            message: 'Danh sách không được chứa dị ứng trùng lặp',
          });
        }
        seen.add(normalized);
      });
    }),

  petId: z.uuid(),
};