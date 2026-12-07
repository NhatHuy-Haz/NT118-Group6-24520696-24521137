package com.example.nt118_group6_24520696_24521137;

import android.os.Handler;
import android.os.Looper;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class AppointmentTimeline {
    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final Handler handler = new Handler(Looper.getMainLooper());

    void clear() { handler.removeCallbacksAndMessages(null); }

    void at(long instant, Runnable update) {
        clear();
        if (instant != Long.MAX_VALUE) {
            handler.postDelayed(update, Math.max(1, instant - System.currentTimeMillis()));
        }
    }

    static long nextStart(List<AppointmentDto> rows, long now) {
        long next = Long.MAX_VALUE;
        for (AppointmentDto row : rows) {
            if (row.starts_at_ms > now) next = Math.min(next, row.starts_at_ms);
        }
        return next;
    }

    static List<AppointmentDto> forTab(List<AppointmentDto> rows, long now, boolean history) {
        List<AppointmentDto> visible = new ArrayList<>();
        for (AppointmentDto row : rows) {
            boolean past = !"CONFIRMED".equals(row.status) || row.starts_at_ms <= now;
            if (past == history) visible.add(row);
        }
        if (history) Collections.reverse(visible);
        return visible;
    }

    static long nextMidnight(long now) {
        return Instant.ofEpochMilli(now).atZone(ZONE).toLocalDate().plusDays(1)
                .atStartOfDay(ZONE).toInstant().toEpochMilli();
    }
}
