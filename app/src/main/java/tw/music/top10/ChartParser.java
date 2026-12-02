package tw.music.top10;

import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.jsoup.select.Elements;
import java.util.*;
import java.util.regex.*;
import java.time.*;
import java.time.format.*;

/** Parser accepts only ranked rows with 1..10 and a verified chart date. */
public final class ChartParser {
    public static final String SOURCE = "https://chartex.com/charts/youtube-music-videos/daily/taiwan";
    public static final String TRENDING = "https://chartex.com/charts/youtube-trending/daily/taiwan";
    static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Pattern VIDEO = Pattern.compile("(?:[?&]v=|youtu\\.be/|/(?:vi|vi_webp|embed|shorts)/)([A-Za-z0-9_-]{11})(?=[/?&#.]|$)");
    private static final Pattern DATE = Pattern.compile("(?:Daily\\s*[·•|:-]\\s*)(\\d{1,2}\\s+[A-Za-z]{3,9}\\s+\\d{4}|\\d{4}-\\d{2}-\\d{2})", Pattern.CASE_INSENSITIVE);
    public static final class Song {
        public final int rank; public final String title, artist, videoId, change, views;
        public Song(int rank,String title,String artist,String videoId,String change,String views){this.rank=rank;this.title=title;this.artist=artist;this.videoId=videoId;this.change=change;this.views=views;}
    }
    public static final class Chart {
        public final String date, source; public final long fetchedAt; public final List<Song> songs;
        Chart(String date,String source,long fetchedAt,List<Song> songs){this.date=date;this.source=source;this.fetchedAt=fetchedAt;this.songs=Collections.unmodifiableList(new ArrayList<>(songs));}
    }
    public static boolean validId(String id){return id!=null && ID.matcher(id).matches();}
    private static String videoId(Element row) {
        for(Element e:row.select("a[href], img[src], img[data-src], source[srcset], img[srcset]")) {
            for(String attr:new String[]{"href","src","data-src","srcset"}) {
                String u=e.attr(attr); if(u.isEmpty())continue;
                String low=u.toLowerCase(Locale.ROOT);
                if(!(low.contains("youtube.com")||low.contains("youtu.be")||low.contains("ytimg.com")))continue;
                Matcher m=VIDEO.matcher(u); if(m.find())return m.group(1);
            }
        }
        return "";
    }
    static String normalize(String s){return s==null?"":s.replaceAll("\\s+"," ").trim();}
    private static String title(Element cell){
        Element img=cell.selectFirst("img[alt]");
        if(img!=null){String t=normalize(img.attr("alt"));if(!t.isEmpty()&&!t.equalsIgnoreCase("image")&&!t.equalsIgnoreCase("cover"))return t;}
        Element link=cell.selectFirst("a[href*=song], a[href*=track]");
        if(link!=null&&!link.text().isEmpty())return normalize(link.text());
        return normalize(cell.text());
    }
    private static String artist(Element cell,String title){
        List<String> artists=new ArrayList<>();
        for(Element a:cell.select("a[href*=artist]")){String t=normalize(a.text());if(!t.isEmpty()&&!artists.contains(t))artists.add(t);}
        if(!artists.isEmpty())return String.join(", ",artists);
        String text=normalize(cell.text());
        if(text.startsWith(title)){text=normalize(text.substring(title.length()));}
        else return "";
        return text.replaceFirst("\\s*\\d{1,2}\\s+[A-Za-z]{3,9}\\s+\\d{4}$","").trim();
    }
    private static String date(Document doc){
        Matcher m=DATE.matcher(doc.text());if(!m.find())throw new IllegalArgumentException("Chart date missing");
        String d=m.group(1);
        for(String p:new String[]{"d MMM uuuu","d MMMM uuuu","uuuu-MM-dd"})try{return LocalDate.parse(d,DateTimeFormatter.ofPattern(p,Locale.ENGLISH)).toString();}catch(Exception ignored){}
        throw new IllegalArgumentException("Invalid chart date");
    }
    public static Chart parse(String html,String source,long now){
        Document doc=Jsoup.parse(html,source);String date=date(doc);
        LocalDate today=Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Taipei")).toLocalDate();
        if(LocalDate.parse(date).isAfter(today))throw new IllegalArgumentException("Future chart date");
        TreeMap<Integer,Song> songs=new TreeMap<>();
        for(Element row:doc.select("table tr")){
            Elements cells=row.select("td");if(cells.size()<2)continue;
            int rank;try{rank=Integer.parseInt(normalize(cells.get(0).text()));}catch(Exception e){continue;}
            if(rank<1||rank>10||songs.containsKey(rank))continue;
            Element cell=cells.get(1);String title=title(cell);if(title.isEmpty())continue;
            String change=cells.size()>5?normalize(cells.get(5).text()):"";
            String views=cells.size()>7?normalize(cells.get(6).text()):"";
            songs.put(rank,new Song(rank,title,artist(cell,title),videoId(row),change,views));
        }
        if(songs.size()!=10)throw new IllegalArgumentException("Incomplete chart: "+songs.size());
        for(int i=1;i<=10;i++)if(!songs.containsKey(i))throw new IllegalArgumentException("Missing rank "+i);
        return new Chart(date,source,now,new ArrayList<>(songs.values()));
    }
}
