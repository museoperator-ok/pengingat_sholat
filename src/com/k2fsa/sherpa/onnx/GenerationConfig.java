// Copyright (c) 2023 Xiaomi Corporation. Apache-2.0. Java port of kotlin-api/Tts.kt v2.0.4.
package com.k2fsa.sherpa.onnx;
import java.util.Map;
public class GenerationConfig {
    public float silenceScale = 0.2f;
    public float speed = 1.0f;
    public int sid = 0;
    public float[] referenceAudio = null;
    public int referenceSampleRate = 0;
    public String referenceText = null;
    public int numSteps = 5;
    public Map<String, String> extra = null;
    public int[][] phonemeCodepoints = null;
    public String[][] tokens = null;
}
