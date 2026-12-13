/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.media.audiofx.AudioEffect;
import android.media.audiofx.Equalizer;
import java.util.*;

/** Main-thread only. Never take over an already-enabled equalizer or increase gain. */
final class EffectController {
 private final LinkedHashSet<Integer> sessions=new LinkedHashSet<>();
 private final HashMap<Integer,Owned> effects=new HashMap<>();
 private final HashSet<Integer> refused=new HashSet<>();
 private final boolean allowGlobal;
 private AcousticDsp.Profile desired=AcousticDsp.ORIGINAL;
 private int speaker=SpeakerPolicy.LEGACY,strength=100;
 private boolean globalRefused=false;
 private String status="尚未偵測支援的音訊工作階段";
 EffectController(boolean allowGlobal){this.allowGlobal=allowGlobal;}
 private static final class Owned {
  final Equalizer eq; final short[] original; final int[] hz,low,high;
  Owned(Equalizer e,short[] original,int[] hz,int[] low,int[] high){eq=e;this.original=original;this.hz=hz;this.low=low;this.high=high;}
  void close(){
   try{if(eq.hasControl()){eq.setEnabled(false);for(short i=0;i<original.length;i++)eq.setBandLevel(i,original[i]);}}catch(RuntimeException ignored){}
   try{eq.release();}catch(RuntimeException ignored){}
  }
 }
 void open(int id){if(id<=0||sessions.size()>=12&&!sessions.contains(id))return;if(sessions.add(id))refused.remove(id);tick();}
 void close(int id){sessions.remove(id);refused.remove(id);release(id);}
 void retryUnavailable(){globalRefused=false;refused.clear();}
 void set(AcousticDsp.Profile p){desired=p;tick();}
 void set(AcousticDsp.Profile p,int speaker,int strength){this.speaker=speaker;this.strength=SpeakerPolicy.strength(strength);desired=p;tick();}
 private void release(int id){Owned e=effects.remove(id);if(e!=null)e.close();}
 private void releaseAll(){for(Integer id:new ArrayList<>(effects.keySet()))release(id);}
 private boolean attach(int id){
  if(effects.containsKey(id))return true;
  Equalizer eq=null;Owned owned=null;
  try{
   eq=new Equalizer(0,id);
   // Shared effect engine: an existing active effect belongs to another controller.
   if(!eq.hasControl()||eq.getEnabled()){eq.release();return false;}
   int n=eq.getNumberOfBands();if(n<1||n>64){eq.release();return false;}
   short[] levels=new short[n];int[] hz=new int[n],low=new int[n],high=new int[n];
   for(short i=0;i<n;i++){
    levels[i]=eq.getBandLevel(i);hz[i]=eq.getCenterFreq(i)/1000;
    try{int[] range=eq.getBandFreqRange(i);if(range!=null&&range.length==2){low[i]=range[0]/1000;high[i]=range[1]/1000;}}catch(RuntimeException ignored){}
   }
   owned=new Owned(eq,levels,hz,low,high);effects.put(id,owned);
   // The first applied settings are attenuation-only; never enable a stored positive boost.
   for(short i=0;i<n;i++)eq.setBandLevel(i,(short)0);
   if(eq.setEnabled(true)!=AudioEffect.SUCCESS||!eq.hasControl()||!eq.getEnabled()){release(id);return false;}
   return true;
  }catch(RuntimeException e){
   if(owned!=null)release(id);else if(eq!=null)try{eq.release();}catch(RuntimeException ignored){}
   return false;
  }
 }
 void tick(){
  if(desired.mode==0){releaseAll();status="原音：未套用 EQ（已知工作階段 "+sessions.size()+"）";return;}
  if(allowGlobal&&!globalRefused&&!effects.containsKey(0)){
   if(attach(0)){for(int id:new ArrayList<>(effects.keySet()))if(id!=0)release(id);}
   else globalRefused=true;
  }
  if(!effects.containsKey(0)){
   for(int id:sessions)if(!effects.containsKey(id)&&!refused.contains(id)&&!attach(id))refused.add(id);
  }
  int applied=0,maxBands=0;
  for(int id:new ArrayList<>(effects.keySet())){
   Owned e=effects.get(id);
   try{
    if(!e.eq.hasControl()||!e.eq.getEnabled())throw new IllegalStateException("Control lost");
    short[] range=e.eq.getBandLevelRange();
    boolean readback=true;
    for(short i=0;i<e.original.length;i++){
     int goal=Math.max(range[0],Math.min(Math.min(0,range[1]),SpeakerPolicy.target(desired,speaker,strength,e.hz[i],e.low[i],e.high[i])));
     int current=e.eq.getBandLevel(i);
     int next=Math.min(0,current+Math.max(-60,Math.min(60,goal-current)));
     if(current!=next)e.eq.setBandLevel(i,(short)next);
     if(Math.abs(e.eq.getBandLevel(i)-next)>100)readback=false;
    }
    if(readback){applied++;maxBands=Math.max(maxBands,e.hz.length);}
   }catch(RuntimeException ex){release(id);if(id==0)globalRefused=true;else refused.add(id);}
  }
  if(applied>0)status=(effects.containsKey(0)?"全域 EQ 參數讀回成功":"工作階段 EQ 參數讀回成功："+applied)+"・裝置最多 "+maxBands+" 頻段（實際聲路未驗證）";
  else if(!effects.isEmpty())status="EQ 已建立，但參數讀回未驗證";
  else status="僅分析：裝置未提供可控制的 EQ（已知工作階段 "+sessions.size()+"）";
 }
 String status(){return status;}
 void shutdown(){releaseAll();sessions.clear();refused.clear();}
}
