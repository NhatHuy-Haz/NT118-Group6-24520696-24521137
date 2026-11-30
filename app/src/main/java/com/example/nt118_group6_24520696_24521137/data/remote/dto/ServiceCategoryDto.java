package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class ServiceCategoryDto implements Serializable {
    public int id;
    public String name;

    @SerializedName("icon_url")
    public String iconUrl;

    @SerializedName("created_at")
    public String createdAt;

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getIconUrl() {
        return iconUrl;
    }
}
