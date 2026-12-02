/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

/** Local, conservative metadata classifier. No microphone, audio capture or external AI. */
final class AutoSoundProfile {
    enum Mode { ORIGINAL, VOCAL, BASS }
    private static final String[] ORIGINAL={
        "classical","orchestra","orchestral","symphony","instrumental","piano solo","solo piano",
        "karaoke","backing track","a cappella instrumental","古典","交響","純音樂","純音乐",
        "伴奏","演奏曲","鋼琴獨奏","钢琴独奏","カラオケ","クラシック","ピアノソロ",
        "연주곡","클래식","피아노 솔로"
    };
    private static final String[] VOCAL={
        "ballad","acoustic","acoustic version","unplugged","singer-songwriter","singer songwriter",
        "a cappella","acapella","vocal jazz","vocal cover","抒情","民謠","民谣","人聲",
        "人声","不插電","不插电","清唱","バラード","アコースティック","弾き語り",
        "발라드","어쿠스틱","무반주"
    };
    private static final String[] BASS={
        "edm","electronic dance music","dance music","dance remix","remix","club mix","house music",
        "deep house","techno","trance","dubstep","drum and bass","drum & bass","dnb","phonk",
        "hip hop","hip-hop","hiphop","rap","trap music","bass music","bass house",
        "電音","电音","舞曲","嘻哈","饒舌","说唱","說唱","重低音","ダンスミュージック",
        "ヒップホップ","リミックス","힙합","일렉트로닉","댄스 음악","리믹스"
    };
    private static String normalize(String value){
        return value==null?"":Normalizer.normalize(value,Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT).replace('_',' ').replace('\u2010','-').replace('\u2011','-');
    }
    private static boolean has(String text,String term){
        if(term.matches("[a-z0-9 &-]+")){
            String expression="(?<![\\p{L}\\p{N}])"+Pattern.quote(term)+"(?![\\p{L}\\p{N}])";
            return Pattern.compile(expression).matcher(text).find();
        }
        return text.contains(term);
    }
    private static boolean matches(String text,String[] terms){
        for(String term:terms)if(has(text,term))return true;return false;
    }
    static Mode choose(String title,Collection<String> tags){
        String name=normalize(title);
        // Instrumental versions and classical material favor unmodified sound.
        if(matches(name,ORIGINAL))return Mode.ORIGINAL;
        boolean vocal=matches(name,VOCAL),bass=matches(name,BASS),original=false;
        if(tags!=null){
            for(String raw:tags){
                String tag=normalize(raw);
                original|=matches(tag,ORIGINAL);
                vocal|=matches(tag,VOCAL);
                bass|=matches(tag,BASS);
            }
        }
        if(original||vocal==bass)return Mode.ORIGINAL;
        return vocal?Mode.VOCAL:Mode.BASS;
    }
    static int bandMillibels(Mode mode,int hz){
        if(mode==Mode.VOCAL)return hz<90?-50:hz<700?-160:hz<2000?-70:hz<7000?0:-70;
        if(mode==Mode.BASS)return hz<180?0:hz<600?-60:hz<3000?-150:-120;
        return 0;
    }
}
