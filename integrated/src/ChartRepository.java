/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

final class ChartRepository {
    private static final String PREF="chart_cache";
    static final String[] SOURCES=ChartRegions.SOURCES.clone();
    private static final Object[] LOCKS=new Object[SOURCES.length];
    static {for(int i=0;i<LOCKS.length;i++)LOCKS[i]=new Object();}
    static String label(String source){return ChartRegions.label(source)+"每日熱播音樂影片榜（Chartex）";}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
    static ChartParser.Chart cached(Context c,String source){
        if(ChartCountries.world(source))return WorldChampions.cached(c);
        try{JSONObject j=new JSONObject(prefs(c).getString(source,""));JSONArray a=j.getJSONArray("songs");List<ChartParser.Song> songs=new ArrayList<>();
            for(int i=0;i<a.length();i++){JSONObject s=a.getJSONObject(i);songs.add(new ChartParser.Song(s.getInt("rank"),s.getString("title"),s.optString("artist"),s.optString("videoId"),s.optString("change"),s.optString("views")));}
            if(songs.size()!=10)return null; List<ChartParser.Song> ready=ChartParser.identified(songs);if(ready.isEmpty())return null;return new ChartParser.Chart(j.getString("date"),source,j.getLong("fetchedAt"),ready);
        }catch(Exception e){return null;}
    }
    private static String download(String source)throws IOException {return download(source,15000,15000);}
    static String download(String source,int connect,int read)throws IOException {
        HttpURLConnection c=(HttpURLConnection)new URL(source).openConnection();
        c.setConnectTimeout(connect);c.setReadTimeout(read);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        c.setRequestProperty("Cache-Control","no-cache");
        c.setRequestProperty("User-Agent","Mozilla/5.0 (Android) TaiwanMusicTop10/2.0");
        c.setRequestProperty("Accept","text/html,application/xhtml+xml");
        try {int status=c.getResponseCode();if(status!=200)throw new IOException("HTTP "+status);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>5_000_000)throw new IOException("Response too large");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
        }finally{c.disconnect();}
    }
    static ChartParser.Chart refresh(Context c,String source)throws Exception{
        int index=ChartRegions.index(source);
        if(index<0)throw new IOException("Unknown chart source");
        long requestedAt=System.currentTimeMillis();
        // Same-region jobs share a lock; different regions may fetch in parallel.
        synchronized(LOCKS[index]){
            ChartParser.Chart current=cached(c,source);
            if(current!=null&&current.fetchedAt>=requestedAt)return current;
            return ChartCountries.world(source)?WorldChampions.refresh(c):fetchAndStore(c,source);
        }
    }
    private static ChartParser.Chart fetchAndStore(Context c,String source)throws Exception{
        String html=download(source);
        // Reject redirects and mismatched country pages instead of caching another region.
        org.jsoup.nodes.Element heading=org.jsoup.Jsoup.parse(html).selectFirst("h1");
        if(heading==null||!ChartRegions.matchesHeading(source,heading.text()))throw new IOException("Chart region mismatch");
        ChartParser.Chart data=ChartParser.parsePlayable(html,source,System.currentTimeMillis());
        ChartParser.Chart prev=cached(c,source);if(prev!=null&&data.date.compareTo(prev.date)<0)throw new IOException("Source returned older chart");
        JSONObject obj=new JSONObject();obj.put("date",data.date);obj.put("fetchedAt",data.fetchedAt);JSONArray arr=new JSONArray();
        for(ChartParser.Song s:data.songs){JSONObject j=new JSONObject();j.put("rank",s.rank);j.put("title",s.title);j.put("artist",s.artist);j.put("videoId",s.videoId);j.put("change",s.change);j.put("views",s.views);arr.put(j);}
        obj.put("songs",arr);if(!prefs(c).edit().putString(source,obj.toString()).commit())throw new IOException("Cache write failed");return data;
    }
}
