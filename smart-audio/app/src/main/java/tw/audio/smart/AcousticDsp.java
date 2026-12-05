/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

/** Conservative attenuation-only EQ profile. */
final class AcousticDsp {
 static final class Profile {
  final float low,mid,high,volume;
  final int mode;
  final PerceptualPolicy.Curve curve;
  Profile(float low,float mid,float high,float volume,int mode){this(low,mid,high,volume,mode,null);}
  Profile(float low,float mid,float high,float volume,int mode,PerceptualPolicy.Curve curve){this.low=clamp(low);this.mid=clamp(mid);this.high=clamp(high);this.volume=clamp(volume);this.mode=mode;this.curve=curve;}
  private static float clamp(float v){return Float.isFinite(v)?Math.max(.707f,Math.min(1f,v)):1f;}
 }
 static final Profile ORIGINAL=new Profile(1,1,1,1,0);
}
