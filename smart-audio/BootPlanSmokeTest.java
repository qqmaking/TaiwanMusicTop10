/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
import java.util.List;
public final class BootPlanSmokeTest {
 static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
 public static void main(String[] args){
  check(BootPlan.select(false,true,true,true,true,true).isEmpty(),"master disabled");
  check(BootPlan.select(true,true,false,false,false,false).equals(List.of(BootPlan.Module.DIAGNOSTICS)),"diagnostics only");
  check(BootPlan.select(true,false,true,false,false,false).equals(List.of(BootPlan.Module.AUDIO)),"audio only");
  check(BootPlan.select(true,false,false,false,true,false).isEmpty(),"empty app selection");
  check(BootPlan.select(true,false,false,false,true,true).equals(List.of(BootPlan.Module.SHORTCUTS)),"shortcuts only");
  check(BootPlan.select(true,true,true,true,true,true).equals(List.of(BootPlan.Module.DIAGNOSTICS,BootPlan.Module.AUDIO,BootPlan.Module.TICKER,BootPlan.Module.SHORTCUTS)),"all modules in order");
  check(BootPlan.select(true,false,false,true,false,false).equals(List.of(BootPlan.Module.TICKER)),"ticker only");
  check(!BootPlan.audioAllowed(false,true,false,false),"master blocks auto audio");
  check(BootPlan.audioAllowed(false,false,true,false),"manual independent of master");
  check(BootPlan.audioAllowed(true,true,false,false),"boot audio enabled");
  check(!BootPlan.audioAllowed(true,true,true,true),"paused");
  check(!BootPlan.audioAllowed(true,false,false,false),"module disabled");
  System.out.println("Boot module registry, master switch, independent module selection and manual-audio policy PASSED");
 }
}
