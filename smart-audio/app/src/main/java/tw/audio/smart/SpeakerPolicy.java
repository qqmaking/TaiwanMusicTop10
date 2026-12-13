/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
/** Generic speaker voicing, not a measured device calibration or crossover.
 *  All adjustments are cuts, never boosts. Profiles are approximate and the
 *  device's available EQ band resolution determines the achievable response.
 */
final class SpeakerPolicy {
 static final int AUTO=0, PHONE=1, DESKTOP=2, BOOKSHELF=3, FULL=4, WALL=5, HEADPHONE=6, LEGACY=7;
 static final String[] LABELS={"自動（僅明確內建喇叭）","手機內建喇叭","小型桌面／藍牙喇叭","近場書架喇叭","全頻大型喇叭","靠牆去轟聲","耳機保守模式","原有智慧 EQ"};
 static int valid(int p){return p>=AUTO&&p<=LEGACY?p:AUTO;}
 static int resolve(int p,boolean internalOnly){return valid(p)==AUTO?(internalOnly?PHONE:LEGACY):valid(p);}
 static int strength(int value){return Math.max(0,Math.min(100,value));}
 static double bump(double hz,double center,double width){
  double x=Math.log(hz/center)/Math.log(2);
  return Math.exp(-.5*x*x/(width*width));
 }
 static double cut(double hz,int profile){
  if(!Double.isFinite(hz)||hz<=0)return 0;
  double bass=0,fc=80,boom=0,mid=0,harsh=0;
  switch(valid(profile)){
   case PHONE:bass=7;fc=145;boom=1.5;mid=.6;harsh=1.0;break;
   case DESKTOP:bass=5.5;fc=85;boom=2;mid=.5;harsh=.7;break;
   case BOOKSHELF:bass=3;fc=55;boom=1.3;mid=.4;harsh=.6;break;
   case FULL:bass=1.5;fc=28;boom=.6;mid=.3;harsh=.4;break;
   case WALL:bass=3.5;fc=65;boom=3;mid=.6;harsh=.7;break;
   case HEADPHONE:harsh=.5;break;
   default:return 0;
  }
  // Smooth low-band attenuation; NOT a literal 24 dB/oct high-pass.
  double low=-bass/(1+Math.pow(hz/fc,4));
  double mud=-boom*bump(hz,220,.75);
  double box=-mid*bump(hz,580,.72);
  double edge=-harsh*bump(hz,4300,.82);
  return Math.max(-9,Math.min(0,low+mud+box+edge));
 }
 static int correction(int profile,int strength,int center,int low,int high){
  double c=cut(center,profile);
  if(low>0&&high>low&&center>=low&&center<=high){
   double l=Math.log(low),h=Math.log(high),sum=0;
   for(int i=0;i<7;i++)sum+=cut(Math.exp(l+(h-l)*(i+.5)/7),profile);
   c=.5*c+.5*sum/7;
  }
  return (int)Math.round(100*c*strength(strength)/100.0);
 }
 static int target(AcousticDsp.Profile p,int profile,int strength,int center,int low,int high){
  if(p.mode==0)return 0;
  return Math.max(-900,Math.min(0,ScenePolicy.bandRange(p,center,low,high)+correction(profile,strength,center,low,high)));
 }
}
