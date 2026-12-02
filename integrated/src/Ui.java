/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
final class Ui {
 static final int BG=Color.rgb(16,20,28),CARD=Color.rgb(27,35,46),TEXT=Color.rgb(245,247,249),MUTED=Color.rgb(162,176,190),ACCENT=Color.rgb(88,215,176);
 static int dp(Context c,float v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
 static GradientDrawable rounded(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(r);return d;}
 static TextView text(Context c,String s,int size,int color,boolean bold){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
 static Button button(Context c,String s,boolean primary){Button b=new Button(c);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(primary?BG:TEXT);b.setBackground(rounded(primary?ACCENT:CARD,dp(c,12)));b.setPadding(dp(c,8),dp(c,4),dp(c,8),dp(c,4));return b;}
 static void insets(View v){v.setOnApplyWindowInsetsListener((view,insets)->{if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets s=insets.getInsets(WindowInsets.Type.systemBars());view.setPadding(s.left,s.top,s.right,s.bottom);}else{view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());}return insets;});v.requestApplyInsets();}
}
