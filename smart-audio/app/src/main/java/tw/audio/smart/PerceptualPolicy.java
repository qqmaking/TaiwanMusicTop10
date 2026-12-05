/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

/** Nominal 1/3-octave analysis, spectral entropy and conservative perceptual EQ.
 *  A heuristic, not a calibrated loudness or critical-band masking measurement.
 */
final class PerceptualPolicy {
 static final int N=31;
 private static final double[] HZ={20,25,31.5,40,50,63,80,100,125,160,200,250,315,400,500,630,800,1000,1250,1600,2000,2500,3150,4000,5000,6300,8000,10000,12500,16000,20000};
 static double center(int i){return HZ[i];}
 static final class Detail {
  final double[] energy;
  final int[] bins;
  final int covered;
  final double entropy;
  Detail(double[] energy,int[] bins){
   this.energy=energy.clone();this.bins=bins.clone();
   double sum=0;int count=0;
   for(int i=0;i<N;i++)if(bins[i]>0){count++;sum+=Math.max(0,energy[i]);}
   covered=count;
   double e=0;
   if(sum>0&&count>1)for(int i=0;i<N;i++)if(bins[i]>0&&energy[i]>0){double p=energy[i]/sum;e-=p*Math.log(p);}
   entropy=count>1?clamp(e/Math.log(count),0,1):0;
  }
 }
 static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
 /** Classify one FFT bin by geometric boundaries; do not fabricate unresolved bands. */
 static int index(double hz){
  if(!Double.isFinite(hz)||hz<HZ[0]/Math.pow(2,1.0/6)||hz>HZ[N-1]*Math.pow(2,1.0/6))return -1;
  int lo=0,hi=N-1;
  while(lo<hi){int mid=(lo+hi)/2;if(hz<Math.sqrt(HZ[mid]*HZ[mid+1]))hi=mid;else lo=mid+1;}
  return lo;
 }
 static Detail smooth(Detail a,Detail b){
  if(a==null||b==null)return b;
  double[] e=new double[N];
  for(int i=0;i<N;i++)e[i]=b.bins[i]<=0?0:a.bins[i]<=0?b.energy[i]:.72*a.energy[i]+.28*b.energy[i];
  return new Detail(e,b.bins);
 }
 static final class Curve {
  private final double[] db;
  Curve(double[] v){
   if(v.length!=N)throw new IllegalArgumentException("31 nominal bands");
   db=v.clone();for(int i=0;i<N;i++)db[i]=Double.isFinite(db[i])?clamp(db[i],-1.8,0):0;
  }
  double at(int i){return db[i];}
  double atHz(double hz){
   if(!Double.isFinite(hz)||hz<HZ[0]||hz>HZ[N-1])return 0;
   int i=index(hz);
   if(i<0)return 0;
   int l=hz<HZ[i]?i-1:i,r=l+1;
   if(l<0)return db[0];if(r>=N)return db[N-1];
   double t=clamp(Math.log(hz/HZ[l])/Math.log(HZ[r]/HZ[l]),0,1);
   return db[l]+t*(db[r]-db[l]);
  }
 }
 /** Relative attenuation in the sensitive midrange at low volume setting.
  *  The volume fraction is a UI setting, not SPL; no claim of ISO 226 compliance.
  */
 static double equalLoudnessHint(double hz,double fraction){
  if(!Double.isFinite(fraction)||fraction<0||fraction>1)return 0;
  double quiet=clamp((.42-fraction)/.42,0,1);
  double distance=Math.log(hz/1800)/Math.log(2);
  return -.45*quiet*Math.exp(-distance*distance/3.2);
 }
 static Curve curve(Detail d,boolean game,double volumeFraction){
  double[] correction=new double[N];
  if(d==null||d.covered<8)return new Curve(correction);
  double total=0;for(double x:d.energy)total+=Math.max(0,x);
  if(!Double.isFinite(total)||total<=0)return new Curve(correction);
  // Compare mean FFT-bin power to adjacent resolved bands. A quantization floor
  // prevents extreme ratios in empty bands; entropy limits corrections on isolated tones.
  double[] density=new double[N];
  for(int i=0;i<N;i++)density[i]=d.bins[i]>0?d.energy[i]/d.bins[i]:0;
  double strength=.35+.65*d.entropy;
  for(int i=0;i<N;i++){
   if(d.bins[i]<=0)continue;
   double neighbor=0;int n=0;
   for(int j=Math.max(0,i-2);j<=Math.min(N-1,i+2);j++)if(j!=i&&d.bins[j]>0){neighbor+=density[j];n++;}
   double floor=total/(Math.max(1,d.covered)*100.0);
   double contrast=n>0?10*Math.log10((density[i]+floor)/(neighbor/n+floor)):0;
   // Positive local prominence is attenuated, not other frequencies boosted.
   double peak=-strength*clamp((contrast-5)*.09,0,.85);
   double higher=0;for(int j=i+1;j<=Math.min(N-1,i+4);j++)if(HZ[j]>=400&&HZ[j]<=5000&&d.bins[j]>0)higher+=d.energy[j];
   // Simplified upward-spread masking proxy: reduce a strong lower masker
   // only when adjacent higher speech-range energy is actually present.
   double masking=0;
   if(HZ[i]>=80&&HZ[i]<=1250&&higher/total>.035&&d.energy[i]/total>.07){
    double ratio=d.energy[i]/Math.max(higher,total*.0001);
    masking=-strength*clamp((10*Math.log10(ratio)-1.5)*.065,0,game?.85:.65);
   }
   correction[i]=clamp(peak+masking+equalLoudnessHint(HZ[i],volumeFraction),-1.8,0);
  }
  // Smooth across measured neighbors; unresolved bands remain neutral.
  double[] result=correction.clone();
  for(int i=1;i<N-1;i++)if(d.bins[i]>0&&d.bins[i-1]>0&&d.bins[i+1]>0)
   result[i]=.2*correction[i-1]+.6*correction[i]+.2*correction[i+1];
  return new Curve(result);
 }
}
