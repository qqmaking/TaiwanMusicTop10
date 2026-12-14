/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import java.util.Arrays;

/**
 * Streaming track-level loudness leveling. Approximate perceptually weighted RMS
 * (not integrated BS.1770 LUFS), with a stereo-linked sample-peak safety ceiling.
 * No PCM storage or lookahead; the first 400 ms estimates the starting level.
 */
final class TrackLoudness {
 static final double TARGET_DB=-18.0, MIN_DB=-12.0, MAX_DB=9.0;
 static final double CEILING=Math.pow(10,-1.0/20.0);
 static final double SILENCE_ENERGY=1e-5; // -50 dBFS weighted RMS
 private final int channels,blockFrames;
 private final double down,up,release,energyBlend;
 private final Biquad highpass,shelf;
 private final double[] hp1,hp2,sh1,sh2;
 private int frames,accepted;
 private double blockEnergy,estimate,gainDb,targetDb,limiter=1.0;
 TrackLoudness(int rate,int channels){
  if(rate<16000||rate>192000||channels<1||channels>8)throw new IllegalArgumentException("PCM format");
  this.channels=channels;blockFrames=Math.max(1,Math.round(rate*.4f));
  down=1-Math.exp(-1.0/(rate*.20));up=1-Math.exp(-1.0/(rate*.85));
  release=1-Math.exp(-1.0/(rate*.18));energyBlend=1-Math.exp(-.4/8.0);
  highpass=Biquad.highpass(rate,38,0.5);shelf=Biquad.shelf(rate,1500,4);
  hp1=new double[channels];hp2=new double[channels];sh1=new double[channels];sh2=new double[channels];
 }
 void reset(){
  frames=accepted=0;blockEnergy=estimate=gainDb=targetDb=0;limiter=1;
  Arrays.fill(hp1,0);Arrays.fill(hp2,0);Arrays.fill(sh1,0);Arrays.fill(sh2,0);
 }
 private static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
 private static final class Biquad{
  final double b0,b1,b2,a1,a2;
  Biquad(double b0,double b1,double b2,double a0,double a1,double a2){
   this.b0=b0/a0;this.b1=b1/a0;this.b2=b2/a0;this.a1=a1/a0;this.a2=a2/a0;
  }
  static Biquad highpass(int rate,double hz,double q){
   double w=2*Math.PI*hz/rate,c=Math.cos(w),alpha=Math.sin(w)/(2*q);
   return new Biquad((1+c)/2,-(1+c),(1+c)/2,1+alpha,-2*c,1-alpha);
  }
  static Biquad shelf(int rate,double hz,double db){
   // RBJ high-shelf, slope = 1. This is a perceptual approximation, not
   // the exact standardized K-weighting filter or a certified loudness meter.
   double a=Math.pow(10,db/40),w=2*Math.PI*hz/rate,c=Math.cos(w);
   double alpha=Math.sin(w)/Math.sqrt(2),s=2*Math.sqrt(a)*alpha;
   return new Biquad(a*((a+1)+(a-1)*c+s),-2*a*((a-1)+(a+1)*c),a*((a+1)+(a-1)*c-s),
     (a+1)-(a-1)*c+s,2*((a-1)-(a+1)*c),(a+1)-(a-1)*c-s);
  }
  double apply(double x,double[] z1,double[] z2,int ch){
   double y=b0*x+z1[ch];z1[ch]=b1*x-a1*y+z2[ch];z2[ch]=b2*x-a2*y;return y;
  }
 }
 private void measure(float[] pcm){
  double energy=0;
  for(int ch=0;ch<channels;ch++){
   double y=shelf.apply(highpass.apply(pcm[ch],hp1,hp2,ch),sh1,sh2,ch);energy+=y*y;
  }
  blockEnergy+=energy/channels;
  if(++frames<blockFrames)return;
  double mean=blockEnergy/frames;frames=0;blockEnergy=0;
  if(!Double.isFinite(mean)||mean<SILENCE_ENERGY)return;
  // Do not chase quiet passages or silence into excessive amplification.
  if(accepted>0&&mean<estimate*.0630957344)return;
  if(accepted==0)estimate=mean;
  else estimate+=(mean-estimate)*(accepted<5?1.0/(accepted+1):energyBlend);
  if(accepted<Integer.MAX_VALUE)accepted++;
  targetDb=clamp(TARGET_DB-10*Math.log10(Math.max(SILENCE_ENERGY,estimate)),MIN_DB,MAX_DB);
 }
 /** In-place, linked across channels. Input is the already EQ-processed frame. */
 void process(float[] pcm){
  if(pcm.length!=channels)throw new IllegalArgumentException("channels");
  for(int ch=0;ch<channels;ch++)if(!Float.isFinite(pcm[ch]))pcm[ch]=0;
  measure(pcm);
  gainDb+=(targetDb-gainDb)*(targetDb<gainDb?down:up);
  double gain=Math.pow(10,gainDb/20.0),peak=0;
  for(int ch=0;ch<channels;ch++)peak=Math.max(peak,Math.abs(pcm[ch])*gain);
  double safe=peak>CEILING?CEILING/peak:1;
  limiter=safe<limiter?safe:Math.min(safe,limiter+(1-limiter)*release);
  float scale=(float)(gain*limiter);
  for(int ch=0;ch<channels;ch++)pcm[ch]*=scale;
 }
 double gainDb(){return gainDb;}
 double targetDb(){return targetDb;}
 int measuredBlocks(){return accepted;}
}
