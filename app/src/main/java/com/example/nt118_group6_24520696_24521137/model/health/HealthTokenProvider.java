package com.example.nt118_group6_24520696_24521137.model.health;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Resolves the auth token for Health API calls without depending on another feature module.
 * It reads the app session preferences first, then falls back to scanning the other usual
 * SharedPreferences files for a JWT-shaped value.
 */
public final class HealthTokenProvider {

    /** Matches {@code SessionManager} in this app. */
    private static final String SESSION_PREFERENCES = "pettie_session";
    private static final String SESSION_TOKEN_KEY = "access_token";

    private static final String[] PREFERENCE_NAMES = {
            SESSION_PREFERENCES,
            "PettiePrefs",
            "pettie_prefs",
            "auth_prefs",
            "auth",
            "session",
            "app_prefs",
            "settings"
    };

    private HealthTokenProvider() {
    }

    public static String getToken(Context context) {
        SharedPreferences session =
                context.getSharedPreferences(SESSION_PREFERENCES, Context.MODE_PRIVATE);
        String sessionToken = session.getString(SESSION_TOKEN_KEY, null);
        if (isJwt(sessionToken)) return sessionToken;

        Set<String> names = new LinkedHashSet<>();
        for (String name : PREFERENCE_NAMES) {
            names.add(name);
        }
        names.add(context.getPackageName() + "_preferences");

        for (String name : names) {
            SharedPreferences preferences = context.getSharedPreferences(name, Context.MODE_PRIVATE);
            Map<String, ?> all = preferences.getAll();
            for (Map.Entry<String, ?> entry : all.entrySet()) {
                Object value = entry.getValue();
                if (value instanceof String && isJwt((String) value)) {
                    return (String) value;
                }
            }
        }
        return HealthConfig.DEV_JWT;
    }

    private static boolean isJwt(String value) {
        return value != null && value.startsWith("eyJ") && value.contains(".");
    }
}
