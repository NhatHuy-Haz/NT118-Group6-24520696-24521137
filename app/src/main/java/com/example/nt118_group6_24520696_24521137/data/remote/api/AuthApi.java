package com.example.nt118_group6_24520696_24521137.data.remote.api;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.Multipart;
import retrofit2.http.Part;
import retrofit2.http.Path;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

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
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;
public interface AuthApi {
    @GET("users/me")
    Call<ApiResponse<UserDto>> getProfile(@Header("Authorization") String token);

    @Multipart
    @PATCH("users/me")
    Call<ApiResponse<UserDto>> updateProfile(@Header("Authorization") String token,
            @Part("full_name") RequestBody fullName, @Part("phone_number") RequestBody phone,
            @Part("gender") RequestBody gender, @Part("date_of_birth") RequestBody dob,
            @Part MultipartBody.Part avatar);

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
