package com.example.nt118_group6_24520696_24521137.data.repository;

import android.content.Context;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Local appointment source until appointment persistence is added to the backend. */
public class MockAppointmentRepository {
    private final List<AppointmentDto> appointments;

    public MockAppointmentRepository(Context context) {
        appointments = new ArrayList<>();
        AppointmentDto appointment = new AppointmentDto();
        appointment.id = "mock-appointment-1";
        appointment.title = "Rabies Booster Due";
        appointment.pet_name = "babi";
        appointment.clinic_name = "Pet Health Centre, 447E Le Van Viet street, Thu Duc ward";
        appointment.appointment_date = "2026-11-11";
        appointment.appointment_time = "08:00";
        appointment.status = "scheduled";
        appointments.add(appointment);
    }

    public List<AppointmentDto> list(String petName) {
        if (petName == null || petName.trim().isEmpty()) return new ArrayList<>(appointments);
        List<AppointmentDto> result = new ArrayList<>();
        for (AppointmentDto appointment : appointments) {
            if (appointment.pet_name != null && appointment.pet_name.equalsIgnoreCase(petName.trim())) result.add(appointment);
        }
        return result;
    }
}
