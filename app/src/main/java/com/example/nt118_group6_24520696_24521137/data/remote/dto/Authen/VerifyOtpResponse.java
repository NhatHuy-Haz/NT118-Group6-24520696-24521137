package com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen;
import com.google.gson.annotations.SerializedName;

public class VerifyOtpResponse {

    @SerializedName("reset_token")
    private String resetToken;

    public String getResetToken() {
        return resetToken;
    }
}