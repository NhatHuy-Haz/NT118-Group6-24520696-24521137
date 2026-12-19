const { z } = require('zod');

// Multipart không gửi được null: "" được hiểu là null
const emptyToNull = (schema, optional) =>
  z.preprocess(
    (value) => (value === '' ? null : value),
    optional ? schema.optional() : schema
  );

const calendarDate = new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit',
});
const birthDate = z.iso.date().refine(value => value <= calendarDate.format(new Date()),
  'Date of birth cannot be in the future');

const buildPetFields = (optional) => ({
  breed: emptyToNull(z.string().trim().max(100).nullable(), optional),
  gender: emptyToNull(z.enum(['MALE', 'FEMALE', 'OTHER']).nullable(), optional),
  date_of_birth: emptyToNull(birthDate.nullable(), optional),
  weight_kg: emptyToNull(z.coerce.number().positive().max(999.99).nullable(), optional),
  last_vet_visit_date: emptyToNull(z.iso.date().nullable(), optional),
});

const speciesId = z.coerce.number().int().min(1).max(32767);
const petName = z.string().trim().min(1, 'Pet name cannot be empty').max(100);

const allergyList = z.array(z.string().trim().min(1).max(100)).superRefine((allergies, context) => {
  const seen = new Set();
  allergies.forEach((allergen, index) => {
    const normalized = allergen.toLowerCase();
    if (seen.has(normalized)) {
      context.addIssue({ code: 'custom', path: [index], message: 'Duplicate allergen found' });
    }
    seen.add(normalized);
  });
});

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
      allergies: z.preprocess(value => {
        if (typeof value !== 'string') return value;
        try { return JSON.parse(value); } catch { return value; }
      }, allergyList).optional(),
      ...buildPetFields(true),
    })
    .strict(),

  replaceAllergies: z.object({ allergies: allergyList }).strict(),

  petId: z.uuid(),
};