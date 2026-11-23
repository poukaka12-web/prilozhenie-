package lv.porcija.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/** Daily reminders: shows the notification and schedules the next one; restores alarms after a reboot or an app update. */
public class ReminderReceiver extends BroadcastReceiver {

    static final String PREFS = "porcija";
    static final String KEY = "reminders";
    static final String CHANNEL = "reminders";
    static final int MAX_IDS = 20;

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            scheduleAll(ctx);
            return;
        }
        int id = intent.getIntExtra("id", 0);
        JSONObject r = find(ctx, id);
        if (r == null || !r.optBoolean("on", false)) return;
        show(ctx, id, r.optString("title", "Karyaunt"), r.optString("text", ""));
        schedule(ctx, r); // next day
    }

    static void save(Context ctx, String json) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json).apply();
        scheduleAll(ctx);
    }

    static JSONArray load(Context ctx) {
        try {
            return new JSONArray(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static JSONObject find(Context ctx, int id) {
        JSONArray a = load(ctx);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optInt("id") == id) return o;
        }
        return null;
    }

    static void scheduleAll(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        for (int id = 1; id <= MAX_IDS; id++) am.cancel(pending(ctx, id));
        JSONArray a = load(ctx);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optBoolean("on", false)) schedule(ctx, o);
        }
    }

    static void schedule(Context ctx, JSONObject r) {
        int id = r.optInt("id");
        if (id < 1 || id > MAX_IDS) return;
        String[] hm = r.optString("time", "09:00").split(":");
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, parse(hm, 0, 9));
        c.set(Calendar.MINUTE, parse(hm, 1, 0));
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= System.currentTimeMillis() + 1000) c.add(Calendar.DAY_OF_YEAR, 1);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pending(ctx, id));
    }

    private static int parse(String[] a, int i, int def) {
        try { return Integer.parseInt(a[i].trim()); } catch (Exception e) { return def; }
    }

    private static PendingIntent pending(Context ctx, int id) {
        Intent i = new Intent(ctx, ReminderReceiver.class);
        i.putExtra("id", id);
        return PendingIntent.getBroadcast(ctx, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void show(Context ctx, int id, String title, String text) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Напоминания", NotificationManager.IMPORTANCE_DEFAULT));
        }
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 100 + id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(title)
                .setContentText(text)
                .setColor(0xFF0F766E)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        try { nm.notify(1000 + id, n); } catch (SecurityException ignored) { }
    }
}
