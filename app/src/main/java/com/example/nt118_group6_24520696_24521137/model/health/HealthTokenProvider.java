package com.example.nt118_group6_24520696_24521137.model.health;

import android.content.Context;
import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;

public final class HealthTokenProvider {
    public static String getToken(Context context) {
        return new SessionManager(context).getToken();
    }
}
