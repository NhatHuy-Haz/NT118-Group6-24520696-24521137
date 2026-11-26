const { z } = require('zod');

// Accept any PostgreSQL UUID-shaped value, including legacy sample IDs whose
// variant nibble is not RFC-compliant (for example d1111111-1111-1111-1111-111111111111).
const uuidLike = z
  .string()
  .regex(
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/,
    'Invalid UUID'
  );

module.exports = {
  petId: uuidLike,
  recordId: uuidLike,
};
