/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import android.content.Context;
import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.Timeline;
import org.schabi.newpipe.player.mediaitem.MediaItemTag;

/** One gain per resolved song; never changes gain as the song's passages change. */
public final class MusicAudioEffects implements Player.Listener {
 private final ExoPlayer player;
 private final AdaptiveAudioProcessor processor;
 private boolean closed;
 private String activeKey;
 private MusicAudioEffects(ExoPlayer player,AdaptiveAudioProcessor processor){
  this.player=player;this.processor=processor;player.addListener(this);refresh(player.getCurrentMediaItem(),true);
 }
 public static MusicAudioEffects attach(Context context,ExoPlayer player,AdaptiveAudioProcessor processor){return new MusicAudioEffects(player,processor);}
 private void refresh(MediaItem item,boolean boundary){
  if(closed||processor==null)return;
  String key=MediaItemTag.from(item).map(TrackPreflight::keyOf).orElse(null);
  if(boundary||!java.util.Objects.equals(activeKey,key)){
   activeKey=key;processor.newTrack(TrackPreflight.cachedGain(key));
  }
 }
 @Override public void onMediaItemTransition(MediaItem item,int reason){refresh(item,true);}
 @Override public void onTimelineChanged(Timeline timeline,int reason){refresh(player.getCurrentMediaItem(),false);}
 @Override public void onTracksChanged(com.google.android.exoplayer2.Tracks tracks){refresh(player.getCurrentMediaItem(),false);}
 public void close(){if(!closed){closed=true;player.removeListener(this);if(processor!=null)processor.newTrack(1f);}}
}
