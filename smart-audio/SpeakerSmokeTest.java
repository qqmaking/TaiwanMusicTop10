/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
public final class SpeakerSmokeTest {
 private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  check(SpeakerPolicy.resolve(0,true)==SpeakerPolicy.PHONE,"auto internal");
  check(SpeakerPolicy.resolve(0,false)==SpeakerPolicy.LEGACY,"auto external uncertain");
  check(SpeakerPolicy.resolve(99,false)==SpeakerPolicy.LEGACY,"invalid mode");
  check(SpeakerPolicy.cut(40,1)<SpeakerPolicy.cut(1000,1),"phone bass protection");
  check(SpeakerPolicy.cut(40,1)<SpeakerPolicy.cut(40,4),"speaker size distinction");
  check(SpeakerPolicy.cut(220,5)<SpeakerPolicy.cut(220,3),"wall boom reduction");
  AcousticDsp.Profile p=AutoPolicy.baseline(true,false,false);
  int count=0;
  for(int m=0;m<=7;m++)for(int s:new int[]{0,25,50,75,100,200,-1})for(int hz=20;hz<=20000;hz=(int)(hz*1.17)+1){
   int a=SpeakerPolicy.target(p,m,s,hz,hz/2,hz*2);
   check(a>=-900&&a<=0,"bounded attenuation");
   check(SpeakerPolicy.target(AcousticDsp.ORIGINAL,m,s,hz,0,0)==0,"bypass");
   if(s==0||m==7)check(a==ScenePolicy.bandRange(p,hz,hz/2,hz*2),"legacy unchanged");
   count++;
  }
  System.out.println("Speaker Studio "+count+" curve cases passed");
 }
}
