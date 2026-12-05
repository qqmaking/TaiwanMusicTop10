/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

/** Bounded, slow level adaptation from Android's actual peak/RMS meter.
 *  This is a control model, not an audio compressor, limiter or LUFS meter.
 */
final class LoudnessModel {
 static final class Reading {
  final double peakDb,rmsDb,gainDb;
  Reading(double peakDb,double rmsDb,double gainDb){this.peakDb=peakDb;this.rmsDb=rmsDb;this.gainDb=gainDb;}
  boolean valid(){return Double.isFinite(peakDb)&&Double.isFinite(rmsDb)&&Double.isFinite(gainDb);}
  float gain(){return valid()?(float)Math.pow(10,Math.max(-2.0,Math.min(0,gainDb))/20):1f;}
 }
 static final Reading UNKNOWN=new Reading(Double.NaN,Double.NaN,0);
 private double gainDb;
 private int stable;
 void reset(){gainDb=0;stable=0;}
 Reading update(int peakMb,int rmsMb){
  double peak=peakMb/100.0,rms=rmsMb/100.0;
  // Reject sentinel values, corrupted reports, and implausible level combinations.
  if(peak< -120||peak>12||rms< -120||rms>12||rms>peak+1.0){reset();return UNKNOWN;}
  if(rms< -55){reset();return new Reading(peak,rms,0);}
  // Slow bounded reduction of sustained hot material; never boost quiet material.
  double target=Math.max(-2.0,Math.min(0,(-15-rms)*.18));
  if(peak>-.8&&rms> -12)target=Math.min(target,-.8);
  if(++stable<3)target=0;else stable=3;
  double speed=target<gainDb?.28:.10;
  gainDb+=speed*(target-gainDb);if(Math.abs(gainDb)<.015)gainDb=0;
  return new Reading(peak,rms,gainDb);
 }
 static AcousticDsp.Profile combine(AcousticDsp.Profile p,Reading r){
  if(p.mode==0||r==null||!r.valid())return p;
  return new AcousticDsp.Profile(p.low,p.mid,p.high,p.volume*r.gain(),p.mode,p.curve);
 }
}
