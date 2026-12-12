/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
/** Only audio needs a persistent foreground service. Network preferences are passive. */
final class BootPlan {
 static boolean startAudio(boolean master,boolean onBoot){return master&&onBoot;}
 static boolean audioAllowed(boolean master,boolean onBoot,boolean manual,boolean paused){
  return !paused&&(manual||startAudio(master,onBoot));
 }
}
