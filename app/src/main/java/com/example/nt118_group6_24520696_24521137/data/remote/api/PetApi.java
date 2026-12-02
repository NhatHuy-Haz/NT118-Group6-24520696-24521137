package com.example.nt118_group6_24520696_24521137.data.remote.api;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.AllergiesRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.AllergyDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.SpeciesDto;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;

public interface PetApi {

    @GET("pet-species")
    Call<ApiResponse<List<SpeciesDto>>> species(
            @Header("Authorization") String t
    );

    @GET("pets")
    Call<ApiResponse<List<PetDto>>> pets(
            @Header("Authorization") String t
    );

    @GET("pets/{id}")
    Call<ApiResponse<PetDto>> get(
            @Header("Authorization") String t,
            @Path("id") String id
    );

    @GET("pets/{id}/allergies")
    Call<ApiResponse<List<AllergyDto>>> allergies(
            @Header("Authorization") String t,
            @Path("id") String id
    );

    @PUT("pets/{id}/allergies")
    Call<ApiResponse<List<AllergyDto>>> replaceAllergies(
            @Header("Authorization") String t,
            @Path("id") String id,
            @Body AllergiesRequest body
    );

    @Multipart
    @POST("pets")
    Call<ApiResponse<PetDto>> create(
            @Header("Authorization") String t,
            @Part("species_id") RequestBody species,
            @Part("name") RequestBody name,
            @Part("breed") RequestBody breed,
            @Part("gender") RequestBody gender,
            @Part("date_of_birth") RequestBody dob,
            @Part("weight_kg") RequestBody weight,
            @Part("last_vet_visit_date") RequestBody visit,
            @Part MultipartBody.Part avatar
    );

    @Multipart
    @PATCH("pets/{id}")
    Call<ApiResponse<PetDto>> update(
            @Header("Authorization") String t,
            @Path("id") String id,
            @Part("species_id") RequestBody species,
            @Part("name") RequestBody name,
            @Part("breed") RequestBody breed,
            @Part("gender") RequestBody gender,
            @Part("date_of_birth") RequestBody dob,
            @Part("weight_kg") RequestBody weight,
            @Part("last_vet_visit_date") RequestBody visit,
            @Part("allergies") RequestBody allergies,
            @Part MultipartBody.Part avatar
    );

    @DELETE("pets/{id}")
    Call<ApiResponse<Object>> delete(
            @Header("Authorization") String t,
            @Path("id") String id
    );
}