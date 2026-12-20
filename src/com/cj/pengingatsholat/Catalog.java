package com.cj.pengingatsholat;

/** Katalog 10 provider AI benar-benar gratis (terkoreksi 20 Des 2026). */
public class Catalog {
    // nama, awalan, baseUrl, isian: key | key+account | none, catatan, model gratis...
    public static final String[][] PROVIDERS = {
        {"Google Gemini AI Studio","gemini","https://generativelanguage.googleapis.com/v1beta/openai/","key",
         "Gratis \u00b1500/hari model Flash-Lite. Data tier gratis bisa dipakai Google melatih model.",
         "gemini-3.5-flash-lite"},
        {"OpenRouter","openrouter","https://openrouter.ai/api/v1","key",
         "Gratis 50/hari, 20/menit per akun. Permintaan gagal ikut mengurangi kuota.",
         "free","nvidia/nemotron-3-ultra-550b-a55b:free","z-ai/glm-5.3:free","google/gemma-4-31b-it:free"},
        {"Groq","groq","https://api.groq.com/openai/v1","key",
         "Gratis sangat cepat, 30/menit, 1.000/hari per model.",
         "openai/gpt-oss-120b","openai/gpt-oss-20b","qwen/qwen3.8-27b"},
        {"Cloudflare Workers AI","cloudflare","https://api.cloudflare.com/client/v4/accounts/{ACCOUNT_ID}/ai/v1","key+account",
         "Gratis 10.000 Neurons/hari. Butuh API token + Account ID.",
         "@cf/google/gemma-4-26b-a4b-it","@cf/openai/gpt-oss-120b"},
        {"NVIDIA NIM","nvidia","https://integrate.api.nvidia.com/v1","key",
         "Endpoint gratis untuk uji coba/prototipe, sampai \u00b140/menit. Prompt dicatat NVIDIA.",
         "z-ai/glm-5.3-flash"},
        {"Z.ai GLM Flash","zai","https://api.z.ai/api/paas/v4","key",
         "Hanya model Flash yang gratis; model GLM lain di kunci yang sama berbayar.",
         "glm-4.7-flash","glm-4.5-flash"},
        {"Cohere","cohere","https://api.cohere.ai/compatibility/v1","key",
         "Kunci trial gratis 1.000 panggilan/bulan, bukan untuk produksi/komersial.",
         "command-a-03-2025"},
        {"OVHcloud AI Endpoints","ovh","https://oai.endpoints.kepler.ai.cloud.ovh.net/v1","none",
         "Gratis anonim tanpa akun/API key, 2/menit per IP. Pelan, cadangan darurat.",
         "Meta-Llama-3.1-8B-Instruct"},
        {"Kilo Gateway","kilo","https://api.kilo.ai/api/gateway","none",
         "Tanpa key, 200/jam per IP. PERINGATAN: rute gratis bisa mencatat prompt untuk pelatihan.",
         "kilo-auto/free"},
        {"SambaNova Cloud","sambanova","https://api.sambanova.ai/v1","key",
         "Gratis hanya 20/hari per model, semua Preview. Jangan tautkan metode pembayaran.",
         "gpt-oss-120b","gemma-4-31B-it"},
    };
}
