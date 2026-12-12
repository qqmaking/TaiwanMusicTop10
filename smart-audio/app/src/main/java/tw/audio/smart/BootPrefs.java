/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
import android.content.*;
/** Retain the existing master preference and minimal internal audio-start status. */
final class BootPrefs {
 private static final String FILE="boot_center",MASTER="master",AUDIO_TEXT="audio_text";
 static SharedPreferences prefs(Context c){return c.getSharedPreferences(FILE,Context.MODE_PRIVATE);}
 static boolean master(Context c){return prefs(c).getBoolean(MASTER,true);}
 static void master(Context c,boolean b){prefs(c).edit().putBoolean(MASTER,b).apply();}
 static void audio(Context c,String s){prefs(c).edit().putString(AUDIO_TEXT,s).apply();}
}
