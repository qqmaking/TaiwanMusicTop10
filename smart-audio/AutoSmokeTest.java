/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
public final class AutoSmokeTest {
 static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
 public static void main(String[] args){
  check(!AutoPolicy.shouldRun(false,false),"disabled boot");
  check(!AutoPolicy.shouldRun(true,true),"manual stop");
  check(AutoPolicy.shouldRun(true,false),"enabled boot");
  check(!AutoPolicy.shouldApply(true,false,true,true,false,false),"AI exclusivity");
  check(!AutoPolicy.shouldApply(true,false,false,false,false,false),"idle");
  check(!AutoPolicy.shouldApply(true,false,false,true,false,true),"nonmedia/mixed exclusion");
  check(!AutoPolicy.shouldApply(false,false,false,true,false,false),"disabled playback");
  check(!AutoPolicy.shouldApply(true,true,false,true,false,false),"paused playback");
  check(AutoPolicy.shouldApply(true,false,false,true,false,false),"media auto");
  check(AutoPolicy.shouldApply(true,false,false,false,true,false),"game auto");
  check(AutoPolicy.baseline(false,false,false).mode==0,"idle original");
  check(AutoPolicy.baseline(true,true,true).mode==0,"mixed safety");
  check(AutoPolicy.baseline(true,false,false).mode==5,"media fixed profile");
  check(AutoPolicy.baseline(false,true,false).mode==4,"game fixed profile");
  for(AcousticDsp.Profile p:new AcousticDsp.Profile[]{AutoPolicy.baseline(true,false,false),AutoPolicy.baseline(false,true,false)})for(int hz:new int[]{40,1000,8000})check(ScenePolicy.band(p,hz)<=0,"never positive gain");
  System.out.println("Auto EQ preference, pause, idle, nonmedia, AI exclusivity and safe baseline tests PASSED");
 }
}
