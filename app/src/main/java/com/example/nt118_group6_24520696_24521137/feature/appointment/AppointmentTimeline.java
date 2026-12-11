package com.example.nt118_group6_24520696_24521137.feature.appointment;

import android.os.Handler;
import android.os.Looper;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class AppointmentTimeline {
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final Handler handler = new Handler(Looper.getMainLooper());

    public void clear() { handler.removeCallbacksAndMessages(null); }

    public void at(long instant, Runnable update) {
        clear();
        if (instant != Long.MAX_VALUE) {
            handler.postDelayed(update, Math.max(1, instant - System.currentTimeMillis()));
        }
    }

    public static long nextStart(List<AppointmentDto> rows, long now) {
        long next = Long.MAX_VALUE;
        for (AppointmentDto row : rows) {
            if (row.starts_at_ms > now) next = Math.min(next, row.starts_at_ms);
        }
        return next;
    }

    public static List<AppointmentDto> forTab(List<AppointmentDto> rows, long now, boolean history) {
        List<AppointmentDto> visible = new ArrayList<>();
        for (AppointmentDto row : rows) {
            String status = row.status == null ? "" : row.status.trim().toUpperCase(Locale.US);
            // Chỉ COMPLETED/CANCELLED mới coi là đã kết thúc. CONFIRMED và PENDING
            // (chưa tới giờ) đều thuộc tab Upcoming, bất kể đã thanh toán hay chưa
            // (Pay at Clinic = CONFIRMED + UNPAID vẫn phải hiển thị).
            boolean finished = "COMPLETED".equals(status) || "CANCELLED".equals(status);
            boolean past = finished || row.starts_at_ms <= now;
            if (past == history) visible.add(row);
        }
        if (history) Collections.reverse(visible);
        return visible;
    }

    public static long nextMidnight(long now) {
        return Instant.ofEpochMilli(now).atZone(ZONE).toLocalDate().plusDays(1)
                .atStartOfDay(ZONE).toInstant().toEpochMilli();
    }
}
