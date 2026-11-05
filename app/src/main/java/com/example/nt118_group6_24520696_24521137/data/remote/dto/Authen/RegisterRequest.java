package com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen;
import com.google.gson.annotations.SerializedName;
public class RegisterRequest {

    @SerializedName("full_name")
    private String fullName;

    @SerializedName("email")
    private String email;

    @SerializedName("password")
    private String password;

    @SerializedName("phone_number")
    private String phoneNumber;

    @SerializedName("gender")
    private String gender;

    public RegisterRequest(String fullName, String email, String password,
                           String phoneNumber, String gender) {
        this.fullName = fullName;
        this.email = email;
        this.password = password;
        this.phoneNumber = phoneNumber;
        this.gender = gender;
    }
}
