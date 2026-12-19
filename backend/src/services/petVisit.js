const today = "(now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date";
const visitDate = `greatest(
  (SELECT max(m.visit_date) FROM medical_records m
   WHERE m.pet_id=pets.id AND m.visit_date <= ${today}
   AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.id=m.appointment_id AND a.status='CANCELLED')),
  (SELECT max(v.vaccination_date) FROM vaccinations v WHERE v.pet_id=pets.id
   AND v.status='Completed' AND v.vaccination_date <= ${today}),
  CASE WHEN last_vet_visit_date <= ${today} THEN last_vet_visit_date END
)`;

module.exports = { visitDate };
