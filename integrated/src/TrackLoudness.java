/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import java.util.ArrayList;

/** Offline mono/stereo BS.1770-style K-weighted, gated track estimator.
 * 400 ms blocks, 100 ms hop, absolute and relative gates, sample-peak headroom.
 * Never used to adjust samples while playing. Not a certified true-peak meter.
 */
final class TrackLoudness {
 static final double TARGET_LUFS=-14.0, PEAK_CEILING=Math.pow(10,-2.0/20);
 private final int rate,channels,hop;
 private final double[][] z=new double[4][2];
 private final Biquad shelf,hp;
 private final double[] bins=new double[4];
 private final ArrayList<Double> blocks=new ArrayList<>();
 private int bin,within,filled;
 private long frames;
 private double energy,peak;
 TrackLoudness(int rate,int channels){
  if(rate<16000||rate>192000||channels<1||channels>2)throw new IllegalArgumentException("PCM format");
  this.rate=rate;this.channels=channels;hop=Math.max(1,Math.round(rate*.1f));
  double k=Math.tan(Math.PI*1681.974450955533/rate),q=.7071752369554196;
  double v=Math.pow(10,3.999843853973347/20),vb=Math.pow(v,.4996667741545416),a=1+k/q+k*k;
  shelf=new Biquad((v+vb*k/q+k*k)/a,2*(k*k-v)/a,(v-vb*k/q+k*k)/a,2*(k*k-1)/a,(1-k/q+k*k)/a);
  k=Math.tan(Math.PI*38.13547087602444/rate);q=.5003270373238773;a=1+k/q+k*k;
  hp=new Biquad(1,-2,1,2*(k*k-1)/a,(1-k/q+k*k)/a);
 }
 private static final class Biquad{
  final double b0,b1,b2,a1,a2;
  Biquad(double b0,double b1,double b2,double a1,double a2){this.b0=b0;this.b1=b1;this.b2=b2;this.a1=a1;this.a2=a2;}
  double apply(double x,double[] a,double[] b,int ch){double y=b0*x+a[ch];a[ch]=b1*x-a1*y+b[ch];b[ch]=b2*x-a2*y;return y;}
 }
 void accept(float left,float right){
  for(int ch=0;ch<channels;ch++){
   double x=ch==0?left:right;if(!Double.isFinite(x))x=0;
   peak=Math.max(peak,Math.abs(x));
   double y=hp.apply(shelf.apply(x,z[0],z[1],ch),z[2],z[3],ch);energy+=y*y;
  }
  frames++;
  if(++within==hop){
   bins[bin]=energy/hop;bin=(bin+1)%4;within=0;energy=0;
   if(filled<4)filled++;
   if(filled==4)blocks.add((bins[0]+bins[1]+bins[2]+bins[3])/4);
  }
 }
 long frames(){return frames;}
 int rate(){return rate;}
 double integratedLufs(){
  double abs=Math.pow(10,(-70+.691)/10),sum=0;int n=0;
  for(double e:blocks)if(e>=abs){sum+=e;n++;}
  if(n==0)return Double.NaN;
  double gate=Math.max(abs,(sum/n)*.1);sum=0;n=0;
  for(double e:blocks)if(e>=gate){sum+=e;n++;}
  return n==0?Double.NaN:-.691+10*Math.log10(sum/n);
 }
 float fixedGain(){
  double l=integratedLufs();
  if(!Double.isFinite(l)||peak<=0)return 1f;
  double wanted=Math.pow(10,Math.max(-30,Math.min(12,TARGET_LUFS-l))/20);
  return (float)Math.min(wanted,PEAK_CEILING/peak);
 }
}
