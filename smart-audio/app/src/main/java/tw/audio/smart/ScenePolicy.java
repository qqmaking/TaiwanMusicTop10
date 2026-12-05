/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

/** Map conservative profiles onto system EQ bands. */
final class ScenePolicy {
 static int band(AcousticDsp.Profile p,int hz){
  float g=(hz<200?p.low:hz<4000?p.mid:p.high)*p.volume;
  if(!Float.isFinite(g)||g<=0)return 0;
  return Math.max(-450,Math.min(0,(int)Math.round(2000*Math.log10(g))));
 }
}
