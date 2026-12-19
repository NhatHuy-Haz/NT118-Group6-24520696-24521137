package com.example.nt118_group6_24520696_24521137.feature.schedule;

import com.example.nt118_group6_24520696_24521137.MainActivity;
import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.feature.appointment.AppointmentReminders;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import com.example.nt118_group6_24520696_24521137.data.DateUtils;
import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskDto;
import com.google.gson.Gson;
import java.time.*;
import java.util.*;

public class Reminders extends BroadcastReceiver {
    private static final String FIRE = "pettie.task.DUE";
    private static final String CHANNEL = "scheduled_tasks";
    private static final Gson gson = new Gson();

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("task_reminders", Context.MODE_PRIVATE);
    }

    public static String owner(Context c) {
        SessionManager session = new SessionManager(c);
        return session.isLoggedIn() && session.getUser() != null ? session.getUser().getId() : "";
    }

    private static TaskDto read(Context c, String id) {
        return gson.fromJson(prefs(c).getString(id, null), TaskDto.class);
    }

    private static PendingIntent alarm(Context c, String id, long due) {
        Uri uri = new Uri.Builder().scheme("pettie").authority("task").appendPath(owner(c)).appendPath(id).build();
        Intent intent = new Intent(c, Reminders.class).setAction(FIRE).setData(uri).putExtra("due", due);
        return PendingIntent.getBroadcast(c, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void remove(Context c, String id) {
        c.getSystemService(AlarmManager.class).cancel(alarm(c, id, 0));
        prefs(c).edit().remove(id).apply();
    }

    public static void clear(Context c) {
        AppointmentReminders.clear(c);
        for (String id : prefs(c).getAll().keySet()) remove(c, id);
        c.getSystemService(NotificationManager.class).cancelAll();
    }

    public static void save(Context c, TaskDto task) {
        TaskDto previous = read(c, task.id);
        if (previous != null) task.completed_dates = previous.completed_dates;
        store(c, task);
    }

    private static void store(Context c, TaskDto task) {
        prefs(c).edit().putString(task.id, gson.toJson(task)).apply();
        schedule(c, task);
    }

    public static void complete(Context c, String id, String date, boolean complete) {
        TaskDto task = read(c, id);
        if (task == null) return;
        if (task.completed_dates == null) task.completed_dates = new ArrayList<>();
        task.completed_dates.remove(date);
        if (complete) task.completed_dates.add(date);
        store(c, task);
    }

    public static void replace(Context c, List<TaskDto> tasks) {
        Set<String> obsolete = new HashSet<>(prefs(c).getAll().keySet());
        for (TaskDto task : tasks) {
            obsolete.remove(task.id);
            store(c, task);
        }
        for (String id : obsolete) remove(c, id);
    }

    static long next(TaskDto task, Instant now) {
        ZoneId zone = DateUtils.getUserZone();
        LocalDate start = DateUtils.parse(task.start_date);
        LocalDate end = DateUtils.parse(task.repeat_until);
        if (start == null || task.task_time == null) return 0;
        LocalTime time;
        try { time = LocalTime.parse(task.task_time); }
        catch (DateTimeException invalidTime) { return 0; }
        LocalDate date = now.atZone(zone).toLocalDate();
        if (date.isBefore(start)) date = start;
        while (end == null || !date.isAfter(end)) {
            boolean occurs;
            switch (String.valueOf(task.repeat_type)) {
                case "once":
                    if (!date.equals(start)) return 0;
                    occurs = true;
                    break;
                case "daily": occurs = true; break;
                case "weekly": occurs = date.getDayOfWeek() == start.getDayOfWeek(); break;
                case "monthly": occurs = date.getDayOfMonth() == start.getDayOfMonth(); break;
                default: return 0;
            }
            Instant due = date.atTime(time).atZone(zone).toInstant();
            if (occurs && due.isAfter(now) && (task.completed_dates == null ||
                    !task.completed_dates.contains(date.toString()))) return due.toEpochMilli();
            date = date.plusDays(1);
        }
        return 0;
    }

    private static void schedule(Context c, TaskDto task) {
        AlarmManager manager = c.getSystemService(AlarmManager.class);
        long due = next(task, Instant.now());
        PendingIntent operation = alarm(c, task.id, due);
        if (due == 0) {
            manager.cancel(operation);
            return;
        }
        setAlarm(manager, due, operation);
    }

    public static void setAlarm(AlarmManager manager, long due, PendingIntent operation) {
        if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, operation);
                return;
            } catch (SecurityException revoked) {
                // Access changed after the check.
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, operation);
    }

    @Override public void onReceive(Context c, Intent intent) {
        if (owner(c).isEmpty()) return;
        if (AppointmentReminders.FIRE.equals(intent.getAction())) {
            AppointmentReminders.fire(c, intent);
            return;
        }
        if (!FIRE.equals(intent.getAction())) {
            AppointmentReminders.restore(c);
            for (String id : prefs(c).getAll().keySet()) schedule(c, read(c, id));
            return;
        }
        Uri uri = intent.getData();
        if (uri == null || !owner(c).equals(uri.getPathSegments().get(0))) return;
        TaskDto task = read(c, uri.getLastPathSegment());
        long due = intent.getLongExtra("due", 0);
        if (task == null || due <= 0 || due > System.currentTimeMillis() ||
                next(task, Instant.ofEpochMilli(due - 1)) != due) return;
        String date = Instant.ofEpochMilli(due).atZone(DateUtils.getUserZone()).toLocalDate().toString();
        if (date.equals(DateUtils.todayApi()) && (Build.VERSION.SDK_INT < 33 ||
                c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) {
            NotificationManager notifications = c.getSystemService(NotificationManager.class);
            notifications.createNotificationChannel(new NotificationChannel(CHANNEL, "Task reminders", NotificationManager.IMPORTANCE_HIGH));
            Intent open = new Intent(c, MainActivity.class).setData(uri.buildUpon().appendPath(date).build())
                    .putExtra("reminder_task", task.id).putExtra("reminder_owner", owner(c)).putExtra("reminder_date", date)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent tap = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            notifications.notify(uri.toString() + date, 0, new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(R.drawable.ic_schedule_active).setContentTitle(task.title)
                    .setContentText(task.getPetNames()).setContentIntent(tap).setAutoCancel(true).build());
        }
        schedule(c, task);
    }
}
