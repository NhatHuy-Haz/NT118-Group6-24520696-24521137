package com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen;

import com.google.gson.annotations.SerializedName;

public class RegisterRequest {

    @SerializedName("full_name")
    private String fullName;

    @SerializedName("email")
    private String email;

    @SerializedName("password")
    private String password;

    @SerializedName("gender")
    private String gender;

    @SerializedName("date_of_birth")
    private String dateOfBirth;

    @SerializedName("phone_number")
    private String phoneNumber;

    public RegisterRequest(String fullName, String email, String password, String dateOfBirth, String gender) {
        this.fullName = fullName;
        this.email = email;
        this.password = password;

        if (isGenderConstant(dateOfBirth) && !isGenderConstant(gender)) {
            this.gender = dateOfBirth;
            this.dateOfBirth = gender;
        } else {
            this.dateOfBirth = dateOfBirth;
            this.gender = gender;
        }
    }

    public RegisterRequest(String fullName, String email, String password, String dateOfBirth, String gender, String phoneNumber) {
        this(fullName, email, password, dateOfBirth, gender);
        this.phoneNumber = phoneNumber;
    }

    private static boolean isGenderConstant(String val) {
        return "MALE".equalsIgnoreCase(val) || "FEMALE".equalsIgnoreCase(val) || "OTHER".equalsIgnoreCase(val);
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public String getGender() {
        return gender;
    }

    public String getDateOfBirth() {
        return dateOfBirth;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }
}
