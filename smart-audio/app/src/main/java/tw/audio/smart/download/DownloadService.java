/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart.download;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class DownloadService extends Service {
 private static final String CHANNEL="file_download",START="download.start",PAUSE="download.pause";
 private static final int ID=520;
 private static final AtomicBoolean BUSY=new AtomicBoolean();
 private static volatile String state="未開始下載";
 private static volatile long done,total=-1,lastUpdate;
 private static volatile int workers;
 private static volatile RangeDownload engine;
 private final Handler main=new Handler(Looper.getMainLooper());
 private boolean owns;
 private volatile boolean ending;
 static boolean busy(){return BUSY.get();}
 static String status(){long d=done,t=total;return state+"\n"+String.format(java.util.Locale.TAIWAN,"%.2f MB",d/1000000.0)+(t>=0?String.format(java.util.Locale.TAIWAN," / %.2f MB",t/1000000.0):" / 大小未確認")+"・"+workers+" 線";}
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("file_download",MODE_PRIVATE);}
 static void start(Context c,String url,String name,String sha){
  Intent i=new Intent(c,DownloadService.class).setAction(START).putExtra("url",url).putExtra("name",name).putExtra("sha",sha);
  c.startForegroundService(i);
 }
 static void pause(Context c){if(busy()){RangeDownload e=engine;if(e!=null)e.cancel();state="正在暫停，保留已完成分段";}}
 private Notification notification(){
  PendingIntent open=PendingIntent.getActivity(this,520,new Intent(this,DownloadActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent stop=PendingIntent.getService(this,521,new Intent(this,DownloadService.class).setAction(PAUSE),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("多線程檔案下載").setContentText(state+"・"+workers+" 線").setContentIntent(open).setOnlyAlertOnce(true).setOngoing(true).addAction(new Notification.Action.Builder(null,"暫停",stop).build());
  long t=total,d=done;if(t>0)b.setProgress(1000,(int)Math.min(1000,d*1000/t),false);else b.setProgress(0,0,true);
  return b.build();
 }
 private void update(String phase,long d,long t,int w){
  state=phase;done=d;total=t;workers=w;
  long now=SystemClock.elapsedRealtime();
  if(now-lastUpdate>=1000){lastUpdate=now;main.post(()->{if(owns&&!ending)try{getSystemService(NotificationManager.class).notify(ID,notification());}catch(RuntimeException ignored){}});}
 }
 @Override public int onStartCommand(Intent i,int flags,int id){
  String action=i==null?null:i.getAction();
  if(PAUSE.equals(action)){pause(this);if(!owns)stopSelf();return START_NOT_STICKY;}
  if(!START.equals(action)){if(!owns)stopSelf();return START_NOT_STICKY;}
  if(owns||!BUSY.compareAndSet(false,true)){if(!owns)stopSelf();return START_NOT_STICKY;}
  owns=true;ending=false;
  String url=i.getStringExtra("url"),name=RangePlan.filename(i.getStringExtra("name")),sha=i.getStringExtra("sha");
  try{
   RangeDownload.https(url==null?"":url);
   if(sha!=null&&!sha.isEmpty()&&!sha.matches("(?i)[0-9a-f]{64}"))throw new IllegalArgumentException("SHA-256");
   update("準備下載",0,-1,0);
   getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"檔案下載進度",NotificationManager.IMPORTANCE_LOW));
   startForeground(ID,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
   prefs(this).edit().putString("url",url).putString("name",name).putString("sha",sha==null?"":sha).putString("last","下載中或中斷，可重新續傳").apply();
  }catch(Exception e){state="無法啟動下載："+e.getClass().getSimpleName();owns=false;BUSY.set(false);stopSelf();return START_NOT_STICKY;}
  RangeDownload task=new RangeDownload(new File(getFilesDir(),"download_parts"),this::update);engine=task;
  new Thread(()->run(task,url,name,sha),"File-download").start();
  return START_NOT_STICKY;
 }
 private void run(RangeDownload task,String url,String name,String sha){
  Uri pending=null;boolean published=false;String finish;
  try{
   cleanupPending();
   RangeDownload.Result result=task.download(url);
   ContentValues v=new ContentValues();
   v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
   v.put(MediaStore.MediaColumns.MIME_TYPE,"application/octet-stream");
   v.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/BootCenter");
   v.put(MediaStore.MediaColumns.IS_PENDING,1);
   pending=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
   if(pending==null)throw new IOException("Cannot create Downloads item");
   prefs(this).edit().putString("pending",pending.toString()).commit();
   String actual;
   try(OutputStream out=getContentResolver().openOutputStream(pending,"w")){
    if(out==null)throw new IOException("Cannot open Downloads item");
    actual=task.copy(result,out,sha);
   }
   if(ending)throw new RangeDownload.Cancelled();
   ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);
   if(getContentResolver().update(pending,ready,null,null)!=1)throw new IOException("Cannot publish file");
   published=true;try{task.discard();}catch(IOException ignored){}
   finish="完成：Downloads/BootCenter/"+name+"\nSHA-256："+actual+(sha==null||sha.isEmpty()?"（未提供預期值）":"（符合預期值）");
  }catch(RangeDownload.Cancelled e){finish="已暫停；重新開啟同一連結可續傳已完成分段";}
  catch(Exception e){finish=ending?"下載已中斷；可重新續傳":"下載未完成："+e.getClass().getSimpleName()+"；可重新嘗試同一連結"+(e instanceof IOException&&"SHA-256 mismatch".equals(e.getMessage())?"（SHA-256 不符）":"");}
  finally{
   if(pending!=null&&!published)try{getContentResolver().delete(pending,null,null);}catch(RuntimeException ignored){}
   prefs(this).edit().remove("pending").apply();
  }
  final String message=finish;state=message;prefs(this).edit().putString("last",message).apply();
  engine=null;BUSY.set(false);
  main.post(()->{ending=true;owns=false;stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();});
 }
 private void cleanupPending(){
  String s=prefs(this).getString("pending","");
  if(s.isEmpty())return;
  try{
   Uri u=Uri.parse(s);
   if("media".equals(u.getAuthority()))try(android.database.Cursor c=getContentResolver().query(u,new String[]{MediaStore.MediaColumns.IS_PENDING},null,null,null)){
    if(c!=null&&c.moveToFirst()&&c.getInt(0)==1)getContentResolver().delete(u,null,null);
   }
  }catch(RuntimeException ignored){}
  prefs(this).edit().remove("pending").apply();
 }
 @Override public void onTimeout(int startId,int fgsType){ending=true;RangeDownload e=engine;if(owns&&e!=null)e.cancel();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public void onDestroy(){if(owns){ending=true;RangeDownload e=engine;if(e!=null)e.cancel();}main.removeCallbacksAndMessages(null);super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
