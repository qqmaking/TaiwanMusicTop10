package tw.qqmaking.indexcapsule;
import android.content.*;
import android.provider.Settings;
import tw.audio.smart.BootPrefs;
public final class TickerModule {
 private TickerModule(){}
 public static boolean running(){return TickerService.active;}
 public static String permissions(Context c){return "浮窗："+(Settings.canDrawOverlays(c)?"已允許":"尚未允許")+"・桌面偵測："+(HomeGate.allowed(c)?"已允許":"尚未允許");}
 public static boolean startAtBoot(Context c){
  if(!Settings.canDrawOverlays(c)||!HomeGate.allowed(c)){BootPrefs.ticker(c,"缺少權限："+permissions(c));return false;}
  BootPrefs.ticker(c,"已提出啟動請求，等待服務確認");
  try{c.startForegroundService(new Intent(c,TickerService.class).putExtra("from_boot",true));return true;}
  catch(RuntimeException e){BootPrefs.ticker(c,"系統拒絕："+e.getClass().getSimpleName());return false;}
 }
 public static void stop(Context c){c.getSharedPreferences("ticker",Context.MODE_PRIVATE).edit().putBoolean("ticker_enabled",false).apply();c.stopService(new Intent(c,TickerService.class));}
}
