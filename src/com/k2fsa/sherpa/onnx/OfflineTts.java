// Copyright (c) 2023 Xiaomi Corporation. Apache-2.0. Java port of kotlin-api/Tts.kt v2.0.4.
package com.k2fsa.sherpa.onnx;
import android.content.res.AssetManager;
import kotlin.jvm.functions.Function1;
public class OfflineTts {
    public OfflineTtsConfig config;
    private long ptr;
    static { System.loadLibrary("sherpa-onnx-jni"); }
    public OfflineTts(OfflineTtsConfig config) {
        this.config = config;
        ptr = newFromFile(config);
        if (ptr == 0) throw new IllegalArgumentException(
                "Invalid OfflineTtsConfig: failed to create native OfflineTts");
    }
    public int sampleRate() { return getSampleRate(ptr); }
    public int numSpeakers() { return getNumSpeakers(ptr); }
    public String lang() { return getLang(ptr); }
    public GeneratedAudio generate(String text, int sid, float speed) {
        return generateImpl(ptr, text, sid, speed);
    }
    public GeneratedAudio generateWithConfig(String text, GenerationConfig cfg) {
        return generateWithConfigImpl(ptr, text, cfg, null);
    }
    public void free() { if (ptr != 0) { delete(ptr); ptr = 0; } }
    private native long newFromAsset(AssetManager assetManager, OfflineTtsConfig config);
    private native long newFromFile(OfflineTtsConfig config);
    private native void delete(long ptr);
    private native int getSampleRate(long ptr);
    private native int getNumSpeakers(long ptr);
    private native String getLang(long ptr);
    private native GeneratedAudio generateImpl(long ptr, String text, int sid, float speed);
    private native GeneratedAudio generateWithCallbackImpl(long ptr, String text, int sid,
            float speed, Function1<float[], Integer> callback);
    private native GeneratedAudio generateWithConfigImpl(long ptr, String text,
            GenerationConfig config, Function1<float[], Integer> callback);
}
