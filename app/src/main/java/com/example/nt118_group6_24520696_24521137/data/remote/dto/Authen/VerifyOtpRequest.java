package com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen;
import com.google.gson.annotations.SerializedName;

public class VerifyOtpRequest {

    @SerializedName("email")
    private String email;

    @SerializedName("code")
    private String code;

    public VerifyOtpRequest(String email, String code) {
        this.email = email;
        this.code = code;
    }
}