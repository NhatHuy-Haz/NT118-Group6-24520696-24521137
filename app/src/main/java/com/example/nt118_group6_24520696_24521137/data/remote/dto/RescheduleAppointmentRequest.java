package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class RescheduleAppointmentRequest {
    @SerializedName("petId")
    public String petId;

    @SerializedName("serviceId")
    public String serviceId;

    @SerializedName("appointmentDate")
    public String appointmentDate;

    @SerializedName("appointmentTime")
    public String appointmentTime;

    public RescheduleAppointmentRequest() {}

    public RescheduleAppointmentRequest(String petId, String serviceId, String appointmentDate, String appointmentTime) {
        this.petId = petId;
        this.serviceId = serviceId;
        this.appointmentDate = appointmentDate;
        this.appointmentTime = appointmentTime;
    }
}
