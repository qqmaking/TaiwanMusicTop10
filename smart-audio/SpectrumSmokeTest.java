/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
public final class SpectrumSmokeTest {
 static void check(boolean b,String what){if(!b)throw new AssertionError(what);}
 static byte[] bin(int k,int re,int im){byte[] a=new byte[2048];a[2*k]=(byte)re;a[2*k+1]=(byte)im;return a;}
 public static void main(String[] args){
  SpectrumPolicy.Bands bass=SpectrumPolicy.read(bin(4,-60,20),48000000),mid=SpectrumPolicy.read(bin(60,50,-60),48000000),high=SpectrumPolicy.read(bin(300,-90,-70),48000000);
  check(bass.audible()&&bass.low>.99&&mid.mid>.99&&high.high>.99,"packed signed FFT and mHz scaling");
  byte[] dc=new byte[2048];dc[0]=127;dc[1]=127;check(!SpectrumPolicy.read(dc,48000000).audible(),"ignore DC and Nyquist");
  check(!SpectrumPolicy.read(null,48000000).audible()&&!SpectrumPolicy.read(bin(4,100,100),48000).audible(),"invalid input");
  check(SpectrumPolicy.profile(SpectrumPolicy.read(new byte[2048],48000000),false).mode==0,"silence");
  SpectrumPolicy.Bands mix=SpectrumPolicy.smooth(bass,high);check(mix.low>.6&&mix.high>.2&&Math.abs(mix.low+mix.mid+mix.high-1)<1e-8,"temporal smoothing");
  AcousticDsp.Profile g=SpectrumPolicy.profile(bass,true),m=SpectrumPolicy.profile(high,false);
  check(g.mode==7&&g.low<1&&m.mode==6&&m.high<1,"dynamic spectrum profiles");
  for(AcousticDsp.Profile p:new AcousticDsp.Profile[]{g,m})for(int hz:new int[]{50,500,2000,7000})check(ScenePolicy.band(p,hz)<=0&&ScenePolicy.band(p,hz)>=-450,"safe attenuation");
  System.out.println("Visualizer FFT signed-bin, frequency mapping, silence, smoothing and attenuation tests PASSED");
 }
}
