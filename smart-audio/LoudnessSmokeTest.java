/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
public final class LoudnessSmokeTest {
 static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
 public static void main(String[] a){
  LoudnessModel m=new LoudnessModel();
  check(!m.update(Integer.MIN_VALUE,-1000).valid(),"reject invalid measurement");
  check(!m.update(-5000,-100).valid(),"RMS cannot exceed peak");
  LoudnessModel.Reading hot=null;
  for(int i=0;i<60;i++)hot=m.update(-20,-600);
  check(hot.valid()&&hot.gainDb<-.8&&hot.gainDb>=-2.0,"bounded sustained attenuation");
  LoudnessModel.Reading quiet=m.update(-1500,-3500);
  check(quiet.gainDb>=hot.gainDb&&quiet.gainDb<=0,"smooth release");
  check(m.update(-8000,-9000).gainDb==0,"silent reset");
  check(LoudnessModel.combine(AcousticDsp.ORIGINAL,hot).mode==0,"no processing original");
  AcousticDsp.Profile combined=LoudnessModel.combine(new AcousticDsp.Profile(.9f,1,.95f,1,6),hot);
  check(combined.volume<=1&&combined.volume>=.79f&&combined.low<=1,"attenuation only");
  System.out.println("RMS/peak adaptive level and gain limits PASSED");
 }
}
