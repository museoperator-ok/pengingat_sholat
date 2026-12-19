// Copyright (c) 2023 Xiaomi Corporation. Apache-2.0. Java port of kotlin-api/Tts.kt v2.0.4.
package com.k2fsa.sherpa.onnx;
public class GeneratedAudio {
    public final float[] samples;
    public final int sampleRate;
    public GeneratedAudio(float[] samples, int sampleRate) {
        this.samples = samples; this.sampleRate = sampleRate;
    }
    public boolean save(String filename) { return saveImpl(filename, samples, sampleRate); }
    private native boolean saveImpl(String filename, float[] samples, int sampleRate);
}
