/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import java.util.*;

final class ChartRegions {
    static final String BASE="https://chartex.com/charts/youtube-music-videos/daily/";
    static final String[] NAMES={"台灣","日本","韓國","全球"};
    static final String[] SLUGS={"taiwan","japan","south-korea","worldwide"};
    static final String[] ENGLISH={"Taiwan","Japan","South Korea","Worldwide"};
    static final String[] SOURCES={BASE+SLUGS[0],BASE+SLUGS[1],BASE+SLUGS[2],BASE+SLUGS[3]};
    static int index(String source){for(int i=0;i<SOURCES.length;i++)if(SOURCES[i].equals(source))return i;return -1;}
    static boolean valid(String source){return index(source)>=0;}
    static String label(String source){int i=index(source);return i<0?"未知地區":NAMES[i];}
    static String initial(String saved){return valid(saved)?saved:SOURCES[0];}
    static boolean matchesHeading(String source,String heading){
        int i=index(source);if(i<0||heading==null)return false;
        String clean=heading.replaceAll("\\s+"," ").trim();
        return clean.equalsIgnoreCase("YouTube Top Music Videos "+ENGLISH[i]);
    }
}
