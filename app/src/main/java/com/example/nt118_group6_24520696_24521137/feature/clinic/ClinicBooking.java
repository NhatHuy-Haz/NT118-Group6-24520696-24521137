package com.example.nt118_group6_24520696_24521137.feature.clinic;

import com.example.nt118_group6_24520696_24521137.R;
import android.content.Context;

import androidx.appcompat.app.AlertDialog;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDetailDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDto;

/**
 * Clinic booking readiness.
 *
 * The authoritative rule lives on the backend (shared by the clinic API and every
 * appointment-creation endpoint). The app only consumes the `is_bookable` flag so
 * discovery/detail/booking all agree with what the backend will accept.
 */
public final class ClinicBooking {
    private ClinicBooking() {}

    public static boolean isBookable(ClinicDto clinic) {
        if (clinic == null) return false;
        if (clinic.bookable != null) return clinic.bookable;
        // Older backend without the flag: fall back to the contact-only check.
        return isReady(clinic.getAddress(), clinic.getPhoneNumber());
    }

    public static boolean isBookable(ClinicDetailDto clinic) {
        if (clinic == null) return false;
        if (clinic.bookable != null) return clinic.bookable;
        return isReady(clinic.getAddress(), clinic.getPhoneNumber());
    }

    public static boolean isReady(String address, String phone) {
        return hasText(address) && hasText(phone);
    }

    private static boolean hasText(String value) {
        return value != null && value.codePoints().anyMatch(c ->
                !Character.isWhitespace(c) && !Character.isSpaceChar(c) && c != 0xfeff);
    }

    public static void showComingSoon(Context context) {
        new AlertDialog.Builder(context)
                .setTitle(R.string.clinic_coming_soon)
                .setMessage(R.string.clinic_not_ready)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
