package com.example.nt118_group6_24520696_24521137.data.remote.api;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.*;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface TaskApi {

 @GET("tasks")
 Call<ApiResponse<List<TaskDto>>> list(
         @Header("Authorization") String token,
         @Query("date") String date,
         @Query("pet_id") String petId,
         @Query("status") String status
 );

 @POST("tasks")
 Call<ApiResponse<TaskDto>> create(
         @Header("Authorization") String token,
         @Body TaskCreateRequest body
 );

 @PUT("tasks/{id}/completions/{date}")
 Call<ApiResponse<TaskDto>> complete(
         @Header("Authorization") String token,
         @Path("id") String id,
         @Path("date") String date
 );

 @DELETE("tasks/{id}/completions/{date}")
 Call<ApiResponse<TaskDto>> uncomplete(
         @Header("Authorization") String token,
         @Path("id") String id,
         @Path("date") String date
 );
}