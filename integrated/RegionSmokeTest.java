/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import java.util.*;
public final class RegionSmokeTest {
    public static void main(String[] args) {
        if(ChartRegions.SOURCES.length!=4||new HashSet<>(Arrays.asList(ChartRegions.SOURCES)).size()!=4)throw new AssertionError("four distinct charts");
        String[] names={"Taiwan","Japan","South Korea","Worldwide"};
        for(int i=0;i<4;i++){
            if(ChartRegions.index(ChartRegions.SOURCES[i])!=i)throw new AssertionError("region index");
            if(!ChartRegions.matchesHeading(ChartRegions.SOURCES[i],"YouTube Top Music Videos "+names[i]))throw new AssertionError("correct heading");
            if(ChartRegions.matchesHeading(ChartRegions.SOURCES[i],"YouTube Top Music Videos "+names[(i+1)%4]))throw new AssertionError("wrong region accepted");
        }
        if(!ChartRegions.initial("bad").equals(ChartRegions.SOURCES[0]))throw new AssertionError("fallback");
        System.out.println("Four-region routing and heading validation PASSED");
    }
}
