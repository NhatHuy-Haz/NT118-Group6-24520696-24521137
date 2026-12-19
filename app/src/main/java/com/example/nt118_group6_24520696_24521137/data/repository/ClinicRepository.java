package com.example.nt118_group6_24520696_24521137.data.repository;

import android.content.Context;
import androidx.annotation.NonNull;

import com.example.nt118_group6_24520696_24521137.data.remote.api.ClinicApi;
import com.example.nt118_group6_24520696_24521137.data.remote.api.RetrofitClient;
import com.example.nt118_group6_24520696_24521137.data.remote.api.ReviewApi;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDetailDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicServiceDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ReviewDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ServiceCategoryDto;
import com.google.gson.Gson;

import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ClinicRepository {

    public interface ClinicCallback<T> {
        void onResult(Resource<T> result);
    }

    private static volatile ClinicRepository instance;
    private final ClinicApi clinicApi;
    private final ReviewApi reviewApi;
    private final Gson gson = new Gson();

    public ClinicRepository(Context context) {
        this.clinicApi = RetrofitClient.getInstance().create(ClinicApi.class);
        this.reviewApi = RetrofitClient.getInstance().create(ReviewApi.class);
    }

    public static ClinicRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (ClinicRepository.class) {
                if (instance == null) {
                    instance = new ClinicRepository(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private String extractError(ResponseBody errorBody, String fallbackMessage) {
        if (errorBody != null) {
            try {
                ApiResponse<?> errorResponse = gson.fromJson(errorBody.charStream(), ApiResponse.class);
                if (errorResponse != null && errorResponse.getError() != null) {
                    String msg = errorResponse.getError().getMessage();
                    if (msg != null && !msg.isEmpty()) {
                        return msg;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return fallbackMessage != null ? fallbackMessage : "Something went wrong";
    }

    public void listClinics(String search, Integer categoryId, Double lat, Double lng, Double radius,
                            ClinicCallback<List<ClinicDto>> callback) {
        callback.onResult(Resource.loading());
        clinicApi.listClinics(search, categoryId, lat, lng, radius).enqueue(new Callback<ApiResponse<List<ClinicDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<ClinicDto>>> call,
                                   @NonNull Response<ApiResponse<List<ClinicDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData(), response.body().getMessage()));
                } else {
                    String msg = extractError(response.errorBody(), "Unable to load clinics");
                    callback.onResult(Resource.error(msg, "HTTP_ERROR"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<ClinicDto>>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    public void getClinic(String clinicId, ClinicCallback<ClinicDetailDto> callback) {
        callback.onResult(Resource.loading());
        clinicApi.getClinic(clinicId).enqueue(new Callback<ApiResponse<ClinicDetailDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<ClinicDetailDto>> call,
                                   @NonNull Response<ApiResponse<ClinicDetailDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData(), response.body().getMessage()));
                } else {
                    String msg = extractError(response.errorBody(), "Unable to load clinic details");
                    callback.onResult(Resource.error(msg, "HTTP_ERROR"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<ClinicDetailDto>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    public void listClinicServices(String clinicId, ClinicCallback<List<ClinicServiceDto>> callback) {
        callback.onResult(Resource.loading());
        clinicApi.listClinicServices(clinicId).enqueue(new Callback<ApiResponse<List<ClinicServiceDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<ClinicServiceDto>>> call,
                                   @NonNull Response<ApiResponse<List<ClinicServiceDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData(), response.body().getMessage()));
                } else {
                    String msg = extractError(response.errorBody(), "Unable to load clinic services");
                    callback.onResult(Resource.error(msg, "HTTP_ERROR"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<ClinicServiceDto>>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    public void listCategories(ClinicCallback<List<ServiceCategoryDto>> callback) {
        clinicApi.listCategories().enqueue(new Callback<ApiResponse<List<ServiceCategoryDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<ServiceCategoryDto>>> call,
                                   @NonNull Response<ApiResponse<List<ServiceCategoryDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData(), response.body().getMessage()));
                } else {
                    String msg = extractError(response.errorBody(), "Unable to load categories");
                    callback.onResult(Resource.error(msg, "HTTP_ERROR"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<ServiceCategoryDto>>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }

    public void listClinicReviews(String clinicId, ClinicCallback<List<ReviewDto>> callback) {
        callback.onResult(Resource.loading());
        reviewApi.listClinicReviews(clinicId).enqueue(new Callback<ApiResponse<List<ReviewDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<ReviewDto>>> call,
                                   @NonNull Response<ApiResponse<List<ReviewDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(
                            response.body().getData(),
                            response.body().getMessage(),
                            response.body().getSummary()
                    ));
                } else {
                    String msg = extractError(response.errorBody(), "Unable to load reviews");
                    callback.onResult(Resource.error(msg, "HTTP_ERROR"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<ReviewDto>>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error("Cannot connect to server. Please check your network connection.", "NETWORK_ERROR"));
            }
        });
    }
}
