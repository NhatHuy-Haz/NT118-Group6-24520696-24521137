package com.example.nt118_group6_24520696_24521137.feature.appointment;

import static org.junit.Assert.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class AppointmentTimelineTest {
    @Test public void movesAtVietnamMidnightWithoutChangingBookingState() {
        long start = Instant.parse("2026-12-06T17:00:00Z").toEpochMilli();
        AppointmentDto booking = new AppointmentDto();
        booking.id = "same-booking";
        booking.status = "CONFIRMED";
        booking.starts_at_ms = start;
        List<AppointmentDto> rows = Arrays.asList(booking);
        assertEquals(start, AppointmentTimeline.nextMidnight(start - 1));
        assertEquals(rows, AppointmentTimeline.forTab(rows, start - 1, false));
        assertTrue(AppointmentTimeline.forTab(rows, start - 1, true).isEmpty());
        assertTrue(AppointmentTimeline.forTab(rows, start, false).isEmpty());
        assertSame(booking, AppointmentTimeline.forTab(rows, start, true).get(0));
        assertEquals("CONFIRMED", booking.status);
        assertEquals(3600000L, AppointmentReminders.LEAD);
    }
}
