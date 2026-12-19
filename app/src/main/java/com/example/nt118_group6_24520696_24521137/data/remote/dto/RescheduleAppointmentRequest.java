package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;

/**
 * Reschedule only allows changing the appointment date and time slot.
 * Pet, service and price are fixed by the existing appointment.
 */
public class RescheduleAppointmentRequest {
    @SerializedName("appointmentDate")
    public String appointmentDate;

    @SerializedName("appointmentTime")
    public String appointmentTime;

    public RescheduleAppointmentRequest() {}

    public RescheduleAppointmentRequest(String appointmentDate, String appointmentTime) {
        this.appointmentDate = appointmentDate;
        this.appointmentTime = appointmentTime;
    }
}
