package com.example.nt118_group6_24520696_24521137.feature.appointment;

import com.example.nt118_group6_24520696_24521137.MainActivity;
import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.feature.schedule.Reminders;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;
import java.util.HashSet;
import java.util.Set;

public final class AppointmentReminders {
    public static final String FIRE = "pettie.appointment.DUE";
    private static final String CHANNEL = "appointment_reminders";
    static final long LEAD = 60L * 60 * 1000;
    private static int generation;

    private static SharedPreferences state(Context c) {
        return c.getSharedPreferences(CHANNEL, Context.MODE_PRIVATE);
    }

    // A positive start is pending. A negative start marks the same occurrence as delivered.
    private static PendingIntent alarm(Context c, Uri uri, long start) {
        Intent intent = new Intent(c, Reminders.class).setAction(FIRE).setData(uri).putExtra("start", start);
        return PendingIntent.getBroadcast(c, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    public static void sync(Context context) {
        Context c = context.getApplicationContext();
        String owner = Reminders.owner(c);
        if (owner.isEmpty()) return;
        int request = ++generation;
        AppointmentRepository.getInstance(c).listAppointments("upcoming", null, result -> {
            if (generation != request || !owner.equals(Reminders.owner(c)) || !result.isSuccess() || result.getData() == null) return;
            Set<String> obsolete = new HashSet<>(state(c).getAll().keySet());
            for (AppointmentDto row : result.getData()) {
                if (row.starts_at_ms <= System.currentTimeMillis()) continue;
                Uri uri = new Uri.Builder().scheme("pettie").authority("appointment").appendPath(owner).appendPath(row.id).build();
                String key = uri.toString();
                obsolete.remove(key);
                long previous = state(c).getLong(key, 0);
                if (previous == -row.starts_at_ms) continue;
                if (Math.abs(previous) != row.starts_at_ms) {
                    c.getSystemService(NotificationManager.class).cancel(key, 0);
                    state(c).edit().putLong(key, row.starts_at_ms).apply();
                }
                schedule(c, uri, row.starts_at_ms);
            }
            for (String key : obsolete) remove(c, key);
        });
    }

    private static void schedule(Context c, Uri uri, long start) {
        long due = Math.max(System.currentTimeMillis(), start - LEAD);
        Reminders.setAlarm(c.getSystemService(AlarmManager.class), due, alarm(c, uri, start));
    }

    public static void restore(Context c) {
        for (String key : state(c).getAll().keySet()) {
            long start = state(c).getLong(key, 0);
            Uri uri = Uri.parse(key);
            if (!Reminders.owner(c).equals(uri.getPathSegments().get(0)) || Math.abs(start) <= System.currentTimeMillis()) remove(c, key);
            else if (start > 0) schedule(c, uri, start);
        }
    }

    private static void remove(Context c, String key) {
        c.getSystemService(AlarmManager.class).cancel(alarm(c, Uri.parse(key), 0));
        c.getSystemService(NotificationManager.class).cancel(key, 0);
        state(c).edit().remove(key).apply();
    }

    public static void bookingChanged(Context c, String owner, String id, AppointmentDto updated) {
        if (owner == null || !owner.equals(Reminders.owner(c))) return;
        Uri uri = new Uri.Builder().scheme("pettie").authority("appointment").appendPath(owner).appendPath(id).build();
        long previous = state(c).getLong(uri.toString(), 0);
        if (updated == null || Math.abs(previous) != updated.starts_at_ms) remove(c, uri.toString());
        sync(c);
    }

    public static void clear(Context c) {
        generation++;
        for (String key : state(c).getAll().keySet()) remove(c, key);
    }

    public static void fire(Context c, Intent intent) {
        Uri uri = intent.getData();
        String owner = Reminders.owner(c);
        long start = intent.getLongExtra("start", 0);
        long now = System.currentTimeMillis();
        if (uri == null || uri.getPathSegments().size() != 2 || !owner.equals(uri.getPathSegments().get(0))
                || start <= now || now < start - LEAD || state(c).getLong(uri.toString(), 0) != start) return;
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, c.getString(R.string.appointment_reminders), NotificationManager.IMPORTANCE_HIGH));
        if (!manager.areNotificationsEnabled() || manager.getNotificationChannel(CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE) return;
        Intent open = new Intent(c, MainActivity.class).setData(uri).putExtra("appointment_owner", owner)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(uri.toString(), 0, new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_schedule_active).setContentTitle(c.getString(R.string.appointment_soon))
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(tap).setAutoCancel(true).build());
        state(c).edit().putLong(uri.toString(), -start).apply();
    }
}
