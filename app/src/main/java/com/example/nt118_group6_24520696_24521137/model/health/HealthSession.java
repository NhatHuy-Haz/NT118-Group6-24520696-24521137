package com.example.nt118_group6_24520696_24521137.model.health;

import android.content.Context;
import android.content.SharedPreferences;

/** Small Health-only store for the pet currently being viewed. */
public final class HealthSession {

    private static final String PREFERENCES = "health_session";
    private static final String KEY_PET_ID = "selected_pet_id";
    private static final String KEY_RECORD_ID = "selected_record_id";

    private HealthSession() {
    }

    public static void setSelectedPetId(Context context, String petId) {
        preferences(context).edit().putString(KEY_PET_ID, petId).apply();
    }

    public static String getSelectedPetId(Context context) {
        return preferences(context).getString(KEY_PET_ID, null);
    }

    public static void setSelectedRecordId(Context context, String recordId) {
        preferences(context).edit().putString(KEY_RECORD_ID, recordId).apply();
    }

    public static String getSelectedRecordId(Context context) {
        return preferences(context).getString(KEY_RECORD_ID, null);
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }
}
