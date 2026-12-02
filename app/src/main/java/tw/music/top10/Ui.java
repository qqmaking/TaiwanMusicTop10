package tw.music.top10;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.content.*;
import android.net.Uri;

final class Ui {
 static final int BG=Color.rgb(16,20,28), CARD=Color.rgb(27,35,46), TEXT=Color.rgb(245,247,249), MUTED=Color.rgb(162,176,190), ACCENT=Color.rgb(88,215,176);
 static int dp(Context c,float v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
 static GradientDrawable rounded(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(r);return d;}
 static TextView text(Context c,String s,int size,int color,boolean bold){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
 static Button button(Context c,String s,boolean primary){Button b=new Button(c);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(primary?BG:TEXT);b.setBackground(rounded(primary?ACCENT:CARD,dp(c,12)));b.setMinHeight(dp(c,48));b.setPadding(dp(c,10),dp(c,5),dp(c,10),dp(c,5));return b;}
 static void open(Activity a,Uri uri){try{a.startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(ActivityNotFoundException e){Toast.makeText(a,"找不到可開啟連結的應用程式",Toast.LENGTH_LONG).show();}}
 static void youtube(Activity a,Uri uri){try{Intent i=new Intent(Intent.ACTION_VIEW,uri);i.setPackage("com.google.android.youtube");a.startActivity(i);}catch(ActivityNotFoundException e){open(a,uri);}}
 static void brave(Activity a,Uri uri){
   String[] browsers={"com.brave.browser","com.brave.browser_beta","com.brave.browser_nightly"};
   for(String pkg:browsers){try{Intent i=new Intent(Intent.ACTION_VIEW,uri);i.addCategory(Intent.CATEGORY_BROWSABLE);i.setPackage(pkg);a.startActivity(i);return;}catch(ActivityNotFoundException ignored){}}
   new android.app.AlertDialog.Builder(a).setTitle("需要 Brave 瀏覽器").setMessage("請安裝 Brave，並在 Brave 設定 → 媒體開啟背景播放。若不安裝，也可以使用官方 YouTube 播放。")
   .setPositiveButton("安裝 Brave",(d,w)->{try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id=com.brave.browser")));}catch(ActivityNotFoundException e){open(a,Uri.parse("https://brave.com/download/"));}})
   .setNeutralButton("官方 YouTube",(d,w)->youtube(a,uri)).setNegativeButton("取消",null).show();
 }
 static void insets(View v){v.setOnApplyWindowInsetsListener((view,insets)->{if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets s=insets.getInsets(WindowInsets.Type.systemBars());view.setPadding(s.left,s.top,s.right,s.bottom);}else{view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());}return insets;});v.requestApplyInsets();}
}
