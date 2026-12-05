/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

/** Map conservative profiles onto system EQ bands. */
final class ScenePolicy {
 static int band(AcousticDsp.Profile p,int hz){
  float g=(hz<200?p.low:hz<4000?p.mid:p.high)*p.volume;
  if(!Float.isFinite(g)||g<=0)return 0;
  double fine=p.curve==null?0:p.curve.atHz(hz)*100;
  return Math.max(-450,Math.min(0,(int)Math.round(2000*Math.log10(g)+fine)));
 }
 /** Project the nominal curve onto the device's actual broad band. */
 static int bandRange(AcousticDsp.Profile p,int center,int low,int high){
  if(p.curve==null||low<=0||high<=low||center<low||center>high)return band(p,center);
  double l=Math.log(low),h=Math.log(high),sum=0;
  for(int i=0;i<5;i++)sum+=band(p,(int)Math.round(Math.exp(l+(h-l)*(i+.5)/5)));
  return (int)Math.round(.5*band(p,center)+.5*sum/5);
 }
}
