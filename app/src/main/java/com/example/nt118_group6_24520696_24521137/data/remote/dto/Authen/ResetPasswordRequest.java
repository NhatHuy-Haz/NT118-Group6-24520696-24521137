package com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen;
import com.google.gson.annotations.SerializedName;

public class ResetPasswordRequest {

    @SerializedName("reset_token")
    private String resetToken;

    @SerializedName("new_password")
    private String newPassword;

    public ResetPasswordRequest(String resetToken, String newPassword) {
        this.resetToken = resetToken;
        this.newPassword = newPassword;
    }
}