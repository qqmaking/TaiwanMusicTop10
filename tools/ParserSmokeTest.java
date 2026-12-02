package tw.music.top10;
import java.time.Instant;
public final class ParserSmokeTest {
 private static final long NOW=Instant.parse("2026-12-02T02:30:00Z").toEpochMilli();
 private static void check(boolean b,String name){if(!b)throw new AssertionError(name);}
 private static String fixture(int count){
  StringBuilder b=new StringBuilder("<h1>YouTube Taiwan</h1><p>Daily &middot; 1 Dec 2026</p><table>");
  for(int i=1;i<=count;i++)b.append("<tr><td>").append(i).append("</td><td><img alt='歌曲 &amp; ").append(i).append("' src='").append(i==1?"https://img.youtube.com/vi/AbcdEF12_-3/hqdefault.jpg":"https://example.com/no-video").append("'>歌曲 &amp; ").append(i).append(" <a href='/artist/test'>歌手</a></td><td>-</td><td>1</td><td>2</td><td>up</td><td>50K</td><td></td></tr>");
  return b.append("</table>").toString();
 }
 private static void reject(String html){try{ChartParser.parse(html,ChartParser.SOURCE,NOW);throw new AssertionError("Invalid chart accepted");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args){ChartParser.Chart c=ChartParser.parse(fixture(10),ChartParser.SOURCE,NOW);
  check(c.songs.size()==10,"complete ranking");check(c.date.equals("2026-12-01"),"date");check(c.songs.get(0).title.equals("歌曲 & 1"),"title");check(c.songs.get(0).artist.equals("歌手"),"artist");check(c.songs.get(0).videoId.equals("AbcdEF12_-3"),"video ID");check(c.songs.get(1).videoId.isEmpty(),"unknown ID");check(ChartParser.idFromUrl("https://www.youtube.com/watch?x=1&v=AbcdEF12_-3").equals("AbcdEF12_-3"),"watch");check(ChartParser.idFromUrl("https://youtube.com.example.org/watch?v=AbcdEF12_-3").isEmpty(),"host validation");reject(fixture(9));reject(fixture(10).replace("1 Dec 2026","3 Dec 2026"));System.out.println("Chart parser smoke tests PASSED");
 }
}
