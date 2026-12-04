/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
public final class AcousticDspSmokeTest {
 static void require(boolean v,String name){if(!v)throw new AssertionError(name);}
 static float[] tone(int hz,float amplitude){float[] x=new float[AcousticDsp.WINDOW];for(int i=0;i<x.length;i++)x[i]=(float)(amplitude*Math.sin(2*Math.PI*hz*i/16000));return x;}
 public static void main(String[] args){
  AcousticDsp.Features low=AcousticDsp.analyze(tone(100,.4f)),mid=AcousticDsp.analyze(tone(1000,.4f)),high=AcousticDsp.analyze(tone(6000,.4f));
  require(low.bass>.95&&mid.mid>.95&&high.high>.95,"FFT band discrimination");
  require(Math.abs(low.rms-.4/Math.sqrt(2))<.003,"RMS");
  String[] labels={"Music","Singing","Electronic music","Classical music"};
  AcousticDsp.Profile vocal=AcousticDsp.choose(new float[]{.9f,.8f,.1f,0},labels,low);
  AcousticDsp.Profile rhythm=AcousticDsp.choose(new float[]{.9f,.1f,.8f,0},labels,mid);
  require(vocal.mode==1&&rhythm.mode==2,"model confidence");
  require(AcousticDsp.choose(new float[]{.9f,.8f,.7f,0},labels,mid).mode==0,"conflict fallback");
  require(AcousticDsp.choose(new float[]{.9f,.8f,0,.9f},labels,mid).mode==0,"classical fallback");
  require(AcousticDsp.choose(new float[]{.9f,.8f,0,0},labels,AcousticDsp.analyze(new float[15600])).mode==0,"silence fallback");
  AcousticDsp.Consensus c=new AcousticDsp.Consensus();
  require(c.accept(vocal).mode==0&&c.accept(vocal).mode==1,"two-window consensus");
  require(c.accept(rhythm).mode==0&&c.accept(rhythm).mode==2,"change hysteresis");
  c.reset();require(c.accept(rhythm).mode==0,"track reset");
  require(vocal.low<=1&&vocal.mid<=1&&vocal.high<=1&&vocal.volume<=1,"attenuation only");
  require(AcousticDsp.pcm16(3)==32767&&AcousticDsp.pcm16(-3)==-32768,"saturation");
  require(AcousticDsp.approach(1,.8f,.1f)>.8f,"gain smoothing");
  System.out.println("PCM FFT, RMS, model score fusion, track isolation and attenuation tests PASSED");
 }
}
