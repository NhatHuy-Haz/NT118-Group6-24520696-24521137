package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.List;

public class CreateReviewRequest implements Serializable {

    @SerializedName("appointmentId")
    public String appointmentId;

    @SerializedName("appointment_id")
    public String appointment_id;

    @SerializedName("rating")
    public int rating;

    @SerializedName("comment")
    public String comment;

    @SerializedName("tags")
    public List<String> tags;

    public CreateReviewRequest() {}

    public CreateReviewRequest(String appointmentId, int rating, String comment, List<String> tags) {
        this.appointmentId = appointmentId;
        this.appointment_id = appointmentId;
        this.rating = rating;
        this.comment = comment;
        this.tags = tags;
    }
}
