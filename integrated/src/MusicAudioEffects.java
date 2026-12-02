/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import android.content.Context;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.Equalizer;
import android.util.Log;
import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.MediaMetadata;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.Timeline;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.player.mediaitem.MediaItemTag;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Automatically choose a conservative EQ profile on track/metadata/session changes. */
public final class MusicAudioEffects implements Player.Listener {
    private final ExoPlayer player;
    private Equalizer eq;
    private int appliedSession=-1;
    private AutoSoundProfile.Mode appliedMode;
    private boolean closed;

    private MusicAudioEffects(Context context,ExoPlayer player){
        this.player=player;
        player.addListener(this);
        evaluate();
    }
    public static MusicAudioEffects attach(Context context,ExoPlayer player){
        return new MusicAudioEffects(context,player);
    }
    @Override public void onMediaItemTransition(MediaItem item,int reason){evaluate();}
    @Override public void onMediaMetadataChanged(MediaMetadata metadata){evaluate();}
    @Override public void onTimelineChanged(Timeline timeline,int reason){evaluate();}
    @Override public void onAudioSessionIdChanged(int audioSessionId){evaluate();}
    private void evaluate(){
        if(closed)return;
        AutoSoundProfile.Mode mode=AutoSoundProfile.Mode.ORIGINAL;
        try{
            MediaItem item=player.getCurrentMediaItem();
            if(item!=null){
                // Use current item's own metadata, never metadata left over from a prior song.
                String title=item.mediaMetadata.title==null?"":item.mediaMetadata.title.toString();
                List<String> tags=new ArrayList<>();
                Optional<MediaItemTag> tagged=MediaItemTag.from(item);
                if(tagged.isPresent()){
                    MediaItemTag tag=tagged.get();
                    if(tag.getTitle()!=null&&!tag.getTitle().isEmpty())title=tag.getTitle();
                    Optional<StreamInfo> stream=tag.getMaybeStreamInfo();
                    if(stream.isPresent()){
                        List<String> values=stream.get().getTags();
                        if(values!=null)tags.addAll(values);
                    }
                }
                mode=AutoSoundProfile.choose(title,tags);
            }
            apply(player.getAudioSessionId(),mode);
        }catch(RuntimeException e){
            releaseEq();appliedMode=null;appliedSession=-1;
            Log.d("MusicAutoEQ","Metadata or audio session unavailable; keeping original sound.");
        }
    }
    private void releaseEq(){
        if(eq!=null){
            try{eq.setEnabled(false);}catch(RuntimeException ignored){}
            try{eq.release();}catch(RuntimeException ignored){}
            eq=null;
        }
    }
    private void apply(int session,AutoSoundProfile.Mode mode){
        if(closed||session==appliedSession&&mode==appliedMode)return;
        // Retain the same equalizer across songs with the same mode and audio session.
        releaseEq();appliedSession=session;appliedMode=mode;
        if(mode==AutoSoundProfile.Mode.ORIGINAL||session<=0)return;
        try{
            eq=new Equalizer(0,session);
            short[] range=eq.getBandLevelRange();
            for(short band=0;band<eq.getNumberOfBands();band++){
                int hz=eq.getCenterFreq(band)/1000;
                int mb=AutoSoundProfile.bandMillibels(mode,hz);
                eq.setBandLevel(band,(short)Math.max(range[0],Math.min(Math.min(range[1],0),mb)));
            }
            if(eq.setEnabled(true)!=AudioEffect.SUCCESS)throw new IllegalStateException("EQ not enabled");
            Log.d("MusicAutoEQ","Applied "+mode+" to current player audio session");
        }catch(RuntimeException e){
            releaseEq();
            Log.d("MusicAutoEQ","Device EQ unavailable; keeping original sound.");
        }
    }
    public void close(){
        if(closed)return;
        closed=true;player.removeListener(this);releaseEq();
    }
}
