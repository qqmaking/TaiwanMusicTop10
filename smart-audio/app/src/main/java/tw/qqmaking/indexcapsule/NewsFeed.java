package tw.qqmaking.indexcapsule;
import android.content.SharedPreferences;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import org.json.*;
import java.io.*;
import java.net.*;
import java.text.*;
import java.util.*;
final class NewsFeed {
 static final String RSS="https://news.google.com/rss?hl=zh-TW&gl=TW&ceid=TW%3Azh-Hant";
 static final int LIMIT=12;
 static final class Item {
 final String title,source; final long published;
 Item(String t,String s,long p){title=t;source=s;published=p;}
 }
 static final class Snapshot {
 final List<Item> items;final long fetchedAt;Snapshot(List<Item> i,long t){items=i;fetchedAt=t;}
 }
 static String clean(String s,int max){if(s==null)return "";s=s.replaceAll("[\\p{Cntrl}\\s]+"," ").trim();return s.length()>max?s.substring(0,max):s;}
 static long date(String text){try{SimpleDateFormat f=new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z",Locale.US);f.setLenient(false);Date d=f.parse(text);return d==null?0:d.getTime();}catch(Exception e){return 0;}}
 static List<Item> parse(String xml)throws Exception {
 if(xml.length()>2000000||xml.toUpperCase(Locale.ROOT).contains("<!DOCTYPE"))throw new IOException("Invalid RSS document");
 XmlPullParser p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);p.setInput(new StringReader(xml));ArrayList<Item> rows=new ArrayList<>();
 String title="",source="",published="";boolean item=false;
 for(int type=p.getEventType();type!=XmlPullParser.END_DOCUMENT;type=p.next()){
  if(type==XmlPullParser.START_TAG){String tag=p.getName();if("item".equals(tag)){item=true;title="";source="";published="";}else if(item){if("title".equals(tag))title=clean(p.nextText(),300);else if("source".equals(tag))source=clean(p.nextText(),60);else if("pubDate".equals(tag))published=p.nextText();}}
  else if(type==XmlPullParser.END_TAG&&"item".equals(p.getName())){item=false;long when=date(published);if(when<=0||when>System.currentTimeMillis()+300000L||title.isEmpty())continue;
   if(!source.isEmpty()&&title.endsWith(" - "+source))title=title.substring(0,title.length()-source.length()-3).trim();
   if(!title.isEmpty())rows.add(new Item(title,source,when));}
 }
 rows.sort((a,b)->Long.compare(b.published,a.published));ArrayList<Item> result=new ArrayList<>();Set<String> seen=new HashSet<>();
 for(Item n:rows){String key=n.title.replaceAll("[\\p{Punct}\\p{P}\\s]","").toLowerCase(Locale.ROOT);if(!key.isEmpty()&&seen.add(key)){result.add(n);if(result.size()>=LIMIT)break;}}
 if(result.isEmpty())throw new IOException("No valid news headlines");return result;
 }
 static Snapshot fetch()throws Exception {HttpURLConnection c=(HttpURLConnection)new URL(RSS).openConnection();c.setConnectTimeout(7000);c.setReadTimeout(7000);c.setUseCaches(false);c.setRequestProperty("Accept","application/rss+xml, application/xml, text/xml");c.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36");
 try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] b=new byte[4096];for(int n;(n=in.read(b))!=-1;){out.write(b,0,n);if(out.size()>2000000)throw new IOException("RSS too large");}}return new Snapshot(parse(new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8)),System.currentTimeMillis());}finally{c.disconnect();}}
 static Snapshot load(SharedPreferences p){try{JSONObject o=new JSONObject(p.getString("news_cache",""));JSONArray a=o.getJSONArray("items");ArrayList<Item> rows=new ArrayList<>();for(int i=0;i<a.length()&&i<LIMIT;i++){JSONObject j=a.getJSONObject(i);rows.add(new Item(j.getString("title"),j.optString("source"),j.getLong("published")));}return new Snapshot(rows,o.getLong("fetched"));}catch(Exception e){return new Snapshot(Collections.emptyList(),0);}}
 static void save(SharedPreferences p,Snapshot snapshot){try{JSONArray a=new JSONArray();for(Item n:snapshot.items)a.put(new JSONObject().put("title",n.title).put("source",n.source).put("published",n.published));p.edit().putString("news_cache",new JSONObject().put("fetched",snapshot.fetchedAt).put("items",a).toString()).apply();}catch(Exception ignored){}}
 static String time(long value){SimpleDateFormat f=new SimpleDateFormat("MM/dd HH:mm",Locale.TAIWAN);f.setTimeZone(TimeZone.getTimeZone("Asia/Taipei"));return f.format(new Date(value));}
}
