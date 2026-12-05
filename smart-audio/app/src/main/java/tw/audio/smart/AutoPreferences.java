/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.content.*;

final class AutoPreferences {
 static final String FILE="prefs",AUTO="auto_eq",PAUSED="auto_paused",GLOBAL="auto_global",REMINDER="boot",MANUAL="manual_eq",SPECTRUM="spectrum_opt_in";
 static SharedPreferences prefs(Context c){return c.getSharedPreferences(FILE,Context.MODE_PRIVATE);}
 static boolean enabled(Context c){return prefs(c).getBoolean(AUTO,false);}
 static boolean allowed(Context c){SharedPreferences p=prefs(c);return AutoPolicy.shouldRun(p.getBoolean(AUTO,false)||p.getBoolean(MANUAL,false),p.getBoolean(PAUSED,false));}
 static boolean global(Context c){return prefs(c).getBoolean(GLOBAL,false);}
 static boolean spectrum(Context c){return prefs(c).getBoolean(SPECTRUM,false);}
 static void spectrum(Context c,boolean enabled){prefs(c).edit().putBoolean(SPECTRUM,enabled).apply();}
 static void startManual(Context c){prefs(c).edit().putBoolean(MANUAL,true).putBoolean(PAUSED,false).apply();}
 static void configure(Context c,boolean enabled,boolean global){
  prefs(c).edit().putBoolean(AUTO,enabled).putBoolean(GLOBAL,global).putBoolean(PAUSED,false).apply();
 }
 static void pause(Context c){prefs(c).edit().putBoolean(PAUSED,true).putBoolean(MANUAL,false).apply();}
 static void resume(Context c){prefs(c).edit().putBoolean(PAUSED,false).apply();}
 static void newBoot(Context c){prefs(c).edit().putBoolean(PAUSED,false).putBoolean(MANUAL,false).apply();}
}
