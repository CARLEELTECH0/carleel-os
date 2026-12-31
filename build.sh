#!/usr/bin/env bash
set -euo pipefail

BT="${ANDROID_HOME:-/opt/android-sdk}/build-tools/33.0.2"
PLAT="${ANDROID_HOME:-/opt/android-sdk}/platforms/android-34/android.jar"
ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT="$ROOT/build"

rm -rf "$OUT" && mkdir -p "$OUT/res_compiled" "$OUT/gen" "$OUT/classes" "$OUT/dex"

# Ensure default mipmap density icon exists too
mkdir -p "$ROOT/app/src/main/res/mipmap"
cp -f "$ROOT/app/src/main/res/mipmap-xxhdpi/ic_launcher.png" "$ROOT/app/src/main/res/mipmap/ic_launcher.png"

"$BT/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$OUT/res_compiled/resources.zip"
"$BT/aapt2" link \
  -I "$PLAT" \
  --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
  -A "$ROOT/app/src/main/assets" \
  --java "$OUT/gen" \
  -o "$OUT/base.apk" \
  "$OUT/res_compiled/resources.zip"

javac -source 11 -target 11 -classpath "$PLAT" \
  -d "$OUT/classes" \
  "$OUT/gen/com/carleel/os/R.java" \
  "$ROOT/app/src/main/java/com/carleel/os/MainActivity.java"

# Use Build-Tools 35 d8 (compatible with JDK 21 bytecode) targeting min-api 21 (DEX 035!)
"${ANDROID_HOME:-/opt/android-sdk}/build-tools/35.0.0/d8" \
  --min-api 21 --lib "$PLAT" --output "$OUT/dex" $(find "$OUT/classes" -name "*.class")

# Merge classes.dex cleanly without POSIX extra fields
python3 - "$OUT/base.apk" "$OUT/dex/classes.dex" "$OUT/unsigned.apk" <<'PYEOF'
import sys, zipfile
base_apk, dex_path, out_apk = sys.argv[1], sys.argv[2], sys.argv[3]
with zipfile.ZipFile(base_apk, 'r') as zin, zipfile.ZipFile(out_apk, 'w') as zout:
    for item in zin.infolist():
        data = zin.read(item.filename)
        zi = zipfile.ZipInfo(item.filename, date_time=(2026, 12, 31, 0, 0, 0))
        zi.compress_type = zipfile.ZIP_STORED if item.compress_type == zipfile.ZIP_STORED else zipfile.ZIP_DEFLATED
        zout.writestr(zi, data)
    zi_dex = zipfile.ZipInfo('classes.dex', date_time=(2026, 12, 31, 0, 0, 0))
    zi_dex.compress_type = zipfile.ZIP_DEFLATED
    with open(dex_path, 'rb') as df:
        zout.writestr(zi_dex, df.read())
PYEOF

"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

KEYSTORE="$ROOT/carleel-sha256.keystore"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v -keystore "$KEYSTORE" -alias carleel \
    -keyalg RSA -keysize 2048 -sigalg SHA256withRSA -validity 10000 \
    -storepass carleel2026 -keypass carleel2026 \
    -dname "CN=THE CARLEEL OS, OU=Hardware OS, O=CARLEELTECH, C=NG"
fi

# Sign cleanly with v1 (JAR) + v2 (APK Sig v2) ONLY, NO v3 block, min-sdk 21!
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
