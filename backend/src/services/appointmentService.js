const APPOINTMENT_TEMPLATES = [
  {
    dayOffset: 2,
    time: '10:30',
    title: 'Routine health check',
    notes: 'Annual wellness examination and weight check.',
    clinicName: 'Pettie Veterinary Clinic',
    clinicAddress: '120 Nguyen Trai, District 5',
  },
  {
    dayOffset: 7,
    time: '14:00',
    title: 'Vaccination',
    notes: 'Bring the previous vaccination record.',
    clinicName: 'Happy Paws Animal Hospital',
    clinicAddress: '45 Le Van Sy, District 3',
  },
  {
    dayOffset: 14,
    time: '09:15',
    title: 'Dental consultation',
    notes: 'Dental and oral health consultation.',
    clinicName: 'Green Vet Care',
    clinicAddress: '88 Vo Van Tan, District 3',
  },
];

const dateAfter = (date, offset) => {
  const result = new Date(`${date}T00:00:00.000Z`);
  result.setUTCDate(result.getUTCDate() + offset);
  return result.toISOString().slice(0, 10);
};

const currentDate = () => new Date().toISOString().slice(0, 10);

exports.getMockAppointments = ({ pets, from, to, petId }) => {
  const today = currentDate();
  return pets.flatMap((pet) => APPOINTMENT_TEMPLATES.map((template, index) => ({
    id: `mock-${pet.id}-${index + 1}`,
    pet_id: pet.id,
    pet_name: pet.name,
    title: template.title,
    notes: template.notes,
    appointment_date: dateAfter(today, template.dayOffset),
    appointment_time: template.time,
    status: 'scheduled',
    clinic_name: template.clinicName,
    clinic_address: template.clinicAddress,
  })))
    .filter((appointment) => (!from || appointment.appointment_date >= from)
      && (!to || appointment.appointment_date <= to)
      && (!petId || appointment.pet_id === petId))
    .sort((left, right) => left.appointment_date.localeCompare(right.appointment_date)
      || left.appointment_time.localeCompare(right.appointment_time));
};
