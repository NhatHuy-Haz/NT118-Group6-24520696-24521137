package com.example.nt118_group6_24520696_24521137;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskDto;
import java.time.Instant;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ReminderTimeTest {
    private final TaskDto task = new TaskDto();
    private final Instant now = Instant.parse("2026-01-31T02:00:00Z");

    public ReminderTimeTest() {
        task.start_date = "2026-01-31";
        task.task_time = "09:00:00";
    }

    @Test public void earlyMorningAppointmentRemindsOnPreviousLocalDay() {
        assertEquals(Instant.parse("2026-11-30T16:00:00Z").toEpochMilli(),
                AppointmentReminders.reminderTime("2026-12-01", "01:00"));
    }

    @Test public void monthlySkipsShortMonthsAndIncludesEndDate() {
        task.repeat_type = "monthly";
        task.repeat_until = "2026-03-31";
        assertEquals(Instant.parse("2026-03-31T02:00:00Z").toEpochMilli(), Reminders.next(task, now));
        task.repeat_until = "2026-03-30";
        assertEquals(0, Reminders.next(task, now));
    }

    @Test public void completionAndUndoApplyToOneDate() {
        task.repeat_type = "weekly";
        task.completed_dates = Collections.singletonList(task.start_date);
        assertEquals(now.plusSeconds(7 * 86400).toEpochMilli(), Reminders.next(task, now.minusSeconds(1)));
        task.completed_dates = Collections.emptyList();
        assertEquals(now.toEpochMilli(), Reminders.next(task, now.minusSeconds(1)));
    }

    @Test public void dailyAdvancesAndOnceExpires() {
        task.repeat_type = "daily";
        assertEquals(now.plusSeconds(86400).toEpochMilli(), Reminders.next(task, now));
        task.repeat_type = "once";
        assertEquals(0, Reminders.next(task, now));
        task.task_time = null;
        assertEquals(0, Reminders.next(task, now.minusSeconds(1)));
    }
}
