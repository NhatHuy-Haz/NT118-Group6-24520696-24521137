package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class CreateAppointmentRequest {
    @SerializedName("petId")
    public String petId;
    @SerializedName("pet_id")
    public String pet_id;

    @SerializedName("clinicId")
    public String clinicId;
    @SerializedName("clinic_id")
    public String clinic_id;

    @SerializedName("serviceId")
    public String serviceId;
    @SerializedName("service_id")
    public String service_id;

    @SerializedName("appointmentDate")
    public String appointmentDate;
    @SerializedName("appointment_date")
    public String appointment_date;

    @SerializedName("appointmentTime")
    public String appointmentTime;
    @SerializedName("appointment_time")
    public String appointment_time;

    @SerializedName("paymentMethod")
    public String paymentMethod;
    @SerializedName("payment_method")
    public String payment_method;

    public CreateAppointmentRequest() {}

    public CreateAppointmentRequest(String petId, String clinicId, String serviceId, String appointmentDate, String appointmentTime, String paymentMethod) {
        this.petId = petId;
        this.pet_id = petId;
        this.clinicId = clinicId;
        this.clinic_id = clinicId;
        this.serviceId = serviceId;
        this.service_id = serviceId;
        this.appointmentDate = appointmentDate;
        this.appointment_date = appointmentDate;
        this.appointmentTime = appointmentTime;
        this.appointment_time = appointmentTime;
        this.paymentMethod = paymentMethod;
        this.payment_method = paymentMethod;
    }
}
