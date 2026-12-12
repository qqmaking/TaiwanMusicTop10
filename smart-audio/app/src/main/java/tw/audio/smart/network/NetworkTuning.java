package tw.audio.smart.network;

import android.content.*;
import android.net.*;
import android.os.SystemClock;
import java.net.*;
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
 private static final AtomicLong successful=new AtomicLong(),failed=new AtomicLong();
 private static ConnectivityManager.NetworkCallback callback;
 private static volatile String probeResult="尚未執行連線測試";
 private static final AtomicBoolean testing=new AtomicBoolean();
 private static final String PREFS="network_tuning";
 private NetworkTuning(){}
 public static synchronized void init(Context c){
  if(app==null){app=c.getApplicationContext();cm=app.getSystemService(ConnectivityManager.class);}
  if(cm!=null&&callback!=null&&(!fast()||!multi())){
   try{cm.unregisterNetworkCallback(callback);}catch(RuntimeException ignored){}
   callback=null;networks.clear();blocked.clear();
  }
  if(callback==null&&cm!=null&&fast()&&multi()){
   try{
    ConnectivityManager.NetworkCallback next=new ConnectivityManager.NetworkCallback(){
     @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities cap){networks.put(n,cap);}
     @Override public void onLost(Network n){networks.remove(n);blocked.remove(n);}
     @Override public void onBlockedStatusChanged(Network n,boolean value){if(value)blocked.add(n);else blocked.remove(n);}
    };
    cm.registerNetworkCallback(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),next);callback=next;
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
 private static final String[] TARGETS={"https://www.google.com/generate_204","https://connectivitycheck.gstatic.com/generate_204"};
 private static String checkEndpoint(String address){
  final long started=SystemClock.elapsedRealtime();
  final Route route=choose();
  HttpURLConnection conn=null;boolean ok=false;String result="";
  try{
   URL url=new URL(address);
   conn=(HttpURLConnection)(route.n==null?url.openConnection():route.n.openConnection(url));
   conn.setInstanceFollowRedirects(false);
   conn.setConnectTimeout(fast()?2800:7000);conn.setReadTimeout(fast()?3300:7000);
   conn.setUseCaches(false);conn.setRequestProperty("User-Agent","BootCenter-NetworkCheck/3.0");
   int code=conn.getResponseCode();ok=code==204;
   result=ok?"HTTP 204":"HTTP "+code+"（非預期回應）";
  }catch(Exception e){result="未成功・"+e.getClass().getSimpleName();}
  finally{
   if(conn!=null)conn.disconnect();
   if(ok)successful.incrementAndGet();else failed.incrementAndGet();
  }
  long ms=Math.max(1,SystemClock.elapsedRealtime()-started);
  String line=route.label+"・"+result+"・"+ms+" ms";
  return line;
 }
 public static boolean testing(){return testing.get();}
 public static void test(Context c){
  init(c);
  if(!testing.compareAndSet(false,true))return;
  probeResult="連線測試中";
  new Thread(()->{
   try{
    Map<String,java.util.concurrent.Callable<String>> tasks=new LinkedHashMap<>();
    tasks.put("Google",()->checkEndpoint(TARGETS[0]));
    tasks.put("gstatic",()->checkEndpoint(TARGETS[1]));
    Map<String,String> result=new LinkedHashMap<>();
    if(fast())result.putAll(FetchBatch.run(tasks,7000));
    else for(Map.Entry<String,java.util.concurrent.Callable<String>> entry:tasks.entrySet())
     try{result.put(entry.getKey(),entry.getValue().call());}catch(Exception ignored){}
    StringBuilder report=new StringBuilder();
    for(String key:tasks.keySet())report.append(key).append("：").append(result.getOrDefault(key,"逾時或未完成")).append("\n");
    probeResult=report.toString().trim();
   }catch(RuntimeException e){probeResult="測試未完成："+e.getClass().getSimpleName();}
   finally{testing.set(false);}
  },"Network-test").start();
 }
 public static String status(Context c){
  init(c);String current="無法取得網路狀態";
  try{Network n=cm.getActiveNetwork();NetworkCapabilities cap=n==null?null:cm.getNetworkCapabilities(n);current=transport(cap)+(validated(cap)?"・網路已驗證":"・未驗證或離線");if(cap!=null&&cap.getLinkDownstreamBandwidthKbps()>0)current+="・系統估計 "+String.format(Locale.TAIWAN,"%.1f Mbps",cap.getLinkDownstreamBandwidthKbps()/1000.0);}catch(RuntimeException ignored){}
  return current+"\n"+(fast()?"有界並行連線測試":"順序連線測試")+"・"+(multi()?"允許可用次要路徑":"僅使用系統預設路徑")+"\n"+probeResult+"\n本程序成功 "+successful.get()+"／失敗 "+failed.get()+" 次";
 }
}
