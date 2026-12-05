#!/usr/bin/env bash
set -Eeuo pipefail
cd "$(dirname "$0")"
mkdir -p dist "$RUNNER_TEMP/audio-tests"
javac -encoding UTF-8 -d "$RUNNER_TEMP/audio-tests" app/src/main/java/tw/audio/smart/AcousticDsp.java app/src/main/java/tw/audio/smart/ScenePolicy.java SceneSmokeTest.java
java -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.SceneSmokeTest
javac -encoding UTF-8 -cp "$RUNNER_TEMP/audio-tests" -d "$RUNNER_TEMP/audio-tests" app/src/main/java/tw/audio/smart/AutoPolicy.java AutoSmokeTest.java
java -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.AutoSmokeTest
javac -encoding UTF-8 -cp "$RUNNER_TEMP/audio-tests" -d "$RUNNER_TEMP/audio-tests" app/src/main/java/tw/audio/smart/SpectrumPolicy.java SpectrumSmokeTest.java
java -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.SpectrumSmokeTest
javac -encoding UTF-8 -cp "$RUNNER_TEMP/audio-tests" -d "$RUNNER_TEMP/audio-tests" app/src/main/java/tw/audio/smart/LoudnessModel.java ModelFusionSmokeTest.java
java -cp "$RUNNER_TEMP/audio-tests" tw.audio.smart.ModelFusionSmokeTest
python3 prepare_model.py .
python3 -c 'import sys; assert sys.version_info[:2] == (3,12), sys.version'
python3 -m venv "$RUNNER_TEMP/smart-audio-model-check"
"$RUNNER_TEMP/smart-audio-model-check/bin/pip" install --disable-pip-version-check --only-binary=:all: 'numpy==2.2.6' 'onnxruntime==1.23.2'
"$RUNNER_TEMP/smart-audio-model-check/bin/python" prepare_silero.py .
gradle --no-daemon :app:assembleRelease --stacktrace
SDK="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
TOOL="$(find "$SDK/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT; umask 077
if [[ -n "${SMART_AUDIO_KEYSTORE_B64:-}" && -n "${SMART_AUDIO_STORE_PASSWORD:-}" ]]; then
 printf '%s' "$SMART_AUDIO_KEYSTORE_B64" | base64 --decode > "$TMP/key.p12"
 ALIAS="${SMART_AUDIO_KEY_ALIAS:-smartaudio}"
 export SMART_AUDIO_KEY_PASSWORD="${SMART_AUDIO_KEY_PASSWORD:-$SMART_AUDIO_STORE_PASSWORD}"
 APK=dist/AISmartAudio-1.3.0.apk
else
 ALIAS=smartaudio-test
 export SMART_AUDIO_STORE_PASSWORD="$(python3 -c 'import secrets;print(secrets.token_hex(24))')"
 export SMART_AUDIO_KEY_PASSWORD="$SMART_AUDIO_STORE_PASSWORD"
 keytool -genkeypair -keystore "$TMP/key.p12" -storetype PKCS12 -storepass:env SMART_AUDIO_STORE_PASSWORD -keypass:env SMART_AUDIO_KEY_PASSWORD -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 3650 -dname 'CN=AI Smart Audio Test,C=TW'
 APK=dist/AISmartAudio-1.3.0-test.apk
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
python3 - "$APK" <<'PY'
import sys,zipfile,hashlib,struct
with zipfile.ZipFile(sys.argv[1]) as z:
 assert hashlib.sha256(z.read("assets/audio_ai/yamnet.tflite")).hexdigest()=="4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf"
 assert len(z.read("assets/audio_ai/yamnet_label_list.txt").decode("utf-8-sig").splitlines())==521
 vad=z.read("assets/audio_ai/silero_vad_16k_op15.onnx")
 assert hashlib.sha1(b"blob "+str(len(vad)).encode()+b"\0"+vad).hexdigest()=="625ad8909b1abdba2292f3a9a10db6864fd5d561"
 assert b"Silero Team" in z.read("assets/audio_ai/LICENSE-SILERO-MIT.txt")
 libs=[n for n in z.namelist() if n.startswith("lib/") and n.endswith(".so")]
 assert libs and all(n.split("/")[1]=="arm64-v8a" for n in libs)
 assert any("tensorflowlite" in n or "litert" in n for n in libs)
 assert any("onnxruntime" in n for n in libs),"Missing ONNX native runtime"
 for n in libs:
  b=z.read(n)
  assert b[:5]==b"\x7fELF\x02",n
  phoff=struct.unpack_from("<Q",b,32)[0]
  phentsize,phnum=struct.unpack_from("<HH",b,54)
  for i in range(phnum):
   off=phoff+i*phentsize
   if struct.unpack_from("<I",b,off)[0]==1:
    assert struct.unpack_from("<Q",b,off+48)[0]>=16384,"16KB ELF alignment: "+n
 assert not any(n.endswith(".apk") for n in z.namelist())
print("Verified YAMNet and Silero model hashes, labels, ARM64-only and 16KB alignment PASSED")
PY
# Include corresponding project source, model assets, and license, excluding build outputs and keys.
tar -czf dist/AISmartAudio-1.3.0-source.tar.gz settings.gradle build.gradle gradle.properties prepare_model.py prepare_silero.py build-release.sh SceneSmokeTest.java AutoSmokeTest.java SpectrumSmokeTest.java ModelFusionSmokeTest.java README.md app/build.gradle app/src
(cd dist; sha256sum *.apk *.tar.gz > SHA256SUMS.txt)
echo "SmartAudio signed APK verified: $APK"
