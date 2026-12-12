package tw.audio.smart.network;
import java.util.*;
import java.util.concurrent.*;
public final class NetworkSmokeTest {
 static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);}
 public static void main(String[] a){
  check(RoutePolicy.secondary(true,true,true,true,true,false,false,false,false),"unmetered optional route");
  check(!RoutePolicy.secondary(true,true,false,true,true,false,true,true,false),"default VPN/proxy unsafe");
  check(!RoutePolicy.secondary(true,true,true,false,true,false,true,true,false),"unvalidated blocked");
  check(!RoutePolicy.secondary(true,true,true,true,true,true,false,true,false),"metered requires opt-in");
  check(!RoutePolicy.secondary(true,true,true,true,true,true,true,false,false),"respect OS multipath preference");
  check(RoutePolicy.secondary(true,true,true,true,true,true,true,true,false),"metered explicit consent plus OS allows");
  check(!RoutePolicy.secondary(true,true,true,true,true,false,true,true,true),"data saver");
  check(!RoutePolicy.secondary(true,false,true,true,true,false,true,true,false),"secondary default off");
  CountDownLatch both=new CountDownLatch(2);
  Map<String,Callable<Integer>> jobs=new LinkedHashMap<>();
  jobs.put("first",()->{both.countDown();if(!both.await(2,TimeUnit.SECONDS))throw new Exception("not parallel");return 1;});
  jobs.put("second",()->{both.countDown();if(!both.await(2,TimeUnit.SECONDS))throw new Exception("not parallel");return 2;});
  jobs.put("failure",()->{throw new java.io.IOException("test");});
  Map<String,Integer> result=FetchBatch.run(jobs,4000);
  check(result.size()==2&&result.get("first")==1&&result.get("second")==2,"parallel partial success");
  jobs.clear();jobs.put("fast",()->3);jobs.put("slow",()->{Thread.sleep(5000);return 4;});
  long start=System.nanoTime();result=FetchBatch.run(jobs,400);
  check(result.get("fast")==3&&!result.containsKey("slow"),"timeout preserves fast data");
  check(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)<2000,"bounded deadline");
  System.out.println("Bounded parallel independent requests, partial results, deadline and opt-in route safety PASSED");
 }
}
