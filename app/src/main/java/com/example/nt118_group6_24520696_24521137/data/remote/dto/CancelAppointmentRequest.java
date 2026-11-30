package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class CancelAppointmentRequest {
    @SerializedName("cancelReason")
    public String cancelReason;

    public CancelAppointmentRequest() {}

    public CancelAppointmentRequest(String cancelReason) {
        this.cancelReason = cancelReason;
    }
}
