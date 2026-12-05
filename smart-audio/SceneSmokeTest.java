/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
public final class SceneSmokeTest{
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static float[] tone(int hz,float gain){float[] a=new float[AcousticDsp.WINDOW];for(int i=0;i<a.length;i++)a[i]=(float)(gain*Math.sin(2*Math.PI*hz*i/16000));return a;}
 public static void main(String[] args){
  AcousticDsp.Features low=AcousticDsp.analyze(tone(100,.4f)),mid=AcousticDsp.analyze(tone(1000,.4f)),high=AcousticDsp.analyze(tone(6000,.4f));
  check(low.bass>.95&&mid.mid>.95&&high.high>.95,"FFT band discrimination");
  String[] l={"Music","Singing","Electronic music","Speech","Classical music"};
  AcousticDsp.Profile vocal=ScenePolicy.choose(new float[]{.9f,.8f,.1f,0,0},l,low,false);
  AcousticDsp.Profile dialogue=ScenePolicy.choose(new float[]{.1f,0,0,.9f,0},l,mid,false);
  AcousticDsp.Profile game=ScenePolicy.choose(new float[]{.1f,0,0,.1f,0},l,low,true);
  check(vocal.mode==1&&dialogue.mode==3&&game.mode==4,"scene rules");
  check(ScenePolicy.choose(new float[]{.1f,0,0,.1f,0},l,mid,false).mode==0,"low confidence");
  check(ScenePolicy.choose(new float[]{.9f,.8f,0,0,.9f},l,mid,false).mode==0,"classical original");
  check(ScenePolicy.choose(new float[5],l,AcousticDsp.analyze(new float[15600]),true).mode==0,"silence");
  for(AcousticDsp.Profile p:new AcousticDsp.Profile[]{vocal,dialogue,game,AcousticDsp.ORIGINAL})for(int h:new int[]{50,500,2000,7000})check(ScenePolicy.band(p,h)<=0&&ScenePolicy.band(p,h)>=-450,"attenuation bounds");
  AcousticDsp.Consensus c=new AcousticDsp.Consensus();check(c.accept(game).mode==0&&c.accept(game).mode==4&&c.accept(dialogue).mode==0,"two-window gate");
  System.out.println("SmartAudio FFT, RMS, vocal/dialogue/game, silence, confidence gate and nonpositive EQ tests PASSED");
 }
}