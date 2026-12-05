#!/usr/bin/env python3
"""Pin the published YAMNet classification artifact; fail closed if verification fails."""
import hashlib, pathlib, subprocess, sys, tempfile, zipfile
root=pathlib.Path(sys.argv[1])
out=root/"app/src/main/assets/audio_ai"
out.mkdir(parents=True,exist_ok=True)
model=out/"yamnet.tflite"
sha="4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf"
urls=[
 "https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/1/yamnet.tflite",
 "https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet/resolve/main/yamnet.tflite"
]
for url in urls:
 try:
  subprocess.run(["curl","--fail","--location","--silent","--show-error","--connect-timeout","15","--max-time","120","--output",str(model),url],check=True)
  if hashlib.sha256(model.read_bytes()).hexdigest()==sha:break
 except (OSError,subprocess.CalledProcessError):pass
else:
 model.unlink(missing_ok=True)
 raise SystemExit("Unable to retrieve pinned YAMNet artifact with expected SHA256")
with zipfile.ZipFile(model) as z:
 labels=[n for n in z.namelist() if n.rsplit("/",1)[-1]=="yamnet_label_list.txt"]
 assert len(labels)==1,"Missing embedded YAMNet class map"
 data=z.read(labels[0])
 assert len(data.decode("utf-8-sig").splitlines())==521
 assert "Music" in data.decode("utf-8-sig").splitlines()
 (out/"yamnet_label_list.txt").write_bytes(data)
subprocess.run(["curl","--fail","--location","--silent","--show-error","--max-time","60","--output",str(out/"LICENSE-APACHE-2.0.txt"),"https://www.apache.org/licenses/LICENSE-2.0.txt"],check=True)
assert "Apache License" in (out/"LICENSE-APACHE-2.0.txt").read_text()
(out/"NOTICE.txt").write_text("YAMNet / TensorFlow and MediaPipe authors. Apache-2.0. Model source: https://github.com/tensorflow/models/tree/master/research/audioset/yamnet\nDistribution: https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet\nSHA256: "+sha+"\n")
print("Pinned YAMNet model SHA256 and embedded 521-label map PASSED")
