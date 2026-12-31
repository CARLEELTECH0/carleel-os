#!/usr/bin/env bash
set -euo pipefail

BT="${ANDROID_HOME:-/opt/android-sdk}/build-tools/33.0.2"
D8="${ANDROID_HOME:-/opt/android-sdk}/build-tools/35.0.0/d8"
PLAT="${ANDROID_HOME:-/opt/android-sdk}/platforms/android-34/android.jar"
ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT="$ROOT/build"

rm -rf "$OUT" && mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

# Ensure default mipmap density icon exists
mkdir -p "$ROOT/app/src/main/res/mipmap"
cp -f "$ROOT/app/src/main/res/mipmap-xxhdpi/ic_launcher.png" "$ROOT/app/src/main/res/mipmap/ic_launcher.png"

# Build APK using classic aapt (100% native Android 5-8 Oreo compatible structure)
"$BT/aapt" package -f -m \
  -J "$OUT/gen" \
  -M "$ROOT/app/src/main/AndroidManifest.xml" \
  -S "$ROOT/app/src/main/res" \
  -A "$ROOT/app/src/main/assets" \
  -I "$PLAT" \
  -F "$OUT/unsigned.apk"

javac -source 8 -target 8 -classpath "$PLAT" \
  -d "$OUT/classes" \
  "$OUT/gen/com/carleel/launcher/R.java" \
  "$ROOT/app/src/main/java/com/carleel/os/MainActivity.java"

"$D8" --min-api 21 --lib "$PLAT" --output "$OUT/dex" $(find "$OUT/classes" -name "*.class")

# Add classes.dex directly via aapt
(cd "$OUT/dex" && "$BT/aapt" add "$OUT/unsigned.apk" classes.dex)

"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

# Backdated 2020-01-01 SHA256withRSA cert so devices with any clock date accept it!
KEYSTORE="$ROOT/carleel-2020.keystore"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v -keystore "$KEYSTORE" -alias carleel \
    -keyalg RSA -keysize 2048 -sigalg SHA256withRSA \
    -startdate "2020/01/01 00:00:00" -validity 10000 \
    -storepass carleel2026 -keypass carleel2026 \
    -dname "CN=THE CARLEEL OS, OU=Hardware OS, O=CARLEELTECH, C=NG"
fi

"$BT/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias carleel \
  --ks-pass pass:carleel2026 \
  --key-pass pass:carleel2026 \
  --min-sdk-version 21 \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled false \
  --out "$OUT/THE_CARLEEL_OS.apk" \
  "$OUT/aligned.apk"

"$BT/apksigner" verify --min-sdk-version 21 --verbose "$OUT/THE_CARLEEL_OS.apk"
echo "Built: $OUT/THE_CARLEEL_OS.apk"
