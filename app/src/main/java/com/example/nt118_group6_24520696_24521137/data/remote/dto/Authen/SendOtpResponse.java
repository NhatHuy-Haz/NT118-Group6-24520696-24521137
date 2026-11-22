package com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen;

import com.google.gson.annotations.SerializedName;

public class SendOtpResponse {

    @SerializedName("email")
    private String email;

    @SerializedName("otp_expires_in")
    private int otpExpiresIn;

    @SerializedName("resend_after")
    private int resendAfter;

    @SerializedName("issued_at")
    private String issuedAt;

    @SerializedName("expires_at")
    private String expiresAt;

    public String getIssuedAt() { return issuedAt; }

    public String getExpiresAt() { return expiresAt; }

    public String getEmail() {
        return email;
    }

    public int getOtpExpiresIn() {
        return otpExpiresIn;
    }

    public int getResendAfter() {
        return resendAfter;
    }
}
