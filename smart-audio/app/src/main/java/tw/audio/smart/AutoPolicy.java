/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

/** Pure state/policy functions used by boot and live playback callbacks. */
final class AutoPolicy {
 static boolean shouldRun(boolean enabled,boolean paused){return enabled&&!paused;}
 static boolean shouldApply(boolean enabled,boolean paused,boolean ai,boolean media,boolean game,boolean blocked){
  return shouldRun(enabled,paused)&&!ai&&!blocked&&(media||game);
 }
 static AcousticDsp.Profile baseline(boolean media,boolean game,boolean blocked){
  if(blocked||(!media&&!game))return AcousticDsp.ORIGINAL;
  // Fixed, non-AI, modest attenuation. No boost, compressor or microphone.
  if(game&&!media)return new AcousticDsp.Profile(.86f,1f,.97f,1f,4);
  return new AcousticDsp.Profile(.94f,1f,.96f,1f,5);
 }
}
