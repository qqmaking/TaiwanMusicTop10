package tw.audio.smart.download;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public final class RangeDownloadTest {
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static final byte[] DATA=new byte[2_100_123];
 static {new Random(42).nextBytes(DATA);}
 static volatile int mode;
 static volatile String tag="\"version-1\"";
 static final AtomicInteger actualParts=new AtomicInteger(),active=new AtomicInteger(),peak=new AtomicInteger(),whole=new AtomicInteger();
 static void reply(HttpExchange x)throws IOException{
  try{
   String range=x.getRequestHeaders().getFirst("Range");
   x.getResponseHeaders().set("ETag",tag);
   if(range!=null&&mode!=1){
    String[] ends=range.substring("bytes=".length()).split("-");
    int a=Integer.parseInt(ends[0]),b=Integer.parseInt(ends[1]);
    boolean probe=a==0&&b==0;
    if(!probe&&mode==2){x.sendResponseHeaders(200,DATA.length);x.getResponseBody().write(DATA);return;}
    if(!probe){
     actualParts.incrementAndGet();int n=active.incrementAndGet();peak.accumulateAndGet(n,Math::max);
     try{Thread.sleep(100);}catch(InterruptedException ignored){}
    }
    try{
     x.getResponseHeaders().set("Content-Range","bytes "+a+"-"+b+"/"+DATA.length);
     x.sendResponseHeaders(206,b-a+1);x.getResponseBody().write(DATA,a,b-a+1);
    }finally{if(!probe)active.decrementAndGet();}
   }else{whole.incrementAndGet();x.sendResponseHeaders(200,DATA.length);x.getResponseBody().write(DATA);}
  }finally{x.close();}
 }
 static RangeDownload engine(File dir){return new RangeDownload(dir,(p,d,t,w)->{},u->(HttpURLConnection)u.openConnection(),true);}
 static byte[] merge(RangeDownload d,RangeDownload.Result r,String expected)throws Exception{
  ByteArrayOutputStream o=new ByteArrayOutputStream();d.copy(r,o,expected);return o.toByteArray();
 }
 public static void main(String[] args)throws Exception{
  check(RangePlan.threads(1_000_000)==1&&RangePlan.threads(1_000_001)==4&&RangePlan.threads(20_000_000)==8,"threshold and worker count");
  long end=0;for(RangePlan.Part p:RangePlan.parts(8L*1024*1024*1024)){check(p.start==end&&p.size()>0,"continuous partition");end=p.end+1;}check(end==RangePlan.MAX,"8 GiB partition");
  check(RangePlan.total("bytes 1-2/5",1,2)==5&&RangePlan.total("bytes 1-3/5",1,2)==-1,"strict range");
  check(!RangePlan.strong("W/\"weak\"")&&RangePlan.strong("\"ok\""),"strong ETag");
  check(!RangePlan.filename("../../x").contains("/"),"safe filename");
  try{RangeDownload.https("http://example.com/file");throw new AssertionError("plain HTTP");}catch(MalformedURLException expected){}
  File dir=Files.createTempDirectory("range-download-test").toFile();
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  ExecutorService pool=Executors.newFixedThreadPool(12);server.setExecutor(pool);server.createContext("/file",RangeDownloadTest::reply);server.start();
  String url="http://127.0.0.1:"+server.getAddress().getPort()+"/file";
  String sha=RangeDownload.hex(MessageDigest.getInstance("SHA-256").digest(DATA));
  try{
   RangeDownload d=engine(dir);RangeDownload.Result r=d.download(url);
   check(r.workers==4&&actualParts.get()>=4&&peak.get()>=2,"actual concurrent HTTP ranges");
   check(Arrays.equals(DATA,merge(d,r,sha)),"exact merged bytes and hash");
   int n=actualParts.get();d=engine(dir);r=d.download(url);
   check(actualParts.get()==n&&Arrays.equals(DATA,merge(d,r,sha)),"completed parts reused");
   // Delete one completed part to model a paused download.
   check(r.files.get(0).delete(),"simulate unfinished range");
   d=engine(dir);r=d.download(url);check(actualParts.get()==n+1&&Arrays.equals(DATA,merge(d,r,sha)),"only missing range fetched");
   tag="\"version-2\"";n=actualParts.get();d=engine(dir);r=d.download(url);
   check(actualParts.get()>n&&Arrays.equals(DATA,merge(d,r,sha)),"changed ETag clears old segments");
   try{merge(d,r,"0".repeat(64));throw new AssertionError("wrong digest accepted");}catch(IOException expected){check("SHA-256 mismatch".equals(expected.getMessage()),"digest mismatch");}
   d.discard();mode=1;d=engine(dir);r=d.download(url);
   check(r.workers==1&&Arrays.equals(DATA,merge(d,r,sha)),"server ignores range: single fallback");
   d.discard();mode=2;d=engine(dir);r=d.download(url);
   check(r.workers==1&&Arrays.equals(DATA,merge(d,r,sha)),"server changes range behavior: single fallback");
   d.discard();mode=0;tag="W/\"weak\"";d=engine(dir);r=d.download(url);
   check(r.workers==1&&Arrays.equals(DATA,merge(d,r,sha)),"weak ETag: safe single fallback");
   d.discard();
   System.out.println("HTTP download tests: >1MB threshold, actual concurrent range transfers, missing-part resume, ETag invalidation, SHA-256 and byte validation, unsupported/changed range single fallback PASSED");
  }finally{server.stop(0);pool.shutdownNow();for(File f:dir.listFiles())f.delete();dir.delete();}
 }
}
