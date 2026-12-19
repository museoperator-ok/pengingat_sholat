package com.cj.pengingatsholat;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.GenerationConfig;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashMap;

/**
 * Mesin suara Supertonic-3 lewat sherpa-onnx native yang tertanam di APK.
 * Model diunduh terpisah sebagai arsip .tar.bz2 di internal, diekstrak
 * sekali saat pertama dipakai, lalu dibaca mesin ini sepenuhnya offline.
 */
public class VoiceEngine {
    public interface Progress { void onProgress(String text, int percent); }

    private static final String[] MODEL_FILES = {
            "duration_predictor.int8.onnx", "text_encoder.int8.onnx",
            "vector_estimator.int8.onnx", "vocoder.int8.onnx",
            "tts.json", "unicode_indexer.bin", "voice.bin"};

    private static OfflineTts tts;
    private static String lastError = "";

    public static File archiveFile(Context c) {
        return new File(new File(c.getFilesDir(), "voice"), "supertonic-3.tar.bz2");
    }

    public static File modelDir(Context c) {
        return new File(new File(c.getFilesDir(), "voice"), "model");
    }

    public static boolean modelExtracted(Context c) {
        File dir = modelDir(c);
        for (String name : MODEL_FILES) {
            File f = new File(dir, name);
            if (!f.exists() || f.length() == 0) return false;
        }
        return true;
    }

    public static boolean engineReady() { return tts != null; }
    public static String lastError() { return lastError; }

    /** Status ringkas untuk layar Model Suara. */
    public static String statusText(Context c) {
        if (tts != null) return "Mesin suara siap: Supertonic-3 tertanam, model terbaca.";
        if (modelExtracted(c)) return "Model sudah diekstrak, mesin siap dinyalakan.";
        if (archiveFile(c).exists()) return "Model terunduh, belum diekstrak. "
                + "Ekstrak sekali, setelah itu suara langsung berbunyi offline.";
        return "Model belum diunduh.";
    }

    /** Ekstrak arsip .tar.bz2 ke folder model. Progres 0-100 bila ada. */
    public static synchronized boolean extract(Context c, Progress progress) {
        if (modelExtracted(c)) return true;
        File archive = archiveFile(c);
        if (!archive.exists()) { lastError = "arsip model tidak ada"; return false; }
        File dir = modelDir(c);
        if (!dir.exists()) dir.mkdirs();
        long archiveSize = Math.max(1, archive.length());
        try (CountingFileInputStream raw = new CountingFileInputStream(archive);
             InputStream in = new BZip2CompressorInputStream(
                     new BufferedInputStream(raw, 65536))) {
            byte[] header = new byte[512];
            byte[] buf = new byte[65536];
            while (true) {
                int read = readFully(in, header, 512);
                if (read < 512) break;
                boolean empty = true;
                for (byte b : header) if (b != 0) { empty = false; break; }
                if (empty) break;
                String name = tarString(header, 0, 100);
                String prefix = tarString(header, 345, 155);
                if (!prefix.isEmpty()) name = prefix + "/" + name;
                long size = tarOctal(header, 124, 12);
                char type = (char) header[156];
                String base = new File(name).getName();
                boolean wanted = (type == '0' || type == 0) && isModelFile(base);
                File out = wanted ? new File(dir, base + ".part") : null;
                FileOutputStream fos = out != null ? new FileOutputStream(out) : null;
                long remaining = size;
                while (remaining > 0) {
                    int n = in.read(buf, 0, (int) Math.min(buf.length, remaining));
                    if (n < 0) throw new java.io.IOException("arsip terpotong");
                    if (fos != null) fos.write(buf, 0, n);
                    remaining -= n;
                }
                if (fos != null) {
                    fos.close();
                    File dest = new File(dir, base);
                    if (dest.exists()) dest.delete();
                    if (!out.renameTo(dest)) throw new java.io.IOException("gagal menyimpan " + base);
                }
                long padding = (512 - (size % 512)) % 512;
                skipFully(in, padding);
                if (progress != null) {
                    int pct = (int) Math.min(99, raw.count * 100 / archiveSize);
                    progress.onProgress("Mengekstrak model: " + pct + "%", pct);
                }
            }
        } catch (Exception e) {
            lastError = "ekstrak gagal: " + e.getMessage();
            return false;
        }
        if (!modelExtracted(c)) {
            lastError = "isi arsip tidak lengkap";
            return false;
        }
        if (progress != null) progress.onProgress("Model selesai diekstrak.", 100);
        return true;
    }

    /** Nyalakan mesin bila model siap. Aman dipanggil berulang. */
    public static synchronized boolean ensureEngine(Context c, Progress progress) {
        if (tts != null) return true;
        if (!modelExtracted(c) && !extract(c, progress)) return false;
        try {
            File dir = modelDir(c);
            OfflineTtsConfig cfg = new OfflineTtsConfig();
            cfg.model.supertonic.durationPredictor = path(dir, "duration_predictor.int8.onnx");
            cfg.model.supertonic.textEncoder = path(dir, "text_encoder.int8.onnx");
            cfg.model.supertonic.vectorEstimator = path(dir, "vector_estimator.int8.onnx");
            cfg.model.supertonic.vocoder = path(dir, "vocoder.int8.onnx");
            cfg.model.supertonic.ttsJson = path(dir, "tts.json");
            cfg.model.supertonic.unicodeIndexer = path(dir, "unicode_indexer.bin");
            cfg.model.supertonic.voiceStyle = path(dir, "voice.bin");
            cfg.model.numThreads = 2;
            cfg.model.provider = "cpu";
            cfg.maxNumSentences = 2;
            tts = new OfflineTts(cfg);
            lastError = "";
            return true;
        } catch (Throwable e) {
            tts = null;
            lastError = "mesin gagal menyala: " + e.getMessage();
            return false;
        }
    }

    /**
     * Hasilkan dan putar suara. Nomor UI 1-10 = sid 0-9, sama seperti
     * contoh suara kemarin. Bahasa Indonesia lewat extra lang=id.
     * Mengembalikan false bila mesin/model gagal, pemanggil memakai
     * TTS Android sebagai cadangan.
     */
    public static synchronized boolean speak(Context c, String text, int voiceNumber,
                                             float speed, Progress progress) {
        if (!ensureEngine(c, progress)) return false;
        try {
            GenerationConfig gen = new GenerationConfig();
            gen.sid = Math.max(0, Math.min(9, voiceNumber - 1));
            gen.speed = Math.max(0.5f, Math.min(2.0f, speed));
            gen.extra = new HashMap<>();
            gen.extra.put("lang", "id");
            GeneratedAudio audio = tts.generateWithConfig(text, gen);
            if (audio == null || audio.samples == null || audio.samples.length == 0) {
                lastError = "mesin tidak menghasilkan suara";
                return false;
            }
            play(audio.samples, audio.sampleRate);
            return true;
        } catch (Throwable e) {
            lastError = "suara gagal: " + e.getMessage();
            return false;
        }
    }

    /** Hangatkan mesin sebelum waktu pengingat (siapkan suara). */
    public static boolean prepare(Context c) { return ensureEngine(c, null); }

    /** Baca per kalimat penuh tanpa batas, kalimat berikutnya disiapkan
     *  sambil kalimat sebelumnya berbunyi di thread yang sama berurutan. */
    public static synchronized boolean speakSentences(Context c, String text,
            int voiceNumber, float speed) {
        String[] parts = text.split("(?<=[.!?])\\s+");
        boolean any = false;
        for (String part : parts) {
            if (part.trim().isEmpty()) continue;
            if (speak(c, part.trim(), voiceNumber, speed, null)) any = true;
            else return any;
        }
        return any;
    }

    private static void play(float[] samples, int sampleRate) throws Exception {
        int minBuf = AudioTrack.getMinBufferSize(sampleRate,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setBufferSizeInBytes(Math.max(minBuf, samples.length * 2))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build();
        short[] pcm = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            float s = Math.max(-1f, Math.min(1f, samples[i]));
            pcm[i] = (short) (s * 32767);
        }
        track.write(pcm, 0, pcm.length);
        track.play();
        long ms = (long) samples.length * 1000 / Math.max(1, sampleRate);
        Thread.sleep(ms + 250);
        track.stop();
        track.release();
    }

    /** Hapus arsip dan hasil ekstrak, matikan mesin. */
    public static synchronized void deleteModel(Context c) {
        if (tts != null) { try { tts.free(); } catch (Throwable ignored) {} tts = null; }
        archiveFile(c).delete();
        File dir = modelDir(c);
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) f.delete();
        dir.delete();
    }

    private static String path(File dir, String name) {
        return new File(dir, name).getAbsolutePath();
    }

    private static boolean isModelFile(String base) {
        for (String name : MODEL_FILES) if (name.equals(base)) return true;
        return false;
    }

    private static int readFully(InputStream in, byte[] buf, int len) throws Exception {
        int done = 0;
        while (done < len) {
            int n = in.read(buf, done, len - done);
            if (n < 0) break;
            done += n;
        }
        return done;
    }

    private static void skipFully(InputStream in, long count) throws Exception {
        byte[] buf = new byte[8192];
        while (count > 0) {
            int n = in.read(buf, 0, (int) Math.min(buf.length, count));
            if (n < 0) return;
            count -= n;
        }
    }

    private static String tarString(byte[] header, int off, int len) {
        int end = off;
        while (end < off + len && header[end] != 0) end++;
        return new String(header, off, end - off).trim();
    }

    private static long tarOctal(byte[] header, int off, int len) {
        long value = 0;
        for (int i = off; i < off + len; i++) {
            byte b = header[i];
            if (b >= '0' && b <= '7') value = value * 8 + (b - '0');
            else if (value > 0) break;
        }
        return value;
    }

    private static class CountingFileInputStream extends FileInputStream {
        long count;
        CountingFileInputStream(File f) throws Exception { super(f); }
        @Override public int read(byte[] b, int off, int len) throws java.io.IOException {
            int n = super.read(b, off, len);
            if (n > 0) count += n;
            return n;
        }
        @Override public int read() throws java.io.IOException {
            int r = super.read();
            if (r >= 0) count++;
            return r;
        }
    }
}
