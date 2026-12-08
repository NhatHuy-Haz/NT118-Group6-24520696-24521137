package com.example.nt118_group6_24520696_24521137.data.remote.api;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.BookedSlotsDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CancelAppointmentRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CreateAppointmentRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.RescheduleAppointmentRequest;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface AppointmentApi {

    @POST("appointments")
    Call<ApiResponse<AppointmentDto>> createAppointment(
            @Header("Authorization") String token,
            @Body CreateAppointmentRequest request
    );

    @GET("appointments")
    Call<ApiResponse<List<AppointmentDto>>> listAppointments(
            @Header("Authorization") String token,
            @Query("tab") String tab,
            @Query("petId") String petId,
            @Query("date") String date
    );

    @GET("appointments/{appointmentId}")
    Call<ApiResponse<AppointmentDto>> getAppointment(
            @Header("Authorization") String token,
            @Path("appointmentId") String appointmentId
    );

    @GET("appointments/booked-slots")
    Call<ApiResponse<BookedSlotsDto>> getBookedSlots(
            @Header("Authorization") String token,
            @Query("clinicId") String clinicId,
            @Query("date") String date
    );

    @PATCH("appointments/{appointmentId}/reschedule")
    Call<ApiResponse<AppointmentDto>> rescheduleAppointment(
            @Header("Authorization") String token,
            @Path("appointmentId") String appointmentId,
            @Body RescheduleAppointmentRequest request
    );

    @PATCH("appointments/{appointmentId}/cancel")
    Call<ApiResponse<AppointmentDto>> cancelAppointment(
            @Header("Authorization") String token,
            @Path("appointmentId") String appointmentId,
            @Body CancelAppointmentRequest request
    );
}
