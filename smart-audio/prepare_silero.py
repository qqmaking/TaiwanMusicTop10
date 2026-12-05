#!/usr/bin/env python3
"""Download the exact upstream MIT weights, validate Git blob, and run actual ONNX inference."""
import hashlib,pathlib,subprocess,sys
import numpy as np
import onnxruntime as ort
out=pathlib.Path(sys.argv[1])/"app/src/main/assets/audio_ai"
out.mkdir(parents=True,exist_ok=True)
base="https://raw.githubusercontent.com/snakers4/silero-vad/60b7ffa243625ebdc1070275a29f18c87843786a/"
name="silero_vad_16k_op15.onnx"
def download(url,path):
 subprocess.run(["curl","--fail","--location","--silent","--show-error","--connect-timeout","15","--max-time","120","--output",str(path),url],check=True)
model=out/name
download(base+"src/silero_vad/data/"+name,model)
data=model.read_bytes()
assert len(data)==1289603
assert hashlib.sha1(b"blob "+str(len(data)).encode()+b"\0"+data).hexdigest()=="625ad8909b1abdba2292f3a9a10db6864fd5d561","Silero Git blob verification failed"
download(base+"LICENSE",out/"LICENSE-SILERO-MIT.txt")
assert "Silero Team" in (out/"LICENSE-SILERO-MIT.txt").read_text() and "MIT License" in (out/"LICENSE-SILERO-MIT.txt").read_text()
(out/"SILERO-NOTICE.txt").write_text("Silero VAD 6.2.2, Copyright Silero Team, MIT. Source: "+base+"\nGit blob: 625ad8909b1abdba2292f3a9a10db6864fd5d561\nSHA256: "+hashlib.sha256(data).hexdigest()+"\n")
opts=ort.SessionOptions()
opts.inter_op_num_threads=opts.intra_op_num_threads=1
s=ort.InferenceSession(str(model),sess_options=opts,providers=["CPUExecutionProvider"])
assert {i.name for i in s.get_inputs()}=={"input","state","sr"}
assert {o.name for o in s.get_outputs()}=={"output","stateN"}
rate=next(i for i in s.get_inputs() if i.name=="sr")
assert len(rate.shape) in (0,1)
sr=np.array(16000,dtype=np.int64) if len(rate.shape)==0 else np.array([16000],dtype=np.int64)
state=np.zeros((2,1,128),dtype=np.float32)
context=np.zeros(64,dtype=np.float32)
probs=[]
for i in range(8):
 chunk=np.zeros(512,dtype=np.float32) if i<4 else (.1*np.sin(2*np.pi*440*np.arange(512)/16000)).astype(np.float32)
 frame=np.concatenate((context,chunk))[None,:]
 prob,state=s.run(["output","stateN"],{"input":frame,"state":state,"sr":sr})
 assert prob.shape==(1,1) and state.shape==(2,1,128)
 assert np.isfinite(prob).all() and np.isfinite(state).all() and 0<=float(prob[0,0])<=1
 probs.append(float(prob[0,0]))
 context=chunk[-64:]
assert max(probs[:4])<.5,"Silence smoke test"
print("Official Silero VAD Git blob, MIT license, actual ONNX recurrent-state CPU inference and silence tests PASSED")
print("Silero SHA256:",hashlib.sha256(data).hexdigest())
