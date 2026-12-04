/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import android.content.Context;
import com.google.android.exoplayer2.DefaultRenderersFactory;
import com.google.android.exoplayer2.audio.AudioProcessor;
import com.google.android.exoplayer2.audio.AudioSink;
import com.google.android.exoplayer2.audio.DefaultAudioSink;

public class AdaptiveRenderersFactory extends DefaultRenderersFactory {
 private AdaptiveAudioProcessor audio;
 public AdaptiveRenderersFactory(Context context){super(context);}
 public AdaptiveAudioProcessor audioProcessor(){return audio;}
 @Override protected AudioSink buildAudioSink(Context context,boolean floatOutput,boolean playbackParams,boolean offload){
  // A processor instance and its reusable buffers must belong to only one audio sink.
  audio=new AdaptiveAudioProcessor(context);
  return new DefaultAudioSink.Builder(context)
   .setAudioProcessors(new AudioProcessor[]{audio})
   .setEnableFloatOutput(false)
   .setEnableAudioTrackPlaybackParams(playbackParams)
   .setOffloadMode(DefaultAudioSink.OFFLOAD_MODE_DISABLED)
   .build();
 }
}
