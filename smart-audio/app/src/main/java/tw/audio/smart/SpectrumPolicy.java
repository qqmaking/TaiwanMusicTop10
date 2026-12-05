/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

/** Android Visualizer packed FFT: signed real/imaginary bytes, not continuous PCM. */
final class SpectrumPolicy {
 static final class Bands {
  final double low,mid,high,power;
  Bands(double low,double mid,double high,double power){this.low=low;this.mid=mid;this.high=high;this.power=power;}
  boolean audible(){return Double.isFinite(power)&&power>=16;}
 }
 static Bands read(byte[] fft,int sampleRateMilliHz){
  if(fft==null||fft.length<8||sampleRateMilliHz<8000000||sampleRateMilliHz>384000000)return new Bands(0,0,0,0);
  double rate=sampleRateMilliHz/1000.0,low=0,mid=0,high=0;
  // FFT[0] DC, FFT[1] Nyquist. Exclude both; each other bin is a signed complex pair.
  for(int k=1;k<fft.length/2;k++){
   double hz=k*rate/fft.length;
   if(hz<30||hz>16000)continue;
   int re=fft[2*k],im=fft[2*k+1];
   double power=(double)re*re+(double)im*im;
   if(hz<200)low+=power;else if(hz<4000)mid+=power;else high+=power;
  }
  double sum=low+mid+high;
  if(sum<=0)return new Bands(0,0,0,0);
  return new Bands(low/sum,mid/sum,high/sum,sum);
 }
 static Bands smooth(Bands previous,Bands next){
  if(previous==null||!previous.audible()||!next.audible())return next;
  double a=.28,b=1-a;
  return new Bands(b*previous.low+a*next.low,b*previous.mid+a*next.mid,b*previous.high+a*next.high,next.power);
 }
 static AcousticDsp.Profile profile(Bands b,boolean game){
  if(b==null||!b.audible())return AcousticDsp.ORIGINAL;
  // Small, continuous, attenuation-only adjustments; spectral balance, not genre classification.
  float low=(float)(1-Math.min(game?.14:.10,Math.max(0,b.low-(game?.18:.24))*(game?.33:.24)));
  float high=(float)(1-Math.min(.08,Math.max(0,b.high-.15)*.22));
  float mid=game?1f:(float)(1-Math.min(.04,Math.max(0,b.mid-.84)*.25));
  return new AcousticDsp.Profile(low,mid,high,1,game?7:6);
 }
}
