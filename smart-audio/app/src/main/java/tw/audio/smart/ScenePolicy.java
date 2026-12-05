/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

/** A classifier-driven, attenuation-only control policy. Not an audio replacement or limiter. */
final class ScenePolicy {
 static AcousticDsp.Profile choose(float[] scores,String[] labels,AcousticDsp.Features f,boolean game){
  return choose(scores,labels,f,game,Float.NaN);
 }
 static AcousticDsp.Profile choose(float[] scores,String[] labels,AcousticDsp.Features f,boolean game,float vad){
  if(!Double.isFinite(f.rms)||f.rms<.012)return AcousticDsp.ORIGINAL;
  float speech=AcousticDsp.maxScore(scores,labels,"speech","conversation","narration, monologue","male speech, man speaking","female speech, woman speaking");
  float music=AcousticDsp.maxScore(scores,labels,"music","musical instrument");
  float transientSound=AcousticDsp.maxScore(scores,labels,"explosion","gunshot, gunfire","boom","burst, pop");
  float volume=(float)Math.max(.707,Math.min(1,.24/f.rms));
  if(game)return new AcousticDsp.Profile(f.bass>.27||transientSound>.45f?.76f:.91f,1,f.high>.18?.88f:.98f,volume,4);
  // Silero estimates speech presence, not speaker identity, genre or dialogue isolation.
  // Require independent classifier agreement, and do not let VAD override music or game.
  boolean valid=Float.isFinite(vad)&&vad>=0&&vad<=1;
  boolean yamnetSpeech=speech>=.55f&&speech-music>=.12f;
  if(yamnetSpeech&&(!valid||vad>=.20f))return new AcousticDsp.Profile(.82f,1,f.high>.18?.9f:.98f,volume,3);
  if(valid&&vad>=.70f&&speech>=.32f&&music<.25f)
   return new AcousticDsp.Profile(.88f,1,f.high>.18?.93f:.98f,volume,3);
  if(yamnetSpeech&&valid&&vad<.20f)return AcousticDsp.ORIGINAL;
  return AcousticDsp.choose(scores,labels,f);
 }
 static int band(AcousticDsp.Profile p,int hz){
  float g=(hz<200?p.low:hz<4000?p.mid:p.high)*p.volume;
  if(!Float.isFinite(g)||g<=0)return 0;
  return Math.max(-450,Math.min(0,(int)Math.round(2000*Math.log10(g))));
 }
 static String name(int mode){switch(mode){case 1:return "音樂・人聲";case 2:return "音樂・節奏";case 3:return "影片・對白";case 4:return "遊戲・清晰化";default:return "原音";}}
}
