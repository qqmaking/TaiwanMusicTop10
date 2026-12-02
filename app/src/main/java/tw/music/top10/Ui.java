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
 static final String NEWPIPE="org.schabi.newpipe";
 static void copy(Activity a,String text){android.content.ClipboardManager cm=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(cm!=null){cm.setPrimaryClip(ClipData.newPlainText("Taiwan Music TOP 10",text));Toast.makeText(a,"已複製",Toast.LENGTH_SHORT).show();}}
 static boolean installed(Activity a){try{a.getPackageManager().getPackageInfo(NEWPIPE,0);return true;}catch(android.content.pm.PackageManager.NameNotFoundException e){return false;}}
 static void setup(Activity a){
  if(!installed(a)){new android.app.AlertDialog.Builder(a).setTitle("需要 NewPipe 背景播放器").setMessage("請自行安裝 NewPipe 官方版本，再將開啟連結的預設動作設為背景播放器。本 App 不會自動開啟瀏覽器。").setPositiveButton("複製官方下載網址",(d,w)->copy(a,"https://newpipe.net/#download")).setNegativeButton("取消",null).show();return;}
  new android.app.AlertDialog.Builder(a).setTitle("背景播放設定").setMessage("在 NewPipe 設定中，將開啟連結的預設動作設為背景播放器（Background player）。首次可能出現確認畫面。").setPositiveButton("開啟 NewPipe",(d,w)->{Intent i=a.getPackageManager().getLaunchIntentForPackage(NEWPIPE);if(i!=null)a.startActivity(i);}).setNegativeButton("取消",null).show();
 }
 static boolean send(Activity a,Intent i){try{i.setPackage(NEWPIPE);a.startActivity(i);return true;}catch(ActivityNotFoundException|SecurityException e){setup(a);return false;}}
 static boolean background(Activity a,String id){if(!ChartParser.validId(id))return false;return send(a,new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.youtube.com/watch?v="+id)));}
 static boolean playlist(Activity a,String id){if(id==null||!id.matches("[A-Za-z0-9_-]{8,150}"))return false;return send(a,new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.youtube.com/playlist?list="+id)));}
 static void search(Activity a,String q){Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,q);send(a,i);}
 static void insets(View v){v.setOnApplyWindowInsetsListener((view,insets)->{if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets s=insets.getInsets(WindowInsets.Type.systemBars());view.setPadding(s.left,s.top,s.right,s.bottom);}else{view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());}return insets;});v.requestApplyInsets();}
}
