package com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet;

import com.google.gson.annotations.SerializedName;

public class PetDto {
    public String id;
    public String name;
    public String breed;
    public String gender;
    public String date_of_birth;
    public String avatar_url;
    public String last_vet_visit_date;
    public String effective_last_vet_visit_date;

    @SerializedName("species_id")
    public int speciesId;

    public Double weight_kg;

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getBreed() {
        return breed;
    }

    public String getGender() {
        return gender;
    }
}