// Copyright (c) 2023 Xiaomi Corporation. Apache-2.0. Java port of kotlin-api/Tts.kt v2.0.4.
package com.k2fsa.sherpa.onnx;
public class OfflineTtsPocketModelConfig {
    public String lmFlow = ""; public String lmMain = ""; public String encoder = "";
    public String decoder = ""; public String textConditioner = "";
    public String vocabJson = ""; public String tokenScoresJson = "";
    public int voiceEmbeddingCacheCapacity = 50;
}
