package com.example.nt118_group6_24520696_24521137;

import android.content.Context;
import androidx.appcompat.app.AlertDialog;

final class ClinicBooking {
    private ClinicBooking() {}

    static boolean isReady(String address, String phone) {
        return hasText(address) && hasText(phone);
    }

    private static boolean hasText(String value) {
        return value != null && value.codePoints().anyMatch(c ->
                !Character.isWhitespace(c) && !Character.isSpaceChar(c) && c != 0xfeff);
    }

    static void showComingSoon(Context context) {
        new AlertDialog.Builder(context)
                .setTitle(R.string.clinic_coming_soon)
                .setMessage(R.string.clinic_not_ready)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
