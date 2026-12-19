package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class ClinicServiceDto implements Serializable {
    public String id;

    @SerializedName("clinic_id")
    public String clinicId;

    @SerializedName("category_id")
    public int categoryId;

    @SerializedName("category_name")
    public String categoryName;

    @SerializedName("category_icon_url")
    public String categoryIconUrl;

    public String name;
    public String description;
    public Double price;

    @SerializedName("duration_minutes")
    public int durationMinutes;

    @SerializedName("created_at")
    public String createdAt;

    @SerializedName("updated_at")
    public String updatedAt;

    public String getId() {
        return id;
    }

    public String getClinicId() {
        return clinicId;
    }

    public int getCategoryId() {
        return categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getCategoryIconUrl() {
        return categoryIconUrl;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Double getPrice() {
        return price != null ? price : 0.0;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }
}
