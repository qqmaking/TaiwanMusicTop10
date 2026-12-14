/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart.network;

import android.app.*;
import android.content.*;
import android.net.*;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiInfo;
import android.os.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** User-enabled connectivity monitor. No forced reconnection or cellular routing. */
public final class WifiRescueService extends Service {
 private static final String PREFS="network_tuning", KEY="wifi_rescue",CHANNEL="boot_wifi_rescue";
 private static final int ID=404;
 private static volatile boolean running;
 private static volatile String status="尚未啟動";
 private final Handler main=new Handler(Looper.getMainLooper());
 private final Map<Network,NetworkCapabilities> wifi=new HashMap<>();
 private final Set<Network> blocked=new HashSet<>();
 private final RescuePolicy policy=new RescuePolicy();
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private ConnectivityManager cm;
 private WifiManager.WifiLock lock;
 private Network selected;
 private ConnectivityManager.NetworkCallback wifiCallback,defaultCallback;
 private volatile boolean alive;
 private boolean screenRegistered,probing,excluded;
 private long lastProbe=-120000;
 private volatile int generation;
 private String repairText="";
 private final Runnable tick=this::evaluate;
 private final BroadcastReceiver screen=new BroadcastReceiver(){
  @Override public void onReceive(Context c,Intent i){evaluate();}
 };
 public static boolean enabled(Context c){return c.getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean(KEY,false);}
 public static void enabled(Context c,boolean b){c.getSharedPreferences(PREFS,MODE_PRIVATE).edit().putBoolean(KEY,b).apply();}
 private static boolean allowed(Context c){return enabled(c)&&c.getSharedPreferences("boot_center",MODE_PRIVATE).getBoolean("master",true);}
 public static void sync(Context c){
  Intent i=new Intent(c,WifiRescueService.class);
  if(!allowed(c)){c.stopService(i);status="已停用";return;}
  if(running)return;
  try{c.startForegroundService(i);}catch(RuntimeException e){status="背景啟動受限："+e.getClass().getSimpleName();}
 }
 public static String status(Context c){return !allowed(c)?"已停用":status;}
 @Override public IBinder onBind(Intent i){return null;}
 private Notification notification(String text){
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Wi-Fi 智慧守護",NotificationManager.IMPORTANCE_LOW));
  Intent i=getPackageManager().getLaunchIntentForPackage(getPackageName());
  PendingIntent pi=i==null?null:PendingIntent.getActivity(this,ID,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_notify_sync)
    .setContentTitle("Wi-Fi 智慧守護").setContentText(text).setOngoing(true).setOnlyAlertOnce(true);
  if(pi!=null)b.setContentIntent(pi);
  return b.build();
 }
 private void publish(String value){
  if(value.equals(status))return;
  status=value;
  if(alive)try{getSystemService(NotificationManager.class).notify(ID,notification(value));}catch(RuntimeException ignored){}
 }
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(!allowed(this)){stopSelf();return START_NOT_STICKY;}
  if(alive)return START_STICKY;
  try{
   startForeground(ID,notification("等待 Wi-Fi 狀態"));
   cm=getSystemService(ConnectivityManager.class);
   if(cm==null)throw new IllegalStateException("No ConnectivityManager");
   alive=running=true;status="等待 Wi-Fi 狀態";
   wifiCallback=new ConnectivityManager.NetworkCallback(){
    @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities cap){wifi.put(n,cap);evaluate();}
    @Override public void onLost(Network n){wifi.remove(n);blocked.remove(n);evaluate();}
    @Override public void onBlockedStatusChanged(Network n,boolean value){if(value)blocked.add(n);else blocked.remove(n);evaluate();}
   };
   cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
     .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),wifiCallback,main);
   defaultCallback=new ConnectivityManager.NetworkCallback(){
    @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities c){evaluate();}
    @Override public void onLost(Network n){evaluate();}
   };
   cm.registerDefaultNetworkCallback(defaultCallback,main);
   IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_SCREEN_OFF);
   if(Build.VERSION.SDK_INT>=33)registerReceiver(screen,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screen,f);
   screenRegistered=true;evaluate();
   return START_STICKY;
  }catch(RuntimeException e){publish("守護服務受限："+e.getClass().getSimpleName());stopSelf();return START_NOT_STICKY;}
 }
 private static boolean cap(NetworkCapabilities c,int key){return c!=null&&c.hasCapability(key);}
 private boolean safeDefault(){
  try{
   Network n=cm.getActiveNetwork();
   NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);
   return c!=null&&!c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
     &&cap(c,NetworkCapabilities.NET_CAPABILITY_NOT_VPN)&&cm.getDefaultProxy()==null
     &&cm.getRestrictBackgroundStatus()==ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED;
  }catch(RuntimeException e){return false;}
 }
 private static boolean eligible(NetworkCapabilities c){
  return c!=null&&c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
   &&cap(c,NetworkCapabilities.NET_CAPABILITY_INTERNET)&&cap(c,NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
   &&cap(c,NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)&&cap(c,NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
   &&cap(c,NetworkCapabilities.NET_CAPABILITY_NOT_METERED)&&!cap(c,NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
 }
 private void releaseLock(){
  if(lock!=null){try{if(lock.isHeld())lock.release();}catch(RuntimeException ignored){}lock=null;}
 }
 private boolean requestLock(boolean wanted){
  if(!wanted){releaseLock();return false;}
  try{
   if(lock==null){
    WifiManager wm=getApplicationContext().getSystemService(WifiManager.class);
    if(wm==null)return false;
    lock=wm.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY,"BootCenter:WiFiRescue");
    lock.setReferenceCounted(false);lock.acquire();
   }
   return lock.isHeld();
  }catch(RuntimeException e){releaseLock();return false;}
 }
 private Network choose(){
  Network active=cm.getActiveNetwork();
  if(active!=null&&wifi.containsKey(active))return active;
  // Never guess which of two simultaneous Wi-Fi connections is the target.
  return wifi.size()==1?wifi.keySet().iterator().next():null;
 }
 private void evaluate(){
  main.removeCallbacks(tick);
  if(!alive)return;
  if(!allowed(this)){stopSelf();return;}
  try{
   Network n=choose();
   if(!Objects.equals(n,selected)){
    releaseLock();selected=n;policy.reset();generation++;repairText="";excluded=false;
   }
   NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);
   String reason=n==null?"等待 Wi-Fi／多重連線不猜測":cap(c,NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)?"需登入 Wi-Fi，不嘗試強化":!safeDefault()?"系統路由、VPN、代理或省流限制":!eligible(c)||blocked.contains(n)?"網路受限／計量，交由系統":"";
   if(!reason.isEmpty()){
    if(!excluded){generation++;excluded=true;}
    policy.step(SystemClock.elapsedRealtime(),RescuePolicy.State.EXCLUDED);
    releaseLock();repairText="";publish(reason);return;
   }
   excluded=false;
   boolean healthy=cap(c,NetworkCapabilities.NET_CAPABILITY_VALIDATED);
   long now=SystemClock.elapsedRealtime();
   RescuePolicy.State state=healthy?RescuePolicy.State.HEALTHY:RescuePolicy.State.UNVALIDATED;
   if(policy.step(now,state)&&!blocked.contains(n)&&!probing&&now-lastProbe>=RescuePolicy.COOLDOWN){
    lastProbe=now;repairText="正在確認修復條件";probe(n,generation);
   }
   int rssi=c.getSignalStrength();
   if(!RescuePolicy.validRssi(rssi)&&c.getTransportInfo() instanceof WifiInfo)
    rssi=((WifiInfo)c.getTransportInfo()).getRssi();
   boolean weak=RescuePolicy.validRssi(rssi)&&rssi<-78;
   PowerManager pm=getSystemService(PowerManager.class);
   boolean held=requestLock(!healthy&&policy.active()&&RescuePolicy.mayRequestLock(pm!=null&&pm.isInteractive(),rssi,lock!=null&&lock.isHeld()));
   if(healthy)repairText="";
   String phase=healthy?(policy.attempts()>0?"網路已恢復・穩定觀察":weak?"網路正常・訊號偏弱，保留系統漫遊":"網路正常・自動守護"):
     policy.active()?(held?"自動急救・已請求低延遲":weak?"自動急救・弱訊號，保留系統漫遊":"自動急救・由系統處理連線"):
     policy.attempts()>=RescuePolicy.MAX_ATTEMPTS?"持續異常・交由系統連線管理":"網路異常・等待／冷卻";
   publish(phase+(repairText.isEmpty()?"":"・"+repairText));
   long delay=policy.nextDelay(now,state);
   if(delay>=0)main.postDelayed(tick,delay);
  }catch(RuntimeException e){releaseLock();publish("監測受限："+e.getClass().getSimpleName());main.postDelayed(tick,30000);}
 }
 private boolean probeAllowed(Network n,int token){
  try{
   return alive&&token==generation&&allowed(this)&&safeDefault()&&eligible(cm.getNetworkCapabilities(n))
    &&!cap(cm.getNetworkCapabilities(n),NetworkCapabilities.NET_CAPABILITY_VALIDATED);
  }catch(RuntimeException e){return false;}
 }
 private static String https204(Network n,String url){
  HttpURLConnection conn=null;
  try{
   conn=(HttpURLConnection)n.openConnection(new URL(url));
   conn.setInstanceFollowRedirects(false);conn.setUseCaches(false);
   conn.setConnectTimeout(2500);conn.setReadTimeout(3000);
   conn.setRequestProperty("User-Agent","BootCenter-WiFiRescue/3.3");
   return conn.getResponseCode()==204?"204":"非 204 回應";
  }catch(Exception e){return e instanceof UnknownHostException?"DNS 解析未成功":"HTTPS 未成功";}
  finally{if(conn!=null)conn.disconnect();}
 }
 private void probe(Network n,int token){
  probing=true;
  worker.execute(()->{
   String outcome="檢測條件變更";
   if(probeAllowed(n,token)&&!Thread.currentThread().isInterrupted()){
    outcome=https204(n,"https://www.google.com/generate_204");
    if(!outcome.equals("204")&&probeAllowed(n,token)&&!Thread.currentThread().isInterrupted())
     outcome=https204(n,"https://connectivitycheck.gstatic.com/generate_204");
   }
   final String result=outcome;
   main.post(()->{
    probing=false;
    if(!alive||token!=generation||!Objects.equals(n,selected))return;
    repairText=result.equals("204")?"已確認原 Wi-Fi 可連線":"等待系統恢復";
    // Only a verified positive result warrants a hint; failure is not proof the entire Internet is down.
    if(result.equals("204")&&probeAllowed(n,token)&&!blocked.contains(n)){
     try{cm.reportNetworkConnectivity(n,true);repairText="已請求系統恢復連線";}
     catch(RuntimeException e){repairText="已確認連線・系統重新驗證受限";}
    }
    evaluate();
   });
  });
 }
 @Override public void onDestroy(){
  alive=running=false;generation++;main.removeCallbacksAndMessages(null);releaseLock();
  if(cm!=null){
   if(wifiCallback!=null)try{cm.unregisterNetworkCallback(wifiCallback);}catch(RuntimeException ignored){}
   if(defaultCallback!=null)try{cm.unregisterNetworkCallback(defaultCallback);}catch(RuntimeException ignored){}
  }
  if(screenRegistered)try{unregisterReceiver(screen);}catch(RuntimeException ignored){}
  worker.shutdownNow();stopForeground(STOP_FOREGROUND_REMOVE);
  if(!allowed(this))status="已停用";else if(!status.contains("受限"))status="守護服務已停止";
  super.onDestroy();
 }
}
