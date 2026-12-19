package com.example.nt118_group6_24520696_24521137.data.remote.api;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskCreateRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.PATCH;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface TaskApi {

 @GET("tasks/reminders")
 Call<ApiResponse<List<TaskDto>>> reminders(@Header("Authorization") String token);

 @GET("tasks/{id}")
 Call<ApiResponse<TaskDto>> get(@Header("Authorization") String token, @Path("id") String id);

 @PATCH("tasks/{id}")
 Call<ApiResponse<TaskDto>> update(@Header("Authorization") String token, @Path("id") String id,
                                 @Body okhttp3.RequestBody body);

 @DELETE("tasks/{id}")
 Call<ApiResponse<TaskDto>> delete(@Header("Authorization") String token, @Path("id") String id);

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
