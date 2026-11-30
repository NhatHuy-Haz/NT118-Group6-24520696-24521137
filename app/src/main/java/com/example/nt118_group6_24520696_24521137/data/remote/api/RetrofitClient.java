package com.example.nt118_group6_24520696_24521137.data.remote.api;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {

    // Địa chỉ Backend chạy trên máy tính
    private static final String BASE_URL =
            "http://192.168.1.41:3000/v1/";

    private static Retrofit retrofit;

    public static String serverOrigin() {
        return getInstance().baseUrl().resolve("/").toString().replaceAll("/$", "");
    }

    public static Retrofit getInstance() {

        if (retrofit == null) {

            HttpLoggingInterceptor logging =
                    new HttpLoggingInterceptor();
            logging.setLevel(
                    HttpLoggingInterceptor.Level.BODY
            );

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(chain -> {
                        String path = chain.request().url().encodedPath();
                        // Auth bodies contain OTPs, passwords and reset/access tokens.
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