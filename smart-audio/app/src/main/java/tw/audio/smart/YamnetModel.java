/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.content.Context;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.DataType;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One CPU-only interpreter, initialized and invoked exclusively on the analysis worker. */
final class YamnetModel implements AutoCloseable {
 private final Interpreter interpreter;
 private final String[] labels;
 private final ByteBuffer input=ByteBuffer.allocateDirect(AcousticDsp.WINDOW*4).order(ByteOrder.nativeOrder());
 private final float[][] output=new float[1][521];
 YamnetModel(Context context)throws IOException{
  byte[] bytes;
  try(InputStream in=context.getAssets().open("audio_ai/yamnet.tflite");ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);bytes=out.toByteArray();
  }
  ByteBuffer model=ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());model.put(bytes).rewind();
  Interpreter loaded=new Interpreter(model,new Interpreter.Options().setNumThreads(1));
  try{
   if(loaded.getInputTensorCount()!=1||loaded.getOutputTensorCount()!=1||
      !Arrays.equals(loaded.getInputTensor(0).shape(),new int[]{15600})||
      !Arrays.equals(loaded.getOutputTensor(0).shape(),new int[]{1,521})||
      loaded.getInputTensor(0).dataType()!=DataType.FLOAT32||loaded.getOutputTensor(0).dataType()!=DataType.FLOAT32)
    throw new IOException("Unexpected YAMNet tensor schema");
   ArrayList<String> list=new ArrayList<>();
   try(BufferedReader reader=new BufferedReader(new InputStreamReader(context.getAssets().open("audio_ai/yamnet_label_list.txt"),StandardCharsets.UTF_8))){
    String line;while((line=reader.readLine())!=null)list.add(line.replace("\uFEFF","").trim());
   }
   if(list.size()!=521||!list.contains("Music"))throw new IOException("Unexpected YAMNet label map");
   labels=list.toArray(new String[0]);
  }catch(IOException|RuntimeException e){loaded.close();throw e;}
  interpreter=loaded;
 }
 AcousticDsp.Profile classify(float[] pcm,boolean game,AcousticDsp.Features features,float vad){
  input.clear();for(float value:pcm)input.putFloat(Math.max(-1,Math.min(1,value)));input.rewind();
  interpreter.run(input,output);
  return ScenePolicy.choose(output[0],labels,features,game,vad);
 }
 @Override public void close(){interpreter.close();}
}
