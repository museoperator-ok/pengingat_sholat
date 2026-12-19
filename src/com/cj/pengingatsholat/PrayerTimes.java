package com.cj.pengingatsholat;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Jadwal sholat Tanjungpandan dari Aladhan (koordinat, metode 20 =
 * Kementerian Agama RI), dengan cache harian dan jam perkiraan
 * sebagai cadangan terakhir bila belum pernah online.
 */
public class PrayerTimes {
    public static final String[] NAMES = {"Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya"};
    private static final String[] KEYS = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};
    // Jam perkiraan Tanjungpandan, hanya dipakai sebelum cache pertama terisi.
    private static final String[] FALLBACK = {"04:13", "11:46", "15:13", "17:54", "19:10"};

    /** Hasil: times[5] format HH:mm, source = "online" / "cache" / "perkiraan". */
    public static class Result {
        public String[] times;
        public String source;
        public String dateLabel;
    }

    public static String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static Result cached(Store store) {
        Result r = new Result();
        r.times = FALLBACK.clone();
        r.source = "perkiraan";
        r.dateLabel = todayKey();
        String raw = store.get("prayer_cache", "");
        if (!raw.isEmpty()) {
            try {
                JSONObject o = new JSONObject(raw);
                r.dateLabel = o.optString("date", todayKey());
                for (int i = 0; i < 5; i++) {
                    String t = o.optString(KEYS[i], "");
                    if (t.length() >= 5) r.times[i] = t.substring(0, 5);
                }
                r.source = r.dateLabel.equals(todayKey()) ? "cache" : "cache lama";
            } catch (Exception ignored) {}
        }
        return r;
    }

    /** Ambil dari internet (panggil dari thread latar), simpan cache. */
    public static Result fetch(Store store) throws Exception {
        String tanggal = new SimpleDateFormat("dd-MM-yyyy", Locale.US).format(new Date());
        String url = "https://api.aladhan.com/v1/timings/" + tanggal
                + "?latitude=-2.7333&longitude=107.6333&method=20";
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("User-Agent", "PengingatSholat/1.0");
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        }
        JSONObject timings = new JSONObject(sb.toString())
                .getJSONObject("data").getJSONObject("timings");
        JSONObject cache = new JSONObject();
        cache.put("date", todayKey());
        Result r = new Result();
        r.times = new String[5];
        r.source = "online";
        r.dateLabel = todayKey();
        for (int i = 0; i < 5; i++) {
            String t = timings.getString(KEYS[i]).substring(0, 5);
            r.times[i] = t;
            cache.put(KEYS[i], t);
        }
        store.put("prayer_cache", cache.toString());
        return r;
    }

    /** Waktu sholat ke-i hari ini (atau besok bila sudah lewat) + kalibrasi detik. */
    public static Calendar prayerCalendar(String hhmm, int calibrationSec, boolean tomorrowIfPast) {
        String[] p = hhmm.split(":");
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(p[0]));
        c.set(Calendar.MINUTE, Integer.parseInt(p[1]));
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.SECOND, calibrationSec);
        if (tomorrowIfPast && c.getTimeInMillis() <= System.currentTimeMillis()) {
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        return c;
    }

    public static int calibration(Store store, int index) {
        return store.getInt("kalibrasi_" + index, 0);
    }
}
