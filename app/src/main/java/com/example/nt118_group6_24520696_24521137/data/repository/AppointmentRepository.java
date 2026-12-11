package com.example.nt118_group6_24520696_24521137.data.repository;

import android.content.Context;
import androidx.annotation.NonNull;

import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.api.AppointmentApi;
import com.example.nt118_group6_24520696_24521137.data.remote.api.RetrofitClient;
import com.example.nt118_group6_24520696_24521137.data.remote.api.ReviewApi;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.BookedSlotsDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CancelAppointmentRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CreateAppointmentRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CreateReviewRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.RescheduleAppointmentRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ReviewDto;
import com.google.gson.Gson;

import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AppointmentRepository {

    public static final String SLOT_FULLY_BOOKED_CODE = "SLOT_FULLY_BOOKED";
    public static final String SLOT_FULLY_BOOKED_MESSAGE =
            "This time slot is fully booked. Please select another time.";

    public interface AppointmentCallback<T> {
        void onResult(Resource<T> result);
    }

    private static volatile AppointmentRepository instance;
    private final AppointmentApi appointmentApi;
    private final ReviewApi reviewApi;
    private final Context context;
    private final SessionManager sessionManager;
    private final Gson gson = new Gson();

    public AppointmentRepository(Context context) {
        this.appointmentApi = RetrofitClient.getInstance().create(AppointmentApi.class);
        this.reviewApi = RetrofitClient.getInstance().create(ReviewApi.class);
        this.context = context.getApplicationContext();
        this.sessionManager = new SessionManager(context.getApplicationContext());
    }

    public static AppointmentRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (AppointmentRepository.class) {
                if (instance == null) {
                    instance = new AppointmentRepository(context);
                }
            }
        }
        return instance;
    }

    private String getAuthHeader() {
        String token = sessionManager.getToken();
        if (token == null || token.isEmpty()) {
            return "";
        }
        return token.startsWith("Bearer ") ? token : "Bearer " + token;
    }

    private String extractError(ResponseBody errorBody, String fallbackMessage) {
        if (errorBody != null) {
            try {
                ApiResponse<?> errorResponse = gson.fromJson(errorBody.charStream(), ApiResponse.class);
                if (errorResponse != null && errorResponse.getError() != null) {
                    String msg = errorResponse.getError().getMessage();
                    if (msg != null && !msg.trim().isEmpty()) {
                        return msg;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return fallbackMessage != null ? fallbackMessage : "Đã có lỗi xảy ra";
    }

    public void createAppointment(CreateAppointmentRequest request, AppointmentCallback<AppointmentDto> callback) {
        appointmentApi.createAppointment(getAuthHeader(), request).enqueue(new Callback<ApiResponse<AppointmentDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Response<ApiResponse<AppointmentDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData()));
                } else {
                    String code = null;
                    String msg = null;
                    if (response.errorBody() != null) {
                        try {
                            ApiResponse<?> errorResponse = gson.fromJson(response.errorBody().charStream(), ApiResponse.class);
                            if (errorResponse != null && errorResponse.getError() != null) {
                                code = errorResponse.getError().getCode();
                                msg = errorResponse.getError().getMessage();
                            }
                        } catch (Exception ignored) {
                        }
                    }
                    if (SLOT_FULLY_BOOKED_CODE.equals(code)) {
                        callback.onResult(Resource.error(SLOT_FULLY_BOOKED_MESSAGE, SLOT_FULLY_BOOKED_CODE));
                        return;
                    }
                    if (msg == null || msg.trim().isEmpty()) {
                        msg = "Không thể đặt lịch hẹn";
                    }
                    callback.onResult(Resource.error(msg, code));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error(t.getMessage() != null ? t.getMessage() : "Lỗi kết nối máy chủ", null));
            }
        });
    }

    public void getBookedSlots(String clinicId, String date, AppointmentCallback<BookedSlotsDto> callback) {
        appointmentApi.getBookedSlots(getAuthHeader(), clinicId, date).enqueue(new Callback<ApiResponse<BookedSlotsDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<BookedSlotsDto>> call, @NonNull Response<ApiResponse<BookedSlotsDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData()));
                } else {
                    String msg = extractError(response.errorBody(), "Unable to load booked slots");
                    callback.onResult(Resource.error(msg, null));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<BookedSlotsDto>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error(t.getMessage() != null ? t.getMessage() : "Lỗi kết nối máy chủ", null));
            }
        });
    }

    public void listAppointments(String tab, String petId, AppointmentCallback<List<AppointmentDto>> callback) {
        listAppointments(tab, petId, null, callback);
    }

    public void listAppointments(String tab, String petId, String date, AppointmentCallback<List<AppointmentDto>> callback) {
        appointmentApi.listAppointments(getAuthHeader(), tab, petId, date).enqueue(new Callback<ApiResponse<List<AppointmentDto>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<AppointmentDto>>> call, @NonNull Response<ApiResponse<List<AppointmentDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData()));
                } else {
                    String msg = extractError(response.errorBody(), "Không thể tải danh sách lịch hẹn");
                    callback.onResult(Resource.error(msg, null));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<AppointmentDto>>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error(t.getMessage() != null ? t.getMessage() : "Lỗi kết nối máy chủ", null));
            }
        });
    }

    public void getAppointment(String appointmentId, AppointmentCallback<AppointmentDto> callback) {
        appointmentApi.getAppointment(getAuthHeader(), appointmentId).enqueue(new Callback<ApiResponse<AppointmentDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Response<ApiResponse<AppointmentDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData()));
                } else {
                    String msg = extractError(response.errorBody(), "Không thể tải thông tin lịch hẹn");
                    callback.onResult(Resource.error(msg, null));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error(t.getMessage() != null ? t.getMessage() : "Lỗi kết nối máy chủ", null));
            }
        });
    }

    public void rescheduleAppointment(String appointmentId, RescheduleAppointmentRequest request, AppointmentCallback<AppointmentDto> callback) {
        String owner = sessionManager.getUser() == null ? null : sessionManager.getUser().getId();
        appointmentApi.rescheduleAppointment(getAuthHeader(), appointmentId, request).enqueue(new Callback<ApiResponse<AppointmentDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Response<ApiResponse<AppointmentDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    com.example.nt118_group6_24520696_24521137.feature.appointment.AppointmentReminders.bookingChanged(context, owner, appointmentId, response.body().getData());
                    callback.onResult(Resource.success(response.body().getData()));
                } else {
                    String msg = extractError(response.errorBody(), "Không thể dời lịch hẹn");
                    callback.onResult(Resource.error(msg, null));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error(t.getMessage() != null ? t.getMessage() : "Lỗi kết nối máy chủ", null));
            }
        });
    }

    public void cancelAppointment(String appointmentId, CancelAppointmentRequest request, AppointmentCallback<AppointmentDto> callback) {
        String owner = sessionManager.getUser() == null ? null : sessionManager.getUser().getId();
        appointmentApi.cancelAppointment(getAuthHeader(), appointmentId, request).enqueue(new Callback<ApiResponse<AppointmentDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Response<ApiResponse<AppointmentDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    com.example.nt118_group6_24520696_24521137.feature.appointment.AppointmentReminders.bookingChanged(context, owner, appointmentId, null);
                    callback.onResult(Resource.success(response.body().getData()));
                } else {
                    String msg = extractError(response.errorBody(), "Không thể hủy lịch hẹn");
                    callback.onResult(Resource.error(msg, null));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error(t.getMessage() != null ? t.getMessage() : "Lỗi kết nối máy chủ", null));
            }
        });
    }

    public void createReview(CreateReviewRequest request, AppointmentCallback<ReviewDto> callback) {
        callback.onResult(Resource.loading());
        reviewApi.createReview(getAuthHeader(), request).enqueue(new Callback<ApiResponse<ReviewDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<ReviewDto>> call, @NonNull Response<ApiResponse<ReviewDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onResult(Resource.success(response.body().getData(), response.body().getMessage()));
                } else {
                    String msg = extractError(response.errorBody(), "Không thể gửi đánh giá");
                    callback.onResult(Resource.error(msg, "HTTP_ERROR"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<ReviewDto>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error(t.getMessage() != null ? t.getMessage() : "Không thể kết nối server", "NETWORK_ERROR"));
            }
        });
    }
}
