package com.example.nt118_group6_24520696_24521137.data.repository;

import android.content.Context;

import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.api.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;

import java.io.File;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileRepository {

 public interface C<T> {
  void r(Resource<T> x);
 }

 private final AuthApi api;
 private final SessionManager session;

 public ProfileRepository(Context c) {
  api = RetrofitClient.getInstance().create(AuthApi.class);
  session = new SessionManager(c);
 }

 private String token() {
  return "Bearer " + session.getToken();
 }

 private RequestBody b(String s) {
  return RequestBody.create(MediaType.parse("text/plain"), s == null ? "" : s);
 }

 public void get(C<UserDto> c) {
  api.getProfile(token()).enqueue(new Callback<ApiResponse<UserDto>>() {
   public void onResponse(Call<ApiResponse<UserDto>> x, Response<ApiResponse<UserDto>> r) {
    if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
     session.saveSession(session.getToken(), r.body().getData());
     c.r(Resource.success(r.body().getData(), r.body().getMessage()));
    } else {
     c.r(Resource.error("Unable to load profile", "HTTP_ERROR"));
    }
   }

   public void onFailure(Call<ApiResponse<UserDto>> x, Throwable t) {
    c.r(Resource.error("Cannot connect to server", "NETWORK_ERROR"));
   }
  });
 }

 // Giữ lại để các chỗ khác đang gọi bản cũ vẫn chạy
 public void update(ProfileUpdate u, C<UserDto> c) {
  update(u, null, c);
 }

 // avatarFile = null nghĩa là không đổi ảnh
 public void update(ProfileUpdate u, File avatarFile, C<UserDto> c) {
  MultipartBody.Part avatarPart = null;
  if (avatarFile != null) {
   RequestBody fileBody = RequestBody.create(MediaType.parse("image/jpeg"), avatarFile);
   avatarPart = MultipartBody.Part.createFormData("avatar", "avatar.jpg", fileBody);
  }

  api.updateProfile(token(), b(u.fullName), b(u.phone), b(u.gender), b(u.dateOfBirth), avatarPart)
          .enqueue(new Callback<ApiResponse<UserDto>>() {
           public void onResponse(Call<ApiResponse<UserDto>> x, Response<ApiResponse<UserDto>> r) {
            if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
             session.saveSession(session.getToken(), r.body().getData());
             c.r(Resource.success(r.body().getData(), r.body().getMessage()));
            } else {
             c.r(Resource.error("Profile update failed", "HTTP_ERROR"));
            }
           }

           public void onFailure(Call<ApiResponse<UserDto>> x, Throwable t) {
            c.r(Resource.error("Cannot connect to server", "NETWORK_ERROR"));
           }
          });
 }
}