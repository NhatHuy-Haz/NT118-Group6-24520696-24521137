package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.List;

public class ReviewDto implements Serializable {

    @SerializedName("id")
    public String id;

    @SerializedName("appointment_id")
    public String appointment_id;
    @SerializedName("appointmentId")
    public String appointmentId;

    @SerializedName("user_id")
    public String user_id;
    @SerializedName("userId")
    public String userId;

    @SerializedName("clinic_id")
    public String clinic_id;
    @SerializedName("clinicId")
    public String clinicId;

    @SerializedName("rating")
    public int rating;

    @SerializedName("comment")
    public String comment;

    @SerializedName("tags")
    public List<String> tags;

    @SerializedName("created_at")
    public String created_at;
    @SerializedName("createdAt")
    public String createdAt;

    @SerializedName("user_name")
    public String user_name;
    @SerializedName("userName")
    public String userName;
    @SerializedName("full_name")
    public String full_name;

    @SerializedName("user_avatar_url")
    public String user_avatar_url;
    @SerializedName("userAvatarUrl")
    public String userAvatarUrl;
    @SerializedName("avatar_url")
    public String avatar_url;

    public String getId() {
        return id;
    }

    public String getAppointmentId() {
        return appointmentId != null ? appointmentId : appointment_id;
    }

    public String getUserId() {
        return userId != null ? userId : user_id;
    }

    public String getClinicId() {
        return clinicId != null ? clinicId : clinic_id;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment != null ? comment : "";
    }

    public List<String> getTags() {
        return tags;
    }

    public String getCreatedAt() {
        return createdAt != null ? createdAt : created_at;
    }

    public String getUserName() {
        if (userName != null && !userName.isEmpty()) return userName;
        if (user_name != null && !user_name.isEmpty()) return user_name;
        if (full_name != null && !full_name.isEmpty()) return full_name;
        return "Pettie User";
    }

    public String getUserAvatarUrl() {
        if (userAvatarUrl != null) return userAvatarUrl;
        if (user_avatar_url != null) return user_avatar_url;
        return avatar_url;
    }
}
