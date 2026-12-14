/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import android.content.Context;
import android.util.Log;
import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.audio.BaseAudioProcessor;
import java.nio.*;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** In-process decoded PCM only. No microphone, no network, no saved samples. */
public final class AdaptiveAudioProcessor extends BaseAudioProcessor {
 private static final ExecutorService ANALYSIS=Executors.newSingleThreadExecutor(r->{
  Thread t=new Thread(r,"Music-AudioAI");t.setDaemon(true);t.setPriority(Thread.MIN_PRIORITY);return t;
 });
 private final Context context;
 private final AtomicLong epoch=new AtomicLong();
 private final AtomicBoolean busy=new AtomicBoolean();
 private final AtomicBoolean modelFailed=new AtomicBoolean();
 private final AcousticDsp.Consensus consensus=new AcousticDsp.Consensus();
 private long workerEpoch=-1,renderEpoch=-1;
 private static final class Decision {
  final long epoch;final AcousticDsp.Profile profile;
  Decision(long epoch,AcousticDsp.Profile profile){this.epoch=epoch;this.profile=profile;}
 }
 private volatile Decision decision=new Decision(-1,AcousticDsp.ORIGINAL);
 private final float[] samples=new float[AcousticDsp.WINDOW];
 private int count,resamplePhase,resampleCount,framesUntilCapture;
 private double resampleSum;
 private float[] lowState=new float[0],upperState=new float[0],levelFrame=new float[0];
 private TrackLoudness loudness;
 private float lowGain=1,midGain=1,highGain=1,volume=1,loCoeff,hiCoeff,smooth;
 public AdaptiveAudioProcessor(Context context){this.context=context.getApplicationContext();}
 public void newTrack(){epoch.incrementAndGet();}
 @Override protected AudioFormat onConfigure(AudioFormat f){
  return f.encoding==C.ENCODING_PCM_16BIT&&f.sampleRate>=16000&&f.sampleRate<=192000&&f.channelCount>0&&f.channelCount<=8?f:AudioFormat.NOT_SET;
 }
 @Override protected void onFlush(){
  newTrack();renderEpoch=-1;
  int channels=Math.max(0,Math.min(8,inputAudioFormat.channelCount));
  lowState=new float[channels];upperState=new float[channels];
  int rate=Math.max(16000,inputAudioFormat.sampleRate);
  levelFrame=new float[channels];loudness=channels>0?new TrackLoudness(rate,channels):null;
  loCoeff=AcousticDsp.coefficient(rate,200);hiCoeff=AcousticDsp.coefficient(rate,4000);
  smooth=(float)(1-Math.exp(-1.0/(rate*.12)));
  lowGain=midGain=highGain=volume=1;
 }
 @Override protected void onReset(){newTrack();Arrays.fill(samples,0);count=0;resampleSum=0;resampleCount=0;lowState=new float[0];upperState=new float[0];levelFrame=new float[0];loudness=null;}
 private void beginEpoch(long generation){
  renderEpoch=generation;count=resamplePhase=resampleCount=framesUntilCapture=0;resampleSum=0;
  Arrays.fill(samples,0);
  Arrays.fill(lowState,0);Arrays.fill(upperState,0);
  lowGain=midGain=highGain=volume=1;
  if(loudness!=null)loudness.reset();
 }
 private void submit(long generation){
  if(modelFailed.get()||!busy.compareAndSet(false,true))return;
  final float[] window=samples.clone();
  try{ANALYSIS.execute(()->{
   try{
    if(generation!=epoch.get())return;
    AcousticDsp.Profile p=YamnetModel.instance(context).classify(window);
    if(generation!=epoch.get())return;
    if(workerEpoch!=generation){consensus.reset();workerEpoch=generation;}
    decision=new Decision(generation,consensus.accept(p));
   }catch(Exception|LinkageError e){
    modelFailed.set(true);decision=new Decision(generation,AcousticDsp.ORIGINAL);
    Log.w("MusicAudioAI","AI unavailable; preserving original PCM",e);
   }finally{Arrays.fill(window,0);busy.set(false);}
  });}catch(RuntimeException e){Arrays.fill(window,0);busy.set(false);}
 }
 private void capture(float mono,int rate,long generation){
  if(modelFailed.get())return;
  if(framesUntilCapture>0){framesUntilCapture--;return;}
  // Box-average downsampling: bounded CPU cost, no sample capture beyond this window.
  resampleSum+=mono;resampleCount++;resamplePhase+=AcousticDsp.RATE;
  if(resamplePhase>=rate){
   resamplePhase-=rate;samples[count++]=(float)(resampleSum/resampleCount);
   resampleSum=0;resampleCount=0;
   if(count==samples.length){submit(generation);Arrays.fill(samples,0);count=0;framesUntilCapture=rate*3;resamplePhase=0;}
  }
 }
 @Override public void queueInput(ByteBuffer in){
  // ExoPlayer drains its pipeline using AudioProcessor.EMPTY_BUFFER. Before the first
  // nonempty input, BaseAudioProcessor also uses that exact object as its output buffer.
  // Never clear it or call put on it with itself as the source.
  if(!in.hasRemaining())return;
  int size=in.remaining();ByteBuffer out=replaceOutputBuffer(size).order(ByteOrder.nativeOrder());
  in.order(ByteOrder.nativeOrder());
  int channels=inputAudioFormat.channelCount,rate=inputAudioFormat.sampleRate;
  if(channels<=0||lowState.length!=channels||loudness==null||levelFrame.length!=channels||rate<16000){copyRemaining(in,out);out.flip();return;}
  long generation=epoch.get();if(renderEpoch!=generation)beginEpoch(generation);
  Decision d=decision;AcousticDsp.Profile p=d.epoch==generation?d.profile:AcousticDsp.ORIGINAL;
  int frameBytes=channels*2;
  while(in.remaining()>=frameBytes){
   lowGain=AcousticDsp.approach(lowGain,p.low,smooth);
   midGain=AcousticDsp.approach(midGain,p.mid,smooth);
   highGain=AcousticDsp.approach(highGain,p.high,smooth);
   volume=AcousticDsp.approach(volume,p.volume,smooth);
   float mono=0;
   for(int ch=0;ch<channels;ch++){
    short raw=in.getShort();float x=raw/32768f;mono+=x;
    lowState[ch]+=loCoeff*(x-lowState[ch]);
    upperState[ch]+=hiCoeff*(x-upperState[ch]);
    if(lowGain==1&&midGain==1&&highGain==1&&volume==1)levelFrame[ch]=x;
    else{
     float lo=lowState[ch],mid=upperState[ch]-lo,hi=x-upperState[ch];
     levelFrame[ch]=(lo*lowGain+mid*midGain+hi*highGain)*volume;
    }
   }
   // Level every song independently of the AI classification result.
   // Measure after tonal DSP, so the old attenuation profile cannot fight leveling.
   loudness.process(levelFrame);
   for(int ch=0;ch<channels;ch++)out.putShort(AcousticDsp.pcm16(levelFrame[ch]));
   capture(mono/channels,rate,generation);
  }
  // Preserve any unexpected incomplete frame, never drop bytes.
  copyRemaining(in,out);out.flip();
 }
 private static void copyRemaining(ByteBuffer in,ByteBuffer out){
  // Empty sources need no copy (including when both references are the shared sentinel).
  if(in.hasRemaining())out.put(in);
 }
}
