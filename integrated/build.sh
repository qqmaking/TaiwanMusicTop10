#!/usr/bin/env bash
set -Eeuo pipefail
OWN="$(cd "$(dirname "$0")/.." && pwd)"
UP="$OWN/upstream"
OUT="$OWN/integrated-dist"
SDK="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
mkdir -p "$OUT"
# Only retry transient dependency fetch failures, once with backoff. Never retry
# a deterministic compiler/test/integrity failure or change dependency sources.
gradle_with_retry() {
  local log rc delay
  log="$(mktemp)"
  if "$@" 2>&1 | tee "$log"; then rm -f "$log"; return 0; else rc=${PIPESTATUS[0]}; fi
  if grep -Eiq 'dependency verification failed|checksum mismatch|signature verification failed|tests? (failed|failing)|compilation failed|error:|FAILURE:.*test' "$log"; then
    rm -f "$log"; return "$((rc == 0 ? 1 : rc))"
  fi
  if ! grep -Eiq 'Could not (resolve|get resource|GET|HEAD|download)|Could not resolve all' "$log" ||
     ! grep -Eiq 'status code (429|502|503|504)|HTTP[^[:alnum:]]*(429|502|503|504)|Too Many Requests' "$log"; then
    rm -f "$log"; return "$((rc == 0 ? 1 : rc))"
  fi
  rm -f "$log"
  delay=$((120 + RANDOM % 31))
  echo "Transient dependency HTTP failure; one retry after ${delay}s using the same Gradle cache."
  sleep "$delay"
  "$@"
}
# Test rank validation before invoking the upstream build.
mkdir -p "$RUNNER_TEMP/chart-smoke"
javac -encoding UTF-8 -d "$RUNNER_TEMP/chart-smoke" "$OWN/integrated/src/ChartParser.java" "$OWN/tools/ParserSmokeTest.java" "$OWN/integrated/PlayableSmokeTest.java"
java -cp "$RUNNER_TEMP/chart-smoke" tw.music.top10.ParserSmokeTest
java -cp "$RUNNER_TEMP/chart-smoke" tw.music.top10.PlayableSmokeTest
javac -encoding UTF-8 -d "$RUNNER_TEMP/chart-smoke" "$OWN/integrated/src/ChartRegions.java" "$OWN/integrated/RegionSmokeTest.java"
java -cp "$RUNNER_TEMP/chart-smoke" tw.music.top10.RegionSmokeTest
javac -encoding UTF-8 -cp "$RUNNER_TEMP/chart-smoke" -d "$RUNNER_TEMP/chart-smoke" "$OWN/integrated/src/ChartCountries.java" "$OWN/integrated/WorldChampionsSmokeTest.java"
java -cp "$RUNNER_TEMP/chart-smoke" tw.music.top10.WorldChampionsSmokeTest
javac -encoding UTF-8 -cp "$RUNNER_TEMP/chart-smoke" -d "$RUNNER_TEMP/chart-smoke" "$OWN/integrated/src/ChartRefreshState.java" "$OWN/integrated/RefreshSmokeTest.java"
java -cp "$RUNNER_TEMP/chart-smoke" tw.music.top10.RefreshSmokeTest
javac -encoding UTF-8 -d "$RUNNER_TEMP/chart-smoke" "$OWN/integrated/src/AutoSoundProfile.java" "$OWN/integrated/AutoSoundSmokeTest.java"
java -cp "$RUNNER_TEMP/chart-smoke" tw.music.top10.AutoSoundSmokeTest
javac -encoding UTF-8 -d "$RUNNER_TEMP/chart-smoke" "$OWN/integrated/src/AcousticDsp.java" "$OWN/integrated/AcousticDspSmokeTest.java"
java -cp "$RUNNER_TEMP/chart-smoke" tw.music.top10.AcousticDspSmokeTest
javac -encoding UTF-8 -d "$RUNNER_TEMP/chart-smoke" "$OWN/integrated/src/TrackLoudness.java" "$OWN/integrated/TrackLoudnessSmokeTest.java"
java -cp "$RUNNER_TEMP/chart-smoke" tw.music.top10.TrackLoudnessSmokeTest
python3 "$OWN/integrated/apply_overlay.py" "$UP" "$OWN"
(
  cd "$UP"
  # Archive the exact GPL source tree used for the binary, including upstream license and modifications.
  git add -A
  git -c user.name="Taiwan Music build" -c user.email="build@example.invalid" commit -m "Integrate Taiwan daily chart and background playback"
  git archive --format=tar.gz --prefix=TaiwanMusicTop10-2.3.0/ -o "$OUT/TaiwanMusicTop10-2.3.0-source.tar.gz" HEAD
  # Real ExoPlayer library regression tests, mandatory before signing/publication.
  gradle_with_retry bash gradlew --no-daemon :app:testReleaseUnitTest --tests tw.music.top10.AdaptiveAudioProcessorTest :app:assembleRelease --stacktrace
  python3 - <<'PYTEST'
import pathlib, xml.etree.ElementTree as ET
reports=list(pathlib.Path("app/build/test-results/testReleaseUnitTest").glob("TEST-tw.music.top10.AdaptiveAudioProcessorTest.xml"))
assert len(reports)==1, "Missing mandatory PCM regression test report"
r=ET.parse(reports[0]).getroot()
assert int(r.attrib.get("tests","0"))==4
assert int(r.attrib.get("failures","0"))==0 and int(r.attrib.get("errors","0"))==0 and int(r.attrib.get("skipped","0"))==0
print("Real ExoPlayer EMPTY_BUFFER, pipeline drain, format-change, independent-buffer and fixed per-track gain and original dynamics regression tests PASSED")
PYTEST
)
mapfile -t candidates < <(find "$UP/app/build/outputs/apk/release" -maxdepth 1 -type f -name '*.apk')
test "${#candidates[@]}" -eq 1
TOOL="$(find "$SDK/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
test -x "$TOOL/apksigner"
test -x "$TOOL/zipalign"
test -x "$TOOL/aapt2"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
umask 077
if [[ -n "${MUSIC_KEYSTORE_B64:-}" && -n "${MUSIC_STORE_PASSWORD:-}" ]]; then
  printf '%s' "$MUSIC_KEYSTORE_B64" | base64 --decode > "$TMP/key.p12"
  ALIAS="${MUSIC_KEY_ALIAS:-taiwanmusic}"
  export MUSIC_KEY_PASSWORD="${MUSIC_KEY_PASSWORD:-$MUSIC_STORE_PASSWORD}"
  APK="$OUT/TaiwanMusicTop10-2.3.0.apk"
else
  ALIAS="taiwanmusic-test"
  export MUSIC_STORE_PASSWORD="$(python3 -c 'import secrets;print(secrets.token_hex(24))')"
  export MUSIC_KEY_PASSWORD="$MUSIC_STORE_PASSWORD"
  keytool -genkeypair -keystore "$TMP/key.p12" -storetype PKCS12 -storepass:env MUSIC_STORE_PASSWORD -keypass:env MUSIC_KEY_PASSWORD -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Taiwan Music Top 10 Test,O=Local Test,C=TW"
  APK="$OUT/TaiwanMusicTop10-2.3.0-test.apk"
fi
"$TOOL/zipalign" -f -P 16 4 "${candidates[0]}" "$TMP/aligned.apk"
"$TOOL/apksigner" sign --ks "$TMP/key.p12" --ks-key-alias "$ALIAS" --ks-pass env:MUSIC_STORE_PASSWORD --key-pass env:MUSIC_KEY_PASSWORD --out "$APK" "$TMP/aligned.apk"
"$TOOL/apksigner" verify --verbose --print-certs "$APK"
"$TOOL/zipalign" -c -P 16 4 "$APK"
"$TOOL/aapt2" dump badging "$APK" > "$TMP/badging.txt"
grep -q "package: name='tw.music.top10'" "$TMP/badging.txt"
grep -q "launchable-activity: name='tw.music.top10.IntegratedChartActivity'" "$TMP/badging.txt"
# Assert that the single application contains its own player and no nested APK.
"$TOOL/aapt2" dump xmltree --file AndroidManifest.xml "$APK" > "$TMP/manifest.txt"
grep -q "org.schabi.newpipe.player.PlayerService" "$TMP/manifest.txt"
python3 - "$APK" <<'PY'
import sys,zipfile,hashlib,struct
with zipfile.ZipFile(sys.argv[1]) as z:
    assert not any(n.lower().endswith(".apk") for n in z.namelist()), "Unexpected nested installer"
    assert "classes.dex" in z.namelist()
    assert hashlib.sha256(z.read("assets/audio_ai/yamnet.tflite")).hexdigest()=="4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf"
    assert len(z.read("assets/audio_ai/yamnet_label_list.txt").decode("utf-8-sig").splitlines())==521
    libs=[n for n in z.namelist() if n.startswith("lib/") and n.endswith(".so")]
    assert libs and all(n.split("/")[1]=="arm64-v8a" for n in libs),"ARM64-only native libraries"
    assert any("tensorflowlite" in n or "litert" in n for n in libs),"LiteRT native runtime absent"
    # Verify 16KB alignment of ELF PT_LOAD segments, not merely ZIP alignment.
    for n in libs:
        b=z.read(n)
        assert b[:5]==b"\x7fELF\x02",n
        phoff=struct.unpack_from("<Q",b,32)[0]
        phentsize,phnum=struct.unpack_from("<HH",b,54)
        for i in range(phnum):
            off=phoff+i*phentsize
            if struct.unpack_from("<I",b,off)[0]==1:
                assert struct.unpack_from("<Q",b,off+48)[0]>=16384, "16KB ELF alignment: "+n
print("One APK; no nested installer.")
PY
(cd "$OUT"; sha256sum *.apk *.tar.gz > SHA256SUMS.txt)
echo "Integrated single-APK build verified: $APK"
