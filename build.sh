#!/bin/bash
# Build manual tanpa Gradle: aapt2 + javac + d8 + zipalign + apksigner.
set -e
cd "$(dirname "$0")"
TOOLCHAIN="${ANDROID_TOOLCHAIN:-$HOME/workspace/android-toolchain}"
SDK="$TOOLCHAIN/sdk"
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"
export JAVA_HOME="${JAVA_HOME:-$TOOLCHAIN/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$PLATFORM" \
  --manifest AndroidManifest.xml \
  --java "$OUT/gen" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 10 --version-name 1.9 \
  "$OUT/res.zip"

find src "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -J-Xmx512m -source 17 -target 17 -encoding UTF-8 \
  -classpath "$PLATFORM" -d "$OUT/classes" @"$OUT/sources.txt"

"$BT/d8" --lib "$PLATFORM" --min-api 26 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex && cd ../..
# Library native sherpa-onnx + onnxruntime (arm64-v8a dan armeabi-v7a),
# disimpan tanpa kompresi agar bisa dimuat langsung dan disejajarkan halaman.
mkdir -p "$OUT/lib/arm64-v8a" "$OUT/lib/armeabi-v7a"
cp jniLibs/arm64-v8a/*.so "$OUT/lib/arm64-v8a/"
cp jniLibs/armeabi-v7a/*.so "$OUT/lib/armeabi-v7a/"
cd "$OUT" && zip -q -0 unsigned.apk lib/arm64-v8a/libonnxruntime.so \
  lib/arm64-v8a/libsherpa-onnx-jni.so lib/armeabi-v7a/libonnxruntime.so \
  lib/armeabi-v7a/libsherpa-onnx-jni.so && cd ..
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

# Keystore dan kata sandinya berada DI LUAR repositori (jangan pernah di-commit).
KEYSTORE="${PENGINGAT_KEYSTORE:-$HOME/workspace/private-keys/pengingat-sholat/keystore.jks}"
KEYSTORE_PASS_FILE="${PENGINGAT_KEYSTORE_PASS_FILE:-$HOME/workspace/private-keys/pengingat-sholat/keystore.pass}"
if [ -z "${PENGINGAT_KEYSTORE_PASS:-}" ] && [ -f "$KEYSTORE_PASS_FILE" ]; then
  PENGINGAT_KEYSTORE_PASS="$(cat "$KEYSTORE_PASS_FILE")"
fi
if [ -z "${PENGINGAT_KEYSTORE_PASS:-}" ]; then
  echo "Kata sandi keystore tidak ditemukan. Isi $KEYSTORE_PASS_FILE atau env PENGINGAT_KEYSTORE_PASS." >&2
  exit 1
fi
mkdir -p "$(dirname "$KEYSTORE")"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -alias pengingat \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$PENGINGAT_KEYSTORE_PASS" -keypass "$PENGINGAT_KEYSTORE_PASS" \
    -dname "CN=Pengingat Sholat, O=cj, C=ID"
  chmod 600 "$KEYSTORE"
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$PENGINGAT_KEYSTORE_PASS" \
  --key-pass "pass:$PENGINGAT_KEYSTORE_PASS" \
  --out pengingat-sholat-v1.9.apk "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose pengingat-sholat-v1.9.apk
ls -lh pengingat-sholat-v1.9.apk
