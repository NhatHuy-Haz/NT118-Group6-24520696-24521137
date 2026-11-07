package com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen;

import com.google.gson.annotations.SerializedName;

public class UserDto {

    @SerializedName("id")
    private String id;

    @SerializedName("full_name")
    private String fullName;

    @SerializedName("email")
    private String email;

    @SerializedName("phone_number")
    private String phoneNumber;

    @SerializedName("gender")
    private String gender;

    @SerializedName("date_of_birth")
    private String dateOfBirth;

    @SerializedName("avatar_url")
    private String avatarUrl;

    @SerializedName("auth_provider")
    private String authProvider;

    @SerializedName("email_verified_at")
    private String emailVerifiedAt;

    public String getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getGender() {
        return gender;
    }

    public String getDateOfBirth() {
        return dateOfBirth;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getAuthProvider() {
        return authProvider;
    }

    public String getEmailVerifiedAt() {
        return emailVerifiedAt;
    }
}