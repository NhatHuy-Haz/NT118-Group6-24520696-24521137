package com.example.nt118_group6_24520696_24521137.data.repository;

import android.content.Context;
import androidx.annotation.NonNull;

import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.api.PaymentApi;
import com.example.nt118_group6_24520696_24521137.data.remote.api.RetrofitClient;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CreatePaymentRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.PaymentResponseDto;
import com.google.gson.Gson;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PaymentRepository {

    public interface PaymentCallback<T> {
        void onResult(Resource<T> result);
    }

    private static volatile PaymentRepository instance;
    private final PaymentApi paymentApi;
    private final Context context;
    private final SessionManager sessionManager;
    private final Gson gson = new Gson();

    public PaymentRepository(Context context) {
        this.paymentApi = RetrofitClient.getInstance().create(PaymentApi.class);
        this.context = context.getApplicationContext();
        this.sessionManager = new SessionManager(context.getApplicationContext());
    }

    public static PaymentRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (PaymentRepository.class) {
                if (instance == null) {
                    instance = new PaymentRepository(context);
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

    public void createPayment(CreatePaymentRequest request, PaymentCallback<PaymentResponseDto> callback) {
        paymentApi.createPayment(getAuthHeader(), request).enqueue(new Callback<ApiResponse<PaymentResponseDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<PaymentResponseDto>> call, @NonNull Response<ApiResponse<PaymentResponseDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    com.example.nt118_group6_24520696_24521137.feature.appointment.AppointmentReminders.sync(context);
                    callback.onResult(Resource.success(response.body().getData(), response.body().getMessage()));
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
                    if (AppointmentRepository.SLOT_FULLY_BOOKED_CODE.equals(code)) {
                        callback.onResult(Resource.error(
                                AppointmentRepository.SLOT_FULLY_BOOKED_MESSAGE,
                                AppointmentRepository.SLOT_FULLY_BOOKED_CODE));
                        return;
                    }
                    if (msg == null || msg.trim().isEmpty()) {
                        msg = "Không thể khởi tạo thanh toán";
                    }
                    callback.onResult(Resource.error(msg, code));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<PaymentResponseDto>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error(t.getMessage() != null ? t.getMessage() : "Lỗi kết nối máy chủ", null));
            }
        });
    }

    public void getPaymentStatus(String appointmentId, PaymentCallback<AppointmentDto> callback) {
        paymentApi.getPaymentStatus(getAuthHeader(), appointmentId).enqueue(new Callback<ApiResponse<AppointmentDto>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Response<ApiResponse<AppointmentDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    com.example.nt118_group6_24520696_24521137.feature.appointment.AppointmentReminders.sync(context);
                    callback.onResult(Resource.success(response.body().getData(), response.body().getMessage()));
                } else {
                    String msg = extractError(response.errorBody(), "Không thể kiểm tra trạng thái thanh toán");
                    callback.onResult(Resource.error(msg, null));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AppointmentDto>> call, @NonNull Throwable t) {
                callback.onResult(Resource.error(t.getMessage() != null ? t.getMessage() : "Lỗi kết nối máy chủ", null));
            }
        });
    }
}
