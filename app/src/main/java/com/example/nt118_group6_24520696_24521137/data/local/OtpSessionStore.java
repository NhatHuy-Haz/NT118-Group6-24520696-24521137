package com.example.nt118_group6_24520696_24521137.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.SendOtpResponse;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Stores issuance deadlines, never the OTP. Opening a screen cannot renew validity. */
public class OtpSessionStore {
    private final SharedPreferences preferences;

    public OtpSessionStore(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences("pettie_otp", Context.MODE_PRIVATE);
    }

    public boolean save(SendOtpResponse response) {
        if (response == null || response.getEmail() == null) return false;
        try {
            long issuedAt = Instant.parse(response.getIssuedAt()).toEpochMilli();
            long expiresAt = Instant.parse(response.getExpiresAt()).toEpochMilli();
            if (expiresAt - issuedAt != 120000L) return false;
            preferences.edit().putString("email", normalize(response.getEmail()))
                    .putLong("expires_at", expiresAt)
                    .putLong("resend_at", issuedAt + response.getResendAfter() * 1000L).apply();
            return true;
        } catch (DateTimeParseException | NullPointerException ignored) {
            return false;
        }
    }

    public long getExpiresAt(String email) {
        return matches(email) ? preferences.getLong("expires_at", 0) : 0;
    }

    public long getResendAt(String email) {
        return matches(email) ? preferences.getLong("resend_at", 0) : 0;
    }

    public void clear(String email) {
        if (matches(email)) preferences.edit().clear().apply();
    }

    private boolean matches(String email) {
        return email != null && normalize(email).equals(preferences.getString("email", ""));
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
