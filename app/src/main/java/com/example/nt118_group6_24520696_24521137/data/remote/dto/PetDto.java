package com.example.nt118_group6_24520696_24521137.data.remote.dto;
import com.google.gson.annotations.SerializedName;
public class PetDto { public String id,name,breed,gender,date_of_birth,avatar_url,last_vet_visit_date; @SerializedName("species_id") public int speciesId; public Double weight_kg; public String getId(){return id;} public String getName(){return name;} public String getBreed(){return breed;} public String getGender(){return gender;} }
