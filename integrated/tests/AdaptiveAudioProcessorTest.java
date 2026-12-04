/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import android.content.Context;
import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.audio.AudioProcessingPipeline;
import com.google.android.exoplayer2.audio.AudioProcessor;
import com.google.android.exoplayer2.audio.AudioProcessor.AudioFormat;
import com.google.common.collect.ImmutableList;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Executes the real ExoPlayer 2.19.1 buffer lifecycle on the JVM, not a mock buffer implementation. */
public final class AdaptiveAudioProcessorTest {
 private static AdaptiveAudioProcessor create() {
  Context context=mock(Context.class);
  when(context.getApplicationContext()).thenReturn(context);
  return new AdaptiveAudioProcessor(context);
 }
 private static AudioFormat format(int rate,int channels){return new AudioFormat(rate,channels,C.ENCODING_PCM_16BIT);}
 private static ByteBuffer buffer(byte[] bytes){ByteBuffer b=ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());b.put(bytes);b.flip();return b;}
 private static byte[] consume(ByteBuffer b){byte[] bytes=new byte[b.remaining()];b.get(bytes);return bytes;}
 @Test public void sharedEmptyBufferBeforeFirstPcmAndAfterReset()throws Exception{
  AdaptiveAudioProcessor processor=create();
  for(int i=0;i<3;i++){
   processor.configure(format(48000,2));processor.flush();
   processor.queueInput(AudioProcessor.EMPTY_BUFFER);
   assertEquals(0,processor.getOutput().remaining());
   assertEquals(0,AudioProcessor.EMPTY_BUFFER.position());assertEquals(0,AudioProcessor.EMPTY_BUFFER.limit());
   processor.queueInput(buffer(new byte[]{0,1,2,3}));
   assertArrayEquals(new byte[]{0,1,2,3},consume(processor.getOutput()));
   processor.queueInput(AudioProcessor.EMPTY_BUFFER);
   assertFalse(processor.getOutput().hasRemaining());
   processor.queueEndOfStream();assertTrue(processor.isEnded());
   processor.reset();
  }
 }
 @Test public void pipelineEmptyDrainAndConsecutivePcmBuffers()throws Exception{
  AdaptiveAudioProcessor processor=create();
  AudioProcessingPipeline pipeline=new AudioProcessingPipeline(ImmutableList.of(processor));
  pipeline.configure(format(44100,2));pipeline.flush();
  assertTrue(pipeline.isOperational());
  assertFalse(pipeline.getOutput().hasRemaining());
  for(int i=0;i<32;i++){
   byte[] pcm=new byte[16+4*(i%7)];
   for(int j=0;j<pcm.length;j++)pcm[j]=(byte)(j*13+i);
   ByteBuffer input=buffer(pcm);pipeline.queueInput(input);
   assertFalse(input.hasRemaining());
   assertArrayEquals(pcm,consume(pipeline.getOutput()));
   assertFalse(pipeline.getOutput().hasRemaining());
  }
  pipeline.queueEndOfStream();
  for(int i=0;i<5&&!pipeline.isEnded();i++)assertFalse(pipeline.getOutput().hasRemaining());
  assertTrue(pipeline.isEnded());
  pipeline.reset();
 }
 @Test public void independentProcessorsAndFormatChanges()throws Exception{
  AdaptiveAudioProcessor first=create(),second=create();
  first.configure(format(48000,2));first.flush();
  second.configure(format(16000,1));second.flush();
  first.queueInput(buffer(new byte[]{1,2,3,4}));
  second.queueInput(AudioProcessor.EMPTY_BUFFER);
  assertFalse(second.getOutput().hasRemaining());
  assertArrayEquals(new byte[]{1,2,3,4},consume(first.getOutput()));
  second.queueInput(buffer(new byte[]{5,6,7,8}));
  assertArrayEquals(new byte[]{5,6,7,8},consume(second.getOutput()));
  first.configure(format(96000,2));first.flush();first.newTrack();
  first.queueInput(AudioProcessor.EMPTY_BUFFER);assertFalse(first.getOutput().hasRemaining());
  first.queueInput(buffer(new byte[]{9,10,11,12,13}));
  assertArrayEquals(new byte[]{9,10,11,12,13},consume(first.getOutput()));
  first.reset();second.reset();
 }
}
