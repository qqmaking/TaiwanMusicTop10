/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
public final class PerceptualSmokeTest {
 static void check(boolean b,String what){if(!b)throw new AssertionError(what);}
 static byte[] fft(int length,int... bins){
  byte[] a=new byte[length];for(int k:bins){a[2*k]=100;a[2*k+1]=30;}return a;
 }
 public static void main(String[] args){
  for(int i=0;i<31;i++)check(PerceptualPolicy.index(PerceptualPolicy.center(i))==i,"nominal center "+i);
  check(PerceptualPolicy.index(0)==-1&&PerceptualPolicy.index(100000)==-1,"exclude DC and beyond range");
  SpectrumPolicy.Bands b=SpectrumPolicy.read(fft(4096,10,90,200,400,800),48000000);
  check(b.audible()&&b.detail.covered>=25&&b.detail.covered<=31,"high resolution coverage");
  SpectrumPolicy.Bands narrow=SpectrumPolicy.read(fft(128,2,10),48000000);
  check(narrow.detail.covered<b.detail.covered,"lower FFT resolution is not fabricated");
  double[] one=new double[31],flat=new double[31];int[] counts=new int[31];
  java.util.Arrays.fill(counts,1);java.util.Arrays.fill(flat,1);one[8]=100;
  check(new PerceptualPolicy.Detail(one,counts).entropy<1e-8,"single band low entropy");
  check(new PerceptualPolicy.Detail(flat,counts).entropy>.99,"uniform high entropy");
  double[] energy=new double[31];java.util.Arrays.fill(energy,5);energy[12]=1000;energy[13]=100;energy[15]=40;
  PerceptualPolicy.Detail rich=new PerceptualPolicy.Detail(energy,counts);
  PerceptualPolicy.Curve c=PerceptualPolicy.curve(rich,false,.2);
  check(c.at(12)<-.3,"prominent masker attenuation with adjacent speech-range energy");
  check(PerceptualPolicy.curve(rich,true,.2).at(12)<=c.at(12),"game masking strength no weaker");
  check(PerceptualPolicy.equalLoudnessHint(1800,.1)<0&&PerceptualPolicy.equalLoudnessHint(1800,.8)==0&&PerceptualPolicy.equalLoudnessHint(1800,Double.NaN)==0,"quiet setting only, not SPL");
  counts[12]=0;PerceptualPolicy.Curve missing=PerceptualPolicy.curve(new PerceptualPolicy.Detail(energy,counts),false,.2);
  check(missing.at(12)==0,"unresolved band neutral");
  AcousticDsp.Profile p=SpectrumPolicy.profile(b,false,.25);
  check(p.curve!=null,"fine curve applied");
  AcousticDsp.Profile fused=LoudnessModel.combine(p,new LoudnessModel.Reading(-1,-6,-1));
  check(fused.curve==p.curve,"retain fine curve with RMS");
  for(int i=20;i<=20000;i+=19){int mb=ScenePolicy.band(fused,i);check(mb<=0&&mb>=-450,"bounded final EQ");}
  int mapped=ScenePolicy.bandRange(fused,1000,500,2000);check(mapped<=0&&mapped>=-450,"physical broad band projection");
  check(ScenePolicy.bandRange(AcousticDsp.ORIGINAL,1000,500,2000)==0,"original preserved");
  System.out.println("31-band resolution, spectral entropy, equal-loudness heuristic, masking proxy, RMS fusion and hardware-band mapping PASSED");
 }
}
