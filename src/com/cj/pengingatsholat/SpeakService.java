package com.cj.pengingatsholat;

import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/**
 * Membacakan teks dengan mesin Supertonic-3 tertanam (sherpa-onnx)
 * bila model terunduh dan siap; TTS bawaan Android hanya cadangan
 * bila model/mesin gagal.
 */
public class SpeakService extends Service implements TextToSpeech.OnInitListener {
    private TextToSpeech tts;
    private String pendingText;
    private boolean ready = false;
    private MediaPlayer player;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public void onCreate() {
        super.onCreate();
        AlarmReceiver.ensureChannel(this);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, AlarmReceiver.CHANNEL)
                : new Notification.Builder(this);
        Notification n = b.setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Pengingat Sholat")
                .setContentText("Membacakan pengingat")
                .build();
        startForeground(777001, n);
        tts = new TextToSpeech(this, this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String text = intent != null ? intent.getStringExtra("text") : null;
        String ringtone = intent != null ? intent.getStringExtra("ringtone_uri") : null;
        // Semua pesan bicara diawali nada dering sambil mesin menyiapkan
        // suara di latar, menutup delay Supertonic.
        if (text != null && !text.isEmpty()) {
            if (ringtone == null || ringtone.isEmpty()) {
                android.net.Uri def = android.media.RingtoneManager.getDefaultUri(
                        android.media.RingtoneManager.TYPE_NOTIFICATION);
                ringtone = def != null ? def.toString() : "";
            }
            final String t = text;
            new Thread(() -> VoiceEngine.prepare(this)).start();
            if (!ringtone.isEmpty()) playRingtoneThen(ringtone, t);
            else speak(t);
        } else if (ringtone != null && !ringtone.isEmpty()) {
            playRingtoneThen(ringtone, null);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            int r = tts.setLanguage(new Locale("id", "ID"));
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.getDefault());
            }
            Store store = new Store(this);
            float rate = store.getInt("tts_rate", 100) / 100f;
            tts.setSpeechRate(Math.max(0.5f, Math.min(2.0f, rate)));
            tts.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { stopSelf(); }
                @Override public void onError(String id) { stopSelf(); }
            });
            ready = true;
            if (pendingText != null) {
                speak(pendingText);
                pendingText = null;
            }
        } else if (pendingText == null) {
            stopSelf();
        } else {
            // TTS Android gagal, coba mesin tertanam untuk teks tertunda.
            String text = pendingText;
            pendingText = null;
            speak(text);
        }
    }

    private void playRingtoneThen(String uri, String text) {
        stopPlayer();
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            player.setDataSource(this, Uri.parse(uri));
            player.setOnCompletionListener(mp -> {
                stopPlayer();
                afterRingtone(text);
            });
            player.setOnErrorListener((mp, what, extra) -> {
                stopPlayer();
                afterRingtone(text);
                return true;
            });
            player.prepare();
            player.start();
            // Nada menutup delay; pengaman dipotong 8 detik lalu pesan dibacakan.
            handler.postDelayed(() -> {
                if (player != null) {
                    stopPlayer();
                    afterRingtone(text);
                }
            }, 8000);
        } catch (Exception e) {
            stopPlayer();
            afterRingtone(text);
        }
    }

    private void afterRingtone(String text) {
        if (text == null || text.isEmpty()) { stopSelf(); return; }
        speak(text);
    }

    private void stopPlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            player.release();
            player = null;
        }
    }

    private void speak(String text) {
        Store store = new Store(this);
        int voice = store.getInt("suara_pilihan", 5);
        float rate = store.getInt("tts_rate", 100) / 100f;
        new Thread(() -> {
            boolean ok = VoiceEngine.speakSentences(this, text, voice, rate);
            if (ok) {
                stopSelf();
            } else {
                // Cadangan: TTS bawaan Android.
                handler.post(() -> {
                    if (tts != null && ready) {
                        Bundle params = new Bundle();
                        tts.speak(text, TextToSpeech.QUEUE_ADD, params, "pengingat");
                    } else {
                        pendingText = text;
                    }
                });
            }
        }).start();
    }

    @Override
    public void onDestroy() {
        stopPlayer();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
