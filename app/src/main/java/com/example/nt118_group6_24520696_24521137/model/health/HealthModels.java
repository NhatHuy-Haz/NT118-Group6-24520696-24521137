package com.example.nt118_group6_24520696_24521137.model.health;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Health-only models. The backend returns both snake_case and camelCase aliases,
 * so every field is read through the alias helpers below.
 */
public final class HealthModels {

    private HealthModels() {
    }

    private static String text(JSONObject json, String... keys) {
        if (json == null) return "";
        for (String key : keys) {
            if (json.has(key) && !json.isNull(key)) {
                String value = json.optString(key, "");
                if (!value.isEmpty()) return value;
            }
        }
        return "";
    }

    private static int number(JSONObject json, String... keys) {
        if (json == null) return 0;
        for (String key : keys) {
            if (json.has(key) && !json.isNull(key)) {
                return json.optInt(key, 0);
            }
        }
        return 0;
    }

    private static JSONArray array(JSONObject json, String... keys) {
        if (json == null) return new JSONArray();
        for (String key : keys) {
            if (json.has(key) && json.opt(key) instanceof JSONArray) {
                return json.optJSONArray(key);
            }
        }
        return new JSONArray();
    }

    private static <T> List<T> map(JSONArray array, Parser<T> parser) {
        List<T> result = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.optJSONObject(i);
            if (item != null) result.add(parser.parse(item));
        }
        return result;
    }

    private interface Parser<T> {
        T parse(JSONObject json);
    }

    public static final class Pet {
        public final String id;
        public final String name;
        public final String breed;
        public final String healthId;
        public final String avatarUrl;

        private Pet(String id, String name, String breed, String healthId, String avatarUrl) {
            this.id = id;
            this.name = name;
            this.breed = breed;
            this.healthId = healthId;
            this.avatarUrl = avatarUrl;
        }

        public static Pet fromJson(JSONObject json) {
            return new Pet(
                    text(json, "id", "pet_id", "petId"),
                    text(json, "name", "pet_name", "petName"),
                    text(json, "breed"),
                    text(json, "health_id", "healthId"),
                    text(json, "avatar_url", "avatarUrl")
            );
        }
    }

    public static final class MedicalRecord {
        public final String recordId;
        public final String appointmentId;
        public final String visitDate;
        public final String clinicName;
        public final String clinicAddress;
        public final String treatment;
        public final String notes;
        public final String attendingVet;
        /** Test summary from backend `test_notes` (shown on the Test tab). */
        public final String testNotes;

        private MedicalRecord(String recordId, String appointmentId, String visitDate,
                              String clinicName, String clinicAddress, String treatment,
                              String notes, String attendingVet, String testNotes) {
            this.recordId = recordId;
            this.appointmentId = appointmentId;
            this.visitDate = visitDate;
            this.clinicName = clinicName;
            this.clinicAddress = clinicAddress;
            this.treatment = treatment;
            this.notes = notes;
            this.attendingVet = attendingVet;
            this.testNotes = testNotes;
        }

        public static MedicalRecord fromJson(JSONObject json) {
            return new MedicalRecord(
                    text(json, "record_id", "recordId"),
                    text(json, "appointment_id", "appointmentId"),
                    text(json, "visit_date", "visitDate"),
                    text(json, "clinic_name", "clinicName"),
                    text(json, "clinic_address", "clinicAddress"),
                    text(json, "treatment", "treatment_summary", "treatmentSummary"),
                    text(json, "notes"),
                    text(json, "attending_vet", "attendingVet"),
                    text(json, "test_notes", "testNotes")
            );
        }

        public String getTestNotes() {
            return testNotes;
        }
    }

    public static final class Vaccination {
        public final String vaccinationId;
        public final String vaccineName;
        public final String vaccinationDate;
        public final String nextDueDate;
        public final String status;
        public final int doseNumber;
        public final String clinicName;

        private Vaccination(String vaccinationId, String vaccineName, String vaccinationDate,
                            String nextDueDate, String status, int doseNumber, String clinicName) {
            this.vaccinationId = vaccinationId;
            this.vaccineName = vaccineName;
            this.vaccinationDate = vaccinationDate;
            this.nextDueDate = nextDueDate;
            this.status = status;
            this.doseNumber = doseNumber;
            this.clinicName = clinicName;
        }

        public static Vaccination fromJson(JSONObject json) {
            return new Vaccination(
                    text(json, "vaccination_id", "vaccinationId"),
                    text(json, "vaccine_name", "vaccineName"),
                    text(json, "vaccination_date", "vaccinationDate", "administered_date", "administeredDate"),
                    text(json, "next_due_date", "nextDueDate"),
                    text(json, "status"),
                    number(json, "dose_number", "doseNumber"),
                    text(json, "clinic_name", "clinicName")
            );
        }
    }

    public static final class QrIdentity {
        public final String id;
        public final String name;
        public final String healthId;
        public final String qrToken;
        public final String species;
        public final String breed;

        private QrIdentity(String id, String name, String healthId, String qrToken,
                           String species, String breed) {
            this.id = id;
            this.name = name;
            this.healthId = healthId;
            this.qrToken = qrToken;
            this.species = species;
            this.breed = breed;
        }

        public static QrIdentity fromJson(JSONObject json) {
            return new QrIdentity(
                    text(json, "id", "pet_id", "petId"),
                    text(json, "name", "pet_name", "petName"),
                    text(json, "health_id", "healthId"),
                    text(json, "qr_token", "qrToken"),
                    text(json, "species"),
                    text(json, "breed")
            );
        }
    }

    public static final class Attachment {
        public final String attachmentId;
        public final String fileName;
        public final String fileUrl;
        public final String fileType;
        public final String mimeType;

        private Attachment(String attachmentId, String fileName, String fileUrl,
                           String fileType, String mimeType) {
            this.attachmentId = attachmentId;
            this.fileName = fileName;
            this.fileUrl = fileUrl;
            this.fileType = fileType;
            this.mimeType = mimeType;
        }

        public static Attachment fromJson(JSONObject json) {
            return new Attachment(
                    text(json, "attachment_id", "attachmentId"),
                    text(json, "file_name", "fileName"),
                    text(json, "file_url", "fileUrl"),
                    text(json, "file_type", "fileType"),
                    text(json, "mime_type", "mimeType")
            );
        }

        public static List<Attachment> list(JSONObject json, String... keys) {
            return map(array(json, keys), Attachment::fromJson);
        }
    }

    public static final class Examination {
        public final String examinationId;
        public final String testName;
        public final String testType;
        public final String testDate;
        public final String resultSummary;
        public final List<Attachment> attachments;

        private Examination(String examinationId, String testName, String testType, String testDate,
                            String resultSummary, List<Attachment> attachments) {
            this.examinationId = examinationId;
            this.testName = testName;
            this.testType = testType;
            this.testDate = testDate;
            this.resultSummary = resultSummary;
            this.attachments = attachments;
        }

        public static Examination fromJson(JSONObject json) {
            return new Examination(
                    text(json, "examination_id", "examinationId"),
                    text(json, "test_name", "testName"),
                    text(json, "test_type", "testType"),
                    text(json, "test_date", "testDate", "exam_date", "examDate"),
                    text(json, "result_summary", "resultSummary", "diagnosis_condition", "diagnosisCondition"),
                    Attachment.list(json, "attachments")
            );
        }

        public static List<Examination> list(JSONObject json, String... keys) {
            return map(array(json, keys), Examination::fromJson);
        }
    }

    public static final class Diagnosis {
        public final String diagnosisId;
        public final String diagnosis;
        public final String notes;
        public final String doctorName;
        public final String diagnosisDate;
        public final List<Attachment> attachments;

        private Diagnosis(String diagnosisId, String diagnosis, String notes, String doctorName,
                          String diagnosisDate, List<Attachment> attachments) {
            this.diagnosisId = diagnosisId;
            this.diagnosis = diagnosis;
            this.notes = notes;
            this.doctorName = doctorName;
            this.diagnosisDate = diagnosisDate;
            this.attachments = attachments;
        }

        public static Diagnosis fromJson(JSONObject json) {
            return new Diagnosis(
                    text(json, "diagnosis_id", "diagnosisId"),
                    text(json, "diagnosis", "diagnosis_title", "diagnosisTitle"),
                    text(json, "notes"),
                    text(json, "doctor_name", "doctorName"),
                    text(json, "diagnosis_date", "diagnosisDate", "diagnosed_date", "diagnosedDate"),
                    Attachment.list(json, "attachments")
            );
        }
    }

    public static final class Medication {
        public final String medicationId;
        public final String medicationName;
        public final String dosage;
        public final String frequency;
        public final int durationDays;
        public final String instructions;
        public final List<Attachment> attachments;

        private Medication(String medicationId, String medicationName, String dosage, String frequency,
                           int durationDays, String instructions, List<Attachment> attachments) {
            this.medicationId = medicationId;
            this.medicationName = medicationName;
            this.dosage = dosage;
            this.frequency = frequency;
            this.durationDays = durationDays;
            this.instructions = instructions;
            this.attachments = attachments;
        }

        public static Medication fromJson(JSONObject json) {
            List<Attachment> attachments = Attachment.list(json, "attachments");
            if (attachments.isEmpty()) {
                String fileUrl = text(json, "file_url", "fileUrl",
                        "prescription_file_url", "prescriptionFileUrl");
                if (!fileUrl.isEmpty()) attachments.add(Attachment.fromJson(json));
            }
            return new Medication(
                    text(json, "medication_id", "medicationId"),
                    text(json, "medication_name", "medicationName", "medicine_name", "medicineName"),
                    text(json, "dosage"),
                    text(json, "frequency"),
                    number(json, "duration_days", "durationDays"),
                    text(json, "instructions"),
                    attachments
            );
        }

        public static List<Medication> list(JSONObject json, String... keys) {
            return map(array(json, keys), Medication::fromJson);
        }
    }

    public static final class RecordDetail {
        public final String recordId;
        public final String appointmentId;
        public final String petName;
        public final String visitDate;
        public final String clinicName;
        public final String clinicAddress;
        public final String treatment;
        public final String notes;
        public final String attendingVet;
        /** Test summary from backend `test_notes` (shown on the Test tab). */
        public final String testNotes;
        public final List<Examination> examinations;
        public final Diagnosis diagnosis;
        public final List<Medication> medications;

        private RecordDetail(String recordId, String appointmentId, String petName, String visitDate,
                             String clinicName, String clinicAddress, String treatment, String notes,
                             String attendingVet, String testNotes, List<Examination> examinations,
                             Diagnosis diagnosis, List<Medication> medications) {
            this.recordId = recordId;
            this.appointmentId = appointmentId;
            this.petName = petName;
            this.visitDate = visitDate;
            this.clinicName = clinicName;
            this.clinicAddress = clinicAddress;
            this.treatment = treatment;
            this.notes = notes;
            this.attendingVet = attendingVet;
            this.testNotes = testNotes;
            this.examinations = examinations;
            this.diagnosis = diagnosis;
            this.medications = medications;
        }

        public static RecordDetail fromJson(JSONObject json) {
            JSONObject diagnosisJson = null;
            if (json != null) {
                if (json.opt("final_diagnosis") instanceof JSONObject) {
                    diagnosisJson = json.optJSONObject("final_diagnosis");
                } else if (json.opt("finalDiagnosis") instanceof JSONObject) {
                    diagnosisJson = json.optJSONObject("finalDiagnosis");
                }
            }
            List<Medication> medications = Medication.list(json, "medications");
            if (medications.isEmpty() && diagnosisJson != null) {
                medications = Medication.list(diagnosisJson, "medications");
            }
            return new RecordDetail(
                    text(json, "record_id", "recordId"),
                    text(json, "appointment_id", "appointmentId"),
                    text(json, "pet_name", "petName"),
                    text(json, "visit_date", "visitDate"),
                    text(json, "clinic_name", "clinicName"),
                    text(json, "clinic_address", "clinicAddress"),
                    text(json, "treatment"),
                    text(json, "notes"),
                    text(json, "attending_vet", "attendingVet"),
                    text(json, "test_notes", "testNotes"),
                    Examination.list(json, "examinations"),
                    diagnosisJson == null ? null : Diagnosis.fromJson(diagnosisJson),
                    medications
            );
        }

        public String getTestNotes() {
            return testNotes;
        }
    }

    public static final class HealthSummary {
        public final List<MedicalRecord> medicalRecords;
        public final List<Vaccination> vaccinations;

        private HealthSummary(List<MedicalRecord> medicalRecords,
                              List<Vaccination> vaccinations) {
            this.medicalRecords = medicalRecords;
            this.vaccinations = vaccinations;
        }

        public static HealthSummary fromJson(JSONObject json) {
            return new HealthSummary(
                    map(array(json, "medical_records", "medicalRecords", "records"),
                            MedicalRecord::fromJson),
                    map(array(json, "vaccinations"), Vaccination::fromJson)
            );
        }
    }
}
