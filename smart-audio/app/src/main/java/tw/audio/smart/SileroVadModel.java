/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.content.Context;
import android.util.Log;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.util.*;

/** Official Silero VAD v6.2.2, 16 kHz ONNX. Only used on explicitly consented contiguous PCM. */
final class SileroVadModel implements AutoCloseable {
 private final OrtEnvironment env;
 private final OrtSession session;
 private final long[] rateShape;
 private boolean available=true;
 private SileroVadModel(Context context)throws Exception{
  byte[] model;
  try(InputStream in=context.getAssets().open("audio_ai/silero_vad_16k_op15.onnx");ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);model=out.toByteArray();
  }
  env=OrtEnvironment.getEnvironment();
  OrtSession loaded;
  try(OrtSession.SessionOptions options=new OrtSession.SessionOptions()){
   options.setIntraOpNumThreads(1);options.setInterOpNumThreads(1);
   loaded=env.createSession(model,options);
  }
  try{
   if(!loaded.getInputNames().equals(new HashSet<>(Arrays.asList("input","state","sr")))||
      !loaded.getOutputNames().equals(new HashSet<>(Arrays.asList("output","stateN"))))
    throw new IOException("Unexpected Silero tensor names");
   long[] rs=((TensorInfo)loaded.getInputInfo().get("sr").getInfo()).getShape();
   if(rs.length==0)rateShape=new long[0];
   else if(rs.length==1&&(rs[0]==1||rs[0]==-1))rateShape=new long[]{1};
   else throw new IOException("Unexpected Silero sample-rate shape");
  }catch(Exception e){loaded.close();throw e;}
  session=loaded;
 }
 static SileroVadModel tryOpen(Context context){
  try{return new SileroVadModel(context);}
  catch(Exception|LinkageError e){Log.w("SmartAudio","Silero unavailable; YAMNet fallback",e);return null;}
 }
 boolean usable(){return available;}
 /** Fraction of 32-ms chunks with confident speech. Separate capture windows are NOT joined. */
 float speechFraction(float[] pcm){
  if(!available||pcm==null||pcm.length<512)return Float.NaN;
  float[] frame=new float[576],state=new float[256];
  int chunks=pcm.length/512,positive=0,valid=0;
  try(OnnxTensor sampleRate=OnnxTensor.createTensor(env,LongBuffer.wrap(new long[]{16000}),rateShape)){
   for(int i=0;i<chunks;i++){
    System.arraycopy(pcm,i*512,frame,64,512);
    try(OnnxTensor input=OnnxTensor.createTensor(env,FloatBuffer.wrap(frame),new long[]{1,576});
        OnnxTensor memory=OnnxTensor.createTensor(env,FloatBuffer.wrap(state),new long[]{2,1,128})){
     Map<String,OnnxTensor> inputs=new HashMap<>();
     inputs.put("input",input);inputs.put("state",memory);inputs.put("sr",sampleRate);
     try(OrtSession.Result result=session.run(inputs)){
      Object raw=result.get("output").orElseThrow().getValue();
      Object memoryOut=result.get("stateN").orElseThrow().getValue();
      if(!(raw instanceof float[][])||!(memoryOut instanceof float[][][]))throw new IOException("Unexpected Silero output types");
      float[][] probability=(float[][])raw;float[][][] next=(float[][][])memoryOut;
      if(probability.length!=1||probability[0].length!=1||next.length!=2||next[0].length!=1||next[1].length!=1||next[0][0].length!=128||next[1][0].length!=128)
       throw new IOException("Unexpected Silero output shapes");
      float v=probability[0][0];
      if(!Float.isFinite(v)||v<0||v>1)throw new IOException("Invalid Silero confidence");
      if(v>=.65f)positive++;valid++;
      System.arraycopy(next[0][0],0,state,0,128);System.arraycopy(next[1][0],0,state,128,128);
     }
    }
    System.arraycopy(frame,512,frame,0,64);
   }
   return valid==0?Float.NaN:(float)positive/valid;
  }catch(Exception|LinkageError e){
   available=false;Log.w("SmartAudio","Silero inference failed; use YAMNet only",e);return Float.NaN;
  }finally{Arrays.fill(frame,0);Arrays.fill(state,0);}
 }
 @Override public void close(){try{session.close();}catch(OrtException ignored){}}
}
