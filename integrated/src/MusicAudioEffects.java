/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import android.content.Context;
import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.Player;

/** Track boundary isolation. PCM DSP replaces Android session EQ, avoiding double processing. */
public final class MusicAudioEffects implements Player.Listener {
 private final ExoPlayer player;
 private final AdaptiveAudioProcessor processor;
 private boolean closed;
 private MusicAudioEffects(ExoPlayer player,AdaptiveAudioProcessor processor){
  this.player=player;this.processor=processor;processor.newTrack();player.addListener(this);
 }
 public static MusicAudioEffects attach(Context context,ExoPlayer player,AdaptiveAudioProcessor processor){return new MusicAudioEffects(player,processor);}
 @Override public void onMediaItemTransition(MediaItem item,int reason){if(!closed)processor.newTrack();}
 public void close(){if(!closed){closed=true;player.removeListener(this);processor.newTrack();}}
}
