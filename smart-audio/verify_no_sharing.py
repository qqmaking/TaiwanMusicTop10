#!/usr/bin/env python3
"""Audit the two retained modules, both before and after packaging."""
import pathlib,sys,zipfile,xml.etree.ElementTree as ET
mode=sys.argv[1]
source_tokens=("android.media.projection","MediaProjection","createScreenCaptureIntent","AudioPlaybackCaptureConfiguration","AudioRecord","FOREGROUND_SERVICE_MEDIA_PROJECTION","mediaProjection","YamnetModel","SileroVadModel","onnxruntime","tensorflow.lite","tw.qqmaking.indexcapsule","AppShortcuts","TickerService","LockNewsWallpaper","DownloadService","DownloadActivity","RangeDownload","TYPE_APPLICATION_OVERLAY","bindProcessToNetwork(","requestNetwork(","VpnService","setWifiEnabled(")
dex_tokens=(b"Landroid/media/projection/",b"Landroid/media/AudioRecord;",b"Landroid/media/AudioPlaybackCaptureConfiguration;",b"createScreenCaptureIntent",b"FOREGROUND_SERVICE_MEDIA_PROJECTION",b"Ltw/audio/smart/AudioService;",b"YamnetModel",b"SileroVadModel",b"Lai/onnxruntime/",b"Lorg/tensorflow/lite/",b"Ltw/qqmaking/indexcapsule/",b"Ltw/audio/smart/download/",b"Ltw/audio/smart/AppShortcuts;",b"Landroid/net/VpnService;")
forbidden=("FOREGROUND_SERVICE_MEDIA_PROJECTION","mediaProjection","tw.audio.smart.AudioService","QUERY_ALL_PACKAGES","PACKAGE_USAGE_STATS","SYSTEM_ALERT_WINDOW","FOREGROUND_SERVICE_DATA_SYNC","BIND_WALLPAPER","CHANGE_NETWORK_STATE","CHANGE_WIFI_STATE","BIND_VPN_SERVICE","TickerService","LockNewsWallpaper","DownloadService","DownloadActivity","android.intent.action.SEND")
required={"android.permission."+x for x in ("RECORD_AUDIO","MODIFY_AUDIO_SETTINGS","FOREGROUND_SERVICE","FOREGROUND_SERVICE_SPECIAL_USE","POST_NOTIFICATIONS","RECEIVE_BOOT_COMPLETED","INTERNET","ACCESS_NETWORK_STATE","WAKE_LOCK")}
if mode=="source":
 root=pathlib.Path("app/src/main")
 for p in root.rglob("*"):
  if p.is_file():
   assert "indexcapsule" not in p.parts and "download" not in p.parts,p
   assert p.suffix.lower() not in (".onnx",".tflite",".pt",".so"),p
   if p.suffix in (".java",".kt",".xml"):
    s=p.read_text()
    for token in source_tokens:assert token not in s,(p,token)
 ns="{http://schemas.android.com/apk/res/android}"
 m=ET.parse(root/"AndroidManifest.xml").getroot();app=m.find("application")
 assert app is not None
 services=app.findall("service");assert len(services)==2
 assert {service.get(ns+"name") for service in services}=={".AutoEqService",".network.WifiRescueService"}
 assert all(service.get(ns+"foregroundServiceType")=="specialUse" and service.get(ns+"exported")=="false" for service in services)
 assert [a.get(ns+"name") for a in app.findall("activity")]==[".MainActivity"]
 assert [r.get(ns+"name") for r in app.findall("receiver")]==[".BootReceiver"]
 assert m.find("queries") is None
 assert {p.get(ns+"name") for p in m.findall("uses-permission")}==required
 assert app.get(ns+"usesCleartextTraffic")=="false"
 for name in ("BootReceiver.java","BootCoordinator.java"):
  src=(root/"java/tw/audio/smart"/name).read_text()
  assert "startActivity(" not in src and "startActivities(" not in src,name
  assert "NetworkTuning" not in src,name
 ui=(root/"java/tw/audio/smart/MainActivity.java").read_text()
 for removed in ("NetworkTuning.java","FetchBatch.java","RoutePolicy.java"):
  assert not (root/"java/tw/audio/smart/network"/removed).exists(),removed
 for removed in ("NetworkTuning","networkTest","測試網路連線","極速並行連線測試","次要網路（選配）"):
  assert removed not in ui,removed
 for module in ("04","06"):assert "模組 "+module+"｜" in ui,module
 for module in ("01","02","03","05"):assert "模組 "+module+"｜" not in ui,module
 print("Source audit: only modules 04 and 06, EQ and Wi-Fi rescue services, minimal permissions, no removed modules or screen sharing PASSED")
elif mode=="apk":
 with zipfile.ZipFile(sys.argv[2]) as z:
  names=z.namelist();dex=[n for n in names if n.startswith("classes") and n.endswith(".dex")]
  assert dex
  for n in dex:
   data=z.read(n)
   for token in dex_tokens:assert token not in data,(n,token)
  for n in names:
   assert not n.startswith("lib/"),("unexpected native library",n)
   assert not n.lower().endswith((".onnx",".tflite",".pt",".apk")),("unused model or nested APK",n)
  assert any(b"Landroid/media/audiofx/Visualizer;" in z.read(n) for n in dex)
  for removed in (b"Ltw/audio/smart/network/NetworkTuning;",b"Ltw/audio/smart/network/FetchBatch;",b"Ltw/audio/smart/network/RoutePolicy;"):
   assert all(removed not in z.read(n) for n in dex),removed
  assert any(b"Ltw/audio/smart/network/WifiRescueService;" in z.read(n) for n in dex)
 manifest=pathlib.Path(sys.argv[3]).read_text()
 for token in forbidden:assert token not in manifest,token
 for token in required|{"BOOT_COMPLETED","AutoEqService","WifiRescueService"}:assert token in manifest,token
 print("APK audit: removed modules, overlay, usage, download and screen-sharing APIs/permissions absent; ARM64-compatible Java/Dex PASSED")
else:
 raise ValueError(mode)
