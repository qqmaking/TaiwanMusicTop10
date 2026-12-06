/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Ordered, explicit opt-in boot module registry. Extend here for future modules. */
final class BootPlan {
 enum Module { DIAGNOSTICS, AUDIO, TICKER, SHORTCUTS }
 static List<Module> select(boolean master,boolean diagnostics,boolean audio,boolean ticker,boolean shortcuts,boolean hasApps){
  ArrayList<Module> plan=new ArrayList<>();
  if(master){
   if(diagnostics)plan.add(Module.DIAGNOSTICS);
   if(audio)plan.add(Module.AUDIO);
   if(ticker)plan.add(Module.TICKER);
   if(shortcuts&&hasApps)plan.add(Module.SHORTCUTS);
  }
  return Collections.unmodifiableList(plan);
 }
 static boolean audioAllowed(boolean master,boolean onBoot,boolean manual,boolean paused){
  return !paused&&(manual||(master&&onBoot));
 }
}
