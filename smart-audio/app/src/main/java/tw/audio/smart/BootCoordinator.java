/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.*;
import tw.qqmaking.indexcapsule.TickerModule;

final class BootCoordinator {
 private static final String CHANNEL="boot_center";
 static final int NOTICE=101;
 static boolean canNotify(Context c){
  if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  return nm!=null&&nm.areNotificationsEnabled();
 }
 static void dispatch(Context c){
  AutoPreferences.newBoot(c);
  List<BootPlan.Module> plan=BootPlan.select(BootPrefs.master(c),BootPrefs.diagnostics(c),AutoPreferences.enabled(c),BootPrefs.tickerEnabled(c),BootPrefs.shortcuts(c),!BootPrefs.apps(c).isEmpty());
  BootPrefs.begin(c,plan);
  if(!BootPrefs.master(c))return;
  boolean audioFailed=false,tickerFailed=false;
  boolean shortcutReady=false;
  for(BootPlan.Module m:plan){
   switch(m){
    case DIAGNOSTICS:
     try{
      BatteryManager battery=c.getSystemService(BatteryManager.class);
      int pct=battery==null?-1:battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
      PowerManager power=c.getSystemService(PowerManager.class);
      BootPrefs.report(c,"Android "+Build.VERSION.RELEASE+"・電量 "+(pct>=0&&pct<=100?pct+"%":"未知")+"・省電模式 "+(power==null?"未知":power.isPowerSaveMode()?"開啟":"關閉"));
     }catch(RuntimeException e){BootPrefs.report(c,"檢查失敗："+e.getClass().getSimpleName());}
     break;
    case AUDIO:
     BootPrefs.audio(c,"已提出啟動請求，等待服務確認");
     try{AutoEqService.startAtBoot(c);}
     catch(RuntimeException e){audioFailed=true;BootPrefs.audio(c,"系統拒絕："+e.getClass().getSimpleName());}
     break;
    case TICKER:
     tickerFailed=!TickerModule.startAtBoot(c);
     break;
    case SHORTCUTS:
     shortcutReady=true;
     BootPrefs.shortcutResult(c,"已準備 "+BootPrefs.apps(c).size()+" 個捷徑；需由使用者點選");
     break;
   }
  }
  if(BootPrefs.notifyBoot(c)||shortcutReady||audioFailed||tickerFailed){
   if(!canNotify(c)){
    if(shortcutReady)BootPrefs.shortcutResult(c,"通知未允許；可從管理中心手動開啟");
    return;
   }
   try{
    NotificationManager nm=c.getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel(CHANNEL,"開機任務摘要",NotificationManager.IMPORTANCE_DEFAULT));
    NotificationChannel ch=nm.getNotificationChannel(CHANNEL);
    if(ch==null||ch.getImportance()==NotificationManager.IMPORTANCE_NONE){
     if(shortcutReady)BootPrefs.shortcutResult(c,"開機通知頻道已關閉；可從管理中心開啟");
     return;
    }
    PendingIntent open=PendingIntent.getActivity(c,2,new Intent(c,MainActivity.class).putExtra("show_shortcuts",shortcutReady),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    String msg=shortcutReady?"常用 App 已準備，點擊通知後選擇開啟":(audioFailed||tickerFailed)?"部分模組啟動受系統限制，點擊查看":"已收到開機事件，點擊查看模組結果";
    nm.notify(NOTICE,new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle("開機自啟動管理中心").setContentText(msg).setAutoCancel(true).setContentIntent(open).build());
   }catch(RuntimeException e){if(shortcutReady)BootPrefs.shortcutResult(c,"通知失敗；可從管理中心手動開啟");}
  }
 }
}
