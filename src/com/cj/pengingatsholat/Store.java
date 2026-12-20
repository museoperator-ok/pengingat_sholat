package com.cj.pengingatsholat;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Penyimpanan lokal sederhana berbasis SharedPreferences + JSON. */
public class Store {
    private final SharedPreferences sp;
    private final Context appContext;

    public Store(Context c) {
        appContext = c.getApplicationContext();
        sp = c.getSharedPreferences("pengingat", Context.MODE_PRIVATE);
    }

    /** Cadangan .md diperbarui otomatis tiap perubahan (ringan, debounce). */
    private void changed() { Backup.schedule(appContext); }

    public String get(String k, String def) { return sp.getString(k, def); }
    public int getInt(String k, int def) { return sp.getInt(k, def); }
    public boolean getBool(String k, boolean def) { return sp.getBoolean(k, def); }
    public long getLong(String k, long def) { return sp.getLong(k, def); }

    public void put(String k, String v) { sp.edit().putString(k, v).apply();  changed(); }
    public void putInt(String k, int v) { sp.edit().putInt(k, v).apply();  changed(); }
    public void putBool(String k, boolean v) { sp.edit().putBoolean(k, v).apply();  changed(); }
    public void putLong(String k, long v) { sp.edit().putLong(k, v).apply();  changed(); }

    public JSONArray getArray(String k) {
        try { return new JSONArray(sp.getString(k, "[]")); }
        catch (JSONException e) { return new JSONArray(); }
    }

    public void putArray(String k, JSONArray a) { put(k, a.toString()); }

    public JSONArray alarms() { return getArray("alarms"); }
    public void saveAlarms(JSONArray a) { putArray("alarms", a); }

    public JSONArray messages() { return getArray("messages"); }
    public void saveMessages(JSONArray a) { putArray("messages", a); }

    public JSONArray providers() { return getArray("providers"); }
    public void saveProviders(JSONArray a) { putArray("providers", a); }

    public long addMessage(String title, String body) {
        return addMessage(title, body, true);
    }

    public long addMessage(String title, String body, boolean speak) {
        long msgId = System.currentTimeMillis();
        JSONArray a = messages();
        JSONObject m = new JSONObject();
        try {
            m.put("id", msgId);
            m.put("time", System.currentTimeMillis());
            m.put("title", title);
            m.put("body", body);
            m.put("read", false);
            m.put("speak", speak);
        } catch (JSONException ignored) {}
        // Pesan terbaru di depan, simpan maks 200.
        JSONArray out = new JSONArray();
        out.put(m);
        for (int i = 0; i < a.length() && out.length() < 200; i++) {
            out.put(a.opt(i));
        }
        saveMessages(out);
        return msgId;
    }

    public boolean isMessageRead(long id) {
        JSONArray a = messages();
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m != null && m.optLong("id") == id) return m.optBoolean("read", false);
        }
        return true;
    }

    public void markMessageRead(long id) {
        JSONArray a = messages();
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m != null && m.optLong("id") == id) {
                try { m.put("read", true); } catch (JSONException ignored) {}
            }
        }
        saveMessages(a);
        // Pilihan "langsung": pengingat yang baru selesai dibaca
        // dibersihkan saat itu juga (percakapan AI tidak ikut di sini).
        if (getBool("bersih_otomatis", true)
                && "langsung".equals(get("bersih_kapan", "1hari"))) {
            JSONArray out = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject m = a.optJSONObject(i);
                if (m != null && m.optLong("id") != id) out.put(m);
            }
            if (out.length() != a.length()) saveMessages(out);
        }
    }

    // ---------- Pembersihan pesan (tab Pesan + percakapan AI) ----------
    // Pengaturan di Pengaturan AI: bersih_otomatis (sakelar),
    // bersih_scope ("selesai" = pengingat selesai saja, "semua" =
    // pengingat + percakapan AI), bersih_kapan ("langsung", "1hari",
    // "7hari"). Bawaan: otomatis nyala, selesai saja, setelah 1 hari.

    /** Batas waktu pembersihan otomatis menurut pilihan kapan. */
    private long cleanCutoff() {
        String kapan = get("bersih_kapan", "1hari");
        long day = 24L * 60L * 60L * 1000L;
        if ("langsung".equals(kapan)) return System.currentTimeMillis();
        if ("7hari".equals(kapan)) return System.currentTimeMillis() - 7L * day;
        return System.currentTimeMillis() - day;
    }

    /**
     * Inti pembersihan. Pengingat hanya dihapus bila sudah dibaca
     * (sudah berjalan dan selesai), kecuali includeUnread untuk
     * pembersihan manual "semuanya" yang sudah dikonfirmasi pengguna.
     * Percakapan AI hanya dihapus bila includeChat.
     * Mengembalikan jumlah pesan yang dihapus.
     */
    private int cleanMessages(boolean includeChat, boolean includeUnread, long cutoff) {
        int removed = 0;
        JSONArray msgs = messages();
        JSONArray keepMsgs = new JSONArray();
        for (int i = 0; i < msgs.length(); i++) {
            JSONObject m = msgs.optJSONObject(i);
            if (m == null) continue;
            boolean eligible = m.optLong("time") <= cutoff
                    && (includeUnread || m.optBoolean("read", false));
            if (eligible) removed++;
            else keepMsgs.put(m);
        }
        if (keepMsgs.length() != msgs.length()) saveMessages(keepMsgs);

        if (includeChat) {
            JSONArray chat = getArray("chat_ai");
            JSONArray keepChat = new JSONArray();
            for (int i = 0; i < chat.length(); i++) {
                JSONObject c = chat.optJSONObject(i);
                if (c == null) continue;
                if (c.optLong("time") <= cutoff) removed++;
                else keepChat.put(c);
            }
            if (keepChat.length() != chat.length()) {
                putArray("chat_ai", keepChat);
                // Log lama jangan sampai menghidupkan lagi chat yang
                // baru dibersihkan lewat migrasi di MainActivity.
                if (!get("ai_log", "").isEmpty()) put("ai_log", "");
            }
        }
        return removed;
    }

    /** Bersihkan sesuai pengaturan (scope + kapan), tanpa melihat sakelar. */
    public int cleanBySettings() {
        boolean all = "semua".equals(get("bersih_scope", "selesai"));
        return cleanMessages(all, false, cleanCutoff());
    }

    /** Pembersihan otomatis: hanya jalan bila sakelarnya nyala. */
    public int autoCleanMessages() {
        if (!getBool("bersih_otomatis", true)) return 0;
        return cleanBySettings();
    }

    /** Jumlah yang akan terhapus pada pembersihan manual. */
    public int countManualClean(boolean all) {
        int n = 0;
        JSONArray msgs = messages();
        for (int i = 0; i < msgs.length(); i++) {
            JSONObject m = msgs.optJSONObject(i);
            if (m != null && (all || m.optBoolean("read", false))) n++;
        }
        if (all) n += getArray("chat_ai").length();
        return n;
    }

    /**
     * Pembersihan manual dari tombol Bersihkan di tab Pesan:
     * all=false hanya pengingat yang sudah selesai dibaca,
     * all=true semuanya termasuk pengingat belum dibaca dan
     * percakapan AI. Selalu setelah konfirmasi pengguna.
     */
    public int manualCleanMessages(boolean all) {
        return cleanMessages(all, all, Long.MAX_VALUE);
    }

    public int nextId(String counterKey) {
        int v = getInt(counterKey, 1000) + 1;
        putInt(counterKey, v);
        return v;
    }
}
