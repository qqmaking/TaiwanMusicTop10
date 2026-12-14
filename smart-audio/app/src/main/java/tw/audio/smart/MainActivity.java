/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import tw.audio.smart.network.NetworkTuning;
import tw.audio.smart.network.WifiRescueService;

public final class MainActivity extends Activity {
 private static final int NOTIFY=13,SPECTRUM=14;
 private final Handler main=new Handler(Looper.getMainLooper());
 private TextView capture,mode,effect,levels,autoStatus,networkStatus;
 private Button networkTest;
 private long lastNetworkStatus;
 private Button start,stop;
 private Switch global,auto,spectrum;
 private boolean permissionPending,updatingSpectrum;
 private final Runnable refresh=new Runnable(){public void run(){
  boolean active=AutoEqService.running;
  capture.setText(active?AutoEqService.spectrumStatus:"未啟動");
  mode.setText(AutoEqService.scene);effect.setText(AutoEqService.effectStatus);levels.setText(AutoEqService.levels);
  autoStatus.setText(AutoEqService.status+(BootPrefs.master(MainActivity.this)&&AutoPreferences.enabled(MainActivity.this)&&!AutoPreferences.allowed(MainActivity.this)?"・暫停至下次啟動":""));
  long now=SystemClock.elapsedRealtime();if(now-lastNetworkStatus>=2000){networkStatus.setText(NetworkTuning.status(MainActivity.this)+"\n智慧急救："+WifiRescueService.status(MainActivity.this));lastNetworkStatus=now;}
  networkTest.setEnabled(!NetworkTuning.testing());
  start.setEnabled(!permissionPending);stop.setEnabled(active||AutoPreferences.allowed(MainActivity.this));spectrum.setEnabled(!permissionPending);
  main.postDelayed(this,500);
 }};
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 private TextView label(String text,int size,int color){TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(6),0,dp(6));return v;}
 private void line(LinearLayout root,String heading,TextView value){root.addView(label(heading,12,0xff65d6ba));root.addView(value);}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  AutoPreferences.prefs(this).edit().remove("boot").apply();
  NetworkTuning.init(this);
  if(Build.VERSION.SDK_INT>=35){getWindow().setStatusBarColor(0xff101820);getWindow().setNavigationBarColor(0xff101820);}
  ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);
  root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff101820);root.setPadding(dp(22),dp(22),dp(22),dp(24));scroll.addView(root);
  scroll.setOnApplyWindowInsetsListener((v,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets x=insets.getInsets(WindowInsets.Type.systemBars());v.setPadding(x.left,x.top,x.right,x.bottom);}return insets;});
  setContentView(scroll);
  root.addView(label("開機自啟動管理中心",27,0xffe6f2f0));
  root.addView(label("V3.2.0・Wi-Fi 智慧急救・免 Root",14,0xff9cb9bb));
  Switch master=new Switch(this);master.setText("開機任務總開關");master.setTextColor(0xffe6f2f0);master.setChecked(BootPrefs.master(this));
  master.setOnCheckedChangeListener((v,c)->{
   BootPrefs.master(this,c);WifiRescueService.sync(this);
   if(!AutoPreferences.allowed(this))AutoEqService.stop(this);
   else if(c&&!AutoEqService.running)startAuto();
  });root.addView(master);
  root.addView(label("開機解鎖後依設定啟動智慧音效及 Wi-Fi 智慧急救；手動音效不受總開關限制。",13,0xff9cb9bb));
  root.addView(label("模組 04｜網路極速模式",21,0xff65d6ba));
  Switch fast=new Switch(this);fast.setText("極速並行連線測試（預設開啟）");fast.setTextColor(0xffe6f2f0);fast.setChecked(NetworkTuning.fast());root.addView(fast);
  Switch multi=new Switch(this);multi.setText("使用已連線的次要網路（選配）");multi.setTextColor(0xffe6f2f0);multi.setChecked(NetworkTuning.multi());root.addView(multi);
  Switch metered=new Switch(this);metered.setText("允許額外計量網路（可能增加行動數據費用）");metered.setTextColor(0xffe6f2f0);metered.setChecked(NetworkTuning.metered());root.addView(metered);
  Switch rescue=new Switch(this);rescue.setText("Wi-Fi 驚嘆號智慧急救／開機自啟動");rescue.setTextColor(0xffe6f2f0);rescue.setChecked(WifiRescueService.enabled(this));
  rescue.setOnCheckedChangeListener((v,c)->{
   WifiRescueService.enabled(this,c);WifiRescueService.sync(this);
   if(c)notifyPermission();
  });root.addView(rescue);
  root.addView(label("開啟後背景監測 Wi-Fi 未通過系統網路驗證。異常持續 5 秒才短暫請求低延遲模式及在原 Wi-Fi 執行 HTTPS 204 檢測；恢復穩定 30 秒、單次 60 秒上限或條件不符即釋放。每次異常最多三輪，間隔冷卻。正常時被動監測。弱訊號避免鎖定影響漫遊，不強制切換行動網路或修改 DNS。Android 16 低延遲鎖受前景、亮屏與硬體限制，不提高天線靈敏度。",13,0xff9cb9bb));
  networkTest=new Button(this);networkTest.setText("測試網路連線");networkTest.setOnClickListener(v->{NetworkTuning.test(this);networkTest.setEnabled(false);});root.addView(networkTest);
  networkStatus=label("",14,0xff9cb9bb);root.addView(networkStatus);
  Runnable updateNetwork=()->{
   multi.setEnabled(fast.isChecked());metered.setEnabled(fast.isChecked()&&multi.isChecked());
   networkStatus.setText(NetworkTuning.status(this)+"\n智慧急救："+WifiRescueService.status(this));lastNetworkStatus=SystemClock.elapsedRealtime();
  };
  fast.setOnCheckedChangeListener((v,c)->{NetworkTuning.configure(this,"fast",c);updateNetwork.run();});
  multi.setOnCheckedChangeListener((v,c)->{NetworkTuning.configure(this,"multi",c);updateNetwork.run();});
  metered.setOnCheckedChangeListener((v,c)->{
   if(c){new AlertDialog.Builder(this).setTitle("額外計量網路").setMessage("僅允許本 App 在 Android 已提供並允許的次要計量連線執行手動連線測試，可能增加數據費用。").setPositiveButton("允許",(d,w)->{NetworkTuning.configure(this,"metered",true);updateNetwork.run();}).setNegativeButton("取消",(d,w)->metered.setChecked(false)).setOnCancelListener(d->metered.setChecked(false)).show();}
   else{NetworkTuning.configure(this,"metered",false);updateNetwork.run();}
  });updateNetwork.run();
  root.addView(label("保留原網路選路與並行引擎，設定重開機後沿用。手動測試或啟用智慧急救後的異常檢測才向 Google 與 gstatic 的 HTTPS 204 端點發送請求；顯示實際 HTTP 回應耗時與系統估計頻寬，不是實測下載速度。只在 Android 已提供且允許時使用次要連線，不影響其他 App、VPN 或電信商頻寬。",13,0xff9cb9bb));
  root.addView(label("模組 06｜智慧音效",21,0xff65d6ba));
  root.addView(label("專業喇叭調校・心理聲學 DSP・31 標稱頻段分析",14,0xff9cb9bb));
  root.addView(label("喇叭類型／調校強度",15,0xffe6f2f0));
  Spinner profile=new Spinner(this);
  ArrayAdapter<String> profileAdapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,SpeakerPolicy.LABELS);
  profile.setAdapter(profileAdapter);
  profile.setSelection(SpeakerPolicy.valid(AutoPreferences.prefs(this).getInt("speaker_profile",0)));
  profile.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   public void onItemSelected(AdapterView<?> parent,View view,int position,long id){
    AutoPreferences.prefs(MainActivity.this).edit().putInt("speaker_profile",position).apply();
   }
   public void onNothingSelected(AdapterView<?> parent){}
  });root.addView(profile);
  TextView strengthText=label("",13,0xff9cb9bb);root.addView(strengthText);
  SeekBar strength=new SeekBar(this);strength.setMax(100);
  int amount=SpeakerPolicy.strength(AutoPreferences.prefs(this).getInt("speaker_strength",100));
  strength.setProgress(amount);strengthText.setText("喇叭調校強度："+amount+"%");
  strength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar bar,int value,boolean fromUser){
    strengthText.setText("喇叭調校強度："+value+"%");
    if(fromUser)AutoPreferences.prefs(MainActivity.this).edit().putInt("speaker_strength",value).apply();
   }
   public void onStartTrackingTouch(SeekBar b){}
   public void onStopTrackingTouch(SeekBar b){}
  });root.addView(strength);
  root.addView(label("自動模式僅在沒有偵測到外接媒體裝置時使用手機喇叭曲線；外接聲路不明時保留原智慧 EQ。手選模式會套用至所有受控工作階段，換裝置請切回自動。調校僅衰減，不是實測校正、分音器或硬體保護。",13,0xff9cb9bb));
  capture=label("",16,0xffe6f2f0);mode=label("",25,0xff65d6ba);effect=label("",16,0xffe6f2f0);levels=label("",13,0xff9cb9bb);
  line(root,"頻譜分析狀態",capture);line(root,"自動情境",mode);line(root,"EQ 實際控制狀態",effect);line(root,"音訊分析",levels);
  global=new Switch(this);global.setText("嘗試全域 EQ（實驗性）");global.setTextColor(0xffe6f2f0);
  global.setChecked(AutoPreferences.prefs(this).getBoolean(AutoPreferences.GLOBAL,getPreferences(MODE_PRIVATE).getBoolean("global",false)));
  global.setOnCheckedChangeListener((v,c)->{AutoPreferences.prefs(this).edit().putBoolean(AutoPreferences.GLOBAL,c).apply();if(AutoPreferences.allowed(this))startAuto();});
  root.addView(global);
  auto=new Switch(this);auto.setText("智慧音效：開機自啟動");auto.setTextColor(0xffe6f2f0);
  auto.setChecked(AutoPreferences.enabled(this));
  auto.setOnCheckedChangeListener((v,c)->{
   AutoPreferences.configure(this,c,global.isChecked());
   if(c&&AutoPreferences.allowed(this)){startAuto();notifyPermission();}
   else if(!AutoPreferences.allowed(this))AutoEqService.stop(this);
  });root.addView(auto);
  spectrum=new Switch(this);spectrum.setText("自適應頻譜分析");spectrum.setTextColor(0xffe6f2f0);
  spectrum.setChecked(AutoPreferences.spectrum(this)&&hasAudioPermission());
  spectrum.setOnCheckedChangeListener((v,c)->{
   if(updatingSpectrum)return;
   if(c&&!hasAudioPermission()){requestSpectrum();return;}
   AutoPreferences.spectrum(this,c);if(AutoPreferences.allowed(this))startAuto();
  });root.addView(spectrum);
  autoStatus=label("",14,0xff9cb9bb);line(root,"背景服務狀態",autoStatus);
  start=new Button(this);start.setText("啟動智慧音效");start.setOnClickListener(v->startDefault());root.addView(start);
  stop=new Button(this);stop.setText("停止並恢復原音");stop.setOnClickListener(v->{AutoPreferences.pause(this);AutoEqService.stop(this);});root.addView(stop);
  Button settings=new Button(this);settings.setText("系統 App／電池／背景自啟動設定");settings.setOnClickListener(v->{
   try{startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}
   catch(RuntimeException e){Toast.makeText(this,"請至系統設定手動開啟自啟動",Toast.LENGTH_LONG).show();}
  });root.addView(settings);
  root.addView(label("智慧音效模組只使用 Android Visualizer 頻譜、峰值／RMS 與自適應 DSP，不包含螢幕共享或完整 PCM 神經網路模式。Android 仍需要音訊權限才能取得頻譜；不錄製麥克風、不存檔、不上傳。",13,0xff9cb9bb));
  root.addView(label("31 個標稱頻段分析＋頻譜熵＋局部峰值與遮蔽估算＋等響度概念補償（只衰減）。數位音量不是實際聲壓，非 ISO 226 校準。分析解析度與可控制頻段數視裝置而定。",13,0xff9cb9bb));
  root.addView(label("若 HyperOS 未開放頻譜或全域等化器，退回基礎 EQ 或原音。EQ 參數讀回並非實際聲路驗證。請允許背景自啟動；本版仍可能顯示一般音訊權限或背景服務通知。",13,0xff9cb9bb));
 }
 private boolean hasAudioPermission(){return checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;}
 private void notifyPermission(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY);}
 private void startAuto(){try{AutoEqService.start(this);}catch(RuntimeException e){AutoEqService.status="自啟動受系統限制："+e.getClass().getSimpleName();}}
 private void requestSpectrum(){
  if(permissionPending)return;
  permissionPending=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},SPECTRUM);
 }
 private void startDefault(){
  AutoPreferences.startManual(this);
  if(hasAudioPermission()){
   updatingSpectrum=true;spectrum.setChecked(true);updatingSpectrum=false;
   AutoPreferences.spectrum(this,true);startAuto();notifyPermission();
  }else requestSpectrum();
 }
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
  super.onRequestPermissionsResult(r,p,g);
  if(r!=SPECTRUM)return;
  permissionPending=false;boolean granted=g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED;
  AutoPreferences.spectrum(this,granted);updatingSpectrum=true;spectrum.setChecked(granted);updatingSpectrum=false;
  if(AutoPreferences.allowed(this)){startAuto();notifyPermission();}
  if(!granted)Toast.makeText(this,"音訊權限未授予，僅使用基礎 EQ",Toast.LENGTH_LONG).show();
 }
 @Override protected void onStart(){super.onStart();WifiRescueService.sync(this);if(AutoPreferences.allowed(this)&&!AutoEqService.running)startAuto();main.post(refresh);}
 @Override protected void onStop(){main.removeCallbacks(refresh);super.onStop();}
}
