/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
import android.content.*;
import android.os.SystemClock;
import java.text.DateFormat;
import java.util.*;

public final class BootPrefs {
 private static final String FILE="boot_center",MASTER="master",REPORT="diagnostics",SHORTCUTS="shortcuts",TICKER="ticker_boot",TICKER_TEXT="ticker_text",APPS="apps",NOTIFY="notify",AT="last_at",UPTIME="uptime",REPORT_TEXT="report_text",AUDIO_TEXT="audio_text",SHORTCUT_TEXT="shortcut_text",PLAN="last_plan";
 static SharedPreferences prefs(Context c){return c.getSharedPreferences(FILE,Context.MODE_PRIVATE);}
 static boolean master(Context c){return prefs(c).getBoolean(MASTER,true);}
 static void master(Context c,boolean b){prefs(c).edit().putBoolean(MASTER,b).apply();}
 static boolean diagnostics(Context c){return prefs(c).getBoolean(REPORT,true);}
 static void diagnostics(Context c,boolean b){prefs(c).edit().putBoolean(REPORT,b).apply();}
 static boolean tickerEnabled(Context c){return prefs(c).getBoolean(TICKER,false);}
 static void tickerEnabled(Context c,boolean b){prefs(c).edit().putBoolean(TICKER,b).apply();}
 public static void ticker(Context c,String s){prefs(c).edit().putString(TICKER_TEXT,s).apply();}
 static boolean shortcuts(Context c){return prefs(c).getBoolean(SHORTCUTS,false);}
 static void shortcuts(Context c,boolean b){prefs(c).edit().putBoolean(SHORTCUTS,b).apply();}
 static boolean notifyBoot(Context c){return prefs(c).getBoolean(NOTIFY,false);}
 static void notifyBoot(Context c,boolean b){prefs(c).edit().putBoolean(NOTIFY,b).apply();}
 static Set<String> apps(Context c){return new TreeSet<>(prefs(c).getStringSet(APPS,Collections.emptySet()));}
 static void apps(Context c,Set<String> apps){prefs(c).edit().putStringSet(APPS,new HashSet<>(apps)).apply();}
 static void begin(Context c,List<BootPlan.Module> plan){
  prefs(c).edit().putLong(AT,System.currentTimeMillis()).putLong(UPTIME,SystemClock.elapsedRealtime())
   .putString(PLAN,master(c)?plan.toString():"總開關關閉")
   .putString(REPORT_TEXT,"未啟用").putString(AUDIO_TEXT,"未排入").putString(TICKER_TEXT,"未排入").putString(SHORTCUT_TEXT,"未排入").apply();
 }
 static void report(Context c,String s){prefs(c).edit().putString(REPORT_TEXT,s).apply();}
 static void audio(Context c,String s){prefs(c).edit().putString(AUDIO_TEXT,s).apply();}
 static void shortcutResult(Context c,String s){prefs(c).edit().putString(SHORTCUT_TEXT,s).apply();}
 static String summary(Context c){
  SharedPreferences p=prefs(c);long at=p.getLong(AT,0);
  if(at==0)return "尚未收到本版開機事件；重新開機解鎖後才會記錄。";
  return "收到開機事件："+DateFormat.getDateTimeInstance().format(new Date(at))+
   "\n事件送達時的系統運行時間："+(p.getLong(UPTIME,0)/1000)+" 秒"+
   "\n執行計畫："+p.getString(PLAN,"—")+
   "\n裝置檢查："+p.getString(REPORT_TEXT,"—")+
   "\n智慧音效："+p.getString(AUDIO_TEXT,"—")+
   "\n台股／新聞跑馬燈："+p.getString(TICKER_TEXT,"—")+
   "\n常用 App："+p.getString(SHORTCUT_TEXT,"—");
 }
}
