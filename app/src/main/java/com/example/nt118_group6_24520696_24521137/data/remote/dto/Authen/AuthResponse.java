package com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen;

import com.google.gson.annotations.SerializedName;

public class AuthResponse {

    @SerializedName("token")
    private String token;

    @SerializedName("user")
    private UserDto user;

    public String getToken() {
        return token;
    }

    public UserDto getUser() {
        return user;
    }
}
