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
 assert len(services)==1 and services[0].get(ns+"name")==".AutoEqService"
 assert services[0].get(ns+"foregroundServiceType")=="specialUse"
 assert all(p.get(ns+"name") not in ("android.permission.INTERNET","android.permission.QUERY_ALL_PACKAGES","android.permission.SYSTEM_ALERT_WINDOW") for p in m.findall("uses-permission"))
 for name in ("BootReceiver.java","BootCoordinator.java"):
  src=(root/"java/tw/audio/smart"/name).read_text()
  assert "startActivity(" not in src and "startActivities(" not in src,name
 print("Source audit: only Visualizer EQ service; no screen sharing, PCM capture, broad package visibility or forced foreground app launches at boot PASSED")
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
 for token in ("FOREGROUND_SERVICE_MEDIA_PROJECTION","mediaProjection","tw.audio.smart.AudioService","android.permission.INTERNET","android.permission.QUERY_ALL_PACKAGES","android.permission.SYSTEM_ALERT_WINDOW"):assert token not in manifest,token
 assert "FOREGROUND_SERVICE_SPECIAL_USE" in manifest and "BOOT_COMPLETED" in manifest and "AutoEqService" in manifest
 print("APK audit: no screen-sharing permission, service, capture API, unused models or native libraries; ARM64-compatible Java/Dex PASSED")
else:
 raise ValueError(mode)
