package tw.music.top10;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.text.SimpleDateFormat;

public final class MainActivity extends Activity {
 private final ExecutorService worker=Executors.newSingleThreadExecutor();private LinearLayout list;private TextView status,sub;private Button refresh,play,tabA,tabB;private String source=ChartParser.SOURCE;private ChartParser.Chart chart;private boolean loading=false;private long request=0;
 @Override public void onCreate(Bundle saved){super.onCreate(saved);getWindow().setStatusBarColor(Ui.BG);getWindow().setNavigationBarColor(Ui.BG);ChartJob.schedule(this);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Ui.BG);setContentView(root);Ui.insets(root);
  LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.VERTICAL);head.setPadding(dp(20),dp(18),dp(20),dp(12));root.addView(head);
  head.addView(Ui.text(this,"TAIWAN  /  DAILY CHART",12,Ui.ACCENT,true));head.addView(Ui.text(this,"台灣音樂 TOP 10",30,Ui.TEXT,true));sub=Ui.text(this,"每日更新 · 背景音訊",13,Ui.MUTED,false);head.addView(sub);
  LinearLayout tabs=new LinearLayout(this);tabA=Ui.button(this,"每日熱播",true);tabB=Ui.button(this,"發燒音樂",false);addEqual(tabs,tabA);addEqual(tabs,tabB);head.addView(tabs);tabA.setOnClickListener(v->switchSource(ChartParser.SOURCE));tabB.setOnClickListener(v->switchSource(ChartParser.TRENDING));
  status=Ui.text(this,"正在讀取榜單",13,Ui.MUTED,false);status.setPadding(0,dp(12),0,dp(7));head.addView(status);
  LinearLayout actions=new LinearLayout(this);play=Ui.button(this,"▶ 背景播放榜單",true);refresh=Ui.button(this,"重新整理",false);addEqual(actions,play);addEqual(actions,refresh);head.addView(actions);TextView hint=Ui.text(this,"內附 NewPipe 安裝包，首次確認安裝並設定背景播放器。無需另行下載。",12,Ui.MUTED,false);hint.setPadding(0,dp(4),0,dp(8));head.addView(hint);play.setOnClickListener(v->queue(0));refresh.setOnClickListener(v->load(true));Button setup=Ui.button(this,Ui.installed(this)?"背景播放設定":"安裝內建播放器",false);head.addView(setup);setup.setOnClickListener(v->Ui.setup(this));
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(16),0,dp(16),dp(16));scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  TextView foot=Ui.text(this,"榜單來源：Chartex 轉載 YouTube Charts · 長按複製網址",12,Ui.MUTED,false);foot.setPadding(dp(20),dp(12),dp(20),dp(12));root.addView(foot);foot.setOnLongClickListener(v->{Ui.copy(this,source);return true;});
  load(false);
  if(!Ui.installed(this)&&!getPreferences(MODE_PRIVATE).getBoolean("bundle_prompt_shown",false)){getPreferences(MODE_PRIVATE).edit().putBoolean("bundle_prompt_shown",true).apply();root.post(()->{if(!isFinishing()&&!isDestroyed())BundledInstaller.prompt(this);});}
 }
 int dp(int n){return Ui.dp(this,n);}void addEqual(LinearLayout row,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(3),dp(5),dp(3),dp(4));row.addView(v,p);}
 private void switchSource(String src){if(src.equals(source))return;source=src;tabA.setBackground(Ui.rounded(src.equals(ChartParser.SOURCE)?Ui.ACCENT:Ui.CARD,dp(12)));tabA.setTextColor(src.equals(ChartParser.SOURCE)?Ui.BG:Ui.TEXT);tabB.setBackground(Ui.rounded(src.equals(ChartParser.TRENDING)?Ui.ACCENT:Ui.CARD,dp(12)));tabB.setTextColor(src.equals(ChartParser.TRENDING)?Ui.BG:Ui.TEXT);load(false);}
 private void load(boolean force){final long id=++request;final String src=source;chart=ChartRepository.cached(this,src);render();if(!force&&chart!=null&&System.currentTimeMillis()-chart.fetchedAt<6*3600_000L){loading=false;refresh.setEnabled(true);return;}loading=true;refresh.setEnabled(false);status.setText(chart==null?"更新中…":"更新中 · 保留上次榜單");worker.submit(()->{ChartParser.Chart next=null;String err="";try{next=ChartRepository.refresh(getApplicationContext(),src);}catch(Exception e){err=e.getClass().getSimpleName();}final ChartParser.Chart result=next;final String failure=err;runOnUiThread(()->{if(isDestroyed()||request!=id)return;loading=false;refresh.setEnabled(true);if(result!=null){chart=result;render();}else{render();status.setText(chart==null?"目前無法取得榜單，請重新整理或查看官方榜單。":"更新失敗（保留 "+chart.date+" 榜單） · "+failure);}});});}
 private void render(){list.removeAllViews();sub.setText(ChartRepository.label(source));if(chart==null){status.setText("尚無有效榜單");play.setEnabled(false);TextView empty=Ui.text(this,"等待第一次成功更新。無資料時不會顯示虛構排名。",15,Ui.MUTED,false);empty.setPadding(dp(8),dp(30),dp(8),dp(12));list.addView(empty);Button official=Ui.button(this,"複製 YouTube 官方榜單網址",false);official.setOnClickListener(v->Ui.copy(this,"https://charts.youtube.com/"));list.addView(official);return;}
  int known=0;for(ChartParser.Song s:chart.songs)if(ChartParser.validId(s.videoId))known++;play.setEnabled(known>0);play.setText("▶ 背景播放 "+known+" 首");SimpleDateFormat f=new SimpleDateFormat("MM/dd HH:mm",Locale.TAIWAN);f.setTimeZone(TimeZone.getTimeZone("Asia/Taipei"));long age=java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(chart.date),java.time.LocalDate.now(java.time.ZoneId.of("Asia/Taipei")));status.setText((age>2?"來源延遲 "+age+" 天 · ":"")+"榜單日期 "+chart.date+"  ·  取得 "+f.format(new Date(chart.fetchedAt))+"\n可直接播放 "+known+" / 10；其餘需搜尋");
  for(int i=0;i<chart.songs.size();i++){ChartParser.Song s=chart.songs.get(i);LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(14),dp(12),dp(12),dp(12));row.setBackground(Ui.rounded(Ui.CARD,dp(15)));LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(8);list.addView(row,rp);
   TextView rank=Ui.text(this,String.format(Locale.ROOT,"%02d",s.rank),24,s.rank<=3?Ui.ACCENT:Ui.MUTED,true);rank.setGravity(Gravity.CENTER);row.addView(rank,new LinearLayout.LayoutParams(dp(44),-2));LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);info.setPadding(dp(9),0,dp(8),0);row.addView(info,new LinearLayout.LayoutParams(0,-2,1));info.addView(Ui.text(this,s.title,16,Ui.TEXT,true));String details=s.artist+(s.views.isEmpty()?"":"  ·  "+s.views)+(s.change.isEmpty()?"":"  ·  "+s.change);if(!details.trim().isEmpty())info.addView(Ui.text(this,details,12,Ui.MUTED,false));boolean direct=ChartParser.validId(s.videoId);Button b=Ui.button(this,direct?"▶":"搜尋",false);row.addView(b,new LinearLayout.LayoutParams(dp(62),dp(44)));b.setOnClickListener(v->{if(direct)Ui.background(this,s.videoId);else search(s);});row.setOnClickListener(v->{if(direct)Ui.background(this,s.videoId);else search(s);});
  }
 }
 private void search(ChartParser.Song s){Ui.search(this,s.title+" "+s.artist);}
 private boolean preparingQueue;
 private void queue(int start){
  if(chart==null||preparingQueue)return;ArrayList<String> ids=new ArrayList<>();for(int i=start;i<chart.songs.size();i++){ChartParser.Song s=chart.songs.get(i);if(ChartParser.validId(s.videoId)&&!ids.contains(s.videoId))ids.add(s.videoId);}
  if(ids.isEmpty())return;if(!Ui.installed(this)){Ui.setup(this);return;}if(ids.size()==1){Ui.background(this,ids.get(0));return;}
  preparingQueue=true;play.setEnabled(false);play.setText("準備播放清單…");worker.submit(()->{String id=PlaylistResolver.resolve(ids);runOnUiThread(()->{if(isDestroyed())return;preparingQueue=false;render();if(!id.isEmpty()){Ui.playlist(this,id);return;}new android.app.AlertDialog.Builder(this).setTitle("暫時無法取得連播清單").setMessage("可先播放第一首或複製全部歌曲網址，不會開啟瀏覽器。").setPositiveButton("播放第一首",(d,w)->Ui.background(this,ids.get(0))).setNeutralButton("複製連結",(d,w)->{ArrayList<String> links=new ArrayList<>();for(String v:ids)links.add("https://www.youtube.com/watch?v="+v);Ui.copy(this,String.join("\n",links));}).setNegativeButton("取消",null).show();});});
 }
 @Override protected void onResume(){super.onResume();if(!loading){ChartParser.Chart latest=ChartRepository.cached(this,source);if(latest!=null&&(chart==null||latest.fetchedAt>chart.fetchedAt)){chart=latest;render();}}}
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);BundledInstaller.onResult(this,requestCode);}
 @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
