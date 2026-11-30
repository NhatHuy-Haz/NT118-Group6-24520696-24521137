package com.example.nt118_group6_24520696_24521137;

import android.app.PendingIntent;
import android.content.*;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.time.LocalDate;
import com.example.nt118_group6_24520696_24521137.data.DateUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import static org.junit.Assert.*;

public class AppointmentRemindersTest {
    @Test public void refreshRescheduleRestoreCancelAndLateBooking() {
        Context context = new ContextWrapper(InstrumentationRegistry.getInstrumentation().getTargetContext()) {
            @Override public Context getApplicationContext() { return this; }
            @Override public SharedPreferences getSharedPreferences(String name, int mode) {
                return super.getSharedPreferences("appointment_test_" + name, mode);
            }
        };
        SharedPreferences session = context.getSharedPreferences("pettie_session", 0);
        session.edit().putString("access_token", "test").putString("user_data", "{\"id\":\"test-owner\"}").commit();
        AppointmentDto a = new AppointmentDto();
        a.id = "test-appointment";
        a.user_id = "test-owner";
        a.status = "CONFIRMED";
        a.pet_id = "test-pet";
        a.appointment_date = LocalDate.now(DateUtils.getUserZone()).plusDays(2).toString();
        a.appointment_time = "01:00";
        SharedPreferences entries = context.getSharedPreferences("appointment_reminders", 0);
        Intent alarm = new Intent(context, Reminders.class).setAction(AppointmentReminders.FIRE)
                .setData(Uri.parse("pettie://appointment/test-owner/test-appointment"));
        int flags = PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE;
        try {
            AppointmentReminders.update(context, a);
            PendingIntent first = PendingIntent.getBroadcast(context, 0, alarm, flags);
            assertNotNull(first);
            String original = entries.getString(a.id, "");
            AppointmentReminders.update(context, a);
            assertEquals(original, entries.getString(a.id, ""));
            a.appointment_time = "02:00";
            AppointmentReminders.update(context, a);
            assertNotEquals(original, entries.getString(a.id, ""));
            assertEquals(first, PendingIntent.getBroadcast(context, 0, alarm, flags));
            first.cancel();
            new Reminders().onReceive(context, new Intent(Intent.ACTION_BOOT_COMPLETED));
            assertNotNull(PendingIntent.getBroadcast(context, 0, alarm, flags));
            a.status = "CANCELLED";
            AppointmentReminders.update(context, a);
            assertFalse(entries.contains(a.id));
            assertNull(PendingIntent.getBroadcast(context, 0, alarm, flags));
            a.status = "CONFIRMED";
            java.time.ZonedDateTime soon = java.time.ZonedDateTime.now(DateUtils.getUserZone()).plusMinutes(30);
            a.appointment_date = soon.toLocalDate().toString();
            a.appointment_time = soon.toLocalTime().toString();
            AppointmentReminders.update(context, a);
            assertNull(PendingIntent.getBroadcast(context, 0, alarm, flags));
        } finally {
            AppointmentReminders.clear(context);
            session.edit().clear().commit();
        }
    }
}
