/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import java.time.Instant;
import java.util.*;
public final class PlayableSmokeTest {
    static final long NOW=Instant.parse("2026-12-02T06:00:00Z").toEpochMilli();
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static String fixture(int count){
        StringBuilder b=new StringBuilder("<p>Daily · 30 Nov 2026</p><table>");
        for(int i=1;i<=count;i++){
            String id=(i==2||i==6||i==9)?"":String.format(Locale.ROOT,"vid%08d",i==8?7:i);
            String src=id.isEmpty()?"https://example.com/cover.jpg":"https://img.youtube.com/vi/"+id+"/hqdefault.jpg";
            b.append("<tr><td>").append(i).append("</td><td><img alt='Song ").append(i).append("' src='").append(src).append("'><a href='/artist/x'>Artist</a></td></tr>");
        }return b.append("</table>").toString();
    }
    public static void main(String[] args){
        ChartParser.Chart c=ChartParser.parsePlayable(fixture(20),ChartParser.SOURCE,NOW);
        check(c.songs.size()==10,"fill ten");
        int[] ranks={1,3,4,5,7,10,11,12,13,14};
        Set<String> ids=new HashSet<>();
        for(int i=0;i<10;i++){ChartParser.Song s=c.songs.get(i);check(s.rank==ranks[i],"original rank "+i);check(ChartParser.validId(s.videoId)&&ids.add(s.videoId),"valid distinct ID");}
        try{ChartParser.parsePlayable(fixture(10),ChartParser.SOURCE,NOW);throw new AssertionError("incomplete list accepted");}catch(IllegalArgumentException expected){}
        check(ChartParser.identified(ChartParser.parse(fixture(10),ChartParser.SOURCE,NOW).songs).size()==6,"legacy cache filtered");
        System.out.println("Playable ranking backfill, deduplication and original-rank tests PASSED");
    }
}
