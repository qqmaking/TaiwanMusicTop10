#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
TOOLS="$SDK/build-tools/35.0.0"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
BUILD="$ROOT/build/direct"
SRC="$ROOT/app/src/main"
OUT="$ROOT/dist"
for x in "$TOOLS/aapt2" "$TOOLS/d8" "$TOOLS/zipalign" "$TOOLS/apksigner" "$ANDROID_JAR"; do
  test -f "$x" || { echo "Missing SDK component: $x"; exit 1; }
done
rm -rf "$BUILD"
mkdir -p "$BUILD"/{test,generated,classes,dex} "$OUT"
javac -encoding UTF-8 -d "$BUILD/test" "$SRC/java/tw/music/top10/ChartParser.java" "$ROOT/tools/ParserSmokeTest.java"
java -cp "$BUILD/test" tw.music.top10.ParserSmokeTest
python3 - "$SRC/AndroidManifest.xml" "$BUILD/AndroidManifest.xml" <<'PY'
import sys, xml.etree.ElementTree as ET
ns='http://schemas.android.com/apk/res/android'
ET.register_namespace('android',ns)
t=ET.parse(sys.argv[1]);r=t.getroot()
r.set('package','tw.music.top10')
r.set('{'+ns+'}versionCode','3')
r.set('{'+ns+'}versionName','1.2.0')
t.write(sys.argv[2],encoding='utf-8',xml_declaration=True)
PY
"$TOOLS/aapt2" compile --dir "$SRC/res" -o "$BUILD/res.zip"
"$TOOLS/aapt2" link -o "$BUILD/unsigned.apk" -I "$ANDROID_JAR" --manifest "$BUILD/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35 --java "$BUILD/generated" --auto-add-overlay -R "$BUILD/res.zip"
find "$SRC/java" "$BUILD/generated" -name '*.java' -print > "$BUILD/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" -d "$BUILD/classes" @"$BUILD/sources.txt"
jar cf "$BUILD/classes.jar" -C "$BUILD/classes" .
"$TOOLS/d8" --min-api 26 --lib "$ANDROID_JAR" --output "$BUILD/dex" "$BUILD/classes.jar"
zip -q -j "$BUILD/unsigned.apk" "$BUILD"/dex/classes*.dex
"$TOOLS/zipalign" -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
umask 077
if [[ -n "${MUSIC_KEYSTORE_B64:-}" && -n "${MUSIC_STORE_PASSWORD:-}" ]]; then
  printf '%s' "$MUSIC_KEYSTORE_B64" | base64 --decode > "$BUILD/signing.p12"
  KEYSTORE="$BUILD/signing.p12"
  ALIAS="${MUSIC_KEY_ALIAS:-taiwanmusic}"
  export MUSIC_KEY_PASSWORD="${MUSIC_KEY_PASSWORD:-$MUSIC_STORE_PASSWORD}"
  APK="$OUT/TaiwanMusicTop10.apk"
else
  KEYSTORE="$BUILD/test.p12"
  ALIAS="taiwanmusic-test"
  export MUSIC_STORE_PASSWORD="$(python3 -c 'import secrets;print(secrets.token_hex(24))')"
  export MUSIC_KEY_PASSWORD="$MUSIC_STORE_PASSWORD"
  keytool -genkeypair -keystore "$KEYSTORE" -storetype PKCS12 -storepass:env MUSIC_STORE_PASSWORD -keypass:env MUSIC_KEY_PASSWORD -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Taiwan Music Top 10 Test,O=Local Test,C=TW"
  APK="$OUT/TaiwanMusicTop10-test.apk"
fi
trap 'rm -f "$KEYSTORE"' EXIT
"$TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$ALIAS" --ks-pass env:MUSIC_STORE_PASSWORD --key-pass env:MUSIC_KEY_PASSWORD --out "$APK" "$BUILD/aligned.apk"
"$TOOLS/apksigner" verify --verbose --print-certs "$APK"
"$TOOLS/zipalign" -c 4 "$APK"
"$TOOLS/aapt2" dump badging "$APK" | head -12 || true
(cd "$OUT"; sha256sum "$(basename "$APK")" > SHA256SUMS.txt)
echo "Verified APK: $APK"
