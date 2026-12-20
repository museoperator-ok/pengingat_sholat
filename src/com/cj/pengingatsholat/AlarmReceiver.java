package com.cj.pengingatsholat;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

import org.json.JSONArray;
import java.util.Calendar;
import org.json.JSONObject;

/**
 * Menerima alarm tambahan dan perintah mode senyap.
 * Notifikasi punya tombol "Sudah dibaca" dan "Putar suara", dan
 * dapat diulang tiap jeda tertentu (bawaan 30 detik, sesuai
 * pengaturan per alarm / jadwal sholat) sampai ditandai sudah
 * dibaca, dengan batas maksimum pengulangan.
 */
public class AlarmReceiver extends BroadcastReceiver {
    public static final String CHANNEL = "pengingat_alarm";
    public static final String ACTION_READ = "com.cj.pengingatsholat.SUDAH_DIBACA";
    public static final String ACTION_PLAY = "com.cj.pengingatsholat.PUTAR_SUARA";
    public static final String ACTION_REPEAT = "com.cj.pengingatsholat.ULANG_NOTIF";

    public static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager)
                c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(
                CHANNEL, "Alarm pengingat", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Alarm sholat dan alarm tambahan");
        ch.enableVibration(true);
        nm.createNotificationChannel(ch);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        Store store = new Store(c);
        if (Scheduler.ACTION_SILENT_ON.equals(action)) {
            setDnd(c, true);
            Scheduler.scheduleSilent(c, store);
            return;
        }
        if (Scheduler.ACTION_SILENT_OFF.equals(action)) {
            setDnd(c, false);
            Scheduler.scheduleSilent(c, store);
            return;
        }
        if (ACTION_READ.equals(action)) {
            long msgId = intent.getLongExtra("msg_id", 0);
            int notifId = intent.getIntExtra("notif_id", 0);
            store.markMessageRead(msgId);
            cancelRepeat(c, notifId);
            NotificationManager nm = (NotificationManager)
                    c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(notifId);
            return;
        }
        if (ACTION_PLAY.equals(action)) {
            playSound(c, intent.getStringExtra("ringtone_uri"),
                    intent.getStringExtra("body"), true);
            return;
        }
        if (ACTION_REPEAT.equals(action)) {
            long msgId = intent.getLongExtra("msg_id", 0);
            if (store.isMessageRead(msgId)) return;
            int count = intent.getIntExtra("repeat_count", 1);
            int max = intent.getIntExtra("repeat_max", 10);
            notify(c, intent, store);
            playSound(c, intent.getStringExtra("ringtone_uri"),
                    intent.getStringExtra("body"),
                    intent.getBooleanExtra("speak", true));
            if (count < max) scheduleRepeat(c, intent, count + 1);
            return;
        }
        if (Scheduler.ACTION_PREPARE.equals(action)) {
            new Thread(() -> VoiceEngine.prepare(c)).start();
            return;
        }
        if (Scheduler.ACTION_UPDATE.equals(action)) {
            new Thread(() -> {
                Library.update(c, store, false);
                if (store.getBool("cek_versi_otomatis", true)) Library.checkVersion(store);
                Scheduler.scheduleUpdate(c, store);
            }).start();
            return;
        }
        if (Scheduler.ACTION_AZAN.equals(action)) {
            int idx = Math.max(0, Math.min(4, intent.getIntExtra("prayer_index", 0)));
            PrayerTimes.Result r = PrayerTimes.cached(store);
            Calendar cal = PrayerTimes.prayerCalendar(
                    r.times[idx], PrayerTimes.calibration(store, idx), false);
            String jam = new java.text.SimpleDateFormat("HH.mm", java.util.Locale.US)
                    .format(cal.getTime());
            String message = Hadith.azanMessage(idx, jam);
            long msgId = store.addMessage("Azan " + PrayerTimes.NAMES[idx], message, true);
            Intent payload = new Intent(c, AlarmReceiver.class);
            payload.putExtra("notif_id", 6500 + idx);
            payload.putExtra("msg_id", msgId);
            payload.putExtra("title", "Azan " + PrayerTimes.NAMES[idx]);
            payload.putExtra("body", message);
            payload.putExtra("speak", true);
            payload.putExtra("ringtone_uri", "");
            payload.putExtra("repeat_sec", 30); payload.putExtra("repeat_max", 0);
            notify(c, payload, store);
            playSound(c, "", message, true);
            Scheduler.schedulePrayer(c, store);
            return;
        }
        if (Scheduler.ACTION_PRAYER.equals(action)) {
            int idx = Math.max(0, Math.min(4, intent.getIntExtra("prayer_index", 0)));
            int offset = intent.getIntExtra("offset_min", 5);
            PrayerTimes.Result r = PrayerTimes.cached(store);
            Calendar cal = PrayerTimes.prayerCalendar(
                    r.times[idx], PrayerTimes.calibration(store, idx), false);
            String jam = new java.text.SimpleDateFormat("HH.mm", java.util.Locale.US)
                    .format(cal.getTime());
            boolean urgent = offset <= 5;
            String name = (urgent ? "Alarm " : "Pengingat ") + PrayerTimes.NAMES[idx];
            String message = urgent
                    ? Hadith.alarmMessage(idx, jam)
                    : Hadith.message(store, idx, offset, jam);
            long msgId = store.addMessage(name, message, urgent);
            int k = offset == 30 ? 0 : offset == 20 ? 1 : offset == 10 ? 2 : 3;
            Intent payload = new Intent(c, AlarmReceiver.class);
            payload.putExtra("notif_id", 6000 + idx * 10 + k);
            payload.putExtra("msg_id", msgId);
            payload.putExtra("title", name);
            payload.putExtra("body", message);
            payload.putExtra("speak", urgent);
            payload.putExtra("ringtone_uri", "");
            payload.putExtra("repeat_sec",
                    Math.max(5, store.getInt("ulang_sholat_detik", 30)));
            payload.putExtra("repeat_max",
                    Math.max(0, store.getInt("ulang_sholat_maks", 10)));
            notify(c, payload, store);
            if (urgent) playSound(c, "", message, true);
            if (urgent && store.getBool("ulang_sholat", false)
                    && payload.getIntExtra("repeat_max", 0) > 0) {
                scheduleRepeat(c, payload, 1);
            }
            Scheduler.schedulePrayer(c, store); // hari berikutnya
            return;
        }
        int id = intent.getIntExtra("alarm_id", 0);
        JSONArray alarms = store.alarms();
        JSONObject alarm = null;
        for (int i = 0; i < alarms.length(); i++) {
            JSONObject a = alarms.optJSONObject(i);
            if (a != null && a.optInt("id") == id) { alarm = a; break; }
        }
        if (alarm == null) return;
        String name = alarm.optString("name", "Alarm");
        String message = alarm.optString("message", "");
        boolean speak = alarm.optBoolean("speak", true);
        String ringtone = alarm.optString("ringtone_uri", "");
        long msgId = store.addMessage(name, message, speak);

        Intent payload = new Intent(c, AlarmReceiver.class);
        payload.putExtra("notif_id", id);
        payload.putExtra("msg_id", msgId);
        payload.putExtra("title", name);
        payload.putExtra("body", message);
        payload.putExtra("speak", speak);
        payload.putExtra("ringtone_uri", ringtone);
        int repeatSec = Math.max(5, alarm.optInt("repeat_sec", 30));
        int repeatMax = Math.max(0, alarm.optInt("repeat_max", 10));
        payload.putExtra("repeat_sec", repeatSec);
        payload.putExtra("repeat_max", repeatMax);
        notify(c, payload, store);
        playSound(c, ringtone, message, speak);
        if (alarm.optBoolean("repeat_on", false) && repeatMax > 0) {
            scheduleRepeat(c, payload, 1);
        }
        if (alarm.optBoolean("once", false)) {
            // Sekali bunyi: selesai, pindah riwayat, tidak dijadwalkan lagi.
            try { alarm.put("active", false); alarm.put("done", true); }
            catch (Exception ignored) {}
            store.saveAlarms(alarms);
        } else {
            Scheduler.scheduleAlarm(c, alarm); // jadwalkan kemunculan berikutnya
        }
    }

    private PendingIntent repeatPending(Context c, Intent payload, int count) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION_REPEAT);
        i.putExtras(payload);
        i.putExtra("repeat_count", count);
        int notifId = payload.getIntExtra("notif_id", 0);
        return PendingIntent.getBroadcast(c, 800000 + notifId, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void scheduleRepeat(Context c, Intent payload, int count) {
        int sec = Math.max(5, payload.getIntExtra("repeat_sec", 30));
        long at = System.currentTimeMillis() + sec * 1000L;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = repeatPending(c, payload, count);
        if (Scheduler.canExact(c)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private void cancelRepeat(Context c, int notifId) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(repeatPending(c,
                new Intent().putExtra("notif_id", notifId), 0));
    }

    /** Nada dering berbunyi dulu, lalu pesan dibacakan (di SpeakService). */
    private void playSound(Context c, String ringtoneUri, String body, boolean speak) {
        boolean hasRing = ringtoneUri != null && !ringtoneUri.isEmpty();
        boolean hasText = speak && body != null && !body.isEmpty();
        if (!hasRing && !hasText) return;
        Intent svc = new Intent(c, SpeakService.class);
        if (hasRing) svc.putExtra("ringtone_uri", ringtoneUri);
        if (hasText) svc.putExtra("text", body);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(svc);
        else c.startService(svc);
    }

    private void setDnd(Context c, boolean on) {
        NotificationManager nm = (NotificationManager)
                c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || !nm.isNotificationPolicyAccessGranted()) return;
        nm.setInterruptionFilter(on
                ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                : NotificationManager.INTERRUPTION_FILTER_ALL);
        new Store(c).putBool("senyap_sedang", on);
    }

    private void notify(Context c, Intent payload, Store store) {
        ensureChannel(c);
        int id = payload.getIntExtra("notif_id", 0);
        String title = payload.getStringExtra("title");
        String body = payload.getStringExtra("body");
        Intent open = new Intent(c, MainActivity.class);
        open.putExtra("tab", 2);
        PendingIntent pi = PendingIntent.getActivity(c, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent readIntent = new Intent(c, AlarmReceiver.class).setAction(ACTION_READ);
        readIntent.putExtras(payload);
        PendingIntent readPi = PendingIntent.getBroadcast(c, 810000 + id, readIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent playIntent = new Intent(c, AlarmReceiver.class).setAction(ACTION_PLAY);
        playIntent.putExtras(payload);
        PendingIntent playPi = PendingIntent.getBroadcast(c, 820000 + id, playIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CHANNEL)
                : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(pi)
                .setAutoCancel(false)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(null, "Sudah dibaca", readPi).build())
                .addAction(new Notification.Action.Builder(null, "Putar suara", playPi).build());
        // Notifikasi ringkas (UI B): satu baris + tombol Sudah dibaca.
        String ringtone = payload.getStringExtra("ringtone_uri");
        boolean hasRing = ringtone != null && !ringtone.isEmpty();
        String soundMode = store.get("bunyi_pesan", "nada");
        if (hasRing) {
            // Suara dimainkan SpeakService (nada lalu pesan), notifikasi diam.
            b.setSound(null); b.setDefaults(0);
        } else if ("nada".equals(soundMode)) {
            String uri = store.get("bunyi_nada_uri", "");
            Uri u = uri.isEmpty()
                    ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    : Uri.parse(uri);
            b.setSound(u, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
        } else if ("file".equals(soundMode)) {
            String uri = store.get("bunyi_file_uri", "");
            if (!uri.isEmpty()) b.setSound(Uri.parse(uri));
        }
        if ("getar".equals(soundMode) || store.getBool("getar", true)) {
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) {
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createWaveform(
                            new long[]{0, 400, 200, 400}, -1));
                } else {
                    v.vibrate(new long[]{0, 400, 200, 400}, -1);
                }
            }
        }
        NotificationManager nm = (NotificationManager)
                c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(id, b.build());
    }
}
