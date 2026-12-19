package com.cj.pengingatsholat;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Cadangan sangat ringan: satu file .md di penyimpanan internal.
 * Bagian atas Markdown terbaca manusia dan AI (progres percakapan
 * ikut menjadi konteks model mana pun), bagian bawah blok data
 * terstruktur JSON untuk pemulihan akurat. Tanpa library tambahan,
 * tanpa nama merek pihak ketiga. Rahasia (kata sandi, kunci API,
 * kunci enkripsi) TIDAK pernah ditulis ke file cadangan.
 */
public class Backup {
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable pending;
    private static final String MARKER = "<!-- data-terstruktur-pengingat-sholat -->";

    private static final String[] SETTING_KEYS = {
            "tema", "font_ukuran", "bunyi_pesan", "bunyi_teks", "getar",
            "tts_rate", "senyap_aktif", "senyap_mulai", "senyap_selesai",
            "ai_routing", "ai_dibacakan", "ai_konfirmasi", "suara_bahasa",
            "ulang_sholat", "ulang_sholat_detik", "ulang_sholat_maks",
            "cadangan_nama", "prayer_cache", "gps_offset_ms", "versi_url",
            "update_status", "versi_terbaru"};

    public static String fileName(Store store) {
        String n = store.get("cadangan_nama", "pengingat-sholat.md").trim();
        n = n.replaceAll("[\\\\/:*?\"<>|]", "-");
        if (n.isEmpty()) n = "pengingat-sholat.md";
        if (!n.toLowerCase(Locale.ROOT).endsWith(".md")) n = n + ".md";
        return n;
    }

    public static File file(Context c, Store store) {
        return new File(c.getFilesDir(), fileName(store));
    }

    /** Jadwalkan penulisan otomatis (debounce ringan) tiap perubahan. */
    public static void schedule(final Context c) {
        if (pending != null) HANDLER.removeCallbacks(pending);
        final Context app = c.getApplicationContext();
        pending = () -> {
            try { write(app, new Store(app)); } catch (Exception ignored) {}
        };
        HANDLER.postDelayed(pending, 900);
    }

    public static synchronized File write(Context c, Store store) throws Exception {
        File f = file(c, store);
        try (FileOutputStream os = new FileOutputStream(f)) {
            os.write(content(store).getBytes(StandardCharsets.UTF_8));
        }
        return f;
    }

    public static String content(Store store) throws Exception {
        StringBuilder sb = new StringBuilder();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());
        sb.append("# Cadangan Pengingat Sholat\n\n");
        sb.append("Diperbarui: ").append(now).append("\n\n");

        PrayerTimes.Result r = PrayerTimes.cached(store);
        sb.append("## Jadwal Sholat (Tanjungpandan)\n\n");
        for (int i = 0; i < 5; i++) {
            sb.append("- ").append(PrayerTimes.NAMES[i]).append(": ")
                    .append(r.times[i]).append("\n");
        }
        sb.append("\n## Alarm Tambahan\n\n");
        JSONArray alarms = store.alarms();
        if (alarms.length() == 0) sb.append("- (belum ada)\n");
        for (int i = 0; i < alarms.length(); i++) {
            JSONObject a = alarms.optJSONObject(i);
            if (a == null) continue;
            sb.append("- ").append(String.format(Locale.US, "%02d.%02d",
                            a.optInt("hour"), a.optInt("minute")))
                    .append(" ").append(a.optString("name", "Alarm"))
                    .append(a.optBoolean("active", true) ? "" : " (nonaktif)")
                    .append(": ").append(a.optString("message", "")).append("\n");
        }

        sb.append("\n## Perpustakaan Hadits dan Ayat (terstruktur, dicari offline)\n\n");
        JSONArray lib = store.getArray("perpustakaan");
        if (lib.length() == 0) sb.append("- (belum ada tambahan, hadits terkunci di aplikasi)\n");
        for (int i = 0; i < lib.length(); i++) {
            JSONObject e = lib.optJSONObject(i);
            if (e == null) continue;
            sb.append("- [").append(e.optString("tema")).append("] ")
                    .append(e.optString("teks")).append(" (")
                    .append(e.optString("perawi")).append(", ")
                    .append(e.optString("kitab")).append(" ")
                    .append(e.optString("nomor")).append(", ")
                    .append(e.optString("status")).append(") ")
                    .append(e.optString("sumber")).append("\n");
        }
        sb.append("\n## Skill AI\n\n");
        for (String[] sk : Skills.LIST) {
            sb.append("- **").append(sk[0]).append(":** ").append(sk[1]).append("\n");
        }
        sb.append("\n## Progres Percakapan AI\n\n");
        JSONArray chat = store.getArray("chat_ai");
        if (chat.length() == 0) sb.append("(belum ada percakapan)\n");
        for (int i = 0; i < chat.length(); i++) {
            JSONObject m = chat.optJSONObject(i);
            if (m == null) continue;
            sb.append("- **").append("user".equals(m.optString("role")) ? "Saya" : "AI")
                    .append(":** ").append(m.optString("text", "").replace("\n", " "))
                    .append("\n");
        }

        sb.append("\n## Riwayat Pengingat\n\n");
        JSONArray msgs = store.messages();
        if (msgs.length() == 0) sb.append("- (belum ada)\n");
        for (int i = 0; i < Math.min(msgs.length(), 50); i++) {
            JSONObject m = msgs.optJSONObject(i);
            if (m == null) continue;
            sb.append("- ").append(m.optString("title", ""))
                    .append(": ").append(m.optString("body", "")).append("\n");
        }

        sb.append("\n").append(MARKER).append("\n```json\n");
        sb.append(structured(store).toString()).append("\n```\n");
        return sb.toString();
    }

    private static JSONObject structured(Store store) throws Exception {
        JSONObject data = new JSONObject();
        data.put("versi", 1);
        data.put("alarms", store.alarms());
        data.put("chat_ai", store.getArray("chat_ai"));
        data.put("messages", store.messages());
        data.put("perpustakaan", store.getArray("perpustakaan"));
        data.put("motivasi_ai", store.getArray("motivasi_ai"));
        JSONObject settings = new JSONObject();
        for (String k : SETTING_KEYS) {
            String v = store.get(k, null);
            if (v != null) settings.put(k, v);
            // Nilai boolean/int disimpan terpisah di SharedPreferences;
            // tangkap lewat penanda tipe sederhana di bawah.
        }
        // Simpan tipe asli untuk kunci yang dikenal.
        settings.put("__int_tema", store.getInt("tema", 1));
        settings.put("__int_font_ukuran", store.getInt("font_ukuran", 0));
        settings.put("__int_tts_rate", store.getInt("tts_rate", 100));
        settings.put("__int_senyap_mulai", store.getInt("senyap_mulai", 5));
        settings.put("__int_senyap_selesai", store.getInt("senyap_selesai", 15));
        settings.put("__int_ulang_sholat_detik", store.getInt("ulang_sholat_detik", 30));
        settings.put("__int_ulang_sholat_maks", store.getInt("ulang_sholat_maks", 10));
        for (int i = 0; i < 5; i++) {
            settings.put("__int_kalibrasi_" + i, store.getInt("kalibrasi_" + i, 0));
            settings.put("__bool_senyap_sholat_" + i, store.getBool("senyap_sholat_" + i, true));
        }
        settings.put("__bool_getar", store.getBool("getar", true));
        settings.put("__bool_senyap_aktif", store.getBool("senyap_aktif", false));
        settings.put("__bool_ai_dibacakan", store.getBool("ai_dibacakan", false));
        settings.put("__bool_ai_konfirmasi", store.getBool("ai_konfirmasi", true));
        settings.put("__bool_ulang_sholat", store.getBool("ulang_sholat", false));
        settings.put("__bool_pengingat_lokal", store.getBool("pengingat_lokal", true));
        settings.put("__int_suara_pilihan", store.getInt("suara_pilihan", 5));
        settings.put("__int_update_interval_hari", store.getInt("update_interval_hari", 7));
        settings.put("__int_asisten_ukuran", store.getInt("asisten_ukuran", 56));
        settings.put("__int_chip_berikutnya", store.getInt("chip_berikutnya", 0));
        settings.put("__int_header_gaya", store.getInt("header_gaya", 0));
        settings.put("__bool_alarm_azan", store.getBool("alarm_azan", true));
        settings.put("__bool_asisten_tampil", store.getBool("asisten_tampil", true));
        settings.put("__bool_cek_versi_otomatis", store.getBool("cek_versi_otomatis", true));
        settings.put("__long_gps_offset_ms", store.getLong("gps_offset_ms", Long.MIN_VALUE));
        data.put("settings", settings);
        // Provider tanpa kunci API (rahasia tidak ikut cadangan).
        JSONArray providers = new JSONArray();
        JSONArray src = store.providers();
        for (int i = 0; i < src.length(); i++) {
            JSONObject p = src.optJSONObject(i);
            if (p == null) continue;
            JSONObject q = new JSONObject(p.toString());
            q.remove("apiKeyEnc");
            providers.put(q);
        }
        data.put("providers", providers);
        return data;
    }

    /** Konteks ringkas untuk model AI mana pun (sinkron antar model). */
    public static String context(Store store) {
        try {
            String c = content(store);
            int cut = c.indexOf(MARKER);
            if (cut > 0) c = c.substring(0, cut);
            if (c.length() > 6000) c = c.substring(c.length() - 6000);
            return c;
        } catch (Exception e) {
            return "";
        }
    }

    /** Pulihkan dari isi file .md. Mengembalikan ringkasan. */
    public static String restore(Context c, Store store, String text) throws Exception {
        int start = text.indexOf("```json");
        int end = text.lastIndexOf("```");
        if (start < 0 || end <= start) {
            throw new Exception("Blok data terstruktur tidak ditemukan di file .md.");
        }
        String json = text.substring(start + 7, end).trim();
        JSONObject data = new JSONObject(json);
        JSONArray alarms = data.optJSONArray("alarms");
        if (alarms != null) store.saveAlarms(alarms);
        JSONArray chat = data.optJSONArray("chat_ai");
        if (chat != null) store.putArray("chat_ai", chat);
        JSONArray msgs = data.optJSONArray("messages");
        if (msgs != null) store.saveMessages(msgs);
        JSONObject s = data.optJSONObject("settings");
        if (s != null) {
            for (String k : SETTING_KEYS) {
                if (s.has(k) && !k.startsWith("__")) store.put(k, s.optString(k));
            }
            store.putInt("tema", s.optInt("__int_tema", store.getInt("tema", 1)));
            store.putInt("font_ukuran", s.optInt("__int_font_ukuran", 0));
            store.putInt("tts_rate", s.optInt("__int_tts_rate", 100));
            store.putInt("senyap_mulai", s.optInt("__int_senyap_mulai", 5));
            store.putInt("senyap_selesai", s.optInt("__int_senyap_selesai", 15));
            store.putInt("ulang_sholat_detik", s.optInt("__int_ulang_sholat_detik", 30));
            store.putInt("ulang_sholat_maks", s.optInt("__int_ulang_sholat_maks", 10));
            for (int i = 0; i < 5; i++) {
                store.putInt("kalibrasi_" + i, s.optInt("__int_kalibrasi_" + i, 0));
                store.putBool("senyap_sholat_" + i,
                        s.optBoolean("__bool_senyap_sholat_" + i, true));
            }
            store.putBool("getar", s.optBoolean("__bool_getar", true));
            store.putBool("senyap_aktif", s.optBoolean("__bool_senyap_aktif", false));
            store.putBool("ai_dibacakan", s.optBoolean("__bool_ai_dibacakan", false));
            store.putBool("ai_konfirmasi", s.optBoolean("__bool_ai_konfirmasi", true));
            store.putBool("ulang_sholat", s.optBoolean("__bool_ulang_sholat", false));
            store.putBool("pengingat_lokal", s.optBoolean("__bool_pengingat_lokal", true));
            store.putInt("suara_pilihan", s.optInt("__int_suara_pilihan", 5));
            store.putInt("update_interval_hari", s.optInt("__int_update_interval_hari", 7));
            store.putInt("asisten_ukuran", s.optInt("__int_asisten_ukuran", 56));
            store.putInt("chip_berikutnya", s.optInt("__int_chip_berikutnya", 0));
            store.putInt("header_gaya", s.optInt("__int_header_gaya", 0));
            store.putBool("alarm_azan", s.optBoolean("__bool_alarm_azan", true));
            store.putBool("asisten_tampil", s.optBoolean("__bool_asisten_tampil", true));
            store.putBool("cek_versi_otomatis", s.optBoolean("__bool_cek_versi_otomatis", true));
        }
        JSONArray lib = data.optJSONArray("perpustakaan");
        if (lib != null) store.putArray("perpustakaan", lib);
        JSONArray mot = data.optJSONArray("motivasi_ai");
        if (mot != null) store.putArray("motivasi_ai", mot);
        JSONArray providers = data.optJSONArray("providers");
        if (providers != null) {
            // Pertahankan kunci API yang sudah ada di HP ini.
            JSONArray existing = store.providers();
            for (int i = 0; i < providers.length(); i++) {
                JSONObject p = providers.optJSONObject(i);
                if (p == null) continue;
                for (int j = 0; j < existing.length(); j++) {
                    JSONObject e = existing.optJSONObject(j);
                    if (e != null && e.optInt("id") == p.optInt("id")
                            && e.has("apiKeyEnc")) {
                        p.put("apiKeyEnc", e.optString("apiKeyEnc"));
                    }
                }
            }
            store.saveProviders(providers);
        }
        Scheduler.scheduleAll(c);
        write(c, store);
        return "Cadangan dipulihkan: " + (alarms != null ? alarms.length() : 0)
                + " alarm, " + (chat != null ? chat.length() : 0) + " percakapan AI.";
    }
}
