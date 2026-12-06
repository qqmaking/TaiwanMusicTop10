package tw.qqmaking.indexcapsule;
import tw.audio.smart.R;
import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
public final class MainActivity extends Activity {
 SharedPreferences prefs; TextView status,fetchStatus,newsStatus; LinearLayout root; TickerView preview; int pending;
 final Handler ui=new Handler(Looper.getMainLooper());
 final Runnable tick=new Runnable(){public void run(){status.setText((Settings.canDrawOverlays(MainActivity.this)?"浮窗權限已允許":"尚未允許浮窗")+" · "+(HomeGate.allowed(MainActivity.this)?"桌面偵測已允許":"尚未允許桌面偵測")+" · "+(TickerService.active?"執行中":"未啟動"));preview.settings(prefs.getInt("speed",36),prefs.getInt("opacity",92));preview.setQuotes(Market.load(prefs,"t00"),Market.load(prefs,"o00"),prefs.getBoolean("fail_t00",false),prefs.getBoolean("fail_o00",false));fetchStatus.setText("行情狀態："+prefs.getString("fetch_status","尚未查詢"));newsStatus.setText("新聞狀態："+prefs.getString("news_status","尚未查詢"));ui.postDelayed(this,2000);}};
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("ticker",MODE_PRIVATE);ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(0xfff4f7f8);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(22),dp(20),dp(22),dp(20));scroll.addView(root);setContentView(scroll);
 if(Build.VERSION.SDK_INT>=30)scroll.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});
 label("台股浮動指數",26,true);label("上市加權指數 ＋ 上櫃櫃買指數",15,false);status=label("",14,true);
 preview=new TickerView(this);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(36));lp.setMargins(0,dp(16),0,dp(16));root.addView(preview,lp);fetchStatus=label("行情狀態：尚未查詢",13,false);button("立即重新整理行情",v->{if(TickerService.active){startService(new Intent(this,TickerService.class).setAction(TickerService.REFRESH));}else begin();});
 button("啟動浮動膠囊",v->begin());button("返回開機自啟動管理中心（跑馬燈繼續）",v->finish());button("停止桌面跑馬燈",v->{pending=0;prefs.edit().putBoolean("ticker_enabled",false).apply();stopService(new Intent(this,TickerService.class));});
 label("外觀與位置",19,true);Switch rotate=new Switch(this);rotate.setText("桌面未旋轉時，橫放仍自動轉向");rotate.setChecked(prefs.getBoolean("rotate_locked",true));rotate.setOnCheckedChangeListener((v,checked)->prefs.edit().putBoolean("rotate_locked",checked).apply());root.addView(rotate);slider("捲動速度（dp／秒）","speed",12,100,36);slider("直式膠囊寬度（%）","width",55,96,88);slider("橫式膠囊長度（%）","horizontal_width",55,100,100);slider("背景不透明度（%）","opacity",40,100,92);
 button("恢復預設位置",v->prefs.edit().putInt("x",0).putInt("y",2).apply());button("開啟 App 背景與電池設定",v->{try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception e){startActivity(new Intent(Settings.ACTION_SETTINGS));}});
 label("Google 新聞",19,true);Switch newsEnabled=new Switch(this);newsEnabled.setText("桌面下方即時新聞跑馬燈");newsEnabled.setChecked(prefs.getBoolean("news_enabled",true));newsEnabled.setOnCheckedChangeListener((v,checked)->prefs.edit().putBoolean("news_enabled",checked).apply());root.addView(newsEnabled);newsStatus=label("新聞狀態：尚未查詢",13,false);slider("新聞捲動速度（dp／秒）","news_speed",12,100,36);slider("新聞膠囊寬度（%）","news_width",55,100,96);slider("新聞垂直位置（%）","news_y",80,90,86);button("立即重新整理新聞",v->{if(TickerService.active){startService(new Intent(this,TickerService.class).setAction(TickerService.REFRESH_NEWS));}else begin();});button("開啟 Google 新聞",v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://news.google.com/?hl=zh-TW&gl=TW&ceid=TW%3Azh-Hant")));}catch(Exception ignored){}});label("繁體中文台灣版 RSS，按發布時間排序，每分鐘更新，實際發布與聚合延遲由來源決定。桌面新聞僅直式顯示，橫放自動隱藏以避開圖示。",12,false);
 label("鎖定畫面新聞",19,true);Switch lockNews=new Switch(this);lockNews.setText("鎖定畫面新聞跑馬燈");lockNews.setChecked(prefs.getBoolean("lock_news_enabled",true));lockNews.setOnCheckedChangeListener((v,checked)->prefs.edit().putBoolean("lock_news_enabled",checked).apply());root.addView(lockNews);slider("鎖屏新聞條數","lock_count",1,10,10);slider("列間距（dp）","lock_gap",0,16,0);slider("新聞安全區內垂直位置（%）","lock_center",0,100,50);lockFontControls();label("鎖屏相容模式（建議：看不到跑馬燈時使用）",15,true);label("透過系統動態桌布顯示新聞，不遮蓋系統解鎖介面。可先選擇原本桌布的照片，再由系統預覽套用；未選圖片則使用深色背景。若系統只允許桌面與鎖屏一起套用，會改變桌面背景，但解鎖後不顯示鎖屏新聞。",12,false);button("選擇動態鎖屏背景圖片",v->chooseLockPhoto());button("預覽／套用動態新聞鎖屏",v->previewLockWallpaper());button("動態鎖屏恢復深色背景",v->{WallpaperBackdrop.file(this).delete();prefs.edit().putLong("lock_wallpaper_photo",System.currentTimeMillis()).apply();Toast.makeText(this,"已恢復深色背景",Toast.LENGTH_SHORT).show();});
 Switch fallback=new Switch(this);fallback.setText("鎖屏浮窗受阻時改用靜音新聞通知");fallback.setChecked(prefs.getBoolean("lock_news_notification",false));fallback.setOnCheckedChangeListener((v,checked)->{prefs.edit().putBoolean("lock_news_notification",checked).apply();if(checked&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},23);});root.addView(fallback);
 button("開啟 App 權限設定",v->{try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception e){startActivity(new Intent(Settings.ACTION_SETTINGS));}});
 label("鎖屏亮屏時，新聞限制在螢幕高度 36%～85% 的中下區域，避開目前 HyperOS 時鐘、日期、天氣與指紋區；在安全區內集中置中。各列預設採隨機字級，按各自的實際文字高度排列，下一列自動下移，不互相重疊。優先保留字級與條數，空間不足時先將列間距縮至 0，再等比例縮字，極小畫面才減少末列。一般浮窗模式不更換桌布、不接管解鎖；動態桌布模式須經系統預覽確認套用。若 HyperOS 支援，請在其他權限開啟在鎖定螢幕上顯示。一般浮窗可能被系統鎖屏阻擋；通知備援不是動畫，顯示行數由系統決定。",12,false);
 label("操作說明",19,true);label("原桌面雙膠囊僅在預設桌面顯示；離開桌面自動隱藏，返回桌面恢復。鎖定畫面另有獨立新聞設定。行情與新聞每 60 秒查詢一次（亮屏期間），螢幕關閉時暫停，亮屏後恢復。關閉設定頁或移除最近使用的 App 不會主動停止跑馬燈；點選停止桌面跑馬燈才會結束服務。系統強制停止或 HyperOS 清理背景程序時可能需要重新啟動。使用情況存取權僅在本機判斷目前前景活動，不傳送 App 使用紀錄。直式可小幅調整，橫式固定上方置中。如果桌面鎖定直式，橫放時跑馬燈會轉到手機實際上方窄邊；橫式預設使用最大安全長度，保留狀態列及導覽列間距，邊緣膠囊採窄版且觸控穿透。若自訂小工具延伸到邊緣，可縮短橫式膠囊。HyperOS 如限制背景服務，請將此 App 電池管理設為不受限制。",14,false);label("資料來源：證交所 MIS 即時行情；TWSE 與 TPEx 官方收盤資料備援。收盤資料明確標示，不當作即時行情。",12,false);
 }
 TextView label(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(0xff183741);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,dp(8),0,dp(4));root.addView(t);return t;}
 void button(String s,View.OnClickListener l){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setOnClickListener(l);root.addView(b,new LinearLayout.LayoutParams(-1,-2));}
 void slider(String title,String key,int min,int max,int def){TextView l=label(title+"："+prefs.getInt(key,def),14,false);SeekBar s=new SeekBar(this);s.setMax(max-min);s.setProgress(prefs.getInt(key,def)-min);root.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar bar,int p,boolean from){int n=p+min;l.setText(title+"："+n);if(from)prefs.edit().putInt(key,n).apply();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});}
 void lockFontControls(){
 label("鎖屏字體模式",15,true);
 Switch random=new Switch(this);random.setText("每排隨機字體大小（每次新聞更新重新分配）");random.setChecked(prefs.getBoolean("lock_font_random",true));root.addView(random);
 LinearLayout outer=root;LinearLayout randomPanel=new LinearLayout(this),manualPanel=new LinearLayout(this);randomPanel.setOrientation(1);manualPanel.setOrientation(1);outer.addView(randomPanel);outer.addView(manualPanel);
 root=randomPanel;
 TextView range=label("",14,false);
 SeekBar min=new SeekBar(this),max=new SeekBar(this);
 label("隨機最小字級",14,false);min.setMax(20);root.addView(min);
 label("隨機最大字級",14,false);max.setMax(20);root.addView(max);
 int lo=LockRandomFonts.limit(prefs.getInt("lock_font_random_min",10)),hi=LockRandomFonts.limit(prefs.getInt("lock_font_random_max",30));
 min.setProgress(Math.min(lo,hi)-10);max.setProgress(Math.max(lo,hi)-10);
 Runnable rangeText=()->range.setText("隨機範圍："+(10+min.getProgress())+"～"+(10+max.getProgress())+" sp");
 SeekBar.OnSeekBarChangeListener listener=new SeekBar.OnSeekBarChangeListener(){
  public void onProgressChanged(SeekBar bar,int progress,boolean from){
   if(!from)return;
   if(bar==min&&min.getProgress()>max.getProgress())max.setProgress(min.getProgress());
   if(bar==max&&max.getProgress()<min.getProgress())min.setProgress(max.getProgress());
   prefs.edit().putInt("lock_font_random_min",10+min.getProgress()).putInt("lock_font_random_max",10+max.getProgress()).apply();rangeText.run();
  }
  public void onStartTrackingTouch(SeekBar bar){}
  public void onStopTrackingTouch(SeekBar bar){}
 };
 min.setOnSeekBarChangeListener(listener);max.setOnSeekBarChangeListener(listener);rangeText.run();
 button("恢復隨機字級範圍",v->{min.setProgress(0);max.setProgress(20);prefs.edit().putInt("lock_font_random_min",10).putInt("lock_font_random_max",30).apply();rangeText.run();});
 label("每次成功取得新聞後重新抽取各排字級，播放期間保持不變；空間不足時仍會自動調整，避免重疊。",12,false);
 root=manualPanel;manualLockFontControls();root=outer;
 Runnable show=()->{randomPanel.setVisibility(random.isChecked()?View.VISIBLE:View.GONE);manualPanel.setVisibility(random.isChecked()?View.GONE:View.VISIBLE);};
 random.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("lock_font_random",on).apply();show.run();});show.run();
 }
 void manualLockFontControls(){
 label("鎖屏字體：全部或單排調整（10–30sp）",15,true);
 Spinner rowSelect=new Spinner(this);String[] choices=new String[11];choices[0]="全部新聞列";for(int i=1;i<=10;i++)choices[i]="第 "+i+" 排";
 ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,choices);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);rowSelect.setAdapter(adapter);root.addView(rowSelect,new LinearLayout.LayoutParams(-1,-2));
 TextView value=label("字體大小",14,false);SeekBar font=new SeekBar(this);font.setMax(20);root.addView(font,new LinearLayout.LayoutParams(-1,-2));
 Runnable sync=()->{int row=Math.max(0,rowSelect.getSelectedItemPosition());int all=prefs.getInt("lock_font_all",14),size=row==0?all:prefs.getInt("lock_font_"+row,all);font.setProgress(LockNewsGeometry.clamp(size,10,30)-10);value.setText((row==0?"全部基準（調整會套用全部列）":"第 "+row+" 排")+"："+size+" sp");};
 rowSelect.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int i,long id){sync.run();}public void onNothingSelected(AdapterView<?> p){}});
 font.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar bar,int progress,boolean from){if(!from)return;int row=Math.max(0,rowSelect.getSelectedItemPosition()),size=10+progress;SharedPreferences.Editor edit=prefs.edit();if(row==0){edit.putInt("lock_font_all",size);for(int i=1;i<=10;i++)edit.remove("lock_font_"+i);}else edit.putInt("lock_font_"+row,size);edit.apply();value.setText((row==0?"全部新聞列":"第 "+row+" 排")+"："+size+" sp");}public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}});
 sync.run();
 button("恢復鎖屏字級預設",v->{SharedPreferences.Editor edit=prefs.edit().putInt("lock_font_all",14);for(int i=1;i<=10;i++)edit.remove("lock_font_"+i);edit.apply();sync.run();});
 }
 void chooseLockPhoto(){try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,82);}catch(Exception e){Toast.makeText(this,"找不到圖片選擇器",Toast.LENGTH_LONG).show();}}
 void previewLockWallpaper(){try{Intent i=new Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);i.putExtra(android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,new ComponentName(this,LockNewsWallpaper.class));startActivity(i);}catch(Exception e){try{startActivity(new Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));}catch(Exception ignored){Toast.makeText(this,"系統未提供動態桌布選擇器，請使用原浮窗或新聞通知",Toast.LENGTH_LONG).show();}}}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=82||result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();Toast.makeText(this,"正在處理背景圖片",Toast.LENGTH_SHORT).show();new Thread(()->{try{WallpaperBackdrop.importPhoto(getApplicationContext(),uri);prefs.edit().putLong("lock_wallpaper_photo",System.currentTimeMillis()).apply();runOnUiThread(()->Toast.makeText(this,"圖片已匯入，請預覽並套用動態新聞鎖屏",Toast.LENGTH_LONG).show());}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"圖片匯入失敗",Toast.LENGTH_LONG).show());}},"wallpaper-photo").start();}
 void begin(){if(!Settings.canDrawOverlays(this)){pending=1;try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}catch(Exception e){pending=0;Toast.makeText(this,"請允許浮動視窗權限",Toast.LENGTH_LONG).show();}return;}if(!HomeGate.allowed(this)){pending=2;Toast.makeText(this,"請允許開機自啟動 App 的使用情況存取權，才能僅在桌面顯示",Toast.LENGTH_LONG).show();try{startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}catch(Exception e){pending=0;Toast.makeText(this,"請從系統設定手動允許使用情況存取權",Toast.LENGTH_LONG).show();}return;}startTicker();}
 void startTicker(){try{startForegroundService(new Intent(this,TickerService.class));}catch(RuntimeException e){Toast.makeText(this,"浮窗啟動失敗",Toast.LENGTH_LONG).show();return;}if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},22);}
 @Override protected void onResume(){super.onResume();ui.removeCallbacks(tick);ui.post(tick);preview.setRunning(true);if(!TickerService.active&&prefs.getBoolean("ticker_enabled",false)&&Settings.canDrawOverlays(this)&&HomeGate.allowed(this))startTicker();if(pending!=0){int previous=pending;pending=0;if((previous==1&&Settings.canDrawOverlays(this))||(previous==2&&HomeGate.allowed(this)))begin();}}
 @Override protected void onPause(){super.onPause();ui.removeCallbacks(tick);preview.setRunning(false);}
}