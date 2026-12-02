package tw.music.top10;
import java.net.*;
import java.util.*;
import java.util.regex.*;
final class PlaylistResolver{
 static String resolve(List<String> ids){
  if(ids==null||ids.size()<2||ids.size()>10)return "";for(String id:ids)if(!ChartParser.validId(id))return "";
  try{URL url=new URL("https://www.youtube.com/watch_videos?video_ids="+String.join(",",ids));for(int i=0;i<4;i++){HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(5000);c.setReadTimeout(5000);c.setRequestProperty("User-Agent","Mozilla/5.0");String location;int status;try{status=c.getResponseCode();location=c.getHeaderField("Location");}finally{c.disconnect();}
    if(status<300||status>=400||location==null)return "";URL next=new URL(url,location);String host=next.getHost().toLowerCase(Locale.ROOT);if(!"https".equals(next.getProtocol())||!(host.equals("youtube.com")||host.endsWith(".youtube.com"))||host.startsWith("consent."))return "";String q=next.getQuery();if(q!=null){Matcher m=Pattern.compile("(?:^|&)list=([A-Za-z0-9_-]{8,150})(?:&|$)").matcher(q);if(m.find())return m.group(1);}url=next;}}
  catch(Exception ignored){}return "";
 }
}
