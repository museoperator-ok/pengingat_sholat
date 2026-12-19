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
    }

    public int nextId(String counterKey) {
        int v = getInt(counterKey, 1000) + 1;
        putInt(counterKey, v);
        return v;
    }
}
