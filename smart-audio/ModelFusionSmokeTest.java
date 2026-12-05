/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
public final class ModelFusionSmokeTest {
 static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
 public static void main(String[] a){
  String[] labels={"Music","Speech","Singing","Classical music"};
  AcousticDsp.Features f=new AcousticDsp.Features(.2,.3,.6,.1);
  float[] talk={.05f,.90f,0,0};
  check(ScenePolicy.choose(talk,labels,f,false,.80f).mode==3,"dual agreement");
  check(ScenePolicy.choose(talk,labels,f,false,.10f).mode==0,"VAD disagreement");
  check(ScenePolicy.choose(talk,labels,f,false,Float.NaN).mode==3,"YAMNet fallback");
  check(ScenePolicy.choose(new float[]{.05f,.40f,0,0},labels,f,false,.85f).mode==3,"VAD confirmation");
  check(ScenePolicy.choose(new float[]{.80f,.40f,.8f,0},labels,f,false,.85f).mode==1,"VAD never overrides music");
  check(ScenePolicy.choose(talk,labels,f,true,.90f).mode==4,"game priority");
  check(ScenePolicy.choose(talk,labels,new AcousticDsp.Features(0,0,0,0),false,.90f).mode==0,"silence");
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
  System.out.println("YAMNet/Silero fusion, disagreement and fallback, RMS/peak adaptive level and gain limits PASSED");
 }
}
