/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import java.util.Arrays;
import java.util.Collections;
public final class AutoSoundSmokeTest {
    private static void expect(AutoSoundProfile.Mode want,String title,String... tags){
        AutoSoundProfile.Mode got=AutoSoundProfile.choose(title,Arrays.asList(tags));
        if(got!=want)throw new AssertionError(title+" expected "+want+" got "+got);
    }
    public static void main(String[] args){
        AutoSoundProfile.Mode original=AutoSoundProfile.Mode.ORIGINAL,vocal=AutoSoundProfile.Mode.VOCAL,bass=AutoSoundProfile.Mode.BASS;
        expect(original,"Ordinary song");
        expect(original,"Trapdoor"); // no substring genre false positive
        expect(vocal,"Song (Acoustic Version)");
        expect(vocal,"夜空 バラード");
        expect(vocal,"我的歌","抒情");
        expect(vocal,"Song","발라드");
        expect(bass,"Song (EDM Remix)");
        expect(bass,"新曲","嘻哈");
        expect(bass,"Song","힙합");
        expect(original,"Song (伴奏)","EDM");
        expect(original,"Song","acoustic","techno");
        expect(original,"Symphony","classical");
        expect(original,"Song","K-pop");
        expect(original,null);
        for(AutoSoundProfile.Mode mode:AutoSoundProfile.Mode.values())
            for(int hz=20;hz<=20000;hz+=10)
                if(AutoSoundProfile.bandMillibels(mode,hz)>0)throw new AssertionError("positive EQ gain");
        System.out.println("Automatic per-track metadata EQ, conflict fallback and safe gain tests PASSED");
    }
}
