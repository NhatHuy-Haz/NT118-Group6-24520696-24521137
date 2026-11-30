package com.example.nt118_group6_24520696_24521137.data.remote.api;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDetailDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicServiceDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ServiceCategoryDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ClinicApi {

    @GET("clinics")
    Call<ApiResponse<List<ClinicDto>>> listClinics(
            @Query("search") String search,
            @Query("categoryId") Integer categoryId,
            @Query("lat") Double lat,
            @Query("lng") Double lng,
            @Query("radius") Double radius
    );

    @GET("clinics/{clinicId}")
    Call<ApiResponse<ClinicDetailDto>> getClinic(
            @Path("clinicId") String clinicId
    );

    @GET("clinics/{clinicId}/services")
    Call<ApiResponse<List<ClinicServiceDto>>> listClinicServices(
            @Path("clinicId") String clinicId
    );

    @GET("service-categories")
    Call<ApiResponse<List<ServiceCategoryDto>>> listCategories();
}
