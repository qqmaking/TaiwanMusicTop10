/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.media.projection.MediaProjectionConfig;
import android.os.*;
import android.view.*;
import android.widget.*;

public final class MainActivity extends Activity {
 private static final int PERM=11,PROJECTION=12,NOTIFY=13;
 private final Handler main=new Handler(Looper.getMainLooper());
 private TextView capture,mode,effect,levels;
 private Button start,stop;
 private Switch global,boot;
 private final Runnable refresh=new Runnable(){public void run(){
  capture.setText(AudioService.captureStatus);mode.setText(AudioService.scene);
  effect.setText(AudioService.effectStatus);levels.setText(AudioService.levels);
  boolean active=AudioService.running;start.setEnabled(!active);stop.setEnabled(active);global.setEnabled(!active);
  main.postDelayed(this,500);
 }};
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 private TextView label(String text,int size,int color){TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(6),0,dp(6));return v;}
 private void line(LinearLayout root,String heading,TextView value){root.addView(label(heading,12,0xff65d6ba));root.addView(value);}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  if(Build.VERSION.SDK_INT>=35){getWindow().setStatusBarColor(0xff101820);getWindow().setNavigationBarColor(0xff101820);}
  ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);
  root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff101820);root.setPadding(dp(22),dp(22),dp(22),dp(24));scroll.addView(root);
  scroll.setOnApplyWindowInsetsListener((v,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets x=insets.getInsets(WindowInsets.Type.systemBars());v.setPadding(x.left,x.top,x.right,x.bottom);}return insets;});
  setContentView(scroll);
  root.addView(label("AI SMART AUDIO",30,0xffe6f2f0));
  root.addView(label("免 Root・本機音訊分析・ARM64",14,0xff9cb9bb));
  capture=label("",16,0xffe6f2f0);mode=label("",25,0xff65d6ba);effect=label("",16,0xffe6f2f0);levels=label("",13,0xff9cb9bb);
  line(root,"音訊擷取",capture);line(root,"自動情境",mode);line(root,"EQ 實際控制狀態",effect);line(root,"音訊分析",levels);
  global=new Switch(this);global.setText("嘗試全域 EQ（實驗性）");global.setTextColor(0xffe6f2f0);
  global.setChecked(getPreferences(MODE_PRIVATE).getBoolean("global",false));
  global.setOnCheckedChangeListener((v,c)->getPreferences(MODE_PRIVATE).edit().putBoolean("global",c).apply());
  root.addView(global);
  boot=new Switch(this);boot.setText("開機提醒重新授權音效");boot.setTextColor(0xffe6f2f0);
  boot.setChecked(getSharedPreferences("prefs",MODE_PRIVATE).getBoolean("boot",false));
  boot.setOnCheckedChangeListener((v,c)->{
   getSharedPreferences("prefs",MODE_PRIVATE).edit().putBoolean("boot",c).apply();
   if(c&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY);
  });root.addView(boot);
  start=new Button(this);start.setText("啟動 AI 智慧音效");start.setOnClickListener(v->ask());root.addView(start);
  stop=new Button(this);stop.setText("停止並恢復原音");stop.setOnClickListener(v->startService(new Intent(this,AudioService.class).setAction(AudioService.STOP)));root.addView(stop);
  root.addView(label("Android 會顯示螢幕分享授權：本套件只擷取允許的媒體／遊戲音訊，不建立影像擷取、不開啟麥克風、不儲存或傳送音訊。EQ 只在系統允許時啟用；讀回成功不代表已驗證實際聲路。若 Dolby 或其他 EQ 已啟用，本套件不搶占。重新開機需要重新授權。",13,0xff9cb9bb));
  root.addView(label("引擎：YAMNet 521 類＋FFT＋RMS＋自動 EQ。低信心時回原音。非完整 PCM 攔截器、非全域壓縮器或 limiter。",13,0xff9cb9bb));
 }
 private void ask(){
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},PERM);return;}
  consent();
 }
 private void consent(){
  MediaProjectionManager m=getSystemService(MediaProjectionManager.class);
  try{Intent i=Build.VERSION.SDK_INT>=34?m.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()):m.createScreenCaptureIntent();startActivityForResult(i,PROJECTION);}
  catch(RuntimeException e){Toast.makeText(this,"系統不支援播放擷取",Toast.LENGTH_LONG).show();}
 }
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==PERM&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)consent();}
 @Override protected void onActivityResult(int r,int result,Intent data){
  super.onActivityResult(r,result,data);
  if(r==PROJECTION&&result==RESULT_OK&&data!=null){
   Intent i=new Intent(this,AudioService.class).setAction(AudioService.START).putExtra("projection",data).putExtra("global",global.isChecked());
   try{startForegroundService(i);}catch(RuntimeException e){Toast.makeText(this,"服務啟動失敗："+e.getClass().getSimpleName(),Toast.LENGTH_LONG).show();}
  }
 }
 @Override protected void onStart(){super.onStart();main.post(refresh);}
 @Override protected void onStop(){main.removeCallbacks(refresh);super.onStop();}
}
