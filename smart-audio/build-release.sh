#!/usr/bin/env bash
set -Eeuo pipefail
cd "$(dirname "$0")"
mkdir -p dist "$RUNNER_TEMP/audio-tests"
# Remove only the old generated model assets from earlier builds.
rm -rf app/src/main/assets/audio_ai
python3 verify_no_sharing.py source
javac -encoding UTF-8 -d "$RUNNER_TEMP/audio-tests" app/src/main/java/tw/audio/smart/BootPlan.java app/src/main/java/tw/audio/smart/PerceptualPolicy.java app/src/main/java/tw/audio/smart/AcousticDsp.java app/src/main/java/tw/audio/smart/ScenePolicy.java app/src/main/java/tw/audio/smart/AutoPolicy.java app/src/main/java/tw/audio/smart/SpectrumPolicy.java app/src/main/java/tw/audio/smart/LoudnessModel.java AutoSmokeTest.java SpectrumSmokeTest.java LoudnessSmokeTest.java PerceptualSmokeTest.java BootPlanSmokeTest.java
java -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.AutoSmokeTest
java -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.SpectrumSmokeTest
java -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.LoudnessSmokeTest
java -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.PerceptualSmokeTest
java -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.BootPlanSmokeTest
TICKER=app/src/main/java/tw/qqmaking/indexcapsule
javac -encoding UTF-8 -d "$RUNNER_TEMP/audio-tests" "$TICKER/CapsuleGeometry.java" "$TICKER/LockNewsGeometry.java" "$TICKER/LockRandomFonts.java" tests/GeometryTest.java tests/LockNewsGeometryTest.java tests/LockRandomFontsTest.java
java -cp "$RUNNER_TEMP/audio-tests" tw.qqmaking.indexcapsule.GeometryTest
java -cp "$RUNNER_TEMP/audio-tests" tw.qqmaking.indexcapsule.LockNewsGeometryTest
java -cp "$RUNNER_TEMP/audio-tests" tw.qqmaking.indexcapsule.LockRandomFontsTest
echo "Original ticker V2.3 geometry, lock-screen safe zone and random font tests PASSED"
javac -encoding UTF-8 -d "$RUNNER_TEMP/audio-tests" "$TICKER/FetchBatch.java" "$TICKER/RoutePolicy.java" tests/NetworkSmokeTest.java
java -cp "$RUNNER_TEMP/audio-tests" tw.qqmaking.indexcapsule.NetworkSmokeTest
javac -encoding UTF-8 -d "$RUNNER_TEMP/audio-tests" "$TICKER/QuotePolicy.java" tests/QuotePolicyTest.java
java -cp "$RUNNER_TEMP/audio-tests" tw.qqmaking.indexcapsule.QuotePolicyTest
DOWNLOAD=app/src/main/java/tw/audio/smart/download
javac --add-modules jdk.httpserver -encoding UTF-8 -d "$RUNNER_TEMP/audio-tests" "$DOWNLOAD/RangePlan.java" "$DOWNLOAD/RangeDownload.java" tests/RangeDownloadTest.java
java --add-modules jdk.httpserver -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.download.RangeDownloadTest
gradle --no-daemon :app:clean :app:assembleRelease --stacktrace
SDK="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
TOOL="$(find "$SDK/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT; umask 077
if [[ -n "${SMART_AUDIO_KEYSTORE_B64:-}" && -n "${SMART_AUDIO_STORE_PASSWORD:-}" ]]; then
 printf '%s' "$SMART_AUDIO_KEYSTORE_B64" | base64 --decode > "$TMP/key.p12"
 ALIAS="${SMART_AUDIO_KEY_ALIAS:-smartaudio}"
 export SMART_AUDIO_KEY_PASSWORD="${SMART_AUDIO_KEY_PASSWORD:-$SMART_AUDIO_STORE_PASSWORD}"
 APK=dist/BootCenter-2.3.0.apk
else
 ALIAS=smartaudio-test
 export SMART_AUDIO_STORE_PASSWORD="$(python3 -c 'import secrets;print(secrets.token_hex(24))')"
 export SMART_AUDIO_KEY_PASSWORD="$SMART_AUDIO_STORE_PASSWORD"
 keytool -genkeypair -keystore "$TMP/key.p12" -storetype PKCS12 -storepass:env SMART_AUDIO_STORE_PASSWORD -keypass:env SMART_AUDIO_KEY_PASSWORD -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 3650 -dname 'CN=AI Smart Audio Test,C=TW'
 APK=dist/BootCenter-2.3.0-test.apk
fi
"$TOOL/zipalign" -f -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk "$TMP/aligned.apk"
"$TOOL/apksigner" sign --ks "$TMP/key.p12" --ks-key-alias "$ALIAS" --ks-pass env:SMART_AUDIO_STORE_PASSWORD --key-pass env:SMART_AUDIO_KEY_PASSWORD --out "$APK" "$TMP/aligned.apk"
"$TOOL/apksigner" verify --verbose --print-certs "$APK"
"$TOOL/zipalign" -c -P 16 4 "$APK"
"$TOOL/aapt2" dump badging "$APK" > "$TMP/badging.txt"
grep -q "package: name='tw.audio.smart'" "$TMP/badging.txt"
"$TOOL/aapt2" dump xmltree --file AndroidManifest.xml "$APK" > "$TMP/manifest.txt"
grep -q "tw.audio.smart.AutoEqService\|.AutoEqService" "$TMP/manifest.txt"
grep -q "FOREGROUND_SERVICE_SPECIAL_USE" "$TMP/manifest.txt"
grep -q "BOOT_COMPLETED" "$TMP/manifest.txt"
python3 verify_no_sharing.py apk "$APK" "$TMP/manifest.txt"
tar -czf dist/BootCenter-2.3.0-source.tar.gz settings.gradle build.gradle gradle.properties verify_no_sharing.py build-release.sh AutoSmokeTest.java SpectrumSmokeTest.java LoudnessSmokeTest.java PerceptualSmokeTest.java BootPlanSmokeTest.java README.md TICKER-V2.3.md tests app/build.gradle app/src
(cd dist; sha256sum *.apk *.tar.gz > SHA256SUMS.txt)
echo "Boot Center signed APK verified: $APK"
