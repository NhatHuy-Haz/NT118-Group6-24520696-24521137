package com.example.nt118_group6_24520696_24521137.data.remote.api;

import com.example.nt118_group6_24520696_24521137.BuildConfig;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {

    // Địa chỉ Backend chạy trên máy tính
    private static final String BASE_URL =
            BuildConfig.BACKEND_ORIGIN + "/v1/";

    private static Retrofit retrofit;

    public static Retrofit getInstance() {

        if (retrofit == null) {

            HttpLoggingInterceptor logging =
                    new HttpLoggingInterceptor();
            logging.setLevel(
                    HttpLoggingInterceptor.Level.NONE
            );

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(chain -> {
                        String path = chain.request().url().encodedPath();
                        // Auth bodies contain OTPs, passwords and reset/access tokens.
                        if (path.equals("/v1/chat")) {
                            return chain.withConnectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                                    .withReadTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
                                    .withWriteTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                                    .proceed(chain.request());
                        }
                        if (path.startsWith("/v1/auth/")) {
                            if (path.equals("/v1/auth/otp/send")) {
                                return chain.withReadTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                                        .proceed(chain.request());
                            }
                            return chain.proceed(chain.request());
                        }
                        return logging.intercept(chain);
                    })
                    .build();

            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(client)
                    .addConverterFactory(
                            GsonConverterFactory.create()
                    )
                    .build();
        }

        return retrofit;
    }
}
