/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.audiofx.AudioEffect;
import android.os.*;
import java.util.*;

/** User-enabled, non-capturing background EQ. No MediaProjection or AudioRecord in this service. */
public final class AutoEqService extends Service {
 static final String START="tw.audio.smart.AUTO_START",STOP="tw.audio.smart.AUTO_STOP";
 static final int NOTIFICATION=102;
 static volatile boolean running;
 static volatile String status="自啟動尚未啟用",effectStatus="未套用基礎 EQ",scene="原音";
 private static AutoEqService current; // Accessed only on the main looper.
 private final Handler main=new Handler(Looper.getMainLooper());
 private final LinkedHashSet<Integer> knownSessions=new LinkedHashSet<>();
 private EffectController controller;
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
  // Only active EQ needs smoothing; no CPU audio sampling or AI inference in this service.
  evaluate();
  main.postDelayed(this,AudioService.running?2000:media||game?600:2500);
 }};
 @Override public IBinder onBind(Intent i){return null;}
 static void start(Context c){c.startForegroundService(new Intent(c,AutoEqService.class).setAction(START));}
 static void stop(Context c){c.stopService(new Intent(c,AutoEqService.class));}
 static Set<Integer> sessionsForAi(){return current==null?Collections.emptySet():new LinkedHashSet<>(current.knownSessions);}
 static void suspendForAi(){if(current!=null)current.releaseForAi();}
 static void resumeAfterAi(){if(current!=null)current.evaluate();}
 private void releaseForAi(){
  if(controller!=null){controller.shutdown();controller=null;}
  lastMode=-1;status="已切換至 AI 分析，基礎 EQ 已釋放";effectStatus="AI 處理中";scene="原音";
 }
 private Notification notification(){
  AudioService.channel(this);
  PendingIntent open=PendingIntent.getActivity(this,30,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  PendingIntent end=PendingIntent.getService(this,31,new Intent(this,AutoEqService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,AudioService.CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("AI Smart Audio・自啟動")
   .setContentText("基礎 EQ 待命，不擷取音訊；AI 需另外授權").setOngoing(true).setContentIntent(open)
   .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"停止基礎 EQ",end).build()).build();
 }
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(i!=null&&STOP.equals(i.getAction())){AutoPreferences.pause(this);stopSelf();return START_NOT_STICKY;}
  if(!AutoPreferences.allowed(this)){stopSelf();return START_NOT_STICKY;}
  try{
   // This service's declared use is continuous user-requested external EQ control,
   // not media playback or projection. On Android 14+ specialUse is required.
   startForeground(NOTIFICATION,notification(),Build.VERSION.SDK_INT>=34?ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE:0);
   boolean newGlobal=AutoPreferences.global(this);
   if(running){
    if(newGlobal!=global){global=newGlobal;dropController();}
    evaluate();return START_STICKY;
   }
   global=newGlobal;manager=getSystemService(AudioManager.class);
   current=this;running=true;destroying=false;lastMode=-1;
   IntentFilter f=new IntentFilter();f.addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION);f.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
   if(Build.VERSION.SDK_INT>=33)registerReceiver(sessions,f,Context.RECEIVER_EXPORTED);else registerReceiver(sessions,f);
   registered=true;
   manager.registerAudioPlaybackCallback(playback,main);playbackRegistered=true;
   manager.registerAudioDeviceCallback(devices,main);deviceRegistered=true;
   updateUsage(manager.getActivePlaybackConfigurations());
   main.post(tick);
   return START_STICKY;
  }catch(RuntimeException e){status="自啟動失敗："+e.getClass().getSimpleName();stopSelf();return START_NOT_STICKY;}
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
  if(change&&controller!=null)controller.retryUnavailable();
  evaluate();
 }
 private void routeChanged(){
  if(destroying)return;
  // Reacquire only on a real route change rather than polling for unsupported effects.
  if(controller!=null)controller.retryUnavailable();
  evaluate();
 }
 private void dropController(){if(controller!=null){controller.shutdown();controller=null;}lastMode=-1;}
 private void evaluate(){
  if(destroying||!running)return;
  if(!AutoPreferences.allowed(this)){dropController();return;}
  if(AudioService.running){releaseForAi();return;}
  if(!AutoPolicy.shouldApply(true,false,false,media,game,blocked)){
   if(controller!=null&&lastMode!=0){controller.set(AcousticDsp.ORIGINAL);lastMode=0;}
   status=blocked?"非媒體音訊／混合情境，保留原音":"自啟動待命，等待媒體或遊戲";
   scene="原音";effectStatus="未套用基礎 EQ";
   return;
  }
  AcousticDsp.Profile p=AutoPolicy.baseline(media,game,blocked);
  if(controller==null){
   controller=new EffectController(global);
   for(int id:knownSessions)controller.open(id);
   lastMode=-1;
  }
  if(lastMode!=p.mode){controller.set(p);lastMode=p.mode;}else controller.tick();
  status="基礎 EQ 自動模式（無 AI 擷取）";
  scene=p.mode==4?"遊戲・基礎 EQ":"媒體・基礎 EQ";
  effectStatus=controller.status();
 }
 @Override public void onDestroy(){
  destroying=true;main.removeCallbacks(tick);
  if(registered)try{unregisterReceiver(sessions);}catch(RuntimeException ignored){}
  if(manager!=null){
   if(playbackRegistered)try{manager.unregisterAudioPlaybackCallback(playback);}catch(RuntimeException ignored){}
   if(deviceRegistered)try{manager.unregisterAudioDeviceCallback(devices);}catch(RuntimeException ignored){}
  }
  dropController();knownSessions.clear();
  if(current==this){current=null;running=false;}
  if(!status.startsWith("自啟動失敗"))status=AutoPreferences.enabled(this)?"基礎 EQ 已停止":"自啟動尚未啟用";
  scene="原音";effectStatus="已釋放基礎 EQ";stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
 }
}
