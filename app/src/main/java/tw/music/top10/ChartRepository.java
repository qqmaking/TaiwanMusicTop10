package tw.music.top10;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import org.jsoup.Jsoup;
import java.util.*;
import java.io.IOException;

final class ChartRepository {
    private static final String PREF="chart_cache";
    static final String[] SOURCES={ChartParser.SOURCE,ChartParser.TRENDING};
    static String label(String source){return ChartParser.TRENDING.equals(source)?"YouTube 台灣發燒音樂榜（Chartex）":"YouTube 台灣每日熱播音樂影片榜（Chartex）";}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
    static ChartParser.Chart cached(Context c,String source){
        try{JSONObject j=new JSONObject(prefs(c).getString(source,""));JSONArray a=j.getJSONArray("songs");List<ChartParser.Song> songs=new ArrayList<>();
            for(int i=0;i<a.length();i++){JSONObject s=a.getJSONObject(i);songs.add(new ChartParser.Song(s.getInt("rank"),s.getString("title"),s.optString("artist"),s.optString("videoId"),s.optString("change"),s.optString("views")));}
            if(songs.size()!=10)return null; return new ChartParser.Chart(j.getString("date"),source,j.getLong("fetchedAt"),songs);
        }catch(Exception e){return null;}
    }
    static synchronized ChartParser.Chart refresh(Context c,String source)throws Exception{
        if(!Arrays.asList(SOURCES).contains(source))throw new IOException("Unknown chart source");
        ChartParser.Chart data=ChartParser.parse(Jsoup.connect(source).userAgent("TaiwanMusicTop10/1.0 (public chart reader)").timeout(15000).maxBodySize(5_000_000).get().outerHtml(),source,System.currentTimeMillis());
        ChartParser.Chart prev=cached(c,source);if(prev!=null&&data.date.compareTo(prev.date)<0)throw new IOException("Source returned older chart");
        JSONObject obj=new JSONObject();obj.put("date",data.date);obj.put("fetchedAt",data.fetchedAt);JSONArray arr=new JSONArray();
        for(ChartParser.Song s:data.songs){JSONObject j=new JSONObject();j.put("rank",s.rank);j.put("title",s.title);j.put("artist",s.artist);j.put("videoId",s.videoId);j.put("change",s.change);j.put("views",s.views);arr.put(j);}
        obj.put("songs",arr);if(!prefs(c).edit().putString(source,obj.toString()).commit())throw new IOException("Cache write failed");return data;
    }
}
