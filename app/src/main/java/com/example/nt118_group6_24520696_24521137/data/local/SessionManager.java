package com.example.nt118_group6_24520696_24521137.data.local;
import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;

public class SessionManager {

    private static final String PREF_NAME = "pettie_session";

    private static final String KEY_TOKEN = "access_token";
    private static final String KEY_USER = "user_data";

    private final Context context;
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

        this.context = context.getApplicationContext();
        preferences = context.getApplicationContext()
                .getSharedPreferences(
                        PREF_NAME,
                        Context.MODE_PRIVATE
                );

        gson = new Gson();
    }

    // Lưu JWT và thông tin người dùng
    public void saveSession(String token, UserDto user) {

        boolean accountChanged = user != null && (getUser() == null || !user.getId().equals(getUser().getId()));
        boolean signedIn = accountChanged || !java.util.Objects.equals(token, getToken());
        if (accountChanged) com.example.nt118_group6_24520696_24521137.feature.schedule.Reminders.clear(context);
        SharedPreferences.Editor editor = preferences.edit();

        if (signedIn) editor.putString("chat_identity", java.util.UUID.randomUUID().toString());
        editor.putString(KEY_TOKEN, token);

        if (user != null) {
            editor.putString(KEY_USER, gson.toJson(user));
        }

        editor.apply();
        if (signedIn) new com.example.nt118_group6_24520696_24521137.data.repository.TaskRepository(context).syncReminders();
    }

    // Lấy JWT
    public String getToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    // Lấy thông tin người dùng
    public String chatIdentity() {
        UserDto user = getUser();
        return isLoggedIn() && user != null ? preferences.getString("chat_identity", user.getId()) : "";
    }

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
        com.example.nt118_group6_24520696_24521137.feature.schedule.Reminders.clear(context);
        preferences.edit()
                .remove(KEY_TOKEN)
                .remove("chat_identity")
                .remove(KEY_USER)
                .apply();
    }
}