const crypto = require('crypto');
const pool = require('../config/db');
const AppError = require('../utils/AppError');

const formatDate = (value) => {
  if (!value) return null;
  if (value instanceof Date) {
    const year = value.getFullYear();
    const month = String(value.getMonth() + 1).padStart(2, '0');
    const day = String(value.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
  }
  return String(value).slice(0, 10);
};

const formatTimestamp = (value) => {
  if (!value) return null;
  return value instanceof Date ? value.toISOString() : value;
};

const ensurePetOwned = async (petId, userId) => {
  const { rows } = await pool.query(
    `SELECT p.id, p.name, p.breed, p.health_id, p.qr_token, p.avatar_url, s.name AS species
     FROM pets p
     LEFT JOIN pet_species s ON s.id = p.species_id
     WHERE p.id = $1 AND p.user_id = $2 AND p.deleted_at IS NULL`,
    [petId, userId]
  );
  if (!rows[0]) throw new AppError(404, 'Pet not found', 'PET_NOT_FOUND');
  return rows[0];
};

const formatAttachment = (row) => ({
  attachment_id: row.id,
  attachmentId: row.id,
  file_name: row.file_name,
  fileName: row.file_name,
  file_url: row.file_url,
  fileUrl: row.file_url,
  file_type: row.file_type,
  fileType: row.file_type,
  mime_type: row.mime_type,
  mimeType: row.mime_type,
  uploaded_at: formatTimestamp(row.uploaded_at),
  uploadedAt: formatTimestamp(row.uploaded_at),
});

const loadAttachmentsByOwner = async (recordId) => {
  const { rows } = await pool.query(
    `SELECT id, owner_type, owner_id, file_name, file_url, file_type, mime_type, uploaded_at
     FROM attachments
     WHERE record_id = $1
     ORDER BY owner_type, file_name`,
    [recordId]
  );
  const grouped = new Map();
  for (const row of rows) {
    const key = `${row.owner_type}:${row.owner_id}`;
    if (!grouped.has(key)) grouped.set(key, []);
    grouped.get(key).push(formatAttachment(row));
  }
  return grouped;
};

/**
 * GET /v1/health/pets/:petId/medical-history
 * Summary of completed visits: clinic name/address, visit date and treatment.
 */
exports.listMedicalHistory = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  await ensurePetOwned(req.params.petId, userId);

  const { rows } = await pool.query(
    `SELECT mr.id AS record_id,
            mr.appointment_id,
            mr.record_type,
            mr.visit_date,
            mr.treatment,
            mr.notes,
            mr.attending_vet,
            mr.test_notes,
            c.name AS clinic_name,
            c.address AS clinic_address
     FROM medical_records mr
     LEFT JOIN clinics c ON c.id = mr.clinic_id
     WHERE mr.pet_id = $1
     ORDER BY mr.visit_date DESC, mr.created_at DESC`,
    [req.params.petId]
  );

  const data = rows.map((row) => ({
    record_id: row.record_id,
    recordId: row.record_id,
    appointment_id: row.appointment_id,
    appointmentId: row.appointment_id,
    record_type: row.record_type,
    recordType: row.record_type,
    visit_date: formatDate(row.visit_date),
    visitDate: formatDate(row.visit_date),
    clinic_name: row.clinic_name,
    clinicName: row.clinic_name,
    clinic_address: row.clinic_address,
    clinicAddress: row.clinic_address,
    treatment: row.treatment,
    notes: row.notes,
    attending_vet: row.attending_vet,
    attendingVet: row.attending_vet,
    test_notes: row.test_notes || null,
    testNotes: row.test_notes || null,
  }));

  res.json({
    success: true,
    message: 'Retrieved medical history successfully',
    data,
  });
};

/**
 * GET /v1/health/pets/:petId/vaccinations
 * Vaccine name, vaccination date and Completed / Upcoming / Overdue status.
 */
exports.listVaccinations = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  await ensurePetOwned(req.params.petId, userId);

  const { rows } = await pool.query(
    `SELECT v.id AS vaccination_id,
            v.vaccine_name,
            v.vaccination_date,
            v.next_due_date,
            v.status,
            v.dose_number,
            v.notes,
            c.name AS clinic_name
     FROM vaccinations v
     LEFT JOIN clinics c ON c.id = v.clinic_id
     WHERE v.pet_id = $1
     ORDER BY v.vaccination_date DESC, v.created_at DESC`,
    [req.params.petId]
  );

  const data = rows.map((row) => ({
    vaccination_id: row.vaccination_id,
    vaccinationId: row.vaccination_id,
    vaccine_name: row.vaccine_name,
    vaccineName: row.vaccine_name,
    vaccination_date: formatDate(row.vaccination_date),
    vaccinationDate: formatDate(row.vaccination_date),
    next_due_date: formatDate(row.next_due_date),
    nextDueDate: formatDate(row.next_due_date),
    status: row.status,
    dose_number: row.dose_number,
    doseNumber: row.dose_number,
    clinic_name: row.clinic_name,
    clinicName: row.clinic_name,
    notes: row.notes,
  }));

  res.json({
    success: true,
    message: 'Retrieved vaccination records successfully',
    data,
  });
};

/**
 * GET /v1/health/pets/:petId/qr-identity
 * Identity payload used by the Pet QR Identity screen.
 */
exports.getQrIdentity = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const pet = await ensurePetOwned(req.params.petId, userId);

  res.json({
    success: true,
    message: 'Retrieved QR identity successfully',
    data: {
      id: pet.id,
      pet_id: pet.id,
      petId: pet.id,
      name: pet.name,
      pet_name: pet.name,
      petName: pet.name,
      health_id: pet.health_id,
      healthId: pet.health_id,
      qr_token: pet.qr_token,
      qrToken: pet.qr_token,
      species: pet.species,
      breed: pet.breed,
      avatar_url: pet.avatar_url,
      avatarUrl: pet.avatar_url,
    },
  });
};

/**
 * GET /v1/health/records/:recordId
 * Full medical record: examinations with test-result files, final diagnosis,
 * and medications with prescription files.
 */
exports.getRecordDetail = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const { rows } = await pool.query(
    `SELECT mr.id AS record_id,
            mr.appointment_id,
            mr.record_type,
            mr.visit_date,
            mr.treatment,
            mr.notes,
            mr.attending_vet,
            mr.test_notes,
            p.id AS pet_id,
            p.name AS pet_name,
            c.name AS clinic_name,
            c.address AS clinic_address
     FROM medical_records mr
     JOIN pets p ON p.id = mr.pet_id
     LEFT JOIN clinics c ON c.id = mr.clinic_id
     WHERE mr.id = $1 AND p.user_id = $2 AND p.deleted_at IS NULL`,
    [req.params.recordId, userId]
  );
  if (!rows[0]) throw new AppError(404, 'Medical record not found', 'MEDICAL_RECORD_NOT_FOUND');

  const record = rows[0];
  const attachments = await loadAttachmentsByOwner(record.record_id);

  const examinationResult = await pool.query(
    `SELECT id, test_name, test_type, test_date, result_summary
     FROM examinations
     WHERE record_id = $1
     ORDER BY test_date DESC, created_at DESC`,
    [record.record_id]
  );
  const examinations = examinationResult.rows.map((row) => {
    const files = attachments.get(`EXAMINATION:${row.id}`) || [];
    return {
      examination_id: row.id,
      examinationId: row.id,
      test_name: row.test_name,
      testName: row.test_name,
      test_type: row.test_type,
      testType: row.test_type,
      test_date: formatDate(row.test_date),
      testDate: formatDate(row.test_date),
      result_summary: row.result_summary,
      resultSummary: row.result_summary,
      result_file_url: files.length ? files[0].file_url : null,
      resultFileUrl: files.length ? files[0].file_url : null,
      attachments: files,
    };
  });

  const diagnosisResult = await pool.query(
    `SELECT id, diagnosis, notes, doctor_name, diagnosis_date
     FROM final_diagnoses
     WHERE record_id = $1`,
    [record.record_id]
  );
  const diagnosisRow = diagnosisResult.rows[0];
  const diagnosisAttachments = diagnosisRow ? (attachments.get(`DIAGNOSIS:${diagnosisRow.id}`) || []) : [];
  const finalDiagnosis = diagnosisRow
    ? {
        diagnosis_id: diagnosisRow.id,
        diagnosisId: diagnosisRow.id,
        diagnosis: diagnosisRow.diagnosis,
        notes: diagnosisRow.notes,
        doctor_name: diagnosisRow.doctor_name,
        doctorName: diagnosisRow.doctor_name,
        diagnosis_date: formatDate(diagnosisRow.diagnosis_date),
        diagnosisDate: formatDate(diagnosisRow.diagnosis_date),
        attachments: diagnosisAttachments,
      }
    : null;

  const medicationResult = await pool.query(
    `SELECT id, medication_name, dosage, frequency, duration_days, instructions
     FROM medications
     WHERE record_id = $1
     ORDER BY created_at, id`,
    [record.record_id]
  );
  const medications = medicationResult.rows.map((row) => {
    const files = attachments.get(`MEDICATION:${row.id}`) || [];
    return {
      medication_id: row.id,
      medicationId: row.id,
      medication_name: row.medication_name,
      medicationName: row.medication_name,
      dosage: row.dosage,
      frequency: row.frequency,
      duration_days: row.duration_days,
      durationDays: row.duration_days,
      instructions: row.instructions,
      prescription_file_url: files.length ? files[0].file_url : null,
      prescriptionFileUrl: files.length ? files[0].file_url : null,
      attachments: files,
    };
  });

  res.json({
    success: true,
    message: 'Retrieved medical record details successfully',
    data: {
      record_id: record.record_id,
      recordId: record.record_id,
      appointment_id: record.appointment_id,
      appointmentId: record.appointment_id,
      record_type: record.record_type,
      recordType: record.record_type,
      pet_id: record.pet_id,
      petId: record.pet_id,
      pet_name: record.pet_name,
      petName: record.pet_name,
      visit_date: formatDate(record.visit_date),
      visitDate: formatDate(record.visit_date),
      clinic_name: record.clinic_name,
      clinicName: record.clinic_name,
      clinic_address: record.clinic_address,
      clinicAddress: record.clinic_address,
      treatment: record.treatment,
      notes: record.notes,
      attending_vet: record.attending_vet,
      attendingVet: record.attending_vet,
      test_notes: record.test_notes || null,
      testNotes: record.test_notes || null,
      examinations,
      final_diagnosis: finalDiagnosis,
      finalDiagnosis,
      medications,
    },
  });
};

const nextHealthId = async () => {
  const { rows } = await pool.query(
    `SELECT nextval('pet_health_id_seq')::int AS value`
  );
  return `#PT-${String(rows[0].value).padStart(4, '0')}`;
};

const ensureHealthIdentity = async (pet) => {
  let healthId = pet.health_id;
  let qrToken = pet.qr_token;
  let changed = false;

  if (!healthId || !/^#PT-\d{4,}$/.test(healthId)) {
    healthId = await nextHealthId();
    changed = true;
  }
  if (!qrToken) {
    qrToken = crypto.randomUUID();
    changed = true;
  }
  if (!changed) return pet;

  const { rows } = await pool.query(
    `UPDATE pets
     SET health_id = $1, qr_token = $2, updated_at = NOW()
     WHERE id = $3 AND deleted_at IS NULL
     RETURNING health_id, qr_token`,
    [healthId, qrToken, pet.id]
  );
  if (!rows[0]) throw new AppError(404, 'Pet not found', 'PET_NOT_FOUND');
  return { ...pet, health_id: rows[0].health_id, qr_token: rows[0].qr_token };
};

/**
 * GET /v1/pets/:petId/health-summary
 * Medical history cards and vaccinations for the selected pet.
 */
exports.getHealthSummary = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const pet = await ensurePetOwned(req.params.petId, userId);

  const recordResult = await pool.query(
    `SELECT mr.id AS record_id,
            mr.appointment_id,
            mr.visit_date,
            mr.treatment,
            mr.notes,
            mr.attending_vet,
            mr.test_notes,
            c.name AS clinic_name,
            c.address AS clinic_address
     FROM medical_records mr
     LEFT JOIN appointments a ON a.id = mr.appointment_id
     LEFT JOIN clinics c ON c.id = mr.clinic_id
     WHERE mr.pet_id = $1
       AND (mr.appointment_id IS NULL OR a.status = 'COMPLETED')
     ORDER BY mr.visit_date DESC, mr.created_at DESC`,
    [pet.id]
  );

  const medicalRecords = recordResult.rows.map((row) => ({
    record_id: row.record_id,
    recordId: row.record_id,
    appointment_id: row.appointment_id,
    appointmentId: row.appointment_id,
    visit_date: formatDate(row.visit_date),
    visitDate: formatDate(row.visit_date),
    clinic_name: row.clinic_name,
    clinicName: row.clinic_name,
    clinic_address: row.clinic_address,
    clinicAddress: row.clinic_address,
    treatment_summary: row.treatment,
    treatmentSummary: row.treatment,
    notes: row.notes,
    attending_vet: row.attending_vet,
    attendingVet: row.attending_vet,
    test_notes: row.test_notes || null,
    testNotes: row.test_notes || null,
  }));

  const vaccinationResult = await pool.query(
    `SELECT v.id AS vaccination_id,
            v.vaccine_name,
            v.vaccination_date,
            v.next_due_date,
            v.status,
            v.dose_number,
            c.name AS clinic_name
     FROM vaccinations v
     LEFT JOIN clinics c ON c.id = v.clinic_id
     WHERE v.pet_id = $1
     ORDER BY v.vaccination_date DESC, v.created_at DESC`,
    [pet.id]
  );

  const vaccinations = vaccinationResult.rows.map((row) => ({
    vaccination_id: row.vaccination_id,
    vaccinationId: row.vaccination_id,
    vaccine_name: row.vaccine_name,
    vaccineName: row.vaccine_name,
    administered_date: formatDate(row.vaccination_date),
    administeredDate: formatDate(row.vaccination_date),
    vaccination_date: formatDate(row.vaccination_date),
    vaccinationDate: formatDate(row.vaccination_date),
    next_due_date: formatDate(row.next_due_date),
    nextDueDate: formatDate(row.next_due_date),
    status: row.status,
    dose_number: row.dose_number,
    doseNumber: row.dose_number,
    clinic_name: row.clinic_name,
    clinicName: row.clinic_name,
  }));

  res.json({
    success: true,
    message: 'Retrieved health summary successfully',
    data: {
      pet_id: pet.id,
      petId: pet.id,
      pet_name: pet.name,
      petName: pet.name,
      health_id: pet.health_id,
      healthId: pet.health_id,
      medical_records: medicalRecords,
      records: medicalRecords,
      vaccinations,
    },
  });
};

/**
 * GET /v1/pets/:petId/qr
 * Returns a stable identity and generates health_id / qr_token when missing.
 */
exports.getQrIdentityForHealth = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const pet = await ensurePetOwned(req.params.petId, userId);
  const identity = await ensureHealthIdentity(pet);

  res.json({
    success: true,
    message: 'Retrieved QR identity successfully',
    data: {
      id: identity.id,
      pet_id: identity.id,
      petId: identity.id,
      pet_name: identity.name,
      petName: identity.name,
      name: identity.name,
      health_id: identity.health_id,
      healthId: identity.health_id,
      qr_token: identity.qr_token,
      qrToken: identity.qr_token,
      species: identity.species,
      breed: identity.breed,
      avatar_url: identity.avatar_url,
      avatarUrl: identity.avatar_url,
    },
  });
};

/**
 * GET /v1/medical-records/:recordId
 * Test tab examinations plus the Final Diagnosis tab summary and medications.
 */
exports.getMedicalRecordDetail = async (req, res) => {
  const userId = req.userId || (req.user && req.user.id);
  const recordResult = await pool.query(
    `SELECT mr.id AS record_id,
            mr.appointment_id,
            mr.record_type,
            mr.visit_date,
            mr.treatment,
            mr.notes,
            mr.attending_vet,
            mr.test_notes,
            p.id AS pet_id,
            p.name AS pet_name,
            c.name AS clinic_name,
            c.address AS clinic_address
     FROM medical_records mr
     JOIN pets p ON p.id = mr.pet_id
     LEFT JOIN clinics c ON c.id = mr.clinic_id
     WHERE mr.id = $1 AND p.user_id = $2 AND p.deleted_at IS NULL`,
    [req.params.recordId, userId]
  );
  const record = recordResult.rows[0];
  if (!record) {
    throw new AppError(404, 'Medical record not found', 'MEDICAL_RECORD_NOT_FOUND');
  }

  const attachments = await loadAttachmentsByOwner(record.record_id);

  const examinationResult = await pool.query(
    `SELECT id, test_name, test_type, test_date, result_summary
     FROM examinations
     WHERE record_id = $1
     ORDER BY test_date DESC, created_at DESC`,
    [record.record_id]
  );

  const examinations = examinationResult.rows.map((row) => {
    const files = attachments.get(`EXAMINATION:${row.id}`) || [];
    return {
      examination_id: row.id,
      examinationId: row.id,
      exam_date: formatDate(row.test_date),
      examDate: formatDate(row.test_date),
      test_date: formatDate(row.test_date),
      testDate: formatDate(row.test_date),
      diagnosis_condition: row.result_summary || row.test_name,
      diagnosisCondition: row.result_summary || row.test_name,
      test_name: row.test_name,
      testName: row.test_name,
      test_type: row.test_type,
      testType: row.test_type,
      result_summary: row.result_summary,
      resultSummary: row.result_summary,
      attachments: files,
    };
  });

  const medicationResult = await pool.query(
    `SELECT id, medication_name, dosage, frequency, duration_days, instructions
     FROM medications
     WHERE record_id = $1
     ORDER BY created_at, id`,
    [record.record_id]
  );

  const medications = medicationResult.rows.map((row) => {
    const files = attachments.get(`MEDICATION:${row.id}`) || [];
    const firstFile = files[0] || null;
    return {
      medication_id: row.id,
      medicationId: row.id,
      medicine_name: row.medication_name,
      medicineName: row.medication_name,
      medication_name: row.medication_name,
      medicationName: row.medication_name,
      dosage: row.dosage,
      frequency: row.frequency,
      duration_days: row.duration_days,
      durationDays: row.duration_days,
      instructions: row.instructions,
      file_name: firstFile ? firstFile.file_name : null,
      fileName: firstFile ? firstFile.file_name : null,
      file_url: firstFile ? firstFile.file_url : null,
      fileUrl: firstFile ? firstFile.file_url : null,
      file_type: firstFile ? firstFile.file_type : null,
      fileType: firstFile ? firstFile.file_type : null,
      mime_type: firstFile ? firstFile.mime_type : null,
      mimeType: firstFile ? firstFile.mime_type : null,
      attachments: files,
    };
  });

  const diagnosisResult = await pool.query(
    `SELECT id, diagnosis, notes, doctor_name, diagnosis_date
     FROM final_diagnoses
     WHERE record_id = $1`,
    [record.record_id]
  );
  const diagnosisRow = diagnosisResult.rows[0];
  const diagnosisFiles = diagnosisRow
    ? (attachments.get(`DIAGNOSIS:${diagnosisRow.id}`) || [])
    : [];

  const finalDiagnosis = diagnosisRow
    ? {
        diagnosis_id: diagnosisRow.id,
        diagnosisId: diagnosisRow.id,
        diagnosis_title: diagnosisRow.diagnosis,
        diagnosisTitle: diagnosisRow.diagnosis,
        diagnosis: diagnosisRow.diagnosis,
        notes: diagnosisRow.notes,
        doctor_name: diagnosisRow.doctor_name,
        doctorName: diagnosisRow.doctor_name,
        diagnosed_date: formatDate(diagnosisRow.diagnosis_date),
        diagnosedDate: formatDate(diagnosisRow.diagnosis_date),
        diagnosis_date: formatDate(diagnosisRow.diagnosis_date),
        diagnosisDate: formatDate(diagnosisRow.diagnosis_date),
        attachments: diagnosisFiles,
        medications,
      }
    : null;

  res.json({
    success: true,
    message: 'Retrieved medical record details successfully',
    data: {
      record_id: record.record_id,
      recordId: record.record_id,
      appointment_id: record.appointment_id,
      appointmentId: record.appointment_id,
      record_type: record.record_type,
      recordType: record.record_type,
      pet_id: record.pet_id,
      petId: record.pet_id,
      pet_name: record.pet_name,
      petName: record.pet_name,
      visit_date: formatDate(record.visit_date),
      visitDate: formatDate(record.visit_date),
      clinic_name: record.clinic_name,
      clinicName: record.clinic_name,
      clinic_address: record.clinic_address,
      clinicAddress: record.clinic_address,
      treatment: record.treatment,
      notes: record.notes,
      attending_vet: record.attending_vet,
      attendingVet: record.attending_vet,
      test_notes: record.test_notes || null,
      testNotes: record.test_notes || null,
      examinations,
      final_diagnosis: finalDiagnosis,
      finalDiagnosis,
      medications,
    },
  });
};
