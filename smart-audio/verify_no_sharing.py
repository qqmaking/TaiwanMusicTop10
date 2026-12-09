#!/usr/bin/env python3
"""Fail closed if the standalone app gains any screen-sharing or PCM-capture path."""
import pathlib,sys,zipfile,xml.etree.ElementTree as ET
mode=sys.argv[1]
source_tokens=("android.media.projection","MediaProjection","createScreenCaptureIntent","AudioPlaybackCaptureConfiguration","AudioRecord","FOREGROUND_SERVICE_MEDIA_PROJECTION","mediaProjection","YamnetModel","SileroVadModel","onnxruntime","tensorflow.lite")
dex_tokens=(b"Landroid/media/projection/",b"Landroid/media/AudioRecord;",b"Landroid/media/AudioPlaybackCaptureConfiguration;",b"createScreenCaptureIntent",b"FOREGROUND_SERVICE_MEDIA_PROJECTION",b"Ltw/audio/smart/AudioService;",b"YamnetModel",b"SileroVadModel",b"Lai/onnxruntime/",b"Lorg/tensorflow/lite/")
if mode=="source":
 root=pathlib.Path("app/src/main")
 for p in root.rglob("*"):
  if p.is_file() and p.suffix in (".java",".kt",".xml"):
   s=p.read_text()
   for token in source_tokens:
    assert token not in s,(p,token)
  if p.is_file():assert p.suffix.lower() not in (".onnx",".tflite",".pt",".so"),p
 ns="{http://schemas.android.com/apk/res/android}"
 m=ET.parse(root/"AndroidManifest.xml").getroot()
 app=m.find("application")
 assert app is not None
 services=app.findall("service")
 allowed={".AutoEqService","tw.qqmaking.indexcapsule.TickerService","tw.qqmaking.indexcapsule.LockNewsWallpaper",".download.DownloadService"}
 byname={s.get(ns+"name"):s for s in services}
 assert set(byname)==allowed and len(services)==4
 d=byname[".download.DownloadService"]
 assert d.get(ns+"foregroundServiceType")=="dataSync" and d.get(ns+"exported")=="false"
 for name in (".AutoEqService","tw.qqmaking.indexcapsule.TickerService"):
  assert byname[name].get(ns+"foregroundServiceType")=="specialUse" and byname[name].get(ns+"exported")=="false"
 w=byname["tw.qqmaking.indexcapsule.LockNewsWallpaper"]
 assert w.get(ns+"permission")=="android.permission.BIND_WALLPAPER" and w.get(ns+"exported")=="true"
 perms={p.get(ns+"name") for p in m.findall("uses-permission")}
 assert {"android.permission.INTERNET","android.permission.PACKAGE_USAGE_STATS","android.permission.SYSTEM_ALERT_WINDOW"}<=perms
 assert "android.permission.ACCESS_NETWORK_STATE" in perms
 assert "android.permission.FOREGROUND_SERVICE_DATA_SYNC" in perms
 assert not ({"android.permission.QUERY_ALL_PACKAGES","android.permission.CHANGE_NETWORK_STATE","android.permission.CHANGE_WIFI_STATE","android.permission.BIND_VPN_SERVICE"}&perms)
 assert app.get(ns+"usesCleartextTraffic")=="false"
 for p in root.rglob("*.java"):
  s=p.read_text()
  if "tw/audio/smart" in p.as_posix():assert "TYPE_APPLICATION_OVERLAY" not in s,p
  for token in ("bindProcessToNetwork(","requestNetwork(","VpnService","setWifiEnabled("):assert token not in s,(p,token)
 for name in ("BootReceiver.java","BootCoordinator.java"):
  src=(root/"java/tw/audio/smart"/name).read_text()
  assert "startActivity(" not in src and "startActivities(" not in src,name
  assert "DownloadService" not in src and "DownloadActivity" not in src,name
 print("Source audit: explicit EQ/ticker/wallpaper services; no screen sharing, PCM capture, broad package visibility or forced foreground app launches at boot PASSED")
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
 manifest=pathlib.Path(sys.argv[3]).read_text()
 for token in ("FOREGROUND_SERVICE_MEDIA_PROJECTION","mediaProjection","tw.audio.smart.AudioService","android.permission.QUERY_ALL_PACKAGES","android.permission.CHANGE_NETWORK_STATE","android.permission.CHANGE_WIFI_STATE","android.permission.BIND_VPN_SERVICE"):assert token not in manifest,token
 assert all(t in manifest for t in ("FOREGROUND_SERVICE_SPECIAL_USE","FOREGROUND_SERVICE_DATA_SYNC","BOOT_COMPLETED","AutoEqService","TickerService","LockNewsWallpaper","DownloadService","DownloadActivity","BIND_WALLPAPER","android.permission.INTERNET","android.permission.ACCESS_NETWORK_STATE","android.permission.PACKAGE_USAGE_STATS","android.permission.SYSTEM_ALERT_WINDOW"))
 print("APK audit: no screen-sharing permission, service, capture API, unused models or native libraries; ARM64-compatible Java/Dex PASSED")
else:
 raise ValueError(mode)
