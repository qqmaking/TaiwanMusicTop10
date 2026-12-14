/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart.network;

/** Pure monotonic-time state machine. No background polling while idle/healthy. */
public final class RescuePolicy {
 public static final long DEBOUNCE=5000,MAX_BURST=60000,STABLE=30000,COOLDOWN=120000;
 public static final int MAX_ATTEMPTS=3;
 public enum State { EXCLUDED, HEALTHY, UNVALIDATED }
 private long bad=-1,good=-1,started=-1,next=0;
 private int attempts;
 public boolean active(){return started>=0;}
 public int attempts(){return attempts;}
 public void reset(){bad=good=started=-1;next=0;attempts=0;}
 public boolean step(long now,State state){
  if(state==State.EXCLUDED){reset();return false;}
  if(state==State.HEALTHY){
   bad=-1;if(good<0)good=now;
   if(now-good>=STABLE){reset();return false;}
   if(active()&&now-started>=MAX_BURST){started=-1;next=now+COOLDOWN;}
   return false;
  }
  good=-1;
  if(active()&&now-started>=MAX_BURST){started=-1;next=now+COOLDOWN;}
  if(active())return false;
  if(bad<0)bad=now;
  if(attempts>=MAX_ATTEMPTS||now<next||now-bad<DEBOUNCE)return false;
  started=now;attempts++;return true;
 }
 public boolean pending(State state){return active()||(state==State.UNVALIDATED&&attempts<MAX_ATTEMPTS)||(state==State.HEALTHY&&attempts>0);}
 public static boolean mayRequestLock(boolean interactive,int rssi){
  // A weak AP may need roaming; the latency lock can suppress scans.
  return interactive&&(rssi<-110||rssi>0||rssi>=-78);
 }
}
