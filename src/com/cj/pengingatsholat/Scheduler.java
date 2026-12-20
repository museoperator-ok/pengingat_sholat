package com.cj.pengingatsholat;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/** Penjadwalan alarm tambahan dan mode senyap otomatis. */
public class Scheduler {
    public static final String ACTION_ALARM = "com.cj.pengingatsholat.ALARM";
    public static final String ACTION_SILENT_ON = "com.cj.pengingatsholat.SILENT_ON";
    public static final String ACTION_SILENT_OFF = "com.cj.pengingatsholat.SILENT_OFF";
    public static final String ACTION_PRAYER = "com.cj.pengingatsholat.SHOLAT";
    public static final String ACTION_AZAN = "com.cj.pengingatsholat.AZAN";
    public static final String ACTION_PREPARE = "com.cj.pengingatsholat.SIAPKAN_SUARA";
    public static final String ACTION_UPDATE = "com.cj.pengingatsholat.UPDATE_BERKALA";
    private static final int SILENT_BASE = 900000;

    public static boolean canExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    private static void setExact(Context c, long at, PendingIntent pi) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        if (canExact(c)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    /** Hitung kemunculan berikutnya alarm (hari 1=Senin .. 7=Minggu). */
    public static long nextOccurrence(JSONObject alarm) {
        if (alarm.optBoolean("once", false)) {
            long at = alarm.optLong("once_at", 0);
            return at > System.currentTimeMillis() ? at : -1;
        }
        int hour = alarm.optInt("hour", 6);
        int minute = alarm.optInt("minute", 0);
        JSONArray days = alarm.optJSONArray("days");
        Calendar now = Calendar.getInstance();
        for (int add = 0; add < 8; add++) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_YEAR, add);
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            if (c.getTimeInMillis() <= now.getTimeInMillis()) continue;
            int dow = c.get(Calendar.DAY_OF_WEEK); // 1=Minggu..7=Sabtu
            int iso = dow == Calendar.SUNDAY ? 7 : dow - 1;
            if (days == null || days.length() == 0) return c.getTimeInMillis();
            for (int i = 0; i < days.length(); i++) {
                if (days.optInt(i) == iso) return c.getTimeInMillis();
            }
        }
        return -1;
    }

    public static void scheduleAlarm(Context c, JSONObject alarm) {
        int id = alarm.optInt("id", 0);
        Intent intent = new Intent(c, AlarmReceiver.class).setAction(ACTION_ALARM);
        intent.putExtra("alarm_id", id);
        PendingIntent pi = PendingIntent.getBroadcast(c, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pi);
        if (!alarm.optBoolean("active", true)) return;
        long at = nextOccurrence(alarm);
        if (at > 0) setExact(c, at, pi);
    }

    public static void scheduleAll(Context c) {
        Store store = new Store(c);
        JSONArray alarms = store.alarms();
        for (int i = 0; i < alarms.length(); i++) {
            JSONObject a = alarms.optJSONObject(i);
            if (a != null) scheduleAlarm(c, a);
        }
        scheduleSilent(c, store);
        schedulePrayer(c, store);
        scheduleUpdate(c, store);
    }

    public static final int[] PRAYER_OFFSETS = {30, 20, 10, 5};

    /**
     * Pengingat sholat lokal -30/-20/-10 (motivasi/hadits) dan
     * -5 (alarm dibacakan), dari jadwal + kalibrasi. Exact alarm,
     * dijadwalkan ulang tiap berbunyi, saat boot, dan saat aplikasi
     * dibuka. Bawaan aktif (dasar cukup lokal); matikan sakelar
     * pengingat_lokal bila server juga mengirim supaya tidak dobel.
     */
    public static void schedulePrayer(Context c, Store store) {
        PrayerTimes.Result r = PrayerTimes.cached(store);
        boolean enabled = store.getBool("pengingat_lokal", true);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        for (int i = 0; i < 5; i++) {
            // Bersihkan jadwal lama v1.5 (satu notifikasi per sholat).
            Intent old = new Intent(c, AlarmReceiver.class).setAction(ACTION_PRAYER);
            old.putExtra("prayer_index", i);
            if (am != null) am.cancel(PendingIntent.getBroadcast(c, 600000 + i, old,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            for (int k = 0; k < PRAYER_OFFSETS.length; k++) {
                Intent intent = new Intent(c, AlarmReceiver.class).setAction(ACTION_PRAYER);
                intent.putExtra("prayer_index", i);
                intent.putExtra("offset_min", PRAYER_OFFSETS[k]);
                PendingIntent pi = PendingIntent.getBroadcast(c, 610000 + i * 10 + k, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                if (am != null) am.cancel(pi);
                if (!enabled) continue;
                Calendar cal = PrayerTimes.prayerCalendar(
                        r.times[i], PrayerTimes.calibration(store, i), true);
                cal.add(Calendar.MINUTE, -PRAYER_OFFSETS[k]);
                if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
                    cal.add(Calendar.DAY_OF_YEAR, 1);
                }
                setExact(c, cal.getTimeInMillis(), pi);
                // Siapkan suara 2 menit sebelum pengingat agar delay kecil.
                Intent prep = new Intent(c, AlarmReceiver.class).setAction(ACTION_PREPARE);
                prep.putExtra("prayer_index", i); prep.putExtra("offset_min", PRAYER_OFFSETS[k]);
                PendingIntent ppi = PendingIntent.getBroadcast(c, 630000 + i * 10 + k, prep,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                if (am != null) am.cancel(ppi);
                long prepAt = cal.getTimeInMillis() - 120000L;
                if (enabled && prepAt > System.currentTimeMillis()) setExact(c, prepAt, ppi);
            }
            // Alarm azan pas waktu sholat tiba.
            Intent azan = new Intent(c, AlarmReceiver.class).setAction(ACTION_AZAN);
            azan.putExtra("prayer_index", i);
            PendingIntent api = PendingIntent.getBroadcast(c, 640000 + i, azan,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            if (am != null) am.cancel(api);
            if (enabled && store.getBool("alarm_azan", true)) {
                Calendar ac = PrayerTimes.prayerCalendar(
                        r.times[i], PrayerTimes.calibration(store, i), true);
                setExact(c, ac.getTimeInMillis(), api);
            }
        }
    }

    /** Cek update hadits/motivasi/versi berkala (harian, interval di pengaturan). */
    public static void scheduleUpdate(Context c, Store store) {
        Intent intent = new Intent(c, AlarmReceiver.class).setAction(ACTION_UPDATE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 620000, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pi);
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.add(java.util.Calendar.DAY_OF_YEAR, 1);
        cal.set(java.util.Calendar.HOUR_OF_DAY, 3);
        cal.set(java.util.Calendar.MINUTE, 0); cal.set(java.util.Calendar.SECOND, 0);
        setExact(c, cal.getTimeInMillis(), pi);
    }

    /** Mode senyap: mulai +X menit, selesai +Y menit dari sholat terkalibrasi. */
    public static void scheduleSilent(Context c, Store store) {
        PrayerTimes.Result r = PrayerTimes.cached(store);
        boolean enabled = store.getBool("senyap_aktif", false);
        int startMin = store.getInt("senyap_mulai", 5);
        int endMin = store.getInt("senyap_selesai", 15);
        for (int i = 0; i < 5; i++) {
            boolean perPrayer = store.getBool("senyap_sholat_" + i, true);
            for (int kind = 0; kind < 2; kind++) {
                Intent intent = new Intent(c, AlarmReceiver.class)
                        .setAction(kind == 0 ? ACTION_SILENT_ON : ACTION_SILENT_OFF);
                intent.putExtra("prayer_index", i);
                int req = SILENT_BASE + i * 2 + kind;
                PendingIntent pi = PendingIntent.getBroadcast(c, req, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                if (am != null) am.cancel(pi);
                if (!enabled || !perPrayer) continue;
                Calendar cal = PrayerTimes.prayerCalendar(
                        r.times[i], PrayerTimes.calibration(store, i), false);
                cal.add(Calendar.MINUTE, kind == 0 ? startMin : endMin);
                if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
                    cal.add(Calendar.DAY_OF_YEAR, 1);
                }
                setExact(c, cal.getTimeInMillis(), pi);
            }
        }
    }
}
