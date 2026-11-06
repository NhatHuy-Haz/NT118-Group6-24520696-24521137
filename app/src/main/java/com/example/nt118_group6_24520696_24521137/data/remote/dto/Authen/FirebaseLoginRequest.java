package com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen;
import com.google.gson.annotations.SerializedName;

public class FirebaseLoginRequest {

    @SerializedName("id_token")
    private String idToken;

    public FirebaseLoginRequest(String idToken) {
        this.idToken = idToken;
    }
}
