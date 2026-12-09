/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Set;
import tw.qqmaking.indexcapsule.TickerModule;
import tw.qqmaking.indexcapsule.NetworkTuning;

public final class MainActivity extends Activity {
 private static final int NOTIFY=13,SPECTRUM=14;
 private final Handler main=new Handler(Looper.getMainLooper());
 private TextView capture,mode,effect,levels,autoStatus,bootReport,shortcutCount,tickerStatus,networkStatus;
 private long lastNetworkStatus;
 private LinearLayout shortcutList;
 private Button start,stop;
 private Switch global,auto,spectrum;
 private boolean permissionPending,updatingSpectrum;
 private final Runnable refresh=new Runnable(){public void run(){
  boolean active=AutoEqService.running;
  capture.setText(active?AutoEqService.spectrumStatus:"未啟動");
  mode.setText(AutoEqService.scene);effect.setText(AutoEqService.effectStatus);levels.setText(AutoEqService.levels);
  autoStatus.setText(AutoEqService.status+(BootPrefs.master(MainActivity.this)&&AutoPreferences.enabled(MainActivity.this)&&!AutoPreferences.allowed(MainActivity.this)?"・暫停至下次啟動":""));
  bootReport.setText(BootPrefs.summary(MainActivity.this));
  tickerStatus.setText((TickerModule.running()?"跑馬燈執行中":"跑馬燈未執行")+"\n"+TickerModule.permissions(MainActivity.this));
  long now=SystemClock.elapsedRealtime();if(now-lastNetworkStatus>=2000){networkStatus.setText(NetworkTuning.status(MainActivity.this));lastNetworkStatus=now;}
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
  root.addView(label("V2.3.1・模組化開機任務・免 Root",14,0xff9cb9bb));
  Switch master=new Switch(this);master.setText("開機任務總開關");master.setTextColor(0xffe6f2f0);master.setChecked(BootPrefs.master(this));
  master.setOnCheckedChangeListener((v,c)->{
   BootPrefs.master(this,c);
   if(!AutoPreferences.allowed(this))AutoEqService.stop(this);
   else if(c&&!AutoEqService.running)startAuto();
  });root.addView(master);
  root.addView(label("收到開機事件並解鎖後，依各模組的設定執行。不會強制開啟第三方 App。手動操作不受總開關限制。",13,0xff9cb9bb));
  root.addView(label("模組 01｜開機狀態紀錄",21,0xff65d6ba));
  Switch diagnostics=new Switch(this);diagnostics.setText("開機裝置檢查");diagnostics.setTextColor(0xffe6f2f0);diagnostics.setChecked(BootPrefs.diagnostics(this));
  diagnostics.setOnCheckedChangeListener((v,c)->BootPrefs.diagnostics(this,c));root.addView(diagnostics);
  Switch notice=new Switch(this);notice.setText("開機摘要通知");notice.setTextColor(0xffe6f2f0);notice.setChecked(BootPrefs.notifyBoot(this));
  notice.setOnCheckedChangeListener((v,c)->{BootPrefs.notifyBoot(this,c);if(c)notifyPermission();});root.addView(notice);
  bootReport=label(BootPrefs.summary(this),14,0xff9cb9bb);root.addView(bootReport);
  root.addView(label("模組 02｜常用 App 啟動清單",21,0xff65d6ba));
  Switch shortcuts=new Switch(this);shortcuts.setText("開機準備常用 App 捷徑通知");shortcuts.setTextColor(0xffe6f2f0);shortcuts.setChecked(BootPrefs.shortcuts(this));
  shortcuts.setOnCheckedChangeListener((v,c)->{BootPrefs.shortcuts(this,c);if(c)notifyPermission();});root.addView(shortcuts);
  Button select=new Button(this);select.setText("選擇常用 App");select.setOnClickListener(v->AppShortcuts.select(this,this::renderShortcuts));root.addView(select);
  shortcutCount=label("",13,0xff9cb9bb);root.addView(shortcutCount);
  shortcutList=new LinearLayout(this);shortcutList.setOrientation(LinearLayout.VERTICAL);root.addView(shortcutList);renderShortcuts();
  root.addView(label("捷徑須由你點選才會開啟，並非強制第三方 App 自啟動。",13,0xff9cb9bb));
  root.addView(label("模組 03｜台股／Google 新聞跑馬燈",21,0xff65d6ba));
  Switch tickerBoot=new Switch(this);tickerBoot.setText("台股／新聞跑馬燈：開機自啟動");tickerBoot.setTextColor(0xffe6f2f0);tickerBoot.setChecked(BootPrefs.tickerEnabled(this));
  tickerBoot.setOnCheckedChangeListener((v,c)->{BootPrefs.tickerEnabled(this,c);if(c)notifyPermission();});root.addView(tickerBoot);
  tickerStatus=label("",14,0xff9cb9bb);root.addView(tickerStatus);
  Button tickerSettings=new Button(this);tickerSettings.setText("開啟跑馬燈完整設定（V2.3）");tickerSettings.setOnClickListener(v->startActivity(new Intent(this,tw.qqmaking.indexcapsule.MainActivity.class)));root.addView(tickerSettings);
  Button tickerStop=new Button(this);tickerStop.setText("停止本次桌面跑馬燈");tickerStop.setOnClickListener(v->TickerModule.stop(this));root.addView(tickerStop);
  root.addView(label("保留原版桌面雙跑馬燈及鎖屏新聞：10 條優先、0～16dp 間距、隨機字級、36%～85% 安全區與每分鐘亮屏更新。首次須手動授予浮窗與使用情況存取權；動態鎖屏仍需系統預覽確認。停止本次服務不更改下次開機開關，也不移除已套用的動態桌布。",13,0xff9cb9bb));
  root.addView(label("模組 04｜網路極速模式",21,0xff65d6ba));
  Switch fast=new Switch(this);fast.setText("極速並行查詢（預設開啟）");fast.setTextColor(0xffe6f2f0);fast.setChecked(NetworkTuning.fast());root.addView(fast);
  Switch multi=new Switch(this);multi.setText("使用已連線的次要網路（選配）");multi.setTextColor(0xffe6f2f0);multi.setChecked(NetworkTuning.multi());root.addView(multi);
  Switch metered=new Switch(this);metered.setText("允許額外計量網路（可能增加行動數據費用）");metered.setTextColor(0xffe6f2f0);metered.setChecked(NetworkTuning.metered());root.addView(metered);
  networkStatus=label("",14,0xff9cb9bb);root.addView(networkStatus);
  Runnable updateNetwork=()->{
   multi.setEnabled(fast.isChecked());metered.setEnabled(fast.isChecked()&&multi.isChecked());
   networkStatus.setText(NetworkTuning.status(this));lastNetworkStatus=SystemClock.elapsedRealtime();
  };
  fast.setOnCheckedChangeListener((v,c)->{NetworkTuning.configure(this,"fast",c);updateNetwork.run();});
  multi.setOnCheckedChangeListener((v,c)->{NetworkTuning.configure(this,"multi",c);updateNetwork.run();});
  metered.setOnCheckedChangeListener((v,c)->{
   if(c){new AlertDialog.Builder(this).setTitle("額外計量網路").setMessage("僅允許本 App 在 Android 已提供並允許的次要計量連線傳送行情與新聞請求，可能增加數據費用。").setPositiveButton("允許",(d,w)->{NetworkTuning.configure(this,"metered",true);updateNetwork.run();}).setNegativeButton("取消",(d,w)->metered.setChecked(false)).setOnCancelListener(d->metered.setChecked(false)).show();}
   else{NetworkTuning.configure(this,"metered",false);updateNetwork.run();}
  });updateNetwork.run();
  root.addView(label("設定保留至下次開機；跑馬燈與鎖屏新聞開始更新時生效。四個有界查詢工作執行緒、行情與新聞各自更新、快取與時間戳驗證、HTTPS 有界讀取。只有裝置已連線且 Android 允許時才分配獨立請求至次要網路，不啟動額外數據連線，不取代 VPN，不提高其他 App 或電信商的頻寬。系統估計 Mbps 非實際測速。",13,0xff9cb9bb));
  root.addView(label("模組 05｜多線程檔案下載",21,0xff65d6ba));
  Button downloads=new Button(this);downloads.setText("開始／續傳多線程下載");downloads.setOnClickListener(v->startActivity(new Intent(this,tw.audio.smart.download.DownloadActivity.class)));root.addView(downloads);
  root.addView(label("HTTPS 直接下載連結可貼上或從其他 App 分享；超過 1 MB 且支援安全 HTTP Range 時，自動使用 4～8 條工作線程。支援分段續傳、長度及 SHA-256 驗證、背景通知和單線備援。不攔截其他 App 的下載，也不於開機時強制啟動下載服務。",13,0xff9cb9bb));
  root.addView(label("模組 06｜智慧音效",21,0xff65d6ba));
  root.addView(label("心理聲學 DSP・31 標稱頻段分析・免螢幕共享",14,0xff9cb9bb));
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
  root.addView(label("智慧音效模組只使用 Android Visualizer 頻譜、峰值／RMS 與自適應 DSP，不包含螢幕共享或完整 PCM 神經網路模式。Android 仍需要音訊權限才能取得頻譜；不錄製麥克風、不存檔、不上傳。跑馬燈模組另使用網路取得公開行情及新聞。",13,0xff9cb9bb));
  root.addView(label("31 個標稱頻段分析＋頻譜熵＋局部峰值與遮蔽估算＋等響度概念補償（只衰減）。數位音量不是實際聲壓，非 ISO 226 校準。分析解析度與可控制頻段數視裝置而定。",13,0xff9cb9bb));
  root.addView(label("若 HyperOS 未開放頻譜或全域等化器，退回基礎 EQ 或原音。EQ 參數讀回並非實際聲路驗證。請允許背景自啟動；本版仍可能顯示一般音訊權限或背景服務通知。",13,0xff9cb9bb));
 }
 private void renderShortcuts(){
  Set<String> saved=BootPrefs.apps(this);shortcutCount.setText("已選 "+saved.size()+"/"+AppShortcuts.LIMIT+" 個常用 App");shortcutList.removeAllViews();
  if(saved.isEmpty())return;
  java.util.Map<String,String> labels=new java.util.HashMap<>();
  try{for(AppShortcuts.Entry e:AppShortcuts.available(this))labels.put(e.pkg,e.label);}catch(RuntimeException ignored){}
  for(String pkg:saved){Button button=new Button(this);button.setText("開啟 "+labels.getOrDefault(pkg,pkg));button.setOnClickListener(v->AppShortcuts.launch(this,pkg));shortcutList.addView(button);}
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
 @Override protected void onStart(){super.onStart();if(AutoPreferences.allowed(this)&&!AutoEqService.running)startAuto();renderShortcuts();main.post(refresh);}
 @Override protected void onStop(){main.removeCallbacks(refresh);super.onStop();}
}
