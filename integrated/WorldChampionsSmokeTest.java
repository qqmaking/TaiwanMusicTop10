/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import java.time.Instant;
import java.util.*;
public final class WorldChampionsSmokeTest {
 static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
 static String fixture(boolean identified){
  StringBuilder b=new StringBuilder("<p>Daily · 1 Dec 2026</p><table>");
  for(int i=1;i<=10;i++){
   String id=String.format(Locale.ROOT,"vid%08d",i);
   String url=i==1&&!identified?"https://example.com/cover.jpg":"https://img.youtube.com/vi/"+id+"/hqdefault.jpg";
   b.append("<tr><td>").append(i).append("</td><td><img alt='Song ").append(i).append("' src='").append(url).append("'><a href='/artist/x'>Artist</a></td></tr>");
  }return b.append("</table>").toString();
 }
 public static void main(String[] args){
  check(ChartCountries.ALL.length==68,"68 source editions");
  Set<String> slugs=new HashSet<>();
  for(ChartCountries.Country c:ChartCountries.ALL){check(slugs.add(c.slug),"unique country");check(c.matches("YouTube Top Music Videos "+c.english),"heading matches");check(!c.matches("YouTube Top Music Videos Worldwide"),"aggregate rejected");}
  check(slugs.contains("the-netherlands")&&slugs.contains("south-korea"),"source slug");
  long now=Instant.parse("2026-12-02T07:00:00Z").toEpochMilli();
  ChartParser.Song tw=ChartParser.champion(fixture(true),ChartParser.SOURCE,now,"台灣"),jp=ChartParser.champion(fixture(true),ChartRegions.SOURCES[1],now,"日本");
  check(tw.rank==1&&tw.chartDate.equals("2026-12-01")&&ChartParser.validId(tw.videoId),"exact rank one");
  check(!tw.country.equals(jp.country)&&ChartParser.distinctCount(Arrays.asList(tw,jp))==1,"country rows and playback dedupe");
  ChartParser.Song missing=ChartParser.champion(fixture(false),ChartParser.SOURCE,now,"台灣");
  check(missing.rank==1&&!ChartParser.validId(missing.videoId),"never substitute rank two");
  System.out.println("World champions strict rank-one, 68 country routes and playback deduplication PASSED");
 }
}
