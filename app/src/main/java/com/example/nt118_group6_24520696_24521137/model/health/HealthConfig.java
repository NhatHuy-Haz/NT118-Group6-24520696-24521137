package com.example.nt118_group6_24520696_24521137.model.health;

/**
 * Health-only API configuration.
 *
 * The base URL matches the app's existing RetrofitClient host. Use adb reverse
 * (adb reverse tcp:3000 tcp:3000) so localhost reaches the backend on the host machine.
 */
public final class HealthConfig {

    public static final String BASE_URL = "http://localhost:3000/v1";
    public static final String FILE_BASE_URL = "http://localhost:3000";

    /**
     * Development fallback token for the seeded test account. A real login token from
     * SharedPreferences always takes precedence. Keep empty to require a real login.
     */
    public static final String DEV_JWT =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIyM2ViZjc2OC1jMmNhLTQ0OTMtYmRjNS01ZTNhYjA5YTliMGQiLCJpYXQiOjE3OTU3MTQ5NTgsImV4cCI6MjExMTA3NDk1OH0.G9S9crCgFmJGk6Kyta-RPiFKre8OdX7964nsT4aqoHA";

    private HealthConfig() {
    }
}
