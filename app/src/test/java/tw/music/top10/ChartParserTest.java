package tw.music.top10;
import org.junit.Test;
import static org.junit.Assert.*;
import java.time.*;

public final class ChartParserTest {
 static final long NOW=Instant.parse("2026-12-02T02:30:00Z").toEpochMilli();
 static String fixture(int count){StringBuilder b=new StringBuilder("<h1>YouTube Top Music Videos Taiwan</h1><p>Daily · 1 Dec 2026</p><table><tr><th>Rank</th><th>Song Title</th></tr>");for(int i=1;i<=count;i++){String id=i==1?"AbcdEF12_-3":"";b.append("<tr><td>").append(i).append("</td><td><img alt='Test Song ").append(i).append("' src='").append(id.isEmpty()?"https://i.scdn.co/image/test":"https://img.youtube.com/vi/"+id+"/hqdefault.jpg").append("'>Test Song ").append(i).append("<a href='/artist/test'>Test Artist</a></td><td>-</td><td>1</td><td>2</td><td>up</td><td>50K</td><td></td></tr>");}return b.append("</table>").toString();}
 @Test public void parsesCompleteChart(){ChartParser.Chart c=ChartParser.parse(fixture(10),ChartParser.SOURCE,NOW);assertEquals("2026-12-01",c.date);assertEquals(10,c.songs.size());assertEquals("Test Song 1",c.songs.get(0).title);assertEquals("Test Artist",c.songs.get(0).artist);assertEquals("AbcdEF12_-3",c.songs.get(0).videoId);assertEquals("",c.songs.get(1).videoId);}
 @Test(expected=IllegalArgumentException.class) public void rejectsIncompleteChart(){ChartParser.parse(fixture(9),ChartParser.SOURCE,NOW);}
 @Test(expected=IllegalArgumentException.class) public void rejectsFutureDate(){ChartParser.parse(fixture(10).replace("1 Dec 2026","3 Dec 2026"),ChartParser.SOURCE,NOW);}
 @Test public void validatesId(){assertTrue(ChartParser.validId("AbcdEF12_-3"));assertFalse(ChartParser.validId("wrong-id"));}
}
