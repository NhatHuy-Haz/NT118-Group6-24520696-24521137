package com.example.nt118_group6_24520696_24521137.model.health;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Formats backend ISO dates (yyyy-MM-dd) as English display dates. */
public final class HealthDateHelper {

    private HealthDateHelper() {
    }

    public static String format(String isoDate) {
        if (isoDate == null || isoDate.isEmpty()) return "";
        String value = isoDate.length() >= 10 ? isoDate.substring(0, 10) : isoDate;
        try {
            SimpleDateFormat source = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            source.setLenient(false);
            Date date = source.parse(value);
            if (date == null) return value;
            return new SimpleDateFormat("MMM d, yyyy", Locale.US).format(date);
        } catch (ParseException exception) {
            return value;
        }
    }
}
