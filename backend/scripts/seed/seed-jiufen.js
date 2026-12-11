const { Pool } = require('pg');
const crypto = require('crypto');
require('dotenv').config();

/**
 * NOTE (clean baseline): The current canonical reseed keeps only 2 pets
 * (Buddy d111..., Whisker d222...) and 0 rows in medical/vaccination/attachment tables.
 * This script targets a legacy pet (Jiufen) and will NO-OP unless that pet exists.
 */

const pool = new Pool({
  host: process.env.DB_HOST,
  port: process.env.DB_PORT,
  database: process.env.DB_NAME,
  user: process.env.DB_USER,
  password: process.env.DB_PASSWORD,
});

const JIUFEN_PET_ID = '525ca21c-f8c5-4e34-bc69-f2ea36f3e316';

async function upsertClinic(name, address) {
  const found = await pool.query('SELECT id FROM clinics WHERE name = $1', [name]);
  if (found.rows[0]) return found.rows[0].id;
  const id = crypto.randomUUID();
  await pool.query(
    'INSERT INTO clinics (id, name, address, latitude, longitude, rating, created_at, updated_at) VALUES ($1,$2,$3,$4,$5,$6,NOW(),NOW())',
    [id, name, address, 10.85, 106.77, 5.0]
  );
  return id;
}

async function findMedicalRecord(petId, visitDate, treatment) {
  const r = await pool.query(
    'SELECT id FROM medical_records WHERE pet_id=$1 AND visit_date=$2 AND treatment=$3',
    [petId, visitDate, treatment]
  );
  return r.rows[0] ? r.rows[0].id : null;
}

async function insertMedicalRecord({ petId, clinicId, visitDate, treatment, notes, attendingVet }) {
  const existing = await findMedicalRecord(petId, visitDate, treatment);
  if (existing) return existing;
  const id = crypto.randomUUID();
  await pool.query(
    `INSERT INTO medical_records (id, pet_id, clinic_id, record_type, visit_date, treatment, notes, attending_vet, created_at, updated_at)
     VALUES ($1,$2,$3,'CHECKUP',$4,$5,$6,$7,NOW(),NOW())`,
    [id, petId, clinicId, visitDate, treatment, notes, attendingVet]
  );
  return id;
}

async function findVaccination(petId, vaccineName, date) {
  const r = await pool.query(
    'SELECT id FROM vaccinations WHERE pet_id=$1 AND vaccine_name=$2 AND vaccination_date=$3',
    [petId, vaccineName, date]
  );
  return r.rows[0] ? r.rows[0].id : null;
}

async function insertVaccination({ petId, clinicId, vaccineName, date, nextDue, status, dose }) {
  const existing = await findVaccination(petId, vaccineName, date);
  if (existing) return existing;
  const id = crypto.randomUUID();
  await pool.query(
    `INSERT INTO vaccinations (id, pet_id, clinic_id, vaccine_name, vaccination_date, next_due_date, status, dose_number, created_at, updated_at)
     VALUES ($1,$2,$3,$4,$5,$6,$7,$8,NOW(),NOW())`,
    [id, petId, clinicId, vaccineName, date, nextDue, status, dose]
  );
  return id;
}

async function findExamination(recordId, testName, testDate) {
  const r = await pool.query(
    'SELECT id FROM examinations WHERE record_id=$1 AND test_name=$2 AND test_date=$3',
    [recordId, testName, testDate]
  );
  return r.rows[0] ? r.rows[0].id : null;
}

async function insertExamination({ recordId, testName, testType, testDate, resultSummary }) {
  const existing = await findExamination(recordId, testName, testDate);
  if (existing) return existing;
  const id = crypto.randomUUID();
  await pool.query(
    `INSERT INTO examinations (id, record_id, test_name, test_type, test_date, result_summary, created_at)
     VALUES ($1,$2,$3,$4,$5,$6,NOW())`,
    [id, recordId, testName, testType, testDate, resultSummary]
  );
  return id;
}

async function insertAttachment({ recordId, ownerType, ownerId, fileName, fileUrl, fileType, mimeType }) {
  const r = await pool.query(
    'SELECT id FROM attachments WHERE record_id=$1 AND owner_type=$2 AND owner_id=$3 AND file_url=$4',
    [recordId, ownerType, ownerId, fileUrl]
  );
  if (r.rows[0]) return r.rows[0].id;
  const id = crypto.randomUUID();
  await pool.query(
    `INSERT INTO attachments (id, record_id, owner_type, owner_id, file_name, file_url, file_type, mime_type, uploaded_at)
     VALUES ($1,$2,$3,$4,$5,$6,$7,$8,NOW())`,
    [id, recordId, ownerType, ownerId, fileName, fileUrl, fileType, mimeType]
  );
  return id;
}

async function findFinalDiagnosis(recordId) {
  const r = await pool.query('SELECT id FROM final_diagnoses WHERE record_id=$1', [recordId]);
  return r.rows[0] ? r.rows[0].id : null;
}

async function insertFinalDiagnosis({ recordId, diagnosis, notes, doctorName, diagnosisDate }) {
  const existing = await findFinalDiagnosis(recordId);
  if (existing) return existing;
  const id = crypto.randomUUID();
  await pool.query(
    `INSERT INTO final_diagnoses (id, record_id, diagnosis, notes, doctor_name, diagnosis_date, created_at)
     VALUES ($1,$2,$3,$4,$5,$6,NOW())`,
    [id, recordId, diagnosis, notes, doctorName, diagnosisDate]
  );
  return id;
}

async function insertMedication({ recordId, name, dosage, frequency, durationDays, instructions }) {
  const r = await pool.query(
    'SELECT id FROM medications WHERE record_id=$1 AND medication_name=$2',
    [recordId, name]
  );
  if (r.rows[0]) return r.rows[0].id;
  const id = crypto.randomUUID();
  await pool.query(
    `INSERT INTO medications (id, record_id, medication_name, dosage, frequency, duration_days, instructions, created_at)
     VALUES ($1,$2,$3,$4,$5,$6,$7,NOW())`,
    [id, recordId, name, dosage, frequency, durationDays, instructions]
  );
  return id;
}

async function main() {
  const pet = await pool.query('SELECT id FROM pets WHERE id = $1', [JIUFEN_PET_ID]);
  if (!pet.rows[0]) {
    console.log(`[SKIP] Jiufen pet ${JIUFEN_PET_ID} not found. Clean baseline keeps only Buddy/Whisker; no data inserted.`);
    return;
  }
  const clinic1 = await upsertClinic('Pet Health Centre', '49, Le Van Viet, Thu Duc Ward');
  const clinic2 = await upsertClinic('PopPop Clinic', '56, Hoang Dieu 2, Thu Duc Ward');
  console.log('clinic1', clinic1);
  console.log('clinic2', clinic2);

  // Medical records
  const record1 = await insertMedicalRecord({
    petId: JIUFEN_PET_ID,
    clinicId: clinic1,
    visitDate: '2026-10-28',
    treatment: 'Gastroenteritis & General Checkup',
    notes: 'Initial presentation with vomiting and lethargy. Full clinical evaluation performed.',
    attendingVet: 'Dr. Maya Chen',
  });
  const record2 = await insertMedicalRecord({
    petId: JIUFEN_PET_ID,
    clinicId: clinic2,
    visitDate: '2026-09-15',
    treatment: 'DHPP Booster & Deworming',
    notes: 'Routine booster vaccination and deworming completed without complications.',
    attendingVet: 'Dr. Leo Park',
  });
  console.log('record1', record1);
  console.log('record2', record2);

  // Vaccinations
  await insertVaccination({
    petId: JIUFEN_PET_ID,
    clinicId: clinic2,
    vaccineName: 'DHPP Dose 1',
    date: '2026-09-15',
    nextDue: '2027-09-15',
    status: 'Completed',
    dose: '1',
  });
  await insertVaccination({
    petId: JIUFEN_PET_ID,
    clinicId: clinic1,
    vaccineName: 'Rabies Annual Vaccine',
    date: '2026-12-15',
    nextDue: '2027-12-15',
    status: 'Upcoming',
    dose: '1',
  });
  console.log('vaccinations seeded');

  // Examinations for record1
  const exam1 = await insertExamination({
    recordId: record1,
    testName: 'CBC Follow-up',
    testType: 'Blood Test',
    testDate: '2026-10-20',
    resultSummary: 'Acute gastroenteritis · improving',
  });
  const exam2 = await insertExamination({
    recordId: record1,
    testName: 'Abdominal X-ray',
    testType: 'Imaging',
    testDate: '2026-10-28',
    resultSummary: 'Follow-up abdominal check · stable',
  });
  console.log('exam1', exam1);
  console.log('exam2', exam2);

  // Attachments for exam1
  await insertAttachment({
    recordId: record1,
    ownerType: 'EXAMINATION',
    ownerId: exam1,
    fileName: 'Jiufen_CBC_Followup.pdf',
    fileUrl: '/uploads/medical/Jiufen_CBC_Followup.pdf',
    fileType: 'pdf',
    mimeType: 'application/pdf',
  });
  // Attachments for exam2 (two files)
  await insertAttachment({
    recordId: record1,
    ownerType: 'EXAMINATION',
    ownerId: exam2,
    fileName: 'Jiufen_CBC_Followup.pdf',
    fileUrl: '/uploads/medical/Jiufen_CBC_Followup.pdf',
    fileType: 'pdf',
    mimeType: 'application/pdf',
  });
  await insertAttachment({
    recordId: record1,
    ownerType: 'EXAMINATION',
    ownerId: exam2,
    fileName: 'Jiufen_Abdominal_Xray.jpg',
    fileUrl: '/uploads/medical/Jiufen_Abdominal_Xray.jpg',
    fileType: 'jpg',
    mimeType: 'image/jpeg',
  });

  // Final diagnosis for record1
  const diagId = await insertFinalDiagnosis({
    recordId: record1,
    diagnosis: 'Acute gastroenteritis secondary to dietary indiscretion',
    notes: 'Diagnostic imaging showed no foreign body or obstruction. Continue bland diet for 5 days.',
    doctorName: 'Dr. Maya Chen',
    diagnosisDate: '2026-10-28',
  });
  console.log('diagnosis', diagId);

  // Medication for record1
  const medId = await insertMedication({
    recordId: record1,
    name: 'Metronidazole',
    dosage: '50mg',
    frequency: 'Every 12 hours',
    durationDays: 5,
    instructions: 'Give with food. Complete full course.',
  });
  console.log('medication', medId);

  // Prescription attachment linked to medication
  await insertAttachment({
    recordId: record1,
    ownerType: 'MEDICATION',
    ownerId: medId,
    fileName: 'Jiufen_Prescription.pdf',
    fileUrl: '/uploads/medical/Jiufen_Prescription.pdf',
    fileType: 'pdf',
    mimeType: 'application/pdf',
  });

  // Also attach prescription to diagnosis (as requested: Final Diagnosis attachments)
  await insertAttachment({
    recordId: record1,
    ownerType: 'DIAGNOSIS',
    ownerId: diagId,
    fileName: 'Jiufen_Prescription.pdf',
    fileUrl: '/uploads/medical/Jiufen_Prescription.pdf',
    fileType: 'pdf',
    mimeType: 'application/pdf',
  });

  console.log('Seed complete.');
  await pool.end();
}

main().catch((e) => { console.error(e); process.exit(1); });
