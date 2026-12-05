/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
import android.app.*;
import android.content.*;
import android.os.Build;
import android.Manifest;
import android.content.pm.PackageManager;

public final class BootReceiver extends BroadcastReceiver{
 @Override public void onReceive(Context c,Intent i){
  if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())||!c.getSharedPreferences("prefs",Context.MODE_PRIVATE).getBoolean("boot",false))return;
  if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
  AudioService.channel(c);
  PendingIntent p=PendingIntent.getActivity(c,2,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  c.getSystemService(NotificationManager.class).notify(101,new Notification.Builder(c,AudioService.CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("AI Smart Audio").setContentText("點擊後重新授權播放音訊分析").setAutoCancel(true).setContentIntent(p).build());
 }
}
