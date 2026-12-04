#!/usr/bin/env bash
set -Eeuo pipefail
OWN="$(cd "$(dirname "$0")/.." && pwd)"
UP="$OWN/upstream"
OUT="$OWN/integrated-dist"
SDK="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
mkdir -p "$OUT"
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
python3 "$OWN/integrated/apply_overlay.py" "$UP" "$OWN"
(
  cd "$UP"
  # Archive the exact GPL source tree used for the binary, including upstream license and modifications.
  git add -A
  git -c user.name="Taiwan Music build" -c user.email="build@example.invalid" commit -m "Integrate Taiwan daily chart and background playback"
  git archive --format=tar.gz --prefix=TaiwanMusicTop10-2.0.0/ -o "$OUT/TaiwanMusicTop10-2.0.0-source.tar.gz" HEAD
  bash gradlew --no-daemon :app:assembleRelease --stacktrace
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
  APK="$OUT/TaiwanMusicTop10-2.0.0.apk"
else
  ALIAS="taiwanmusic-test"
  export MUSIC_STORE_PASSWORD="$(python3 -c 'import secrets;print(secrets.token_hex(24))')"
  export MUSIC_KEY_PASSWORD="$MUSIC_STORE_PASSWORD"
  keytool -genkeypair -keystore "$TMP/key.p12" -storetype PKCS12 -storepass:env MUSIC_STORE_PASSWORD -keypass:env MUSIC_KEY_PASSWORD -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Taiwan Music Top 10 Test,O=Local Test,C=TW"
  APK="$OUT/TaiwanMusicTop10-2.0.0-test.apk"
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
import sys,zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
    assert not any(n.lower().endswith(".apk") for n in z.namelist()), "Unexpected nested installer"
    assert "classes.dex" in z.namelist()
print("One APK; no nested installer.")
PY
(cd "$OUT"; sha256sum *.apk *.tar.gz > SHA256SUMS.txt)
echo "Integrated single-APK build verified: $APK"
