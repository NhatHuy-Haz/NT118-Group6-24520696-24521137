package com.example.nt118_group6_24520696_24521137.model.health;

import com.example.nt118_group6_24520696_24521137.data.remote.api.RetrofitClient;

public final class HealthConfig {
    public static final String FILE_BASE_URL = RetrofitClient.serverOrigin();
    public static final String BASE_URL = RetrofitClient.getInstance().baseUrl().toString().replaceAll("/$", "");
}
