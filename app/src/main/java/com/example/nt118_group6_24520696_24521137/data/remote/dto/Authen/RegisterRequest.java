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

    // Constructor chuẩn có tham số phoneNumber
    public RegisterRequest(String fullName, String email, String phoneNumber, String password, String dateOfBirth, String gender) {
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.password = password;

        if (isGenderConstant(dateOfBirth) && !isGenderConstant(gender)) {
            this.gender = dateOfBirth;
            this.dateOfBirth = gender;
        } else {
            this.dateOfBirth = dateOfBirth;
            this.gender = gender;
        }
    }

    // Constructor cũ giữ lại để tránh break code ở các nơi khác chưa truyền phoneNumber
    public RegisterRequest(String fullName, String email, String password, String dateOfBirth, String gender) {
        this(fullName, email, null, password, dateOfBirth, gender);
    }

    private static boolean isGenderConstant(String val) {
        return "MALE".equalsIgnoreCase(val) || "FEMALE".equalsIgnoreCase(val) || "OTHER".equalsIgnoreCase(val);
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(String dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }
}