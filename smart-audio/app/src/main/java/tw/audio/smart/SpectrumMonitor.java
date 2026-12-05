/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.media.audiofx.Visualizer;
import android.os.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

/** Explicitly authorized, FFT-only output-mix visualization. Never creates a projection or AudioRecord. */
final class SpectrumMonitor {
 enum State { WAITING, VALID, SILENT, UNAVAILABLE }
 static final class Snapshot {
  final State state;final SpectrumPolicy.Bands bands;final long at;final String info;final LoudnessModel.Reading level;
  Snapshot(State state,SpectrumPolicy.Bands bands,String info){this(state,bands,info,LoudnessModel.UNKNOWN);}
  Snapshot(State state,SpectrumPolicy.Bands bands,String info,LoudnessModel.Reading level){this.state=state;this.bands=bands;this.info=info;this.level=level;at=SystemClock.elapsedRealtime();}
 }
 private final HandlerThread thread=new HandlerThread("Audio-Spectrum",android.os.Process.THREAD_PRIORITY_BACKGROUND);
 private final Handler handler;
 private final AtomicInteger generation=new AtomicInteger();
 private volatile boolean active,closed;
 private volatile Snapshot latest=new Snapshot(State.WAITING,null,"等待媒體頻譜");
 // Worker-thread only:
 private Visualizer visualizer;
 private boolean enabledByUs,meterEnabled;
 private final LoudnessModel loudness=new LoudnessModel();
 private final Visualizer.MeasurementPeakRms meter=new Visualizer.MeasurementPeakRms();
 private byte[] fft;
 private SpectrumPolicy.Bands smoothed;
 private int good;
 SpectrumMonitor(){thread.start();handler=new Handler(thread.getLooper());}
 Snapshot snapshot(){return latest;}
 void start(){
  if(closed||active)return;
  active=true;int token=generation.incrementAndGet();
  latest=new Snapshot(State.WAITING,null,"等待可分析的播放頻譜");
  handler.post(()->poll(token));
 }
 void stop(){
  if(!active)return;
  active=false;generation.incrementAndGet();
  latest=new Snapshot(State.WAITING,null,"頻譜分析暫停");
  handler.removeCallbacksAndMessages(null);handler.post(this::release);
 }
 void restart(){if(active){stop();start();}}
 void close(){
  if(closed)return;
  closed=true;active=false;generation.incrementAndGet();
  handler.removeCallbacksAndMessages(null);
  handler.post(()->{release();thread.quitSafely();});
 }
 private boolean live(int token){return active&&!closed&&generation.get()==token;}
 private void post(int token,State state,SpectrumPolicy.Bands b,String info){
  if(live(token))latest=new Snapshot(state,b,info);
 }
 private void release(){
  Visualizer v=visualizer;visualizer=null;
  boolean owned=enabledByUs;enabledByUs=false;
  if(v!=null){if(owned)try{v.setEnabled(false);}catch(RuntimeException ignored){}try{v.release();}catch(RuntimeException ignored){}}
  if(fft!=null)Arrays.fill(fft,(byte)0);fft=null;smoothed=null;good=0;meterEnabled=false;loudness.reset();
 }
 private void open(){
  Visualizer v=new Visualizer(0);
  visualizer=v;
  int[] range=Visualizer.getCaptureSizeRange();
  if(range==null||range.length!=2||range[0]<8||range[1]<range[0])throw new IllegalStateException("capture size range");
  int cap=Integer.highestOneBit(Math.min(4096,range[1]));
  if(cap<range[0])cap=range[0];
  if(v.getEnabled())throw new IllegalStateException("visualizer already enabled");
  if(v.setCaptureSize(cap)!=Visualizer.SUCCESS)throw new IllegalStateException("capture size rejected");
  if(v.setScalingMode(Visualizer.SCALING_MODE_AS_PLAYED)!=Visualizer.SUCCESS)throw new IllegalStateException("scaling unsupported");
  if(v.setEnabled(true)!=Visualizer.SUCCESS)throw new IllegalStateException("enable rejected");
  enabledByUs=true;
  try{meterEnabled=v.setMeasurementMode(Visualizer.MEASUREMENT_MODE_PEAK_RMS)==Visualizer.SUCCESS;}catch(RuntimeException e){meterEnabled=false;}
  fft=new byte[v.getCaptureSize()];
 }
 private void poll(int token){
  if(!live(token))return;
  long delay=550;
  try{
   if(visualizer==null)open();
   if(!live(token)){release();return;}
   int rc=visualizer.getFft(fft);
   if(rc!=Visualizer.SUCCESS)throw new IllegalStateException("getFft="+rc);
   SpectrumPolicy.Bands b=SpectrumPolicy.read(fft,visualizer.getSamplingRate());
   Arrays.fill(fft,(byte)0);
   if(!b.audible()){
    good=0;smoothed=null;loudness.reset();post(token,State.SILENT,null,"無有效頻譜：靜音或系統限制，保留原音");
   }else{
    smoothed=SpectrumPolicy.smooth(smoothed,b);
    LoudnessModel.Reading level=LoudnessModel.UNKNOWN;
    if(meterEnabled){
     try{if(visualizer.getMeasurementPeakRms(meter)==Visualizer.SUCCESS)level=loudness.update(meter.mPeak,meter.mRms);else loudness.reset();}
     catch(RuntimeException e){meterEnabled=false;loudness.reset();}
    }
    if(++good>=2){good=2;if(live(token))latest=new Snapshot(State.VALID,smoothed,level.valid()?"取得播放頻譜與峰值／RMS":"取得系統播放頻譜",level);}
    else post(token,State.WAITING,null,"確認頻譜穩定度");
   }
  }catch(RuntimeException|LinkageError e){
   release();post(token,State.UNAVAILABLE,null,"Visualizer 未開放或不相容；退回基礎 EQ");delay=15000;
  }
  if(live(token))handler.postDelayed(()->poll(token),delay);
 }
}
