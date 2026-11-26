package com.example.nt118_group6_24520696_24521137.data.remote.api;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CreatePaymentRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.PaymentResponseDto;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;

public interface PaymentApi {

    @POST("payments/create")
    Call<ApiResponse<PaymentResponseDto>> createPayment(
            @Header("Authorization") String authHeader,
            @Body CreatePaymentRequest request
    );

    @GET("payments/status/{appointmentId}")
    Call<ApiResponse<AppointmentDto>> getPaymentStatus(
            @Header("Authorization") String authHeader,
            @Path("appointmentId") String appointmentId
    );
}
