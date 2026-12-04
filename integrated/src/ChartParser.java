/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import java.net.URI;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;

/** Dependency-free parser for explicit ranked HTML tables. Unknown video IDs remain empty. */
public final class ChartParser {
 public static final String SOURCE="https://chartex.com/charts/youtube-music-videos/daily/taiwan";
 public static final String TRENDING="https://chartex.com/charts/youtube-trending/daily/taiwan";
 private static final int F=Pattern.CASE_INSENSITIVE|Pattern.DOTALL;
 private static final Pattern ID=Pattern.compile("[A-Za-z0-9_-]{11}");
 private static final Pattern TABLE=Pattern.compile("<table\\b[^>]*>(.*?)</table\\s*>",F);
 private static final Pattern ROW=Pattern.compile("<tr\\b[^>]*>(.*?)</tr\\s*>",F);
 private static final Pattern CELL=Pattern.compile("<td\\b[^>]*>(.*?)</td\\s*>",F);
 private static final Pattern IMG=Pattern.compile("<img\\b((?:[^>\"']|\"[^\"]*\"|'[^']*')*)>",F);
 private static final Pattern TAG=Pattern.compile("<(?:a|img|source)\\b((?:[^>\"']|\"[^\"]*\"|'[^']*')*)>",F);
 private static final Pattern ANCHOR=Pattern.compile("<a\\b((?:[^>\"']|\"[^\"]*\"|'[^']*')*)>(.*?)</a\\s*>",F);
 private static final Pattern ATTR=Pattern.compile("([\\w:.-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'=<>]+))",F);
 private static final Pattern DATE=Pattern.compile("Daily\\s*[·•|:-]\\s*(\\d{1,2}\\s+[A-Za-z]{3,9}\\s+\\d{4}|\\d{4}-\\d{2}-\\d{2})",F);
 private static final Pattern ENTITY=Pattern.compile("&(#x[0-9a-fA-F]+|#[0-9]+|[A-Za-z][A-Za-z0-9]+);");
 private static final Pattern PATH=Pattern.compile("^/(?:vi|vi_webp|embed|shorts|live)/([A-Za-z0-9_-]{11})(?:/|$)");
 private static final Pattern QUERY=Pattern.compile("(?:^|&)v=([A-Za-z0-9_-]{11})(?:&|$)");
 public static final class Song {
  public final int rank;public final String title,artist,videoId,change,views,country,chartDate;
  public Song(int rank,String title,String artist,String videoId,String change,String views){this(rank,title,artist,videoId,change,views,"","");}
  public Song(int rank,String title,String artist,String videoId,String change,String views,String country,String chartDate){this.rank=rank;this.title=title;this.artist=artist;this.videoId=videoId;this.change=change;this.views=views;this.country=country;this.chartDate=chartDate;}
 }
 public static final class Chart {
  public final String date,source;public final long fetchedAt;public final List<Song> songs;
  Chart(String date,String source,long fetchedAt,List<Song> songs){this.date=date;this.source=source;this.fetchedAt=fetchedAt;this.songs=Collections.unmodifiableList(new ArrayList<>(songs));}
 }
 public static boolean validId(String id){return id!=null&&ID.matcher(id).matches();}
 static String normalize(String s){return s==null?"":s.replaceAll("[\\s\\u00a0\\u2007\\u202f]+"," ").trim();}
 private static String decode(String s){
  Matcher m=ENTITY.matcher(s);StringBuffer out=new StringBuffer();
  while(m.find()){String t=m.group(1),r=m.group();
   try{if(t.startsWith("#x"))r=new String(Character.toChars(Integer.parseInt(t.substring(2),16)));
    else if(t.startsWith("#"))r=new String(Character.toChars(Integer.parseInt(t.substring(1))));
    else switch(t){case "amp":r="&";break;case "lt":r="<";break;case "gt":r=">";break;case "quot":r="\"";break;case "apos":r="'";break;case "nbsp":r=" ";break;case "middot":r="·";break;case "bull":r="•";break;case "ndash":r="–";break;case "mdash":r="—";break;case "rsquo":r="’";break;case "lsquo":r="‘";break;case "rdquo":r="”";break;case "ldquo":r="“";break;case "hellip":r="…";break;}
   }catch(IllegalArgumentException ignored){}
   m.appendReplacement(out,Matcher.quoteReplacement(r));
  }m.appendTail(out);return out.toString();
 }
 private static String text(String html){return normalize(decode(html.replaceAll("(?is)<!--.*?-->|<script\\b[^>]*>.*?</script\\s*>|<style\\b[^>]*>.*?</style\\s*>"," ").replaceAll("(?s)<(?:[^>\"']|\"[^\"]*\"|'[^']*')*>"," ")));}
 private static String attr(String attrs,String name){Matcher m=ATTR.matcher(attrs);while(m.find())if(name.equalsIgnoreCase(m.group(1)))return decode(m.group(2)!=null?m.group(2):m.group(3)!=null?m.group(3):m.group(4));return "";}
 static String idFromUrl(String value){
  try{String u=value.trim();if(u.startsWith("//"))u="https:"+u;URI uri=URI.create(u);String host=uri.getHost(),scheme=uri.getScheme();if(host==null||!("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme)))return "";
   host=host.toLowerCase(Locale.ROOT);String path=uri.getPath();if(path==null)path="";
   if(host.equals("youtu.be")){String id=path.replaceFirst("^/","").split("/")[0];return validId(id)?id:"";}
   boolean yt=host.equals("youtube.com")||host.endsWith(".youtube.com")||host.equals("youtube-nocookie.com")||host.endsWith(".youtube-nocookie.com");
   boolean img=host.equals("ytimg.com")||host.endsWith(".ytimg.com");if(!yt&&!img)return "";
   Matcher m=PATH.matcher(path);if(m.find())return m.group(1);
   if(yt&&path.equals("/watch")&&uri.getRawQuery()!=null){m=QUERY.matcher(uri.getRawQuery());if(m.find())return m.group(1);}
  }catch(Exception ignored){}return "";
 }
 private static String videoId(String row){Matcher m=TAG.matcher(row);while(m.find())for(String key:new String[]{"href","src","data-src","srcset","data-srcset"})for(String u:attr(m.group(1),key).split("[\\s,]+")){String id=idFromUrl(u);if(validId(id))return id;}return "";}
 private static String title(String cell){Matcher m=IMG.matcher(cell);while(m.find()){String t=normalize(attr(m.group(1),"alt"));if(!t.isEmpty()&&!t.equalsIgnoreCase("image")&&!t.equalsIgnoreCase("cover"))return t;}
  m=ANCHOR.matcher(cell);while(m.find()){String href=attr(m.group(1),"href"),t=text(m.group(2));if(!t.isEmpty()&&(href.contains("/song")||href.contains("/track")||validId(idFromUrl(href))))return t;}return text(cell);
 }
 private static String artist(String cell,String title){LinkedHashSet<String> names=new LinkedHashSet<>();Matcher m=ANCHOR.matcher(cell);while(m.find())if(attr(m.group(1),"href").contains("/artist")){String t=text(m.group(2));if(!t.isEmpty())names.add(t);}if(!names.isEmpty())return String.join(", ",names);String s=text(cell);return s.startsWith(title)?normalize(s.substring(title.length())).replaceFirst("\\s*\\d{1,2}\\s+[A-Za-z]{3,9}\\s+\\d{4}$","").trim():"";}
 private static String date(String html){Matcher m=DATE.matcher(text(html));if(!m.find())throw new IllegalArgumentException("Chart date missing");String d=m.group(1);for(String p:new String[]{"d MMM uuuu","d MMMM uuuu","uuuu-MM-dd"})try{return LocalDate.parse(d,DateTimeFormatter.ofPattern(p,Locale.ENGLISH)).toString();}catch(Exception ignored){}throw new IllegalArgumentException("Invalid chart date");}
 public static Chart parse(String html,String source,long now){return parseRows(html,source,now,false);}
 /** Read deeper ranks and choose the first ten distinct identified videos in original rank order. */
 public static Chart parsePlayable(String html,String source,long now){return parseRows(html,source,now,true);}
 public static Song champion(String html,String source,long now,String country){
  Chart data=parse(html,source,now);
  Song s=data.songs.get(0);
  if(s.rank!=1)throw new IllegalArgumentException("Missing first rank");
  return new Song(1,s.title,s.artist,s.videoId,s.change,s.views,country,data.date);
 }
 static int distinctCount(List<Song> songs){Set<String> seen=new HashSet<>();for(Song s:songs)if(validId(s.videoId))seen.add(s.videoId);return seen.size();}
 static List<Song> identified(List<Song> ranked){
  List<Song> ordered=new ArrayList<>(ranked);ordered.sort(Comparator.comparingInt(s->s.rank));
  ArrayList<Song> result=new ArrayList<>();HashSet<String> seen=new HashSet<>();
  for(Song song:ordered){
   if(validId(song.videoId)&&seen.add(song.videoId)){result.add(song);if(result.size()==10)break;}
  }
  return result;
 }
 private static Chart parseRows(String html,String source,long now,boolean fill){
  if(html==null||html.length()>5_000_000)throw new IllegalArgumentException("Invalid HTML size");
  String d=date(html);if(LocalDate.parse(d).isAfter(Instant.ofEpochMilli(now).atZone(ZoneId.of("Asia/Taipei")).toLocalDate()))throw new IllegalArgumentException("Future chart date");
  Matcher tables=TABLE.matcher(html);while(tables.find()){
   TreeMap<Integer,Song> songs=new TreeMap<>();Matcher rows=ROW.matcher(tables.group(1));
   while(rows.find()){String row=rows.group(1);List<String> cells=new ArrayList<>();Matcher c=CELL.matcher(row);while(c.find())cells.add(c.group(1));if(cells.size()<2)continue;
    int rank;try{rank=Integer.parseInt(text(cells.get(0)));}catch(Exception e){continue;}if(rank<1||rank>(fill?100:10)||songs.containsKey(rank))continue;
    String title=title(cells.get(1));if(title.isEmpty())continue;String change=cells.size()>5?text(cells.get(5)):"",views=cells.size()>7?text(cells.get(6)):"";
    songs.put(rank,new Song(rank,title,artist(cells.get(1),title),videoId(row),change,views));
   }
   boolean firstTen=true;for(int rank=1;rank<=10;rank++)if(!songs.containsKey(rank)){firstTen=false;break;}
   if(!firstTen)continue;
   if(!fill)return new Chart(d,source,now,new ArrayList<>(songs.values()));
   ArrayList<Song> contiguous=new ArrayList<>();
   for(int rank=1;rank<=100;rank++){Song song=songs.get(rank);if(song==null)break;contiguous.add(song);}
   List<Song> ready=identified(contiguous);
   if(ready.size()==10)return new Chart(d,source,now,ready);
   throw new IllegalArgumentException("Only "+ready.size()+" distinct identified videos in source ranking");
  }throw new IllegalArgumentException("Incomplete chart");
 }
}
