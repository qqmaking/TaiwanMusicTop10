/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.audiofx.AudioEffect;
import android.media.projection.*;
import android.os.*;
import java.util.Arrays;
import java.util.List;

public final class AudioService extends Service {
 static final String START="tw.audio.smart.START",STOP="tw.audio.smart.STOP",CHANNEL="audio_analysis";
 static volatile boolean running=false;
 static volatile String captureStatus="未啟動",effectStatus="未套用音效",scene="原音",levels="—";
 private final Handler main=new Handler(Looper.getMainLooper());
 private volatile boolean stop;
 private volatile AudioRecord recorder;
 private MediaProjection projection;
 private EffectController controller;
 private boolean registered=false;
 private Thread worker;
 private long lastWindow;
 private final MediaProjection.Callback callback=new MediaProjection.Callback(){@Override public void onStop(){finish("系統已停止音訊擷取");}};
 private final BroadcastReceiver sessions=new BroadcastReceiver(){
  @Override public void onReceive(Context c,Intent i){
   if(controller==null||stop)return;
   int id=i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION,-1);
   if(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION.equals(i.getAction()))controller.open(id);
   else if(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(i.getAction()))controller.close(id);
  }
 };
 private final Runnable tick=new Runnable(){public void run(){
  if(stop||controller==null)return;
  if(lastWindow>0&&SystemClock.elapsedRealtime()-lastWindow>8000){
   controller.set(AcousticDsp.ORIGINAL);scene="原音";captureStatus="未取得有效音訊（可能暫停或來源禁止擷取）";
  }
  controller.tick();effectStatus=controller.status();main.postDelayed(this,250);
 }};
 @Override public IBinder onBind(Intent i){return null;}
 static void channel(Context c){
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel(CHANNEL,"AI 音效背景服務",NotificationManager.IMPORTANCE_LOW));
 }
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(i==null){stopSelf();return START_NOT_STICKY;}
  if(STOP.equals(i.getAction())){AutoPreferences.pause(this);AutoEqService.stop(this);finish("已停止");return START_NOT_STICKY;}
  if(!START.equals(i.getAction())||running){return START_NOT_STICKY;}
  stop=false;captureStatus="正在取得 Android 音訊授權";effectStatus="未套用音效";scene="原音";levels="—";
  try{
   channel(this);
   PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   PendingIntent end=PendingIntent.getService(this,1,new Intent(this,AudioService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("AI Smart Audio").setContentText("僅本機分析獲准的播放音訊；點擊停止可恢復原音").setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"停止音效",end).build()).build();
   if(Build.VERSION.SDK_INT>=29)startForeground(100,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(100,n);
   Intent data=Build.VERSION.SDK_INT>=33?i.getParcelableExtra("projection",Intent.class):i.getParcelableExtra("projection");
   if(data==null)throw new IllegalArgumentException("Missing projection token");
   projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,data);
   if(projection==null)throw new SecurityException("Projection denied");
   projection.registerCallback(callback,main);
   // Release baseline control synchronously before creating any AI effect.
   running=true;AutoEqService.suspendForAi();
   controller=new EffectController(i.getBooleanExtra("global",false));
   for(int session:AutoEqService.sessionsForAi())controller.open(session);
   IntentFilter f=new IntentFilter();f.addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION);f.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
   if(Build.VERSION.SDK_INT>=33)registerReceiver(sessions,f,Context.RECEIVER_EXPORTED);else registerReceiver(sessions,f);
   registered=true;
   running=true;lastWindow=SystemClock.elapsedRealtime();
   worker=new Thread(this::analyze,"Audio-AI-Local");worker.start();
   main.post(tick);
  }catch(RuntimeException e){finish("啟動失敗："+e.getClass().getSimpleName());}
  return START_NOT_STICKY;
 }
 private AudioRecord makeRecord(int rate,int channels){
  int mask=channels==2?AudioFormat.CHANNEL_IN_STEREO:AudioFormat.CHANNEL_IN_MONO;
  int min=AudioRecord.getMinBufferSize(rate,mask,AudioFormat.ENCODING_PCM_16BIT);
  if(min<=0)return null;
  AudioRecord r=null;
  try{
   AudioPlaybackCaptureConfiguration cfg=new AudioPlaybackCaptureConfiguration.Builder(projection)
    .addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME).addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build();
   r=new AudioRecord.Builder().setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(mask).build())
    .setBufferSizeInBytes(Math.max(min,rate*channels*2/2)).setAudioPlaybackCaptureConfig(cfg).build();
   if(r.getState()==AudioRecord.STATE_INITIALIZED)return r;
  }catch(RuntimeException ignored){}
  if(r!=null)r.release();return null;
 }
 private boolean onlyGame(){
  try{
   AudioManager am=getSystemService(AudioManager.class);
   List<AudioPlaybackConfiguration> active=am.getActivePlaybackConfigurations();
   boolean game=false,media=false;
   for(AudioPlaybackConfiguration p:active){
    int u=p.getAudioAttributes().getUsage();
    if(u==AudioAttributes.USAGE_GAME)game=true;
    else if(u==AudioAttributes.USAGE_MEDIA||u==AudioAttributes.USAGE_UNKNOWN)media=true;
   }
   return game&&!media;
  }catch(RuntimeException e){return false;}
 }
 private void analyze(){
  AudioRecord local=null;float[] window=new float[AcousticDsp.WINDOW];short[] read=new short[4096];
  android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
  try(YamnetModel model=new YamnetModel(this);SileroVadModel vad=SileroVadModel.tryOpen(this)){
   if(stop)return;
   int rate=48000,channels=2;
   local=makeRecord(rate,channels);
   if(local==null){rate=16000;channels=1;local=makeRecord(rate,channels);}
   if(local==null){rate=44100;channels=2;local=makeRecord(rate,channels);}
   if(local==null)throw new IllegalStateException("AudioRecord unavailable");
   recorder=local;if(stop)return;
   local.startRecording();
   if(local.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("Capture not recording");
   main.post(()->{if(!stop)captureStatus="已授權，等待可擷取的媒體音訊";});
   AcousticDsp.Consensus gate=new AcousticDsp.Consensus();
   int count=0,phase=0,resampleCount=0,skip=0;double sum=0;
   while(!stop){
    int n=local.read(read,0,read.length,AudioRecord.READ_BLOCKING);
    if(n<0){if(!stop)throw new IllegalStateException("AudioRecord "+n);break;}
    for(int k=0;k+channels<=n&&!stop;k+=channels){
     if(skip>0){skip--;continue;}
     float mono=0;for(int c=0;c<channels;c++)mono+=read[k+c]/32768f;
     sum+=mono/channels;resampleCount++;phase+=16000;
     if(phase>=rate){
      phase-=rate;window[count++]=(float)(sum/resampleCount);sum=0;resampleCount=0;
      if(count==window.length){
       AcousticDsp.Features f=AcousticDsp.analyze(window);
       boolean game=onlyGame();
       // Speech detector only receives contiguous, consented PCM; skip silence and game-only material.
       float speech=f.rms>=.012&&!game&&vad!=null?vad.speechFraction(window):Float.NaN;
       AcousticDsp.Profile p=f.rms<.012?AcousticDsp.ORIGINAL:model.classify(window,game,f,speech);
       AcousticDsp.Profile decision=gate.accept(p);
       String meter=String.format(java.util.Locale.TAIWAN,"RMS %.1f dBFS · 低頻 %.0f%% · 中頻 %.0f%% · 高頻 %.0f%%",20*Math.log10(Math.max(1e-6,f.rms)),100*f.bass,100*f.mid,100*f.high);
       final boolean audible=f.rms>=.012;
       final String engine=Float.isFinite(speech)?String.format(java.util.Locale.TAIWAN,"YAMNet＋Silero・語音視窗 %.0f%%",speech*100):"YAMNet（Silero 未啟用或備援）";
       main.post(()->{
        if(stop||controller==null)return;
        lastWindow=SystemClock.elapsedRealtime();levels=meter;scene=ScenePolicy.name(decision.mode);
        captureStatus=audible?"已取得播放音訊・"+engine:"靜音或來源不允許擷取";
        controller.set(decision);effectStatus=controller.status();
       });
       Arrays.fill(window,0);count=phase=resampleCount=0;sum=0;skip=rate*3;
      }
     }
    }
   }
  }catch(Exception|LinkageError e){main.post(()->{if(!stop)finish("分析停止："+e.getClass().getSimpleName());});}
  finally{
   Arrays.fill(window,0);Arrays.fill(read,(short)0);
   recorder=null;if(local!=null){try{local.stop();}catch(RuntimeException ignored){}try{local.release();}catch(RuntimeException ignored){}}
  }
 }
 private void finish(String why){captureStatus=why;stop=true;stopSelf();}
 @Override public void onDestroy(){
  stop=true;running=false;main.removeCallbacks(tick);
  if(registered){try{unregisterReceiver(sessions);}catch(RuntimeException ignored){}registered=false;}
  if(controller!=null){controller.shutdown();controller=null;}
  AudioRecord r=recorder;if(r!=null)try{r.stop();}catch(RuntimeException ignored){}
  if(projection!=null){try{projection.unregisterCallback(callback);projection.stop();}catch(RuntimeException ignored){}projection=null;}
  scene="原音";effectStatus="已釋放本套件 EQ";stopForeground(STOP_FOREGROUND_REMOVE);
  AutoEqService.resumeAfterAi();
  super.onDestroy();
 }
}
