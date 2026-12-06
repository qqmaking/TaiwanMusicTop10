package tw.qqmaking.indexcapsule;

import android.content.*;
import android.net.*;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.*;

/** Public HTTPS requests only. No VPN, process-wide routing, or forced radio activation. */
public final class NetworkTuning {
 private static volatile Context app;
 private static volatile ConnectivityManager cm;
 private static final Map<Network,NetworkCapabilities> networks=new ConcurrentHashMap<>();
 private static final Set<Network> blocked=ConcurrentHashMap.newKeySet();
 private static final AtomicInteger serial=new AtomicInteger();
 private static final AtomicLong successful=new AtomicLong(),failed=new AtomicLong(),bytes=new AtomicLong();
 private static volatile String latest="尚無實際傳輸紀錄";
 private static volatile boolean registered;
 private static final String PREFS="network_tuning";
 private NetworkTuning(){}
 public static synchronized void init(Context c){
  if(app==null){app=c.getApplicationContext();cm=app.getSystemService(ConnectivityManager.class);}
  if(!registered&&cm!=null&&fast()&&multi()){
   try{
    cm.registerNetworkCallback(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),new ConnectivityManager.NetworkCallback(){
     @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities cap){networks.put(n,cap);}
     @Override public void onLost(Network n){networks.remove(n);blocked.remove(n);}
     @Override public void onBlockedStatusChanged(Network n,boolean value){if(value)blocked.add(n);else blocked.remove(n);}
    });registered=true;
   }catch(RuntimeException ignored){}
  }
 }
 private static SharedPreferences prefs(){Context c=app;return c==null?null:c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
 private static boolean read(String key,boolean def){SharedPreferences p=prefs();return p==null?def:p.getBoolean(key,def);}
 public static boolean fast(){return read("fast",true);}
 public static boolean multi(){return read("multi",false);}
 public static boolean metered(){return read("metered",false);}
 public static void configure(Context c,String key,boolean enabled){
  init(c);if(!Arrays.asList("fast","multi","metered").contains(key))return;
  prefs().edit().putBoolean(key,enabled).apply();init(c);
 }
 private static boolean validated(NetworkCapabilities c){return c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)&&!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);}
 private static String transport(NetworkCapabilities c){
  if(c==null)return "系統預設";
  if(c.hasTransport(NetworkCapabilities.TRANSPORT_VPN))return "VPN";
  if(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))return "Wi-Fi";
  if(c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))return "行動網路";
  if(c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))return "有線網路";
  return "其他連線";
 }
 private static final class Route {
  final Network n;final String label;
  Route(Network n,String label){this.n=n;this.label=label;}
 }
 private static Route choose(){
  ConnectivityManager manager=cm;
  if(manager==null)return new Route(null,"系統預設");
  try{
   Network primary=manager.getActiveNetwork();NetworkCapabilities pc=primary==null?null:manager.getNetworkCapabilities(primary);
   Route normal=new Route(null,transport(pc));
   boolean safe=primary!=null&&validated(pc)&&pc.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)&&!pc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)&&manager.getDefaultProxy()==null;
   // Honor user and OS data-saver restrictions and stay on the default VPN/proxy.
   boolean restricted=manager.getRestrictBackgroundStatus()!=ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED;
   if(!fast()||!multi()||!safe||restricted||(serial.getAndIncrement()&1)==0)return normal;
   Network best=null;NetworkCapabilities bestCap=null;int score=-1;
   for(Map.Entry<Network,NetworkCapabilities> e:networks.entrySet()){
    Network n=e.getKey();NetworkCapabilities c=e.getValue();if(n.equals(primary)||blocked.contains(n))continue;
    if(!(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)||c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)))continue;
    boolean metered=!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
    boolean allowed=!metered||(manager.getMultipathPreference(n)&ConnectivityManager.MULTIPATH_PREFERENCE_PERFORMANCE)!=0;
    if(!RoutePolicy.secondary(true,true,safe,validated(c),c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN),metered,metered(),allowed,restricted))continue;
    int estimate=c.getLinkDownstreamBandwidthKbps();if(best==null||estimate>score){best=n;bestCap=c;score=estimate;}
   }
   if(best!=null){
    // Recheck default network before selecting a secondary path.
    if(!primary.equals(manager.getActiveNetwork())||manager.getDefaultProxy()!=null)return normal;
    NetworkCapabilities current=manager.getNetworkCapabilities(best);if(!validated(current)||blocked.contains(best))return normal;
    boolean cost=!current.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
    if(!RoutePolicy.secondary(fast(),multi(),true,true,current.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN),cost,metered(),!cost||(manager.getMultipathPreference(best)&ConnectivityManager.MULTIPATH_PREFERENCE_PERFORMANCE)!=0,manager.getRestrictBackgroundStatus()!=ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED))return normal;
    return new Route(best,transport(bestCap)+"（次要路徑）");
   }
   return normal;
  }catch(RuntimeException e){return new Route(null,"系統預設");}
 }
 private static boolean allowed(URL u){
  String host=u.getHost().toLowerCase(Locale.ROOT);
  return "https".equalsIgnoreCase(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&(host.equals("news.google.com")||host.equals("twse.com.tw")||host.endsWith(".twse.com.tw")||host.equals("tpex.org.tw")||host.endsWith(".tpex.org.tw"));
 }
 static String get(String address,String referer,String accept,int limit)throws Exception{
  final long started=SystemClock.elapsedRealtime(),deadline=started+(fast()?6500:15000);
  final Route route=choose();URL url=new URL(address);int total=0;boolean ok=false;
  try{
   for(int redirects=0;redirects<=2;redirects++){
    if(!allowed(url))throw new IOException("Unsupported HTTPS endpoint");
    long remaining=deadline-SystemClock.elapsedRealtime();
    if(remaining<=0||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Request deadline");
    HttpURLConnection conn=(HttpURLConnection)(route.n==null?url.openConnection():route.n.openConnection(url));
    try{
     conn.setInstanceFollowRedirects(false);conn.setConnectTimeout((int)Math.min(remaining,fast()?2800:7000));conn.setReadTimeout((int)Math.min(remaining,fast()?3300:7000));conn.setUseCaches(false);
     conn.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36");
     if(referer!=null)conn.setRequestProperty("Referer",referer);conn.setRequestProperty("Accept",accept);
     int status=conn.getResponseCode();
     if(status==301||status==302||status==303||status==307||status==308){String next=conn.getHeaderField("Location");if(next==null||redirects==2)throw new IOException("Redirect limit");url=new URL(url,next);continue;}
     if(status!=200)throw new IOException("HTTP "+status);
     ByteArrayOutputStream out=new ByteArrayOutputStream(Math.min(limit,32768));
     try(InputStream in=conn.getInputStream()){
      byte[] buf=new byte[16384];
      for(int n;(n=in.read(buf))!=-1;){
       if(Thread.currentThread().isInterrupted()||SystemClock.elapsedRealtime()>deadline)throw new InterruptedIOException("Request deadline");
       if(n>limit-total)throw new IOException("Response too large");
       out.write(buf,0,n);total+=n;
      }
     }
     ok=true;return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }finally{conn.disconnect();}
   }
   throw new IOException("Redirect limit");
  }finally{
   long ms=Math.max(1,SystemClock.elapsedRealtime()-started);
   if(ok){successful.incrementAndGet();bytes.addAndGet(total);}else failed.incrementAndGet();
   latest=route.label+"・"+(ok?"成功":"失敗")+"・"+ms+" ms"+(ok?"・"+String.format(Locale.TAIWAN,"%.1f KB",total/1024.0):"");
  }
 }
 public static String status(Context c){
  init(c);String current="無法取得網路狀態";
  try{Network n=cm.getActiveNetwork();NetworkCapabilities cap=n==null?null:cm.getNetworkCapabilities(n);current=transport(cap)+(validated(cap)?"・網路已驗證":"・未驗證或離線");if(cap!=null&&cap.getLinkDownstreamBandwidthKbps()>0)current+="・系統估計 "+String.format(Locale.TAIWAN,"%.1f Mbps",cap.getLinkDownstreamBandwidthKbps()/1000.0);}catch(RuntimeException ignored){}
  return current+"\n"+(fast()?"有界並行查詢":"原版順序查詢")+"・"+(multi()?"允許可用次要路徑":"僅使用系統預設路徑")+"\n最近請求："+latest+"\n本程序成功 "+successful.get()+"／失敗 "+failed.get()+" 次・已取得 "+String.format(Locale.TAIWAN,"%.1f KB",bytes.get()/1024.0)+"（解碼資料量，非電信流量）";
 }
}
