package com.example.nt118_group6_24520696_24521137.data.repository;

import android.content.Context;
import android.util.Log;
import androidx.annotation.NonNull;

import com.google.gson.Gson;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.api.AuthApi;
import com.example.nt118_group6_24520696_24521137.data.remote.api.RetrofitClient;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.AuthResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.FirebaseLoginRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.LoginRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.RegisterRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.ResetPasswordRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.SendOtpRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.SendOtpResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.VerifyOtpRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.VerifyOtpResponse;

public class AuthRepository {

    private static volatile AuthRepository instance;
    private final AuthApi authApi;
    private final SessionManager sessionManager;
    private final Gson gson;

    public interface RepositoryCallback<T> {
        void onResult(Resource<T> result);
    }

    public AuthRepository(Context context) {
        this.authApi = RetrofitClient.getInstance().create(AuthApi.class);
        this.sessionManager = new SessionManager(context.getApplicationContext());
        this.gson = new Gson();
    }

    public static AuthRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (AuthRepository.class) {
                if (instance == null) {
                    instance = new AuthRepository(context);
                }
            }
        }
        return instance;
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }

    public boolean isLoggedIn() {
        return sessionManager.isLoggedIn();
    }

    public UserDto getCurrentUser() {
        return sessionManager.getUser();
    }

    public String getToken() {
        return sessionManager.getToken();
    }

    // Phương thức register mới nhận thêm phoneNumber
    public void register(String fullName, String email, String phoneNumber, String password,
                         String dateOfBirth, String gender,
                         RepositoryCallback<AuthResponse> callback) {

        RegisterRequest request = new RegisterRequest(fullName, email, phoneNumber, password, dateOfBirth, gender);
        authApi.register(request).enqueue(new Callback<ApiResponse<AuthResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AuthResponse>> call,
                                   @NonNull Response<ApiResponse<AuthResponse>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    AuthResponse authResponse = response.body().getData();
                    if (authResponse != null && authResponse.getToken() != null) {
                        sessionManager.saveSession(authResponse.getToken(), authResponse.getUser());
                    }
                    callback.onResult(Resource.success(authResponse, response.body().getMessage()));
                } else {
                    ErrorDetails err = extractError(response.errorBody(), response.message());
                    callback.onResult(Resource.error(err.message, err.code));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AuthResponse>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    // Phương thức register cũ để giữ backward compatibility
    public void register(String fullName, String email, String password,
                         String dateOfBirth, String gender,
                         RepositoryCallback<AuthResponse> callback) {
        register(fullName, email, null, password, dateOfBirth, gender, callback);
    }

    public void login(String email, String password, RepositoryCallback<AuthResponse> callback) {
        LoginRequest request = new LoginRequest(email, password);
        authApi.login(request).enqueue(new Callback<ApiResponse<AuthResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AuthResponse>> call,
                                   @NonNull Response<ApiResponse<AuthResponse>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    AuthResponse authResponse = response.body().getData();
                    if (authResponse != null && authResponse.getToken() != null) {
                        sessionManager.saveSession(authResponse.getToken(), authResponse.getUser());
                    }
                    callback.onResult(Resource.success(authResponse, response.body().getMessage()));
                } else {
                    ErrorDetails err = extractError(response.errorBody(), response.message());
                    callback.onResult(Resource.error(err.message, err.code));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AuthResponse>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    public void loginWithFirebase(String idToken, RepositoryCallback<AuthResponse> callback) {
        FirebaseLoginRequest request = new FirebaseLoginRequest(idToken);
        authApi.loginWithFirebase(request).enqueue(new Callback<ApiResponse<AuthResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AuthResponse>> call,
                                   @NonNull Response<ApiResponse<AuthResponse>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    AuthResponse authResponse = response.body().getData();
                    if (authResponse != null && authResponse.getToken() != null) {
                        sessionManager.saveSession(authResponse.getToken(), authResponse.getUser());
                    }
                    Log.d("AuthRepository", "loginWithFirebase success: user=" + (authResponse != null && authResponse.getUser() != null ? authResponse.getUser().getEmail() : "null"));
                    callback.onResult(Resource.success(authResponse, response.body().getMessage()));
                } else {
                    ErrorDetails err = extractError(response.errorBody(), response.message());
                    Log.e("AuthRepository", "loginWithFirebase HTTP error code: " + response.code() + ", msg: " + err.message + ", errCode: " + err.code);
                    callback.onResult(Resource.error(err.message, err.code));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AuthResponse>> call, @NonNull Throwable t) {
                Log.e("AuthRepository", "loginWithFirebase network failure", t);
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    public void sendOtp(String email, RepositoryCallback<SendOtpResponse> callback) {
        SendOtpRequest request = new SendOtpRequest(email);
        authApi.sendOtp(request).enqueue(new Callback<ApiResponse<SendOtpResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<SendOtpResponse>> call,
                                   @NonNull Response<ApiResponse<SendOtpResponse>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData(), response.body().getMessage()));
                } else {
                    ErrorDetails err = extractError(response.errorBody(), response.message());
                    callback.onResult(Resource.error(err.message, err.code));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<SendOtpResponse>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    public void verifyOtp(String email, String code, RepositoryCallback<VerifyOtpResponse> callback) {
        VerifyOtpRequest request = new VerifyOtpRequest(email, code);
        authApi.verifyOtp(request).enqueue(new Callback<ApiResponse<VerifyOtpResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<VerifyOtpResponse>> call,
                                   @NonNull Response<ApiResponse<VerifyOtpResponse>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData(), response.body().getMessage()));
                } else {
                    ErrorDetails err = extractError(response.errorBody(), response.message());
                    callback.onResult(Resource.error(err.message, err.code));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<VerifyOtpResponse>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    public void resetPassword(String resetToken, String newPassword, RepositoryCallback<Void> callback) {
        ResetPasswordRequest request = new ResetPasswordRequest(resetToken, newPassword);
        authApi.resetPassword(request).enqueue(new Callback<ApiResponse<Void>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Void>> call,
                                   @NonNull Response<ApiResponse<Void>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(null, response.body().getMessage()));
                } else {
                    ErrorDetails err = extractError(response.errorBody(), response.message());
                    callback.onResult(Resource.error(err.message, err.code));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Void>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    public void logout(RepositoryCallback<Void> callback) {
        String token = sessionManager.getToken();
        sessionManager.clearSession();

        if (token != null && !token.isEmpty()) {
            authApi.logout("Bearer " + token).enqueue(new Callback<Void>() {
                @Override
                public void onResponse(@NonNull Call<Void> call, @NonNull Response<Void> response) {
                    callback.onResult(Resource.success(null, "Logout successfully"));
                }

                @Override
                public void onFailure(@NonNull Call<Void> call, @NonNull Throwable t) {
                    // Local session is already cleared
                    callback.onResult(Resource.success(null, "Logout successfully"));
                }
            });
        } else {
            callback.onResult(Resource.success(null, "Logout successfully"));
        }
    }

    private ErrorDetails extractError(ResponseBody errorBody, String fallbackMessage) {
        if (errorBody != null) {
            try {
                ApiResponse<?> errorResponse = gson.fromJson(errorBody.charStream(), ApiResponse.class);
                if (errorResponse != null && errorResponse.getError() != null) {
                    String msg = errorResponse.getError().getMessage();
                    String code = errorResponse.getError().getCode();
                    if (msg != null && !msg.isEmpty()) {
                        return new ErrorDetails(msg, code);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        String msg = (fallbackMessage != null && !fallbackMessage.isEmpty())
                ? fallbackMessage
                : "Something went wrong. Please try again";
        return new ErrorDetails(msg, "UNKNOWN_ERROR");
    }

    private static class ErrorDetails {
        final String message;
        final String code;

        ErrorDetails(String message, String code) {
            this.message = message;
            this.code = code;
        }
    }
}