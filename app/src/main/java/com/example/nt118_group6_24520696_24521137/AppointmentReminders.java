package com.example.nt118_group6_24520696_24521137;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import com.google.gson.Gson;
import java.time.*;
import java.util.*;
import com.example.nt118_group6_24520696_24521137.data.DateUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;

public final class AppointmentReminders {
    static final String FIRE = "pettie.appointment.REMINDER";
    private static final String CHANNEL = "appointment_reminders";
    private static final Gson JSON = new Gson();
    private static long revision;

    private static class Entry {
        String id, owner, petId, pet, clinic, time, date;
        long due;
    }

    static long reminderTime(String date, String time) {
        return LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(DateUtils.getUserZone())
                .minusHours(2).toInstant().toEpochMilli();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(CHANNEL, Context.MODE_PRIVATE);
    }

    private static Uri uri(Entry entry) {
        return new Uri.Builder().scheme("pettie").authority("appointment")
                .appendPath(entry.owner).appendPath(entry.id).build();
    }

    private static PendingIntent alarm(Context c, Entry entry) {
        Intent intent = new Intent(c, Reminders.class).setAction(FIRE).setData(uri(entry))
                .putExtra("due", entry.due);
        return PendingIntent.getBroadcast(c, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static Entry read(Context c, String id) {
        return JSON.fromJson(prefs(c).getString(id, null), Entry.class);
    }

    public static void update(Context c, AppointmentDto a) {
        if (a == null || a.id == null) return;
        String owner = Reminders.owner(c);
        if (owner.isEmpty() || !owner.equals(a.userId != null ? a.userId : a.user_id)) return;
        revision++;
        if (!"CONFIRMED".equals(a.status)) {
            remove(c, a.id);
            return;
        }
        long due;
        try {
            due = reminderTime(a.getAppointmentDate(), a.getAppointmentTime());
        } catch (DateTimeException invalid) {
            remove(c, a.id);
            return;
        }
        if (due <= System.currentTimeMillis()) {
            Entry pending = read(c, a.id);
            if (pending != null && pending.due != due) remove(c, a.id);
            return;
        }
        Entry entry = new Entry();
        entry.id = a.id;
        entry.owner = owner;
        entry.petId = a.getPetId();
        entry.pet = a.getPetName();
        entry.clinic = a.getClinicName();
        entry.time = a.getAppointmentTime();
        entry.date = a.getAppointmentDate();
        entry.due = due;
        prefs(c).edit().putString(entry.id, JSON.toJson(entry)).apply();
        Reminders.scheduleAlarm(c, due, alarm(c, entry));
    }

    private static void remove(Context c, String id) {
        Entry entry = read(c, id);
        if (entry == null) return;
        PendingIntent operation = alarm(c, entry);
        c.getSystemService(AlarmManager.class).cancel(operation);
        operation.cancel();
        c.getSystemService(NotificationManager.class).cancel(uri(entry).toString(), 0);
        prefs(c).edit().remove(id).apply();
    }

    static void clear(Context c) {
        revision++;
        for (String id : prefs(c).getAll().keySet()) remove(c, id);
    }

    static void restore(Context c) {
        for (String id : prefs(c).getAll().keySet()) {
            Entry entry = read(c, id);
            if (entry.due > System.currentTimeMillis() && entry.owner.equals(Reminders.owner(c)))
                Reminders.scheduleAlarm(c, entry.due, alarm(c, entry));
            else remove(c, id);
        }
    }

    static void refresh(Context context) {
        Context c = context.getApplicationContext();
        long version = ++revision;
        String owner = Reminders.owner(c);
        if (owner.isEmpty()) return;
        AppointmentRepository.getInstance(c).listAppointments("upcoming", null, result -> {
            if (version != revision || !owner.equals(Reminders.owner(c)) || !result.isSuccess()
                    || result.getData() == null) return;
            Set<String> obsolete = new HashSet<>(prefs(c).getAll().keySet());
            for (AppointmentDto a : result.getData()) {
                obsolete.remove(a.id);
                update(c, a);
            }
            for (String id : obsolete) remove(c, id);
        });
    }

    static void deliver(Context c, Intent intent) {
        Uri uri = intent.getData();
        if (uri == null) return;
        Entry entry = read(c, uri.getLastPathSegment());
        if (entry == null || !uri.equals(uri(entry)) || !entry.owner.equals(Reminders.owner(c))
                || intent.getLongExtra("due", 0) != entry.due) return;
        long now = System.currentTimeMillis();
        if (now < entry.due) return;
        prefs(c).edit().remove(entry.id).apply();
        if (now >= entry.due + Duration.ofHours(2).toMillis() || (Build.VERSION.SDK_INT >= 33 &&
                c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)) return;
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Appointments", NotificationManager.IMPORTANCE_HIGH));
        Intent open = new Intent(c, MainActivity.class).setData(uri)
                .putExtra("reminder_owner", entry.owner).putExtra("reminder_date", entry.date)
                .putExtra("appointment_pet", entry.petId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(uri.toString(), 0, new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_schedule_active).setContentTitle(entry.pet + " - appointment reminder")
                .setContentText(entry.clinic + " at " + entry.time).setContentIntent(tap).setAutoCancel(true).build());
    }
}
