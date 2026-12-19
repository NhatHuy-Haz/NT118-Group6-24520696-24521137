package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class ClinicDto implements Serializable {
    public String id;
    public String name;
    public String address;

    @SerializedName("phone_number")
    public String phoneNumber;

    public String email;

    @SerializedName("avatar_url")
    public String avatarUrl;

    public String description;
    public Double rating;
    public Double latitude;
    public Double longitude;

    @SerializedName("distance_km")
    public Double distanceKm;

    @SerializedName("is_open")
    public Boolean isOpen;

    @SerializedName("is_bookable")
    public Boolean bookable;

    @SerializedName("booking_missing")
    public java.util.List<String> bookingMissing;

    @SerializedName("open_time")
    public String openTime;

    @SerializedName("close_time")
    public String closeTime;

    @SerializedName("created_at")
    public String createdAt;

    @SerializedName("updated_at")
    public String updatedAt;

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getEmail() {
        return email;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getDescription() {
        return description;
    }

    public Double getRating() {
        return rating != null ? rating : 5.0;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public Double getDistanceKm() {
        return distanceKm;
    }

    public boolean isOpen() {
        return isOpen != null && isOpen;
    }

    public String getOpenTime() {
        return openTime;
    }

    public String getCloseTime() {
        return closeTime;
    }
}
