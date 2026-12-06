package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

public class BookedSlotsDto {

    @SerializedName("maxSlotsPerHour")
    private Integer maxSlotsPerHour;

    @SerializedName("fullHours")
    private List<Integer> fullHours;

    public int getMaxSlotsPerHour() {
        return maxSlotsPerHour != null ? maxSlotsPerHour : 3;
    }

    public List<Integer> getFullHours() {
        return fullHours != null ? fullHours : new ArrayList<>();
    }
}
