package com.example.nt118_group6_24520696_24521137.data.remote.api;
import retrofit2.Call; import retrofit2.http.*; import okhttp3.MultipartBody; import okhttp3.RequestBody;
import java.util.List; import com.example.nt118_group6_24520696_24521137.data.remote.dto.*;

public interface PetApi {
    @GET("pet-species") Call<ApiResponse<List<SpeciesDto>>> species(@Header("Authorization") String t);
    @GET("pets") Call<ApiResponse<List<PetDto>>> pets(@Header("Authorization") String t);
    @GET("pets/{id}") Call<ApiResponse<PetDto>> get(@Header("Authorization") String t,@Path("id") String id);
    @GET("pets/{id}/allergies") Call<ApiResponse<List<AllergyDto>>> allergies(@Header("Authorization") String t,@Path("id") String id);
    @PUT("pets/{id}/allergies") Call<ApiResponse<List<AllergyDto>>> replaceAllergies(@Header("Authorization") String t,@Path("id") String id,@Body AllergiesRequest body);
    @Multipart @POST("pets") Call<ApiResponse<PetDto>> create(@Header("Authorization") String t,@Part("species_id") RequestBody species,@Part("name") RequestBody name,@Part("breed") RequestBody breed,@Part("gender") RequestBody gender,@Part("date_of_birth") RequestBody dob,@Part("weight_kg") RequestBody weight,@Part("last_vet_visit_date") RequestBody visit,@Part MultipartBody.Part avatar);
    @Multipart @PATCH("pets/{id}") Call<ApiResponse<PetDto>> update(@Header("Authorization") String t,@Path("id") String id,@Part("species_id") RequestBody species,@Part("name") RequestBody name,@Part("breed") RequestBody breed,@Part("gender") RequestBody gender,@Part("date_of_birth") RequestBody dob,@Part("weight_kg") RequestBody weight,@Part("last_vet_visit_date") RequestBody visit,@Part MultipartBody.Part avatar);
    @DELETE("pets/{id}") Call<ApiResponse<Object>> delete(@Header("Authorization") String t,@Path("id") String id);
}
