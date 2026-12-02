/*
 * Taiwan Music Top 10 integration. SPDX-License-Identifier: GPL-3.0-or-later
 * Modified distribution based on NewPipe v0.29.3; not an official NewPipe product.
 */
package tw.music.top10;

import android.Manifest;
import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.*;
import android.widget.*;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.player.playqueue.SinglePlayQueue;
import org.schabi.newpipe.util.NavigationHelper;
import java.util.*;
import java.util.concurrent.*;

public final class IntegratedChartActivity extends Activity {
    private static final int NOTIFICATION_PERMISSION = 901;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private String source=ChartParser.SOURCE;
    private ChartParser.Chart chart;
    private TextView status,nowPlaying;
    private LinearLayout list;
    private Button play,refresh,tabA,tabB;
    private long request;
    private boolean loading;
    private ArrayList<StreamInfoItem> pendingQueue;
    private int pendingIndex;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        ChartJob.schedule(this);
        getWindow().setStatusBarColor(Ui.BG);getWindow().setNavigationBarColor(Ui.BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);setContentView(root);Ui.insets(root);
        LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(20),dp(16),dp(20),dp(8));root.addView(head);
        head.addView(Ui.text(this,"TAIWAN / DAILY CHART",12,Ui.ACCENT,true));
        head.addView(Ui.text(this,"台灣音樂 TOP 10",29,Ui.TEXT,true));
        head.addView(Ui.text(this,"一個 App · 內建背景音訊",13,Ui.MUTED,false));
        LinearLayout tabs=new LinearLayout(this);
        tabA=Ui.button(this,"每日熱播",true);tabB=Ui.button(this,"發燒音樂",false);
        equal(tabs,tabA);equal(tabs,tabB);head.addView(tabs);
        tabA.setOnClickListener(v->switchSource(ChartParser.SOURCE));
        tabB.setOnClickListener(v->switchSource(ChartParser.TRENDING));
        status=Ui.text(this,"讀取榜單",13,Ui.MUTED,false);head.addView(status);
        LinearLayout controls=new LinearLayout(this);
        play=Ui.button(this,"▶ 播放榜單",true);refresh=Ui.button(this,"更新榜單",false);
        equal(controls,play);equal(controls,refresh);head.addView(controls);
        play.setOnClickListener(v->startQueue(0));refresh.setOnClickListener(v->load(true));
        ScrollView scroller=new ScrollView(this);list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(16),0,dp(16),0);
        scroller.addView(list);root.addView(scroller,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout bottom=new LinearLayout(this);bottom.setOrientation(LinearLayout.VERTICAL);bottom.setPadding(dp(16),dp(6),dp(16),dp(9));
        nowPlaying=Ui.text(this,"背景播放器：音樂播放後可由通知列控制",12,Ui.MUTED,false);bottom.addView(nowPlaying);
        LinearLayout more=new LinearLayout(this);
        Button queue=Ui.button(this,"播放佇列",false),search=Ui.button(this,"搜尋音樂",false);
        equal(more,queue);equal(more,search);bottom.addView(more);
        queue.setOnClickListener(v->NavigationHelper.openPlayQueue(this));
        search.setOnClickListener(v->NavigationHelper.openSearch(this,ServiceList.YouTube.getServiceId(),""));
        TextView credits=Ui.text(this,"Chartex / YouTube Charts · 播放引擎源自 NewPipe (GPLv3)",11,Ui.MUTED,false);
        credits.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("開源授權與資料來源")
            .setMessage("本 App 為 NewPipe v0.29.3 的修改版本，保留 GPLv3 授權，非官方產品。原始碼與建置方式隨 APK 發布。榜單來源為 Chartex，未辨識影片須手動搜尋。")
            .setPositiveButton("關閉",null).show());
        bottom.addView(credits);root.addView(bottom);
        load(false);
    }
    private int dp(int n){return Ui.dp(this,n);}
    private void equal(LinearLayout row,View view){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(46),1);p.setMargins(dp(3),dp(5),dp(3),dp(4));row.addView(view,p);
    }
    private void switchSource(String next){
        if(next.equals(source))return;source=next;
        for(Button b:new Button[]{tabA,tabB}){
            boolean active=b==tabA?source.equals(ChartParser.SOURCE):source.equals(ChartParser.TRENDING);
            b.setBackground(Ui.rounded(active?Ui.ACCENT:Ui.CARD,dp(12)));b.setTextColor(active?Ui.BG:Ui.TEXT);
        }load(false);
    }
    private void load(boolean force){
        final long token=++request;final String current=source;
        chart=ChartRepository.cached(this,current);render();
        if(!force&&chart!=null&&System.currentTimeMillis()-chart.fetchedAt<21600000L){loading=false;refresh.setEnabled(true);return;}
        loading=true;refresh.setEnabled(false);status.setText(chart==null?"更新中…":"更新中 · 保留既有榜單");
        worker.submit(()->{
            ChartParser.Chart value=null;String error="";
            try{value=ChartRepository.refresh(getApplicationContext(),current);}catch(Exception e){error=e.getClass().getSimpleName();}
            final ChartParser.Chart result=value;final String failure=error;
            runOnUiThread(()->{
                if(isDestroyed()||token!=request)return;loading=false;refresh.setEnabled(true);
                if(result!=null){chart=result;render();}
                else{render();status.setText(chart==null?"目前無法取得榜單，請重新整理":"更新失敗 · 保留 "+chart.date+" 榜單（"+failure+"）");}
            });
        });
    }
    private void render(){
        list.removeAllViews();
        if(chart==null){status.setText("尚無有效榜單");play.setEnabled(false);list.addView(Ui.text(this,"首次成功更新後才會顯示實際排名。",15,Ui.MUTED,false));return;}
        int known=0;for(ChartParser.Song s:chart.songs)if(ChartParser.validId(s.videoId))known++;
        play.setEnabled(known>0);play.setText("▶ 播放 "+known+" 首");
        long age=java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(chart.date),java.time.LocalDate.now(java.time.ZoneId.of("Asia/Taipei")));
        status.setText((age>2?"來源延遲 "+age+" 天 · ":"")+"榜單日期 "+chart.date+" · 已辨識 "+known+"/10");
        for(int i=0;i<chart.songs.size();i++){
            final int position=i;final ChartParser.Song song=chart.songs.get(i);
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(10),dp(12),dp(10));
            row.setBackground(Ui.rounded(Ui.CARD,dp(14)));
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(7);list.addView(row,rp);
            TextView rank=Ui.text(this,String.format(Locale.ROOT,"%02d",song.rank),23,song.rank<=3?Ui.ACCENT:Ui.MUTED,true);
            row.addView(rank,new LinearLayout.LayoutParams(dp(42),-2));
            LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);info.setPadding(dp(6),0,dp(6),0);
            row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            info.addView(Ui.text(this,song.title,16,Ui.TEXT,true));
            info.addView(Ui.text(this,song.artist,12,Ui.MUTED,false));
            boolean direct=ChartParser.validId(song.videoId);
            Button b=Ui.button(this,direct?"▶":"搜尋",false);row.addView(b,new LinearLayout.LayoutParams(dp(60),dp(44)));
            View.OnClickListener action=v->{if(direct)startQueue(position);else NavigationHelper.openSearch(this,ServiceList.YouTube.getServiceId(),song.title+" "+song.artist);};
            row.setOnClickListener(action);b.setOnClickListener(action);
        }
    }
    private void startQueue(int selected){
        if(chart==null)return;
        ArrayList<StreamInfoItem> items=new ArrayList<>();HashSet<String> seen=new HashSet<>();int start=-1;
        for(int i=0;i<chart.songs.size();i++){
            ChartParser.Song s=chart.songs.get(i);if(!ChartParser.validId(s.videoId)||!seen.add(s.videoId))continue;
            if(i>=selected&&start<0)start=items.size();
            StreamInfoItem item=new StreamInfoItem(ServiceList.YouTube.getServiceId(),"https://www.youtube.com/watch?v="+s.videoId,s.title,StreamType.VIDEO_STREAM);
            item.setUploaderName(s.artist);items.add(item);
        }
        if(items.isEmpty()||start<0)return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!getPreferences(MODE_PRIVATE).getBoolean("notification_asked",false)){
            pendingQueue=items;pendingIndex=start;getPreferences(MODE_PRIVATE).edit().putBoolean("notification_asked",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFICATION_PERMISSION);return;
        }
        playItems(items,start);
    }
    private void playItems(ArrayList<StreamInfoItem> items,int start){
        try{
            NavigationHelper.playOnBackgroundPlayer(this,new SinglePlayQueue(items,start),false);
            nowPlaying.setText("已送至內建背景播放器 · "+items.size()+" 首 · 可由通知列切歌");
        }catch(RuntimeException e){
            nowPlaying.setText("啟動播放器失敗："+e.getClass().getSimpleName());
        }
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==NOTIFICATION_PERMISSION&&pendingQueue!=null){ArrayList<StreamInfoItem> items=pendingQueue;pendingQueue=null;playItems(items,pendingIndex);}
    }
    @Override protected void onResume(){
        super.onResume();if(!loading&&list!=null){ChartParser.Chart cached=ChartRepository.cached(this,source);if(cached!=null&&(chart==null||cached.fetchedAt>chart.fetchedAt)){chart=cached;render();}}
    }
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
