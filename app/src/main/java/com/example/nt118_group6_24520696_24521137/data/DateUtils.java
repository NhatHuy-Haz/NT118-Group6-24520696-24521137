package com.example.nt118_group6_24520696_24521137.data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public final class DateUtils {
    private static final ZoneId USER_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter API = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US);

    private DateUtils() { }

    public static LocalDate parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String v = value.trim();
        try {
            return LocalDate.parse(v, API);
        } catch (DateTimeParseException ignored) { }
        try {
            return LocalDate.parse(v, DISPLAY);
        } catch (DateTimeParseException ignored) { }
        try {
            return Instant.parse(v).atZone(USER_ZONE).toLocalDate();
        } catch (DateTimeParseException ignored) { }
        try {
            return OffsetDateTime.parse(v).atZoneSameInstant(USER_ZONE).toLocalDate();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    public static String display(String value) {
        LocalDate d = parse(value);
        return d == null ? "Not set" : DISPLAY.format(d);
    }

    public static String api(String value) {
        LocalDate d = parse(value);
        return d == null ? "" : API.format(d);
    }

    public static String todayApi() {
        return API.format(LocalDate.now(USER_ZONE));
    }

    public static ZoneId getUserZone() {
        return USER_ZONE;
    }

    public static boolean isTaskOverdue(String occurrenceDate, String taskTime, boolean completed) {
        if (completed) {
            return false;
        }
        LocalDate occDate = parse(occurrenceDate);
        if (occDate == null) {
            return false;
        }
        LocalDate today = LocalDate.now(USER_ZONE);
        if (occDate.isBefore(today)) {
            return true;
        }
        if (occDate.isEqual(today)) {
            if (taskTime == null || taskTime.trim().isEmpty()) {
                return false;
            }
            try {
                String cleanTime = taskTime.trim();
                java.time.LocalTime tTime;
                if (cleanTime.matches("^\\d{1,2}:\\d{2}(?::\\d{2})?$")) {
                    String[] parts = cleanTime.split(":");
                    int h = Integer.parseInt(parts[0]);
                    int m = Integer.parseInt(parts[1]);
                    tTime = java.time.LocalTime.of(h, m);
                } else {
                    DateTimeFormatter tf = DateTimeFormatter.ofPattern("h:mm a", Locale.US);
                    tTime = java.time.LocalTime.parse(cleanTime, tf);
                }
                java.time.LocalTime nowTime = java.time.LocalTime.now(USER_ZONE);
                return tTime.isBefore(nowTime);
            } catch (Exception ignored) {
                return false;
            }
        }
        return false;
    }

    public static String age(String value) {
        LocalDate d = parse(value);
        if (d == null) {
            return "Not set";
        }
        Period p = Period.between(d, LocalDate.now(USER_ZONE));
        if (p.isNegative()) {
            return "Not set";
        }
        if (p.getYears() > 0) {
            return p.getYears() + " year" + (p.getYears() == 1 ? "" : "s")
                    + (p.getMonths() > 0 ? " " + p.getMonths() + " month" + (p.getMonths() == 1 ? "" : "s") : "");
        }
        if (p.getMonths() > 0) {
            return p.getMonths() + " month" + (p.getMonths() == 1 ? "" : "s");
        }
        return "Less than 1 month";
    }
}