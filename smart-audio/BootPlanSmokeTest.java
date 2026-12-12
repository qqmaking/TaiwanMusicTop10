/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
public final class BootPlanSmokeTest {
 static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
 public static void main(String[] args){
  check(!BootPlan.startAudio(false,true),"master disabled");
  check(!BootPlan.startAudio(true,false),"audio opt-out");
  check(BootPlan.startAudio(true,true),"audio boot opt-in");
  check(!BootPlan.audioAllowed(false,true,false,false),"master blocks auto");
  check(BootPlan.audioAllowed(false,false,true,false),"manual independent");
  check(BootPlan.audioAllowed(true,true,false,false),"boot audio enabled");
  check(!BootPlan.audioAllowed(true,true,true,true),"paused");
  check(!BootPlan.audioAllowed(true,false,false,false),"module disabled");
  System.out.println("Audio-only boot, master, opt-in, pause and manual policy PASSED");
 }
}
