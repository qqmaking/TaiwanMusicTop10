/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
import android.content.*;

public final class BootReceiver extends BroadcastReceiver{
 @Override public void onReceive(Context c,Intent i){
  if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))BootCoordinator.dispatch(c);
 }
}
