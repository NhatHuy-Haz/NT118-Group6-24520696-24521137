package com.example.nt118_group6_24520696_24521137.data.remote.api;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.POST;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.AuthResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.FirebaseLoginRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.LoginRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.RegisterRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.ResetPasswordRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.SendOtpRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.SendOtpResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.VerifyOtpRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.VerifyOtpResponse;

public interface AuthApi {

    // Đăng ký
    @POST("auth/register")
    Call<ApiResponse<AuthResponse>> register(
            @Body RegisterRequest request
    );

    // Đăng nhập bằng Email / Password
    @POST("auth/login")
    Call<ApiResponse<AuthResponse>> login(
            @Body LoginRequest request
    );

    // Đăng nhập bằng Google / Facebook thông qua Firebase
    @POST("auth/firebase")
    Call<ApiResponse<AuthResponse>> loginWithFirebase(
            @Body FirebaseLoginRequest request
    );

    // Gửi OTP
    @POST("auth/otp/send")
    Call<ApiResponse<SendOtpResponse>> sendOtp(
            @Body SendOtpRequest request
    );

    // Xác minh OTP
    @POST("auth/otp/verify")
    Call<ApiResponse<VerifyOtpResponse>> verifyOtp(
            @Body VerifyOtpRequest request
    );

    // Đặt lại mật khẩu
    @POST("auth/password/reset")
    Call<ApiResponse<Void>> resetPassword(
            @Body ResetPasswordRequest request
    );

    // Đăng xuất
    @POST("auth/logout")
    Call<Void> logout(
            @Header("Authorization") String bearerToken
    );
}