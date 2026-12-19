package com.cj.pengingatsholat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Klien AI untuk provider OpenAI-compatible dan Anthropic-compatible,
 * dengan routing round robin / fallback / prioritas antar provider
 * yang tersimpan. Panggil dari thread latar.
 */
public class AiClient {

    public static String chat(Store store, String userText) throws Exception {
        return chat(store, userText, "");
    }

    /** Konteks cadangan .md ikut dikirim agar progres sinkron antar model. */
    public static String chat(Store store, String userText, String context) throws Exception {
        JSONArray providers = store.providers();
        if (providers.length() == 0) {
            throw new Exception("Belum ada provider AI. Tambahkan di Pengaturan AI.");
        }
        String routing = store.get("ai_routing", "fallback");
        int start = 0;
        if ("roundrobin".equals(routing)) {
            start = store.getInt("ai_rr_index", 0) % providers.length();
            store.putInt("ai_rr_index", start + 1);
        }
        Exception last = null;
        int tries = "prioritas".equals(routing) ? providers.length() : providers.length();
        for (int t = 0; t < tries; t++) {
            JSONObject p = providers.optJSONObject((start + t) % providers.length());
            if (p == null) continue;
            try {
                return callProvider(p, userText, context);
            } catch (Exception e) {
                last = e;
                if ("prioritas".equals(routing) && t == 0 && providers.length() == 1) break;
            }
        }
        throw last != null ? last : new Exception("Semua provider gagal.");
    }

    /** Uji satu provider (tombol Periksa). Panggil dari thread latar. */
    public static String test(JSONObject p) throws Exception {
        return callProvider(p, "Balas singkat: OK", "");
    }

    private static String systemPrompt(String context) {
        String base = "Kamu asisten di aplikasi Pengingat Sholat. "
                + "Jawab dalam Bahasa Indonesia.\n" + Skills.prompt();
        if (context == null || context.trim().isEmpty()) return base;
        return base + "\n\nBerikut cadangan progres pengguna (jadwal sholat, "
                + "alarm, dan percakapan sebelumnya) agar kamu nyambung "
                + "walau berganti model:\n" + context;
    }

    private static String callProvider(JSONObject p, String userText, String context) throws Exception {
        String type = p.optString("type", "openai");
        String base = p.optString("baseUrl", "").trim();
        String model = p.optString("model", "").trim();
        String apiKey = Crypto.decrypt(p.optString("apiKeyEnc", ""));
        if (base.isEmpty() || model.isEmpty()) {
            throw new Exception("URL dasar atau model ID provider belum diisi.");
        }
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);

        JSONObject body = new JSONObject();
        String url;
        if ("anthropic".equals(type)) {
            url = base + "/messages";
            body.put("model", model);
            body.put("max_tokens", 1024);
            body.put("system", systemPrompt(context));
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "user").put("content", userText));
            body.put("messages", msgs);
        } else {
            url = base + "/chat/completions";
            body.put("model", model);
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content",
                    systemPrompt(context)));
            msgs.put(new JSONObject().put("role", "user").put("content", userText));
            body.put("messages", msgs);
        }

        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        if (!apiKey.isEmpty()) {
            if ("anthropic".equals(type)) {
                conn.setRequestProperty("x-api-key", apiKey);
                conn.setRequestProperty("anthropic-version", "2023-06-01");
            } else {
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            }
        }
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (is != null) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
        }
        if (code < 200 || code >= 300) {
            throw new Exception("Provider membalas HTTP " + code + ": "
                    + sb.substring(0, Math.min(200, sb.length())));
        }
        JSONObject resp = new JSONObject(sb.toString());
        if ("anthropic".equals(type)) {
            JSONArray content = resp.optJSONArray("content");
            if (content != null && content.length() > 0) {
                return content.getJSONObject(0).optString("text", "(kosong)");
            }
            return "(kosong)";
        }
        JSONArray choices = resp.optJSONArray("choices");
        if (choices != null && choices.length() > 0) {
            JSONObject msg = choices.getJSONObject(0).optJSONObject("message");
            if (msg != null) return msg.optString("content", "(kosong)");
        }
        return "(kosong)";
    }
}
