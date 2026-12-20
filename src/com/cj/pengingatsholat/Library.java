package com.cj.pengingatsholat;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Perpustakaan hadits/ayat terstruktur ringan: satu catatan kecil per
 * entri (teks, perawi, kitab, nomor, status, tema, tautan sumber).
 * Tidak dibersihkan berkala; makin hari makin lengkap, tercatat di
 * Cadangan .md dan bisa dicari offline. Motivasi AI sebaliknya
 * dibersihkan berkala agar selalu baru.
 * Update lewat AI provider hanya menerima kandidat ber-tautan sumber
 * rujukan (Sunnah.com, Dorar, Lidwa, Shamela, API Quran Kemenag,
 * Quran.com, Tanzil) dan berstatus; yang tidak cocok ditolak.
 * Catatan jujur: aplikasi tidak bisa memastikan AI benar-benar
 * membuka web; validasi domain+kelengkapan adalah pagarnya, dan
 * tautan sumber tampil agar pengguna bisa memeriksa sendiri.
 */
public class Library {
    private static final String[] ALLOWED = {
        "sunnah.com", "dorar.net", "lidwa.com", "shamela.ws",
        "quran-api.kemenag.go.id", "kemenag.go.id", "quran.com", "tanzil.net"};

    public static JSONArray entries(Store s) { return s.getArray("perpustakaan"); }

    /** Cari offline di perpustakaan + hadits terkunci. */
    public static String searchOffline(Store s, String query) {
        String q = query.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        JSONArray a = entries(s);
        for (int i = 0; i < a.length(); i++) {
            JSONObject e = a.optJSONObject(i);
            if (e == null) continue;
            String all = (e.optString("teks") + " " + e.optString("tema") + " "
                    + e.optString("perawi") + " " + e.optString("kitab"))
                    .toLowerCase(Locale.ROOT);
            if (all.contains(q)) sb.append("- ").append(e.optString("teks"))
                    .append(" (").append(e.optString("perawi")).append(", ")
                    .append(e.optString("status")).append(") ")
                    .append(e.optString("sumber")).append("\n");
        }
        String locked = Hadith.searchLocked(q);
        if (locked != null) sb.append(locked);
        return sb.length() == 0 ? null : sb.toString();
    }

    static boolean validCandidate(JSONObject e) {
        String sumber = e.optString("sumber", "").toLowerCase(Locale.ROOT);
        boolean domainOk = false;
        for (String d : ALLOWED) if (sumber.contains(d)) domainOk = true;
        return domainOk
                && e.optString("teks").length() > 10
                && !e.optString("perawi").isEmpty()
                && !e.optString("kitab").isEmpty()
                && !e.optString("status").isEmpty();
    }

    /** Update berkala; panggil dari thread latar. Mengembalikan laporan jujur. */
    public static String update(Context c, Store s, boolean force) {
        long now = System.currentTimeMillis();
        int intervalDays = Math.max(1, s.getInt("update_interval_hari", 7));
        long last = s.getLong("update_terakhir", 0);
        if (!force && now - last < intervalDays * 86400000L) {
            return "Belum waktunya update (interval " + intervalDays + " hari).";
        }
        if (s.providers().length() == 0) {
            s.put("update_status", "Tidak ada provider AI, stok lama tetap dipakai.");
            return s.get("update_status", "");
        }
        try {
            String prompt = "Cari hadits shahih tentang keutamaan sholat lima waktu "
                    + "di Sunnah.com/Lidwa, cek status di Dorar, dan ayat tentang "
                    + "sholat di API Quran Kemenag/Quran.com. Balas HANYA JSON array, "
                    + "tiap entri: {\"teks\":\"...\",\"perawi\":\"HR. ...\","
                    + "\"kitab\":\"...\",\"nomor\":\"...\",\"status\":\"sahih\","
                    + "\"tema\":\"Subuh\",\"sumber\":\"https://sunnah.com/...\"}. "
                    + "Maksimal 5 entri. Yang tidak ditemukan di sumber jangan dikarang. "
                    + "Juga beri motivasi sholat baru singkat dalam entri "
                    + "{\"motivasi\":\"...\",\"tema\":\"Subuh\"} maksimal 5.";
            String reply = AiClient.chat(s, prompt, "");
            int a = reply.indexOf('['), b = reply.lastIndexOf(']');
            if (a < 0 || b <= a) throw new Exception("AI tidak membalas JSON.");
            JSONArray cand = new JSONArray(reply.substring(a, b + 1));
            JSONArray lib = entries(s);
            JSONArray motivasiBaru = new JSONArray();
            int diterima = 0, ditolak = 0;
            for (int i = 0; i < cand.length(); i++) {
                JSONObject e = cand.optJSONObject(i);
                if (e == null) { ditolak++; continue; }
                if (e.has("motivasi")) { motivasiBaru.put(e); continue; }
                if (!validCandidate(e)) { ditolak++; continue; }
                boolean dup = false;
                for (int j = 0; j < lib.length(); j++) {
                    JSONObject o = lib.optJSONObject(j);
                    if (o != null && o.optString("teks").equals(e.optString("teks"))) dup = true;
                }
                if (!dup) {
                    e.put("dicatat", now);
                    lib.put(e); diterima++;
                }
            }
            s.putArray("perpustakaan", lib); // tanpa pembersihan, buku catatan
            if (motivasiBaru.length() > 0) {
                // Motivasi dibersihkan berkala: yang lama diganti yang baru.
                s.putArray("motivasi_ai", motivasiBaru);
            }
            s.putLong("update_terakhir", now);
            String laporan = "Update selesai: " + diterima + " hadits/ayat masuk "
                    + "perpustakaan, " + ditolak + " ditolak tidak lulus verifikasi, "
                    + motivasiBaru.length() + " motivasi baru.";
            s.put("update_status", laporan);
            Backup.schedule(c);
            return laporan;
        } catch (Exception e) {
            String laporan = "Update gagal (" + e.getMessage()
                    + "), stok lama tetap dipakai, tidak ada yang dikarang.";
            s.put("update_status", laporan);
            return laporan;
        }
    }

    /** Cek versi otomatis/manual dari URL JSON/teks yang diatur pengguna. */
    public static final String VERSION_URL =
            "https://raw.githubusercontent.com/museoperator-ok/pengingat_sholat/main/versi.json";
    public static final String APP_VERSION = "1.9";

    public static String checkVersion(Store s) {
        String url = VERSION_URL; // langsung GitHub, tanpa isi alamat manual
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000); conn.setReadTimeout(15000);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line; while ((line = br.readLine()) != null) sb.append(line);
            }
            String body = sb.toString();
            String versi = body;
            String urlUnduh = "";
            try {
                JSONObject jo = new JSONObject(body);
                versi = jo.optString("versionName", jo.optString("versi", body));
                urlUnduh = jo.optString("urlUnduh", "");
            } catch (Exception ignored) {}
            versi = versi.trim();
            s.put("versi_terbaru", versi);
            s.putLong("versi_cek_terakhir", System.currentTimeMillis());
            if (compare(versi, APP_VERSION) > 0) {
                return "Ada versi baru: " + versi + " (sekarang " + APP_VERSION + ")."
                        + (urlUnduh.isEmpty() ? "" : "\nUnduh: " + urlUnduh);
            }
            return "Sudah versi terbaru: " + APP_VERSION
                    + " (terhubung GitHub museoperator-ok/pengingat_sholat).";
        } catch (Exception e) {
            return "Cek versi gagal: " + e.getMessage();
        }
    }

    private static int compare(String a, String b) {
        String[] x = a.replaceAll("[^0-9.]", "").split("\\.");
        String[] y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int xi = i < x.length && !x[i].isEmpty() ? Integer.parseInt(x[i]) : 0;
            int yi = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (xi != yi) return xi - yi;
        }
        return 0;
    }
}
