/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import java.util.Locale;

/** Conservative audio-only signal features and attenuation profiles, independent of Android. */
final class AcousticDsp {
 static final int RATE=16000, WINDOW=15600, FFT=2048;
 static final class Features {
  final double rms,bass,mid,high;
  Features(double rms,double bass,double mid,double high){this.rms=rms;this.bass=bass;this.mid=mid;this.high=high;}
 }
 static final class Profile {
  final float low,mid,high,volume;
  final int mode;
  Profile(float low,float mid,float high,float volume,int mode){this.low=clamp(low);this.mid=clamp(mid);this.high=clamp(high);this.volume=clamp(volume);this.mode=mode;}
  private static float clamp(float v){return Float.isFinite(v)?Math.max(.707f,Math.min(1f,v)):1f;}
 }
 static final Profile ORIGINAL=new Profile(1,1,1,1,0);
 static Features analyze(float[] pcm){
  double rms=0;
  for(float x:pcm)rms+=(double)x*x;
  rms=Math.sqrt(rms/Math.max(1,pcm.length));
  double[] re=new double[FFT],im=new double[FFT];
  double low=0,mid=0,high=0;
  for(int offset=0;offset+FFT<=pcm.length;offset+=FFT){
   for(int i=0;i<FFT;i++){re[i]=pcm[offset+i]*(.5-.5*Math.cos(2*Math.PI*i/(FFT-1)));im[i]=0;}
   fft(re,im);
   for(int k=3;k<FFT/2;k++){
    double hz=(double)k*RATE/FFT,p=re[k]*re[k]+im[k]*im[k];
    if(hz<200)low+=p;else if(hz<4000)mid+=p;else high+=p;
   }
  }
  double total=low+mid+high;
  return new Features(rms,total>1e-10?low/total:0,total>1e-10?mid/total:0,total>1e-10?high/total:0);
 }
 private static void fft(double[] r,double[] im){
  int n=r.length;
  for(int i=1,j=0;i<n;i++){
   int bit=n>>1;for(; (j&bit)!=0;bit>>=1)j^=bit;j^=bit;
   if(i<j){double t=r[i];r[i]=r[j];r[j]=t;t=im[i];im[i]=im[j];im[j]=t;}
  }
  for(int len=2;len<=n;len<<=1){
   double angle=-2*Math.PI/len,wr=Math.cos(angle),wi=Math.sin(angle);
   for(int i=0;i<n;i+=len){double ar=1,ai=0;for(int j=0;j<len/2;j++){
    int u=i+j,v=u+len/2;double br=r[v]*ar-im[v]*ai,bi=r[v]*ai+im[v]*ar;
    r[v]=r[u]-br;im[v]=im[u]-bi;r[u]+=br;im[u]+=bi;
    double next=ar*wr-ai*wi;ai=ar*wi+ai*wr;ar=next;
   }}
  }
 }
 static float maxScore(float[] scores,String[] labels,String... names){
  float best=0;if(scores==null||labels==null||scores.length!=labels.length)return 0;
  for(int i=0;i<labels.length;i++){
   String label=labels[i].trim().toLowerCase(Locale.ROOT);
   for(String name:names)if(label.equals(name)&&Float.isFinite(scores[i]))best=Math.max(best,scores[i]);
  }return best;
 }
 static Profile choose(float[] scores,String[] labels,Features f){
  if(f.rms<.012||!Double.isFinite(f.rms))return ORIGINAL;
  float music=maxScore(scores,labels,"music","musical instrument");
  float vocal=maxScore(scores,labels,"singing","choir","vocal music","a cappella");
  float rhythm=maxScore(scores,labels,"electronic music","dance music","hip hop music","rapping","techno","dubstep","drum and bass","house music");
  float preserve=maxScore(scores,labels,"classical music","orchestra","instrumental music");
  if(music<.30f||preserve>=.35f)return ORIGINAL;
  boolean v=vocal>=.43f&&vocal-rhythm>=.15f,b=rhythm>=.43f&&rhythm-vocal>=.15f;
  if(!v&&!b)return ORIGINAL;
  // Short-window RMS attenuation, NOT integrated LUFS or peak normalization.
  float volume=(float)Math.max(.707,Math.min(1,.24/f.rms));
  if(v)return new Profile(f.bass>.25?.84f:.94f,1f,f.high>.15?.90f:.97f,volume,1);
  return new Profile(f.bass>.55?.88f:1f,.90f,f.high>.12?.85f:.96f,volume,2);
 }
 /** Require two consecutive confident windows in the same mode; unknown restores unity. */
 static final class Consensus {
  private int previous;
  Profile accept(Profile p){int old=previous;previous=p.mode;return p.mode!=0&&old==p.mode?p:ORIGINAL;}
  void reset(){previous=0;}
 }
 static float coefficient(int rate,double hz){return (float)(1-Math.exp(-2*Math.PI*hz/rate));}
 static short pcm16(float x){return (short)Math.round(Math.max(-32768,Math.min(32767,x*32768f)));}
 static float approach(float current,float goal,float coefficient){return current+(goal-current)*coefficient;}
}
