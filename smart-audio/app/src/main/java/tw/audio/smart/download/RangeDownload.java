/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart.download;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Public HTTPS downloader. Each range is pinned to the same strong entity tag. */
final class RangeDownload {
 interface Opener {HttpURLConnection open(URL url)throws IOException;}
 interface Observer {void progress(String phase,long done,long total,int workers);}
 static final class RangeRejected extends IOException{RangeRejected(){super("Range or representation changed");}}
 static final class Cancelled extends IOException{Cancelled(){super("Paused");}}
 static final class Result {
  final List<File> files;final long length;final int workers;
  Result(List<File> f,long n,int w){files=f;length=n;workers=w;}
 }
 static final class Probe {
  final String url,etag;final long length;
  Probe(String u,String e,long n){url=u;etag=e;length=n;}
  boolean parallel(){return length>RangePlan.THRESHOLD&&RangePlan.strong(etag);}
 }
 private final File dir;private final Observer observer;private final Opener opener;private final boolean testHttp;
 private final AtomicBoolean stopped=new AtomicBoolean();
 private final Set<HttpURLConnection> connections=ConcurrentHashMap.newKeySet();
 private final AtomicLong received=new AtomicLong();
 RangeDownload(File d,Observer o){this(d,o,u->(HttpURLConnection)u.openConnection(),false);}
 RangeDownload(File d,Observer o,Opener p,boolean testHttp){dir=d;observer=o;opener=p;this.testHttp=testHttp;}
 static URL https(String value)throws MalformedURLException{
  URL u=new URL(value);
  if(!"https".equalsIgnoreCase(u.getProtocol())||u.getUserInfo()!=null||u.getHost().isEmpty()||u.getRef()!=null||value.length()>8192)throw new MalformedURLException("Only HTTPS direct links without user credentials");
  return u;
 }
 private URL checked(String value)throws MalformedURLException{
  if(testHttp){URL u=new URL(value);if("http".equals(u.getProtocol())&&"127.0.0.1".equals(u.getHost())&&u.getUserInfo()==null)return u;}
  return https(value);
 }
 void cancel(){stopped.set(true);abortConnections();}
 private void abortConnections(){for(HttpURLConnection c:connections)c.disconnect();}
 private void check()throws Cancelled{if(stopped.get()||Thread.currentThread().isInterrupted())throw new Cancelled();}
 private void report(String p,long done,long total,int workers){if(observer!=null)observer.progress(p,done,total,workers);}
 private HttpURLConnection request(String address,String range,String tag)throws IOException{
  URL url=checked(address);
  for(int redirects=0;redirects<=5;redirects++){
   check();HttpURLConnection c=opener.open(url);connections.add(c);
   try{
    c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setUseCaches(false);
    c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("User-Agent","BootCenter-Download/2.3");
    if(range!=null)c.setRequestProperty("Range",range);
    if(tag!=null)c.setRequestProperty("If-Range",tag);
    check();int status=c.getResponseCode();
    if(status==301||status==302||status==303||status==307||status==308){
     String loc=c.getHeaderField("Location");if(loc==null||redirects==5)throw new IOException("Redirect limit");
     url=checked(new URL(url,loc).toExternalForm());close(c);continue;
    }
    return c;
   }catch(IOException|RuntimeException e){close(c);throw e;}
  }
  throw new IOException("Redirect limit");
 }
 private void close(HttpURLConnection c){if(c!=null){connections.remove(c);c.disconnect();}}
 private static boolean identity(HttpURLConnection c){String s=c.getHeaderField("Content-Encoding");return s==null||s.trim().equalsIgnoreCase("identity");}
 private Probe probe(String link)throws IOException{
  HttpURLConnection c=null;
  try{
   c=request(link,"bytes=0-0",null);int status=c.getResponseCode();
   if(status==206&&identity(c)){
    long n=RangePlan.total(c.getHeaderField("Content-Range"),0,0);
    if(n>RangePlan.MAX)throw new IOException("File exceeds 8 GiB limit");
    if(n>0&&c.getContentLengthLong()==1)return new Probe(c.getURL().toExternalForm(),c.getHeaderField("ETag"),n);
   }
   if(status==200&&c.getContentLengthLong()>RangePlan.MAX)throw new IOException("File exceeds 8 GiB limit");
   if(status!=200&&status!=206&&status!=416)throw new IOException("HTTP "+status);
   return new Probe(c.getURL().toExternalForm(),null,status==200?c.getContentLengthLong():-1);
  }finally{close(c);}
 }
 private void ensureDir()throws IOException{if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create download cache");}
 private void clear()throws IOException{
  ensureDir();File[] files=dir.listFiles();if(files==null)throw new IOException("Cannot read download cache");
  for(File f:files)if(f.isFile()&&!f.delete())throw new IOException("Cannot clear download cache");
 }
 static String hex(byte[] data){StringBuilder b=new StringBuilder(data.length*2);for(byte x:data)b.append(String.format(Locale.ROOT,"%02x",x&255));return b.toString();}
 private static MessageDigest digest()throws IOException{try{return MessageDigest.getInstance("SHA-256");}catch(Exception e){throw new IOException("SHA-256 unavailable",e);}}
 private void prepare(Probe p)throws IOException{
  ensureDir();File meta=new File(dir,"representation");
  String key=hex(digest().digest(("v1\n"+p.url+"\n"+p.etag+"\n"+p.length).getBytes(StandardCharsets.UTF_8)));
  String prior=meta.isFile()?new String(Files.readAllBytes(meta.toPath()),StandardCharsets.UTF_8):"";
  if(!key.equals(prior)){clear();try(FileOutputStream out=new FileOutputStream(meta)){out.write(key.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}}
 }
 private File part(RangePlan.Part p){return new File(dir,"part-"+p.number);}
 private void transfer(HttpURLConnection c,File tmp,long expected,int workers,long total)throws IOException{
  long written=0;boolean complete=false;
  try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
   byte[] buf=new byte[65536];for(int n;(n=in.read(buf))!=-1;){
    check();if(n==0)continue;
    if(n>RangePlan.MAX-written||(expected>=0&&n>expected-written))throw new IOException("Unexpected file length");
    out.write(buf,0,n);written+=n;long done=received.addAndGet(n);report("下載中",done,total,workers);
   }
   check();if(expected>=0&&written!=expected)throw new IOException("Incomplete transfer");
   out.getFD().sync();complete=true;
  }finally{if(!complete){received.addAndGet(-written);tmp.delete();}}
 }
 private void getPart(Probe p,RangePlan.Part part,int workers)throws IOException{
  File dest=part(part);if(dest.isFile()&&dest.length()==part.size())return;
  File tmp=new File(dir,"tmp-"+part.number);
  for(int attempt=0;attempt<3;attempt++){
   check();HttpURLConnection c=null;
   try{
    c=request(p.url,"bytes="+part.start+"-"+part.end,p.etag);int code=c.getResponseCode();
    if(code==200||code==412||code==416)throw new RangeRejected();
    if(code!=206)throw new IOException("HTTP "+code);
    if(!identity(c)||!p.url.equals(c.getURL().toExternalForm())||!p.etag.equals(c.getHeaderField("ETag"))||
      RangePlan.total(c.getHeaderField("Content-Range"),part.start,part.end)!=p.length||
      (c.getContentLengthLong()>=0&&c.getContentLengthLong()!=part.size()))throw new RangeRejected();
    transfer(c,tmp,part.size(),workers,p.length);
    if(dest.exists()&&!dest.delete()||!tmp.renameTo(dest)){received.addAndGet(-part.size());tmp.delete();throw new IOException("Cannot save segment");}
    return;
   }catch(RangeRejected|Cancelled e){throw e;}
   catch(IOException e){check();if(attempt==2)throw e;try{Thread.sleep(200L*(attempt+1));}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new Cancelled();}}
   finally{close(c);}
  }
 }
 private Result parallel(Probe p)throws IOException{
  prepare(p);List<RangePlan.Part> parts=RangePlan.parts(p.length);int workers=RangePlan.threads(p.length);
  long reused=0;List<File> result=new ArrayList<>();
  for(RangePlan.Part part:parts){File f=part(part);result.add(f);if(f.isFile()&&f.length()==part.size())reused+=part.size();}
  if(dir.getUsableSpace()<p.length-reused)throw new IOException("Insufficient storage");
  received.set(reused);report(reused>0?"續傳已完成分段":"多線程下載",reused,p.length,workers);
  ExecutorService pool=Executors.newFixedThreadPool(workers);CompletionService<Void> completion=new ExecutorCompletionService<>(pool);List<Future<Void>> pending=new ArrayList<>();
  IOException error=null;
  try{
   for(RangePlan.Part part:parts){check();File f=part(part);if(f.isFile()&&f.length()==part.size())continue;pending.add(completion.submit(()->{getPart(p,part,workers);return null;}));}
   for(int i=0;i<pending.size();i++){
    Future<Void> f;
    do{check();f=completion.poll(500,TimeUnit.MILLISECONDS);}while(f==null);
    f.get();
   }
  }catch(InterruptedException e){Thread.currentThread().interrupt();error=new Cancelled();}
  catch(ExecutionException e){Throwable cause=e.getCause();error=cause instanceof IOException?(IOException)cause:new IOException("Segment failed",cause);}
  catch(IOException e){error=e;}
  finally{
   if(error!=null||stopped.get()){for(Future<?> f:pending)f.cancel(true);abortConnections();pool.shutdownNow();}else pool.shutdown();
   boolean interrupted=Thread.interrupted();
   // Do not clear or merge parts while a worker can still write them.
   while(!pool.isTerminated()){
    try{if(!pool.awaitTermination(1,TimeUnit.SECONDS)&&stopped.get())abortConnections();}
    catch(InterruptedException e){interrupted=true;pool.shutdownNow();abortConnections();}
   }
   if(interrupted)Thread.currentThread().interrupt();
  }
  if(error!=null)throw error;check();
  for(int i=0;i<parts.size();i++)if(result.get(i).length()!=parts.get(i).size())throw new IOException("Missing segment");
  return new Result(result,p.length,workers);
 }
 private Result single(String link)throws IOException{
  clear();received.set(0);File tmp=new File(dir,"whole.tmp"),dest=new File(dir,"whole");HttpURLConnection c=null;
  try{
   c=request(link,null,null);int status=c.getResponseCode();if(status!=200||!identity(c))throw new IOException("Unsupported HTTP response "+status);
   long size=c.getContentLengthLong();
   if(size>RangePlan.MAX)throw new IOException("File exceeds 8 GiB limit");
   if(size>0&&dir.getUsableSpace()<size)throw new IOException("Insufficient storage");
   report("單線下載",0,size,1);transfer(c,tmp,size,1,size);check();
   if(!tmp.renameTo(dest))throw new IOException("Cannot save download");
   return new Result(Collections.singletonList(dest),dest.length(),1);
  }finally{close(c);tmp.delete();}
 }
 Result download(String link)throws IOException{
  check();ensureDir();report("檢查伺服器分段支援",0,-1,0);
  Probe p=probe(link);check();
  if(p.length>RangePlan.MAX)throw new IOException("File exceeds 8 GiB limit");
  if(p.parallel())try{return parallel(p);}catch(RangeRejected e){check();report("伺服器不接受安全分段，改用單線",0,p.length,1);}
  return single(link);
 }
 String copy(Result result,OutputStream out,String expected)throws IOException{
  MessageDigest md=digest();long done=0;
  for(File f:result.files)try(InputStream in=new FileInputStream(f)){
   byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;){check();if(n>result.length-done)throw new IOException("Merged length mismatch");out.write(b,0,n);md.update(b,0,n);done+=n;report("合併及 SHA-256 檢查",done,result.length,result.workers);}
  }
  check();if(done!=result.length)throw new IOException("Merged length mismatch");
  String actual=hex(md.digest());if(expected!=null&&!expected.isEmpty()&&!actual.equalsIgnoreCase(expected))throw new IOException("SHA-256 mismatch");
  out.flush();return actual;
 }
 void discard()throws IOException{clear();}
}
