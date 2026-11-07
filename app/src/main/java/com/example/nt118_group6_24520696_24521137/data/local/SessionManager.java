package com.example.nt118_group6_24520696_24521137.data.local;
import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;

public class SessionManager {

    private static final String PREF_NAME = "pettie_session";

    private static final String KEY_TOKEN = "access_token";
    private static final String KEY_USER = "user_data";

    private final SharedPreferences preferences;
    private final Gson gson;
    private static final String KEY_ONBOARDING_COMPLETED =
            "is_onboarding_completed";

    public boolean isOnboardingCompleted() {
        return preferences.getBoolean(
                KEY_ONBOARDING_COMPLETED, false
        );
    }

    public void setOnboardingCompleted() {
        preferences.edit()
                .putBoolean(KEY_ONBOARDING_COMPLETED, true)
                .apply();
    }
    public SessionManager(Context context) {

        preferences = context.getApplicationContext()
                .getSharedPreferences(
                        PREF_NAME,
                        Context.MODE_PRIVATE
                );

        gson = new Gson();
    }

    // Lưu JWT và thông tin người dùng
    public void saveSession(String token, UserDto user) {

        SharedPreferences.Editor editor = preferences.edit();

        editor.putString(KEY_TOKEN, token);

        if (user != null) {
            editor.putString(KEY_USER, gson.toJson(user));
        }

        editor.apply();
    }

    // Lấy JWT
    public String getToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    // Lấy thông tin người dùng
    public UserDto getUser() {

        String userJson = preferences.getString(KEY_USER, null);

        if (userJson == null) {
            return null;
        }

        return gson.fromJson(userJson, UserDto.class);
    }

    // Kiểm tra trạng thái đăng nhập
    public boolean isLoggedIn() {

        String token = getToken();

        return token != null && !token.isEmpty();
    }

    // Xóa phiên đăng nhập
    public void clearSession() {
        preferences.edit()
                .remove(KEY_TOKEN)
                .remove(KEY_USER)
                .apply();
    }
}