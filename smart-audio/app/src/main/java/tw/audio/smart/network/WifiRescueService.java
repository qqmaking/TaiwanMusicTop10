/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart.network;

import android.app.*;
import android.content.*;
import android.net.*;
import android.net.wifi.WifiManager;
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
 private boolean alive,screenRegistered,probing;
 private long lastProbe=-120000;
 private int generation;
 private String probeText="";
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
  nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Wi-Fi 智慧急救",NotificationManager.IMPORTANCE_LOW));
  Intent i=getPackageManager().getLaunchIntentForPackage(getPackageName());
  PendingIntent pi=i==null?null:PendingIntent.getActivity(this,ID,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_notify_sync)
    .setContentTitle("Wi-Fi 智慧急救").setContentText(text).setOngoing(true).setOnlyAlertOnce(true);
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
    releaseLock();selected=n;policy.reset();generation++;probeText="";
   }
   NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);
   String reason=n==null?"等待 Wi-Fi／多重連線不猜測":cap(c,NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)?"需登入 Wi-Fi，不嘗試強化":!safeDefault()?"系統路由、VPN、代理或省流限制":!eligible(c)||blocked.contains(n)?"網路受限／計量，不主動檢測":"";
   if(!reason.isEmpty()){
    if(policy.active())generation++;
    policy.step(SystemClock.elapsedRealtime(),RescuePolicy.State.EXCLUDED);
    releaseLock();publish(reason);return;
   }
   boolean healthy=cap(c,NetworkCapabilities.NET_CAPABILITY_VALIDATED);
   long now=SystemClock.elapsedRealtime();
   RescuePolicy.State state=healthy?RescuePolicy.State.HEALTHY:RescuePolicy.State.UNVALIDATED;
   if(policy.step(now,state)&&!probing&&now-lastProbe>=RescuePolicy.COOLDOWN){
    lastProbe=now;probeText="檢測中";probe(n,generation);
   }
   int rssi=c.getSignalStrength();
   String signal=rssi>=-110&&rssi<0?"・"+rssi+" dBm":"";
   PowerManager pm=getSystemService(PowerManager.class);
   boolean held=requestLock(policy.active()&&RescuePolicy.mayRequestLock(pm!=null&&pm.isInteractive(),rssi));
   String phase=healthy?(policy.active()?"已恢復・觀察穩定性":"正常・被動監測"):
     policy.active()?(held?"未驗證・已請求低延遲模式":"未驗證・受條件限制，僅診斷"):
     policy.attempts()>=RescuePolicy.MAX_ATTEMPTS?"未驗證・已達急救上限":"未驗證・等待／冷卻";
   publish(phase+signal+(probeText.isEmpty()?"":"・"+probeText));
   if(policy.pending(state))main.postDelayed(tick,2000);
  }catch(RuntimeException e){releaseLock();publish("監測受限："+e.getClass().getSimpleName());main.postDelayed(tick,30000);}
 }
 private boolean probeAllowed(Network n){
  try{
   return allowed(this)&&safeDefault()&&eligible(cm.getNetworkCapabilities(n))
    &&!cap(cm.getNetworkCapabilities(n),NetworkCapabilities.NET_CAPABILITY_VALIDATED);
  }catch(RuntimeException e){return false;}
 }
 private static String https204(Network n,String url){
  HttpURLConnection conn=null;
  try{
   conn=(HttpURLConnection)n.openConnection(new URL(url));
   conn.setInstanceFollowRedirects(false);conn.setUseCaches(false);
   conn.setConnectTimeout(2500);conn.setReadTimeout(3000);
   conn.setRequestProperty("User-Agent","BootCenter-WiFiCheck/3.2");
   return conn.getResponseCode()==204?"204":"非 204 回應";
  }catch(Exception e){return e instanceof UnknownHostException?"DNS 解析未成功":"HTTPS 未成功";}
  finally{if(conn!=null)conn.disconnect();}
 }
 private void probe(Network n,int token){
  probing=true;
  worker.execute(()->{
   String outcome="檢測條件變更";
   if(probeAllowed(n)&&!Thread.currentThread().isInterrupted()){
    outcome=https204(n,"https://www.google.com/generate_204");
    if(!outcome.equals("204")&&probeAllowed(n)&&!Thread.currentThread().isInterrupted())
     outcome=https204(n,"https://connectivitycheck.gstatic.com/generate_204");
   }
   final String result=outcome;
   main.post(()->{
    probing=false;
    if(!alive||token!=generation||!Objects.equals(n,selected))return;
    probeText=result;
    // Only a verified positive result warrants a hint; failure is not proof the entire Internet is down.
    if(result.equals("204")&&probeAllowed(n)&&!blocked.contains(n)){
     try{cm.reportNetworkConnectivity(n,true);probeText="HTTPS 204・已請求系統重驗";}
     catch(RuntimeException e){probeText="HTTPS 204・系統重驗受限";}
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
