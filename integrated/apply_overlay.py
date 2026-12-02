#!/usr/bin/env python3
"""Apply our GPL chart overlay to the exact upstream source revision."""
import pathlib, shutil, sys, re, subprocess
root=pathlib.Path(sys.argv[1]).resolve()
own=pathlib.Path(sys.argv[2]).resolve()
pin="8e15d04efea1285839c9e1f9fcd0792d8476770b"
assert subprocess.check_output(["git","-C",str(root),"rev-parse","HEAD"],text=True).strip()==pin
java=root/"app/src/main/java/tw/music/top10"
java.mkdir(parents=True,exist_ok=True)
for name in ("ChartParser.java","ChartRepository.java","ChartJob.java"):
    src=own/"app/src/main/java/tw/music/top10"/name
    (java/name).write_text("/* SPDX-License-Identifier: GPL-3.0-or-later */\n"+src.read_text(),encoding="utf-8")
for name in ("IntegratedChartActivity.java","Ui.java"):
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
manifest.write_text(s,encoding="utf-8")
gradle=root/"app/build.gradle.kts"
s=gradle.read_text()
def replace_once(src,old,new):
    assert src.count(old)==1,old
    return src.replace(old,new,1)
s=replace_once(s,"applicationId = NEWPIPE_APPLICATION_ID_OLD",'applicationId = "tw.music.top10"')
s=replace_once(s,'resValue("string", "app_name", "NewPipe")','resValue("string", "app_name", "台灣音樂 TOP 10")')
s=replace_once(s,"version = release(NEWPIPE_VERSION_SDK_MIN)","version = release(26)")
s=replace_once(s,'versionName = NEWPIPE_VERSION_NAME','versionName = "1.5.0"')
s=replace_once(s,'versionCode = System.getProperty("versionCodeOverride")?.toInt() ?: NEWPIPE_VERSION_CODE','versionCode = 6')
# Build an unsigned release without R8 to simplify initial compatibility validation.
s=replace_once(s,"isMinifyEnabled = true","isMinifyEnabled = false")
s=replace_once(s,"isShrinkResources = true","isShrinkResources = false")
gradle.write_text(s,encoding="utf-8")
# Give the modified app its own launcher branding.
icon=root/"app/src/main/res/drawable/ic_taiwan_music.xml"
shutil.copyfile(own/"app/src/main/res/drawable/ic_music.xml",icon)
s=manifest.read_text().replace('android:icon="@mipmap/ic_launcher"','android:icon="@drawable/ic_taiwan_music"',1).replace('android:logo="@mipmap/ic_launcher"','android:logo="@drawable/ic_taiwan_music"',1)
manifest.write_text(s,encoding="utf-8")
shutil.copyfile(own/"integrated/NOTICE.md",root/"TAIWAN-MUSIC-MODIFICATIONS.md")
# A fork's differently signed APK cannot use the official NewPipe update channel.
# The original updater already checks the release signature before fetching updates.
print("Integrated chart screen and single-package playback source prepared.")
