package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class CreatePaymentRequest {

    @SerializedName("appointmentId")
    public String appointmentId;

    @SerializedName("paymentMethod")
    public String paymentMethod;

    @SerializedName("petId")
    public String petId;

    @SerializedName("clinicId")
    public String clinicId;

    @SerializedName("serviceId")
    public String serviceId;

    @SerializedName("appointmentDate")
    public String appointmentDate;

    @SerializedName("appointmentTime")
    public String appointmentTime;

    public CreatePaymentRequest() {
    }

    public CreatePaymentRequest(String petId, String clinicId, String serviceId, String appointmentDate, String appointmentTime, String paymentMethod) {
        this.petId = petId;
        this.clinicId = clinicId;
        this.serviceId = serviceId;
        this.appointmentDate = appointmentDate;
        this.appointmentTime = appointmentTime;
        this.paymentMethod = paymentMethod;
    }

    public CreatePaymentRequest(String appointmentId, String paymentMethod) {
        this.appointmentId = appointmentId;
        this.paymentMethod = paymentMethod;
    }
}
