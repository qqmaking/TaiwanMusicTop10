/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.AudioFormat;
import android.os.Looper;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.*;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.player.mediaitem.MediaItemTag;
import org.schabi.newpipe.player.resolver.PlaybackResolver;

/** Bounded pre-play analysis of the actual selected progressive audio stream.
 *  A failed, incomplete, live or unsupported source stays at unity gain.
 *  No persisted PCM, no microphone, no external service, no late gain changes.
 */
public final class TrackPreflight {
 private static final long BUDGET_MS=12000;
 private static final Map<String,Float> CACHE=Collections.synchronizedMap(new LinkedHashMap<String,Float>(64,.75f,true){
  @Override protected boolean removeEldestEntry(Map.Entry<String,Float> e){return size()>256;}
 });
 private static final ExecutorService WORK=new ThreadPoolExecutor(0,2,30,TimeUnit.SECONDS,new SynchronousQueue<>(),r->{
  Thread t=new Thread(r,"Music-TrackPreflight");t.setDaemon(true);return t;
 });
 private TrackPreflight(){}
 public static String keyOf(MediaItemTag tag){
  if(tag==null)return null;
  StreamInfo info=tag.getMaybeStreamInfo().orElse(null);
  AudioStream stream=tag.getMaybeAudioTrack().map(t->t.getSelectedAudioStream()).orElse(null);
  return info==null||stream==null?null:PlaybackResolver.cacheKeyOf(info,stream);
 }
 static float cachedGain(String key){if(key==null)return 1f;Float gain=CACHE.get(key);return gain==null?1f:gain;}
 public static void prepare(StreamInfo info,AudioStream stream,String key){
  if(key==null||CACHE.containsKey(key)||info==null||stream==null||info.getDuration()<2||info.getDuration()>900
    ||stream.getDeliveryMethod()!=DeliveryMethod.PROGRESSIVE_HTTP||!stream.isUrl()
    ||stream.getContent()==null||!stream.getContent().startsWith("https://")
    ||Looper.myLooper()==Looper.getMainLooper())return;
  Future<Float> f;
  try{f=WORK.submit(()->scan(stream.getContent(),info.getDuration()));}
  catch(RejectedExecutionException e){return;}
  try{Float gain=f.get(BUDGET_MS,TimeUnit.MILLISECONDS);if(gain!=null&&Float.isFinite(gain)&&gain>0)CACHE.put(key,gain);}
  catch(InterruptedException e){Thread.currentThread().interrupt();}
  catch(ExecutionException|TimeoutException e){/* no analysis: original volume */}
  finally{if(!f.isDone())f.cancel(true);}
 }
 private static Float scan(String url,long seconds) throws Exception{
  long deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(BUDGET_MS-300);
  MediaExtractor ex=new MediaExtractor();MediaCodec decoder=null;
  try{
   ex.setDataSource(url,Collections.emptyMap());
   MediaFormat fmt=null;
   for(int i=0;i<ex.getTrackCount();i++){
    MediaFormat x=ex.getTrackFormat(i);String mime=x.getString(MediaFormat.KEY_MIME);
    if(mime!=null&&mime.startsWith("audio/")){fmt=x;ex.selectTrack(i);break;}
   }
   if(fmt==null)return null;
   long expected=fmt.containsKey(MediaFormat.KEY_DURATION)?fmt.getLong(MediaFormat.KEY_DURATION):seconds*1000000L;
   decoder=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
   decoder.configure(fmt,null,null,0);decoder.start();
   MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();
   TrackLoudness meter=null;int channels=0,encoding=AudioFormat.ENCODING_PCM_16BIT;
   boolean inputEnd=false,outputEnd=false;
   while(!outputEnd&&System.nanoTime()<deadline&&!Thread.currentThread().isInterrupted()){
    if(!inputEnd){
     int in=decoder.dequeueInputBuffer(1000);
     if(in>=0){
      ByteBuffer b=decoder.getInputBuffer(in);if(b==null)return null;b.clear();
      int n=ex.readSampleData(b,0);
      if(n<0){decoder.queueInputBuffer(in,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}
      else{decoder.queueInputBuffer(in,0,n,ex.getSampleTime(),0);ex.advance();}
     }
    }
    int out=decoder.dequeueOutputBuffer(bi,1000);
    if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
     MediaFormat of=decoder.getOutputFormat();
     int rate=of.getInteger(MediaFormat.KEY_SAMPLE_RATE),ch=of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
     int enc=of.containsKey(MediaFormat.KEY_PCM_ENCODING)?of.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
     if(ch<1||ch>2||rate<16000||rate>192000||(enc!=AudioFormat.ENCODING_PCM_16BIT&&enc!=AudioFormat.ENCODING_PCM_FLOAT))return null;
     if(meter!=null&&(meter.rate()!=rate||channels!=ch||encoding!=enc))return null;
     channels=ch;encoding=enc;if(meter==null)meter=new TrackLoudness(rate,ch);
    }else if(out>=0){
     try{
      if(bi.size>0&&(bi.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
       if(meter==null)return null;
       ByteBuffer b=decoder.getOutputBuffer(out);if(b==null)return null;
       b.order(ByteOrder.nativeOrder());b.position(bi.offset);b.limit(bi.offset+bi.size);
       int width=encoding==AudioFormat.ENCODING_PCM_FLOAT?4:2;
       while(b.remaining()>=width*channels){
        float l=width==4?b.getFloat():b.getShort()/32768f;
        float r=channels==2?(width==4?b.getFloat():b.getShort()/32768f):0;
        meter.accept(l,r);
       }
       if(b.hasRemaining())return null;
      }
      outputEnd=(bi.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
     }finally{decoder.releaseOutputBuffer(out,false);}
    }
   }
   if(!outputEnd||meter==null||meter.frames()<meter.rate()*1.0||expected<=0
      ||meter.frames()*1000000.0/meter.rate()<expected*.90
      ||meter.frames()*1000000.0/meter.rate()<seconds*1000000.0*.90)return null;
   return Double.isFinite(meter.integratedLufs())?meter.fixedGain():null;
  }finally{
   if(decoder!=null){try{decoder.stop();}catch(Exception ignored){}try{decoder.release();}catch(Exception ignored){}}
   ex.release();
  }
 }
}
