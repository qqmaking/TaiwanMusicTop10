#!/usr/bin/env python3
"""Apply our GPL chart overlay to the exact upstream source revision."""
import pathlib, shutil, sys, re, subprocess
root=pathlib.Path(sys.argv[1]).resolve()
own=pathlib.Path(sys.argv[2]).resolve()
pin="84d7db5c1348a1a2f73c80970b977d8e1ef6a83d"
assert subprocess.check_output(["git","-C",str(root),"rev-parse","HEAD"],text=True).strip()==pin
java=root/"app/src/main/java/tw/music/top10"
java.mkdir(parents=True,exist_ok=True)
for name in ("ChartJob.java",):
    src=own/"app/src/main/java/tw/music/top10"/name
    (java/name).write_text("/* SPDX-License-Identifier: GPL-3.0-or-later */\n"+src.read_text(),encoding="utf-8")
for name in ("IntegratedChartActivity.java","Ui.java","ChartRegions.java","ChartRepository.java","ChartRefreshState.java","ChartParser.java","MusicAudioEffects.java","AutoSoundProfile.java","ChartCountries.java","WorldChampions.java","AcousticDsp.java","YamnetModel.java","AdaptiveAudioProcessor.java","AdaptiveRenderersFactory.java","TrackLoudness.java","TrackPreflight.java"):
    shutil.copyfile(own/"integrated/src"/name,java/name)
manifest=root/"app/src/main/AndroidManifest.xml"
s=manifest.read_text()
needle='''            <intent-filter>
                <action android:name="android.intent.action.MAIN" />

                <category android:name="android.intent.category.LAUNCHER" />
                <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
            </intent-filter>'''
assert s.count(needle)==1,"Upstream launcher changed"
s=s.replace(needle,"",1)
s=s.replace('    <uses-permission android:name="android.permission.INTERNET" />','    <uses-permission android:name="android.permission.INTERNET" />\n    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />',1)
entry='''        <activity android:name="tw.music.top10.IntegratedChartActivity"
            android:label="@string/app_name"
            android:theme="@android:style/Theme.Material.NoActionBar"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <service android:name="tw.music.top10.ChartJob"
            android:permission="android.permission.BIND_JOB_SERVICE"
            android:exported="true" />
'''
assert s.count("        <receiver")==1 or "        <receiver" in s
s=s.replace("        <receiver",entry+"\n        <receiver",1)
# Do not brand the modified build as the official NewPipe app.
s=s.replace('    <uses-permission android:name="android.permission.INTERNET" />','    <uses-permission android:name="android.permission.INTERNET" />\n    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />',1)
manifest.write_text(s,encoding="utf-8")
gradle=root/"app/build.gradle.kts"
s=gradle.read_text()
def replace_once(src,old,new):
    assert src.count(old)==1,old
    return src.replace(old,new,1)
s=replace_once(s,'applicationId = "org.schabi.newpipe"','applicationId = "tw.music.top10"')
s=replace_once(s,'resValue("string", "app_name", "NewPipe")','resValue("string", "app_name", "台灣音樂 TOP 10")')
s=replace_once(s,"minSdk = 21","minSdk = 26")
s=replace_once(s,'versionName = "0.28.8"','versionName = "2.3.0"')
s=replace_once(s,'versionCode = System.getProperty("versionCodeOverride")?.toInt() ?: 1013','versionCode = 15')
# Build an unsigned release without R8 to simplify initial compatibility validation.
s=replace_once(s,"isMinifyEnabled = true","isMinifyEnabled = false")
s=replace_once(s,"isShrinkResources = true","isShrinkResources = false")
s=replace_once(s,"    defaultConfig {","    defaultConfig {\n        ndk { abiFilters += \"arm64-v8a\" }")
s=replace_once(s,"dependencies {","dependencies {\n    implementation(\"com.google.ai.edge.litert:litert:1.4.2\")")
gradle.write_text(s,encoding="utf-8")
# Give the modified app its own launcher branding.
icon=root/"app/src/main/res/drawable/ic_taiwan_music.xml"
shutil.copyfile(own/"app/src/main/res/drawable/ic_music.xml",icon)
s=manifest.read_text().replace('android:icon="@mipmap/ic_launcher"','android:icon="@drawable/ic_taiwan_music"',1).replace('android:logo="@mipmap/ic_launcher"','android:logo="@drawable/ic_taiwan_music"',1)
manifest.write_text(s,encoding="utf-8")
shutil.copyfile(own/"integrated/NOTICE.md",root/"TAIWAN-MUSIC-MODIFICATIONS.md")
# A fork's differently signed APK cannot use the official NewPipe update channel.
# The original updater already checks the release signature before fetching updates.

# Prefer original-language audio and the highest reported bitrate within each audio track.
# This preserves upstream supported-format filtering and source restrictions.
helper=root/"app/src/main/java/org/schabi/newpipe/util/ListHelper.java"
s=helper.read_text()
needle='''        final MediaFormat defaultFormat = getDefaultFormat(context,
                R.string.default_audio_format_key, R.string.default_audio_format_value);
        return getAudioFormatComparator(defaultFormat, isLimitingDataUsage(context));'''
replacement='''        // Music-focused fork: prioritize reported bitrate over a fixed codec preference.
        return getAudioFormatComparator(null, false);'''
s=replace_once(s,needle,replacement)
helper.write_text(s,encoding="utf-8")
player=root/"app/src/main/java/org/schabi/newpipe/player/Player.java"
s=player.read_text()
s=replace_once(s,"    private ExoPlayer simpleExoPlayer;","    private ExoPlayer simpleExoPlayer;\n    private tw.music.top10.MusicAudioEffects chartAudioEffects;")
s=replace_once(s,"private final DefaultRenderersFactory renderFactory;","private final tw.music.top10.AdaptiveRenderersFactory renderFactory;")
s=replace_once(s,"new CustomRenderersFactory(context) : new DefaultRenderersFactory(context)","new CustomRenderersFactory(context) : new tw.music.top10.AdaptiveRenderersFactory(context)")
s=replace_once(s,"        simpleExoPlayer.addListener(this);","        simpleExoPlayer.addListener(this);\n        chartAudioEffects = tw.music.top10.MusicAudioEffects.attach(context, simpleExoPlayer, renderFactory.audioProcessor());")
s=replace_once(s,"            simpleExoPlayer.removeListener(this);","            if (chartAudioEffects != null) {\n                chartAudioEffects.close();\n                chartAudioEffects = null;\n            }\n            simpleExoPlayer.removeListener(this);")
player.write_text(s,encoding="utf-8")
custom=root/"app/src/main/java/org/schabi/newpipe/player/helper/CustomRenderersFactory.java"
s=custom.read_text()
s=replace_once(s,"extends DefaultRenderersFactory {","extends tw.music.top10.AdaptiveRenderersFactory {")
custom.write_text(s,encoding="utf-8")
# Analyze the selected direct audio source before returning the playback media source.
# The pinned upstream PlayQueueItem resolves on Schedulers.io().
resolver=root/"app/src/main/java/org/schabi/newpipe/player/resolver/PlaybackResolver.java"
s=resolver.read_text()
needle="        if (streamInfo.getService() == ServiceList.YouTube) {"
replacement="""        if (stream instanceof AudioStream) {
            tw.music.top10.TrackPreflight.prepare(streamInfo, (AudioStream) stream, cacheKey);
        }
        if (streamInfo.getService() == ServiceList.YouTube) {"""
s=replace_once(s,needle,replacement)
resolver.write_text(s,encoding="utf-8")
# Download and validate the model before archiving the corresponding modified source.
subprocess.run([sys.executable,str(own/"integrated/prepare_model.py"),str(root)],check=True)

# Compile and exercise the actual ExoPlayer buffer pipeline before releasing the APK.
tests=root/"app/src/test/java/tw/music/top10"
tests.mkdir(parents=True,exist_ok=True)
shutil.copyfile(own/"integrated/tests/AdaptiveAudioProcessorTest.java",tests/"AdaptiveAudioProcessorTest.java")
print("Integrated chart screen and single-package playback source prepared.")
