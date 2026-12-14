/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
import android.content.Context;
final class BootCoordinator {
 static void dispatch(Context c){
  AutoPreferences.newBoot(c);
  tw.audio.smart.network.WifiRescueService.sync(c);
  if(!BootPlan.startAudio(BootPrefs.master(c),AutoPreferences.enabled(c)))return;
  BootPrefs.audio(c,"已提出智慧音效啟動請求");
  try{AutoEqService.startAtBoot(c);}
  catch(RuntimeException e){AutoEqService.status="開機音效啟動受限："+e.getClass().getSimpleName();BootPrefs.audio(c,AutoEqService.status);}
 }
}
