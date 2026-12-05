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
 private static final int PERM=11,PROJECTION=12,NOTIFY=13,SPECTRUM=14;
 private final Handler main=new Handler(Looper.getMainLooper());
 private TextView capture,mode,effect,levels,autoStatus;
 private Button start,stop,advanced;
 private Switch global,boot,auto,spectrum;
 private final Runnable refresh=new Runnable(){public void run(){
  boolean active=AudioService.running,baseline=AutoEqService.running;
  capture.setText(active?AudioService.captureStatus:baseline?AutoEqService.spectrumStatus:"未啟動・不使用螢幕共享");mode.setText(active?AudioService.scene:AutoEqService.scene);
  effect.setText(active?AudioService.effectStatus:AutoEqService.effectStatus);levels.setText(active?AudioService.levels:AutoEqService.levels);
  autoStatus.setText(AutoEqService.status+(AutoPreferences.enabled(MainActivity.this)&&!AutoPreferences.allowed(MainActivity.this)?"・暫停至下次啟動":""));
  start.setEnabled(!active);advanced.setEnabled(!active);spectrum.setEnabled(!active);stop.setEnabled(active||baseline||AutoPreferences.allowed(MainActivity.this));global.setEnabled(!active);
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
  root.addView(label("V1.3.0・免 Root・本機音訊分析・ARM64",14,0xff9cb9bb));
  capture=label("",16,0xffe6f2f0);mode=label("",25,0xff65d6ba);effect=label("",16,0xffe6f2f0);levels=label("",13,0xff9cb9bb);
  line(root,"音訊擷取",capture);line(root,"自動情境",mode);line(root,"EQ 實際控制狀態",effect);line(root,"音訊分析",levels);
  global=new Switch(this);global.setText("嘗試全域 EQ（實驗性）");global.setTextColor(0xffe6f2f0);
  global.setChecked(AutoPreferences.prefs(this).getBoolean(AutoPreferences.GLOBAL,getPreferences(MODE_PRIVATE).getBoolean("global",false)));
  global.setOnCheckedChangeListener((v,c)->{
   AutoPreferences.prefs(this).edit().putBoolean(AutoPreferences.GLOBAL,c).apply();
   if(AutoPreferences.allowed(this))startAuto();
  });
  root.addView(global);
  auto=new Switch(this);auto.setText("開機自啟動（免螢幕共享 EQ）");auto.setTextColor(0xffe6f2f0);
  auto.setChecked(AutoPreferences.enabled(this));
  auto.setOnCheckedChangeListener((v,c)->{
   AutoPreferences.configure(this,c,global.isChecked());
   if(c){startAuto();if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY);}
   else if(!AutoPreferences.allowed(this))AutoEqService.stop(this);
  });root.addView(auto);
  spectrum=new Switch(this);spectrum.setText("自適應頻譜分析（免螢幕共享）");spectrum.setTextColor(0xffe6f2f0);
  spectrum.setChecked(AutoPreferences.spectrum(this));
  spectrum.setOnCheckedChangeListener((v,c)->{
   if(c&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},SPECTRUM);return;}
   AutoPreferences.spectrum(this,c);if(AutoPreferences.allowed(this))startAuto();
  });root.addView(spectrum);
  autoStatus=label("",14,0xff9cb9bb);line(root,"自啟動狀態",autoStatus);
  Button resume=new Button(this);resume.setText("立即恢復智慧 EQ");resume.setOnClickListener(v->{
   if(!auto.isChecked())auto.setChecked(true);
   else{AutoPreferences.resume(this);startAuto();}
  });root.addView(resume);
  Button settings=new Button(this);settings.setText("系統 App／電池／背景自啟動設定");settings.setOnClickListener(v->{
   try{startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}
   catch(RuntimeException e){Toast.makeText(this,"請至系統設定手動開啟自啟動",Toast.LENGTH_LONG).show();}
  });root.addView(settings);
  root.addView(label("開機與預設模式皆不使用螢幕共享。頻譜分析需要 Android 音訊權限，可能受 HyperOS 限制；不支援時退回基礎 EQ。可在 App 資訊或安全中心允許背景自啟動。",13,0xff9cb9bb));
  boot=new Switch(this);boot.setText("開機提醒進階雙模型 授權（選配）");boot.setTextColor(0xffe6f2f0);
  boot.setChecked(getSharedPreferences("prefs",MODE_PRIVATE).getBoolean("boot",false));
  boot.setOnCheckedChangeListener((v,c)->{
   getSharedPreferences("prefs",MODE_PRIVATE).edit().putBoolean("boot",c).apply();
   if(c&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY);
  });root.addView(boot);
  start=new Button(this);start.setText("啟動智慧音效（免螢幕共享）");start.setOnClickListener(v->startDefault());root.addView(start);
  advanced=new Button(this);advanced.setText("進階雙模型（會顯示螢幕共享）");advanced.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("進階完整 AI 分析").setMessage("此選配模式使用 Android MediaProjection，因此一定會出現螢幕共享提示。預設頻譜模式不需要此授權。").setNegativeButton("取消",null).setPositiveButton("繼續授權",(d,w)->ask()).show());root.addView(advanced);
  stop=new Button(this);stop.setText("停止並恢復原音");stop.setOnClickListener(v->{AutoPreferences.pause(this);AutoEqService.stop(this);if(AudioService.running)startService(new Intent(this,AudioService.class).setAction(AudioService.STOP));});root.addView(stop);
  root.addView(label("預設使用 Android Visualizer 提供的低解析度 FFT，不錄製麥克風或畫面，不儲存、不傳送音訊。進階雙模型 另需螢幕共享授權。EQ 讀回成功不代表已驗證實際聲路；不搶占已啟用的等化器。",13,0xff9cb9bb));
  root.addView(label("預設引擎：FFT 頻譜平滑＋峰值／RMS 動態衰減＋自適應 DSP；進階選配：YAMNet 521 類＋Silero VAD 語音偵測＋RMS＋FFT。預設不是完整 AI 分類，系統不允許時保留原音或使用基礎 EQ。",13,0xff9cb9bb));
 }
 private void startAuto(){try{AutoEqService.start(this);}catch(RuntimeException e){AutoEqService.status="自啟動受系統限制："+e.getClass().getSimpleName();}}
 private void startDefault(){
  AutoPreferences.startManual(this);
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){spectrum.setChecked(true);AutoPreferences.spectrum(this,true);startAuto();}
  else if(!spectrum.isChecked())spectrum.setChecked(true);
  else requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},SPECTRUM);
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
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
  super.onRequestPermissionsResult(r,p,g);
  boolean granted=g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED;
  if(r==PERM&&granted)consent();
  if(r==SPECTRUM){AutoPreferences.spectrum(this,granted);if(spectrum.isChecked()!=granted)spectrum.setChecked(granted);if(AutoPreferences.allowed(this))startAuto();if(!granted)Toast.makeText(this,"音訊權限未授予，僅使用基礎 EQ",Toast.LENGTH_LONG).show();}
 }
 @Override protected void onActivityResult(int r,int result,Intent data){
  super.onActivityResult(r,result,data);
  if(r==PROJECTION&&result==RESULT_OK&&data!=null){
   Intent i=new Intent(this,AudioService.class).setAction(AudioService.START).putExtra("projection",data).putExtra("global",global.isChecked());
   try{startForegroundService(i);}catch(RuntimeException e){Toast.makeText(this,"服務啟動失敗："+e.getClass().getSimpleName(),Toast.LENGTH_LONG).show();}
  }
 }
 @Override protected void onStart(){super.onStart();if(AutoPreferences.allowed(this)&&!AutoEqService.running)startAuto();main.post(refresh);}
 @Override protected void onStop(){main.removeCallbacks(refresh);super.onStop();}
}
