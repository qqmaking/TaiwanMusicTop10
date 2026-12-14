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
import java.lang.reflect.Field;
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
   for(int j=0;j<pcm.length;j+=2){pcm[j]=(byte)(j*13+i);pcm[j+1]=(byte)((i+j)%32-16);}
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

 @Test public void loudnessTrackTransitionAndPeakSafety()throws Exception{
  AdaptiveAudioProcessor processor=create();
  // Avoid loading the Android TFLite model in this JVM test; leveling must
  // work even when model inference is unavailable.
  Field f=AdaptiveAudioProcessor.class.getDeclaredField("modelFailed");
  f.setAccessible(true);((java.util.concurrent.atomic.AtomicBoolean)f.get(processor)).set(true);
  processor.configure(format(16000,2));processor.flush();
  double loud=renderTone(processor,.7,6);
  processor.newTrack();
  double quiet=renderTone(processor,.09,6);
  assertTrue("independent track gains",Math.abs(20*Math.log10(loud/quiet))<1.2);
  ByteBuffer peak=ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder());
  peak.putShort((short)32767).putShort((short)16384).flip();
  processor.queueInput(peak);ByteBuffer out=processor.getOutput().order(ByteOrder.nativeOrder());
  int left=out.getShort(),right=out.getShort();
  assertTrue(Math.abs(left)<=Math.ceil(TrackLoudness.CEILING*32768));
  assertTrue(Math.abs(right-left*.5)<2);
  processor.reset();
 }
 private static double renderTone(AdaptiveAudioProcessor p,double amp,int seconds){
  double energy=0;int count=0,rate=16000;
  for(int k=0;k<seconds*100;k++){
   ByteBuffer b=ByteBuffer.allocateDirect(160*4).order(ByteOrder.nativeOrder());
   for(int i=0;i<160;i++){short x=(short)Math.round(amp*32767*Math.sin(2*Math.PI*440*(k*160+i)/rate));b.putShort(x).putShort((short)(x/2));}
   b.flip();p.queueInput(b);assertFalse(b.hasRemaining());
   ByteBuffer out=p.getOutput().order(ByteOrder.nativeOrder());assertEquals(160*4,out.remaining());
   while(out.hasRemaining()){
    short x=out.getShort(),y=out.getShort();
    assertTrue(Math.abs((int)x)<=Math.ceil(TrackLoudness.CEILING*32768));
    assertTrue(Math.abs(y-x*.5)<3);
    if(k>=(seconds-1)*100){energy+=Math.pow(x/32768.0,2);count++;}
   }
  }
  return Math.sqrt(energy/count);
 }
}
