package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class ClinicDetailDto implements Serializable {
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

    @SerializedName("review_count")
    public Integer review_count;

    @SerializedName("reviewCount")
    public Integer reviewCount;

    @SerializedName("is_open")
    public Boolean isOpen;

    @SerializedName("is_bookable")
    public Boolean bookable;

    @SerializedName("booking_missing")
    public java.util.List<String> bookingMissing;

    @SerializedName("opening_hours")
    public List<OpeningHourDto> openingHours = new ArrayList<>();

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

    public int getReviewCount() {
        if (reviewCount != null) return reviewCount;
        if (review_count != null) return review_count;
        return 0;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public boolean isOpen() {
        return isOpen != null && isOpen;
    }

    public List<OpeningHourDto> getOpeningHours() {
        return openingHours != null ? openingHours : new ArrayList<>();
    }
}
