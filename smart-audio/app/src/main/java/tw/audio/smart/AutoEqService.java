/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.app.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.audiofx.AudioEffect;
import android.os.*;
import java.util.*;

/** User-enabled EQ based on the Android Visualizer output spectrum. */
public final class AutoEqService extends Service {
 static final String START="tw.audio.smart.AUTO_START",STOP="tw.audio.smart.AUTO_STOP";
 static final int NOTIFICATION=102;
 static final String CHANNEL="audio_analysis";
 static void channel(Context c){
  c.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"智慧音效背景服務",NotificationManager.IMPORTANCE_LOW));
 }
 static volatile boolean running;
 static volatile String status="自啟動尚未啟用",effectStatus="未套用 EQ",scene="原音",spectrumStatus="未啟動頻譜分析",levels="—";
 private final Handler main=new Handler(Looper.getMainLooper());
 private final LinkedHashSet<Integer> knownSessions=new LinkedHashSet<>();
 private EffectController controller;
 private SpectrumMonitor spectrum;
 private AudioManager manager;
 private boolean registered,playbackRegistered,deviceRegistered,destroying,global;
 private boolean media,game,blocked;
 private int lastMode=-1;
 private final AudioManager.AudioPlaybackCallback playback=new AudioManager.AudioPlaybackCallback(){
  @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> list){updateUsage(list);}
 };
 private final AudioDeviceCallback devices=new AudioDeviceCallback(){
  @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d){routeChanged();}
  @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d){routeChanged();}
 };
 private final BroadcastReceiver sessions=new BroadcastReceiver(){
  @Override public void onReceive(Context c,Intent i){
   if(destroying)return;
   int id=i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION,-1);
   if(id<=0)return;
   if(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION.equals(i.getAction())){
    if(knownSessions.size()<12||knownSessions.contains(id)){knownSessions.add(id);if(controller!=null)controller.open(id);}
   }else if(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(i.getAction())){
    knownSessions.remove(id);if(controller!=null)controller.close(id);
   }
   evaluate();
  }
 };
 private final Runnable tick=new Runnable(){public void run(){
  if(destroying)return;
  if(!AutoPreferences.allowed(AutoEqService.this)){stopSelf();return;}
  // Poll controls only while eligible; Visualizer runs on a background worker.
  evaluate();
  main.postDelayed(this,media||game?600:2500);
 }};
 @Override public IBinder onBind(Intent i){return null;}
 static void start(Context c){c.startForegroundService(new Intent(c,AutoEqService.class).setAction(START));}
 static void startAtBoot(Context c){c.startForegroundService(new Intent(c,AutoEqService.class).setAction(START).putExtra("from_boot",true));}
 static void stop(Context c){c.stopService(new Intent(c,AutoEqService.class));}
 private Notification notification(){
  channel(this);
  PendingIntent open=PendingIntent.getActivity(this,30,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  PendingIntent end=PendingIntent.getService(this,31,new Intent(this,AutoEqService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Speaker Studio・自啟動")
   .setContentText("免螢幕共享智慧 EQ；視系統支援分析頻譜").setOngoing(true).setContentIntent(open)
   .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"停止音效",end).build()).build();
 }
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(i!=null&&STOP.equals(i.getAction())){AutoPreferences.pause(this);stopSelf();return START_NOT_STICKY;}
  boolean fromBoot=i!=null&&i.getBooleanExtra("from_boot",false);
  if(!AutoPreferences.allowed(this)){if(fromBoot)BootPrefs.audio(this,"已取消：模組或總開關關閉");stopSelf();return START_NOT_STICKY;}
  try{
   // This service's declared use is continuous user-requested external EQ control,
   // not media playback. On Android 14+ specialUse is required.
   startForeground(NOTIFICATION,notification(),Build.VERSION.SDK_INT>=34?ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE:0);
   boolean newGlobal=AutoPreferences.global(this);
   if(running){
    if(newGlobal!=global){global=newGlobal;dropController();}
    evaluate();if(fromBoot)BootPrefs.audio(this,"音效背景服務已啟動；實際 EQ 視裝置支援");return START_STICKY;
   }
   global=newGlobal;manager=getSystemService(AudioManager.class);
   running=true;destroying=false;lastMode=-1;
   IntentFilter f=new IntentFilter();f.addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION);f.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
   if(Build.VERSION.SDK_INT>=33)registerReceiver(sessions,f,Context.RECEIVER_EXPORTED);else registerReceiver(sessions,f);
   registered=true;
   manager.registerAudioPlaybackCallback(playback,main);playbackRegistered=true;
   manager.registerAudioDeviceCallback(devices,main);deviceRegistered=true;
   updateUsage(manager.getActivePlaybackConfigurations());
   main.post(tick);
   if(fromBoot)BootPrefs.audio(this,"音效背景服務已啟動；實際 EQ 視裝置支援");
   return START_STICKY;
  }catch(RuntimeException e){status="自啟動失敗："+e.getClass().getSimpleName();if(fromBoot)BootPrefs.audio(this,status);stopSelf();return START_NOT_STICKY;}
 }
 private void updateUsage(List<AudioPlaybackConfiguration> list){
  if(destroying)return;
  boolean m=false,g=false,b=false;
  if(list!=null)for(AudioPlaybackConfiguration p:list){
   int u=p.getAudioAttributes().getUsage();
   if(u==AudioAttributes.USAGE_MEDIA)m=true;
   else if(u==AudioAttributes.USAGE_GAME)g=true;
   // Unknown, calls, alarms, accessibility and notifications are not eligible.
   else b=true;
  }
  boolean change=m!=media||g!=game||b!=blocked;
  media=m;game=g;blocked=b;
  if(change){if(controller!=null)controller.retryUnavailable();if(spectrum!=null)spectrum.restart();}
  evaluate();
 }
 private void routeChanged(){
  if(destroying)return;
  // Reacquire only on a real route change rather than polling for unsupported effects.
  if(controller!=null)controller.retryUnavailable();
  if(spectrum!=null)spectrum.restart();
  evaluate();
 }
 /** Available devices are not a verified active playback route. If any external
  *  media route is present, auto mode conservatively keeps the legacy curve. */
 private boolean internalOnly(){
  boolean speaker=false;
  try{
   for(AudioDeviceInfo device:manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)){
    int t=device.getType();
    if(t==AudioDeviceInfo.TYPE_BUILTIN_SPEAKER||t==AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE)speaker=true;
    else if(t!=AudioDeviceInfo.TYPE_BUILTIN_EARPIECE&&t!=AudioDeviceInfo.TYPE_TELEPHONY)return false;
   }
  }catch(RuntimeException e){return false;}
  return speaker;
 }
 private void stopSpectrum(){if(spectrum!=null)spectrum.stop();spectrumStatus="頻譜分析暫停";levels="—";}
 private void dropController(){stopSpectrum();if(controller!=null){controller.shutdown();controller=null;}lastMode=-1;}
 private void evaluate(){
  if(destroying||!running)return;
  if(!AutoPreferences.allowed(this)){dropController();return;}
  boolean unsafe=blocked;
  try{unsafe|=manager.getMode()!=AudioManager.MODE_NORMAL;}catch(RuntimeException e){unsafe=true;}
  if(!AutoPolicy.shouldApply(true,false,media,game,unsafe)){
   stopSpectrum();
   if(controller!=null&&lastMode!=0){controller.set(AcousticDsp.ORIGINAL);lastMode=0;}
   status=unsafe?"非媒體音訊／混合情境，保留原音":"自啟動待命，等待媒體或遊戲";
   scene="原音";effectStatus="未套用基礎 EQ";
   return;
  }
  AcousticDsp.Profile p=AutoPolicy.baseline(media,game,unsafe);
  boolean dynamic=false;
  if(AutoPreferences.spectrum(this)&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){
   if(spectrum==null)spectrum=new SpectrumMonitor();
   spectrum.start();SpectrumMonitor.Snapshot snapshot=spectrum.snapshot();
   spectrumStatus=snapshot.info;
   if(snapshot.state==SpectrumMonitor.State.VALID&&SystemClock.elapsedRealtime()-snapshot.at<=2500){
    double volume=Double.NaN;
    try{int max=manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);int min=manager.getStreamMinVolume(AudioManager.STREAM_MUSIC);if(max>min)volume=(double)(manager.getStreamVolume(AudioManager.STREAM_MUSIC)-min)/(max-min);}catch(RuntimeException ignored){}
    p=LoudnessModel.combine(SpectrumPolicy.profile(snapshot.bands,game&&!media,volume),snapshot.level);dynamic=true;
    levels=String.format(Locale.TAIWAN,"低頻 %.0f%%・中頻 %.0f%%・高頻 %.0f%%（相對頻譜能量）",100*snapshot.bands.low,100*snapshot.bands.mid,100*snapshot.bands.high);
    if(snapshot.bands.detail!=null)levels+=String.format(Locale.TAIWAN,"\n31 頻段分析・可解析 %d/31・頻譜熵 %.2f",snapshot.bands.detail.covered,snapshot.bands.detail.entropy);
    if(snapshot.level.valid())levels+=String.format(Locale.TAIWAN,"\n峰值 %.1f・RMS %.1f dBFS・緩慢衰減 %.1f dB",snapshot.level.peakDb,snapshot.level.rmsDb,snapshot.level.gainDb);
   }else if(snapshot.state==SpectrumMonitor.State.UNAVAILABLE){levels="—（基礎 EQ）";}
   else{p=AcousticDsp.ORIGINAL;levels="—";}
  }else{stopSpectrum();spectrumStatus="基礎 EQ：未啟用頻譜或未授予音訊權限";}
  if(controller==null){
   controller=new EffectController(global);
   for(int id:knownSessions)controller.open(id);
   lastMode=-1;
  }
  // The mode may be unchanged while the measured spectrum and safe attenuation change.
  int selected=AutoPreferences.prefs(this).getInt("speaker_profile",SpeakerPolicy.AUTO);
  int tuning=SpeakerPolicy.resolve(selected,internalOnly());
  int amount=AutoPreferences.prefs(this).getInt("speaker_strength",100);
  controller.set(p,tuning,amount);lastMode=p.mode;
  status=dynamic?"免螢幕共享・心理聲學自適應 EQ":"免螢幕共享・基礎 EQ／原音";
  scene=p.mode==7?"遊戲・頻譜 EQ":p.mode==6?"媒體・頻譜 EQ":p.mode==4?"遊戲・基礎 EQ":p.mode==5?"媒體・基礎 EQ":"原音";
  effectStatus=controller.status()+"\n喇叭調校："+SpeakerPolicy.LABELS[tuning]+"・"+SpeakerPolicy.strength(amount)+"%";
 }
 @Override public void onDestroy(){
  destroying=true;main.removeCallbacks(tick);
  if(registered)try{unregisterReceiver(sessions);}catch(RuntimeException ignored){}
  if(manager!=null){
   if(playbackRegistered)try{manager.unregisterAudioPlaybackCallback(playback);}catch(RuntimeException ignored){}
   if(deviceRegistered)try{manager.unregisterAudioDeviceCallback(devices);}catch(RuntimeException ignored){}
  }
  dropController();if(spectrum!=null){spectrum.close();spectrum=null;}knownSessions.clear();
  running=false;
  if(!status.startsWith("自啟動失敗"))status=AutoPreferences.enabled(this)?"基礎 EQ 已停止":"自啟動尚未啟用";
  scene="原音";effectStatus="已釋放基礎 EQ";stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
 }
}
