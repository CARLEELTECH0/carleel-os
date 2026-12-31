#!/usr/bin/env bash
set -euo pipefail

BT="${ANDROID_HOME:-/opt/android-sdk}/build-tools/35.0.0"
PLAT="${ANDROID_HOME:-/opt/android-sdk}/platforms/android-35/android.jar"
ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT="$ROOT/build"

rm -rf "$OUT" && mkdir -p "$OUT/res_compiled" "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$OUT/res_compiled/resources.zip"
"$BT/aapt2" link \
  -I "$PLAT" \
  --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
  -A "$ROOT/app/src/main/assets" \
  --java "$OUT/gen" \
  -o "$OUT/unsigned.apk" \
  "$OUT/res_compiled/resources.zip"

javac -source 11 -target 11 -classpath "$PLAT" \
  -d "$OUT/classes" \
  "$OUT/gen/com/carleel/os/R.java" \
  "$ROOT/app/src/main/java/com/carleel/os/MainActivity.java"

"$BT/d8" --min-api 24 --lib "$PLAT" --output "$OUT/dex" $(find "$OUT/classes" -name "*.class")
(cd "$OUT/dex" && zip -u "$OUT/unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

KEYSTORE="$ROOT/carleel-release.keystore"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v -keystore "$KEYSTORE" -alias carleel \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass carleel2026 -keypass carleel2026 \
    -dname "CN=THE CARLEEL OS, OU=Hardware OS, O=CARLEELTECH, C=NG"
fi

"$BT/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias carleel \
  --ks-pass pass:carleel2026 \
  --key-pass pass:carleel2026 \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --out "$OUT/THE_CARLEEL_OS.apk" \
  "$OUT/aligned.apk"

"$BT/apksigner" verify "$OUT/THE_CARLEEL_OS.apk"
echo "Built: $OUT/THE_CARLEEL_OS.apk"
