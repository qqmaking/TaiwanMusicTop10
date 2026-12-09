/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart.download;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.net.URL;
import java.util.regex.*;

public final class DownloadActivity extends Activity{
 private EditText url,name,sha;private TextView status;private Button begin,pause;
 private final Handler main=new Handler(Looper.getMainLooper());
 private final Runnable tick=new Runnable(){public void run(){boolean running=DownloadService.busy();
  status.setText(running?DownloadService.status():DownloadService.prefs(DownloadActivity.this).getString("last","未開始下載"));
  begin.setEnabled(!running);pause.setEnabled(running);url.setEnabled(!running);name.setEnabled(!running);sha.setEnabled(!running);
  main.postDelayed(this,1000);
 }};
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private TextView label(String s,int n){TextView t=new TextView(this);t.setText(s);t.setTextSize(n);t.setTextColor(0xffe6f2f0);t.setPadding(0,dp(8),0,dp(8));return t;}
 private EditText field(LinearLayout root,String hint,String value,int type){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setInputType(type);root.addView(e);return e;}
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(20),dp(20),dp(24));root.setBackgroundColor(0xff101820);scroll.addView(root);setContentView(scroll);
  scroll.setOnApplyWindowInsetsListener((v,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars());v.setPadding(i.left,i.top,i.right,i.bottom);}return insets;});
  root.addView(label("多線程檔案下載",26));
  root.addView(label("大於 1 MB 自動分段；4～8 條工作線程。安全分段不可用則單線下載。",14));
  SharedPreferences p=DownloadService.prefs(this);
  String link=p.getString("url","");String filename=p.getString("name","");String digest=p.getString("sha","");
  if(Intent.ACTION_SEND.equals(getIntent().getAction())&&!DownloadService.busy()){
   CharSequence shared=getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT);
   if(shared!=null){Matcher m=Pattern.compile("https://[^\\s<>]+").matcher(shared);if(m.find()){link=m.group();filename="";digest="";}}
  }
  url=field(root,"HTTPS 檔案直接下載連結",link,android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
  name=field(root,"檔名（選填）",filename,android.text.InputType.TYPE_CLASS_TEXT);
  sha=field(root,"預期 SHA-256（選填，64 位十六進位）",digest,android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
  begin=new Button(this);begin.setText("開始／續傳下載");begin.setOnClickListener(v->start());root.addView(begin);
  pause=new Button(this);pause.setText("暫停下載");pause.setOnClickListener(v->DownloadService.pause(this));root.addView(pause);
  status=label("",15);root.addView(status);
  root.addView(label("完成後儲存至 Downloads/BootCenter。中斷保留已完成且版本一致的分段；同一連結可續傳。單線模式須重頭下載。僅能下載公開 HTTPS 直接連結，不匯入其他 App 的登入狀態。最大 8 GiB，需足夠空間。背景服務受 Android 時限及省電設定限制。",14));
  root.addView(label("其他 App：選擇分享下載連結 → 開機自啟動。必須由你確認開始，不能攔截其他 App 的私人下載。重開機不自動啟動下載服務；可回來續傳。不使用 VPN 或螢幕共享。",14));
  Button back=new Button(this);back.setText("返回管理中心");back.setOnClickListener(v->finish());root.addView(back);
 }
 private void start(){
  if(DownloadService.busy())return;
  String link=url.getText().toString().trim(),filename=name.getText().toString().trim(),hash=sha.getText().toString().trim();
  try{URL u=RangeDownload.https(link);if(filename.isEmpty()){String path=u.getPath();filename=path.substring(path.lastIndexOf('/')+1);}}
  catch(Exception e){url.setError("請輸入有效的 HTTPS 直接連結（不含帳密）");return;}
  if(!hash.isEmpty()&&!hash.matches("(?i)[0-9a-f]{64}")){sha.setError("須為 64 位十六進位字元");return;}
  String safe=RangePlan.filename(filename);
  Runnable run=()->{try{DownloadService.start(this,link,safe,hash);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},523);}
   catch(RuntimeException e){Toast.makeText(this,"系統限制下載服務啟動",Toast.LENGTH_LONG).show();}};
  String old=DownloadService.prefs(this).getString("url","");
  if(!old.isEmpty()&&!old.equals(link))new AlertDialog.Builder(this).setTitle("開始新檔案").setMessage("新下載會取代上一個檔案尚未完成的暫存分段。已完成的 Downloads 檔案不會刪除。").setNegativeButton("取消",null).setPositiveButton("開始",(d,w)->run.run()).show();else run.run();
 }
 @Override protected void onResume(){super.onResume();main.removeCallbacks(tick);main.post(tick);}
 @Override protected void onPause(){main.removeCallbacks(tick);super.onPause();}
}
