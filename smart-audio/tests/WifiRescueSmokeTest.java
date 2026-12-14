/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart.network;
public final class WifiRescueSmokeTest {
 private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 public static void main(String[] args){
  RescuePolicy p=new RescuePolicy();
  RescuePolicy.State bad=RescuePolicy.State.UNVALIDATED,good=RescuePolicy.State.HEALTHY,excluded=RescuePolicy.State.EXCLUDED;
  check(!p.step(0,good)&&!p.pending(good)&&p.nextDelay(0,good)==-1,"idle healthy");
  check(!p.step(10,bad)&&!p.step(5009,bad),"debounce");
  check(p.nextDelay(5009,bad)==1,"debounce deadline");
  check(p.step(5010,bad)&&p.active()&&p.nextDelay(5010,bad)==60000,"burst deadline");
  check(!p.step(6000,good)&&p.active()&&p.nextDelay(6000,good)==30000,"recover observation");
  check(!p.step(36000,good)&&!p.active()&&p.attempts()==0,"stable release");
  p.step(40000,bad);check(p.step(45000,bad),"new episode");
  check(!p.step(105000,bad)&&!p.active(),"hard cap");
  check(!p.step(224999,bad)&&p.nextDelay(224999,bad)==1,"cooldown deadline");
  check(p.step(225000,bad),"retry");
  p.step(285000,bad);check(p.step(405000,bad),"third attempt");
  p.step(465000,bad);check(!p.step(999999,bad)&&!p.pending(bad)&&p.nextDelay(999999,bad)==-1,"bounded retries");
  p.step(1000000,excluded);check(!p.active()&&p.attempts()==0,"excluded immediate reset");
  check(!RescuePolicy.mayRequestLock(false,-50,false)&&!RescuePolicy.mayRequestLock(true,-85,true)
    &&!RescuePolicy.mayRequestLock(true,Integer.MIN_VALUE,false)&&!RescuePolicy.mayRequestLock(true,-75,false)
    &&RescuePolicy.mayRequestLock(true,-75,true)&&RescuePolicy.mayRequestLock(true,-65,false),"screen, unknown signal and RSSI hysteresis");
  System.out.println("Wi-Fi rescue state, debounce, cooldown, hard limit, recovery and scan guard PASSED");
 }
}
