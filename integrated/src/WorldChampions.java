/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Validated, independently dated champions. Bounded concurrency and progressive cache snapshots. */
final class WorldChampions {
 private static final String PREF="world_champions_v2";
 private static final int WORKERS=4;
 private static final AtomicInteger DONE=new AtomicInteger();
 private static final AtomicLong REVISION=new AtomicLong();
 private static volatile boolean scanning;
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
 static int total(){return ChartCountries.ALL.length;}
 static int done(){return DONE.get();}
 static long revision(){return REVISION.get();}
 static boolean scanning(){return scanning;}
 static ChartParser.Chart cached(Context c){
  SharedPreferences p=prefs(c); List<ChartParser.Song> rows=new ArrayList<>();String latest="";
  int confirmed=0;
  for(ChartCountries.Country country:ChartCountries.ALL){
   try{
    JSONObject j=new JSONObject(p.getString(country.slug,""));
    if(j.getInt("rank")!=1)continue;
    String date=LocalDate.parse(j.getString("date")).toString();
    String title=j.getString("title"),id=j.optString("id","");
    if(title.isEmpty())continue;
    confirmed++;
    if(date.compareTo(latest)>0)latest=date;
    if(ChartParser.validId(id))rows.add(new ChartParser.Song(1,title,j.optString("artist"),id,"","",country.label,date));
   }catch(Exception ignored){}
  }
  if(confirmed==0)return null;
  return new ChartParser.Chart(latest,ChartRegions.SOURCES[3],p.getLong("last_scan",0),rows);
 }
 static String summary(Context c){
  SharedPreferences p=prefs(c);int ok=p.getInt("ok",-1);
  if(ok<0)return "";
  return "最近掃描：取得 "+ok+" · 無影片 "+p.getInt("missing",0)+" · 未取得 "+p.getInt("failed",0);
 }
 private static int fetch(Context c,ChartCountries.Country country,AtomicBoolean limited){
  if(limited.get()||Thread.currentThread().isInterrupted())return 2;
  try{
   String html=ChartRepository.download(country.url(),8000,10000);
   org.jsoup.nodes.Element h=org.jsoup.Jsoup.parse(html).selectFirst("h1");
   if(h==null||!country.matches(h.text()))throw new IOException("Country heading mismatch");
   ChartParser.Song top=ChartParser.champion(html,country.url(),System.currentTimeMillis(),country.label);
   SharedPreferences p=prefs(c);
   String previous="";
   try{previous=new JSONObject(p.getString(country.slug,"")).optString("date","");}catch(Exception ignored){}
   if(top.chartDate.compareTo(previous)<0)throw new IOException("Older chart");
   JSONObject value=new JSONObject();
   value.put("rank",1);value.put("date",top.chartDate);value.put("title",top.title);value.put("artist",top.artist);value.put("id",top.videoId);
   if(Thread.currentThread().isInterrupted())return 2;
   if(!p.edit().putString(country.slug,value.toString()).commit())throw new IOException("Cache write failed");
   REVISION.incrementAndGet();
   return ChartParser.validId(top.videoId)?0:1;
  }catch(Exception e){
   if("HTTP 429".equals(e.getMessage())||"HTTP 503".equals(e.getMessage()))limited.set(true);
   return 2;
  }
 }
 static ChartParser.Chart refresh(Context context)throws Exception{
  Context c=context.getApplicationContext();
  ExecutorService pool=Executors.newFixedThreadPool(WORKERS);
  CompletionService<Integer> completion=new ExecutorCompletionService<>(pool);
  AtomicBoolean limited=new AtomicBoolean(false);
  int ok=0,missing=0,fail=0;DONE.set(0);scanning=true;
  try{
   for(ChartCountries.Country country:ChartCountries.ALL)completion.submit(()->fetch(c,country,limited));
   for(int i=0;i<total();i++){
    int result;try{result=completion.take().get();}catch(ExecutionException e){result=2;}
    if(result==0)ok++;else if(result==1){ok++;missing++;}else fail++;
    DONE.incrementAndGet();
   }
   if(!prefs(c).edit().putLong("last_scan",System.currentTimeMillis()).putInt("ok",ok).putInt("missing",missing).putInt("failed",fail).commit())throw new IOException("Cache write failed");
   REVISION.incrementAndGet();
   if(ok==0)throw new IOException(limited.get()?"來源暫時限制請求":"各國榜單更新失敗");
   ChartParser.Chart result=cached(c);
   if(result==null)throw new IOException("No confirmed country charts");
   return result;
  }finally{scanning=false;pool.shutdownNow();}
 }
}
