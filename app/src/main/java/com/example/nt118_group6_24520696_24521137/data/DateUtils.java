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