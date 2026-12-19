package com.example.nt118_group6_24520696_24521137.data.remote.api;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CreateReviewRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ReviewDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;

public interface ReviewApi {

    @POST("reviews")
    Call<ApiResponse<ReviewDto>> createReview(
            @Header("Authorization") String token,
            @Body CreateReviewRequest request
    );

    @GET("clinics/{clinicId}/reviews")
    Call<ApiResponse<List<ReviewDto>>> listClinicReviews(
            @Path("clinicId") String clinicId
    );
}
