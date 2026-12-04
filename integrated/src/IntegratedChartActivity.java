/*
 * Taiwan Music Top 10 integration. SPDX-License-Identifier: GPL-3.0-or-later
 * Modified distribution based on NewPipe v0.28.8; not an official NewPipe product.
 */
package tw.music.top10;

import android.Manifest;
import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.*;
import android.widget.*;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.player.playqueue.SinglePlayQueue;
import org.schabi.newpipe.player.Player;
import org.schabi.newpipe.player.PlayerService;
import com.google.android.exoplayer2.ExoPlayer;
import org.schabi.newpipe.util.NavigationHelper;
import java.util.*;
import java.util.concurrent.*;

public final class IntegratedChartActivity extends Activity {
    private static final int NOTIFICATION_PERMISSION = 901;
    private final ExecutorService worker=Executors.newFixedThreadPool(ChartRegions.SOURCES.length);
    private final ChartRefreshState refreshState=new ChartRefreshState();
    private String source=ChartRegions.SOURCES[0];
    private ChartParser.Chart chart;
    private TextView status,nowPlaying;
    private LinearLayout list;
    private ScrollView scroller;
    private long worldRevision=-1;
    private long lastWorldUi;
    private Button play,refresh,pause;
    private final Button[] tabs=new Button[ChartRegions.SOURCES.length];
    private final Handler playerHandler=new Handler(Looper.getMainLooper());
    private boolean activityVisible,binding;
    private PlayerService localService;
    private long playbackRequestedAt;
    private final ServiceConnection playerConnection=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName name,IBinder binder){
            localService=binder instanceof PlayerService.LocalBinder?((PlayerService.LocalBinder)binder).getService():null;
            updatePlaybackControls();
        }
        @Override public void onServiceDisconnected(ComponentName name){localService=null;updatePlaybackControls();}
        @Override public void onBindingDied(ComponentName name){disconnectPlayer();}
        @Override public void onNullBinding(ComponentName name){disconnectPlayer();}
    };
    private final Runnable playerTick=new Runnable(){
        @Override public void run(){
            if(!activityVisible)return;
            connectPlayer();updatePlaybackControls();
            if(ChartCountries.world(source)&&refreshState.updating(source)){
                long now=android.os.SystemClock.elapsedRealtime();
                if(now-lastWorldUi>=2000L){
                    lastWorldUi=now;
                    if(worldRevision!=WorldChampions.revision()){
                        int y=scroller.getScrollY();showCurrent();scroller.post(()->{if(ChartCountries.world(source))scroller.scrollTo(0,y);});
                    }else updateRefreshStatus();
                }
            }
            playerHandler.postDelayed(this,500);
        }
    };
    private ArrayList<StreamInfoItem> pendingQueue;
    private int pendingIndex;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        source=ChartRegions.initial(getPreferences(MODE_PRIVATE).getString("region",ChartRegions.SOURCES[0]));
        ChartJob.schedule(this);
        getWindow().setStatusBarColor(Ui.BG);getWindow().setNavigationBarColor(Ui.BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);setContentView(root);Ui.insets(root);
        LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(20),dp(16),dp(20),dp(8));root.addView(head);
        head.addView(Ui.text(this,"MUSIC / DAILY CHART",12,Ui.ACCENT,true));
        head.addView(Ui.text(this,"音樂排行榜",29,Ui.TEXT,true));
        head.addView(Ui.text(this,"開啟即更新四榜 · 內建背景音訊",13,Ui.MUTED,false));
        LinearLayout tabRow=new LinearLayout(this);
        for(int i=0;i<tabs.length;i++){
            final String region=ChartRegions.SOURCES[i];
            tabs[i]=Ui.button(this,ChartRegions.NAMES[i],source.equals(region));
            equal(tabRow,tabs[i]);tabs[i].setOnClickListener(v->switchSource(region));
        }
        head.addView(tabRow);
        status=Ui.text(this,"讀取榜單",13,Ui.MUTED,false);head.addView(status);
        LinearLayout controls=new LinearLayout(this);
        play=Ui.button(this,"▶ 播放榜單",true);refresh=Ui.button(this,"更新榜單",false);
        pause=Ui.button(this,"暫停",false);pause.setEnabled(false);
        equal(controls,play);equal(controls,pause);equal(controls,refresh);head.addView(controls);
        play.setOnClickListener(v->startQueue(0));pause.setOnClickListener(v->togglePlayback());refresh.setOnClickListener(v->refreshAll());
        scroller=new ScrollView(this);list=new LinearLayout(this);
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
            .setMessage("本 App 為 NewPipe v0.28.8 的修改版本，保留 GPLv3 授權，非官方產品。原始碼與建置方式隨 APK 發布。榜單來源為 Chartex。台日韓遞補十首；全球只保留各國第1名，缺影片 ID 略過。")
            .setPositiveButton("關閉",null).show());
        bottom.addView(credits);root.addView(bottom);
        showCurrent();
    }
    private int dp(int n){return Ui.dp(this,n);}
    private void equal(LinearLayout row,View view){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(46),1);p.setMargins(dp(3),dp(5),dp(3),dp(4));row.addView(view,p);
    }
    private void switchSource(String next){
        if(next.equals(source)||!ChartRegions.valid(next))return;source=next;
        getPreferences(MODE_PRIVATE).edit().putString("region",source).apply();
        for(int i=0;i<tabs.length;i++){
            boolean active=source.equals(ChartRegions.SOURCES[i]);Button b=tabs[i];
            b.setBackground(Ui.rounded(active?Ui.ACCENT:Ui.CARD,dp(12)));b.setTextColor(active?Ui.BG:Ui.TEXT);
        }
        showCurrent();scroller.scrollTo(0,0);
        if(chart==null&&!refreshState.updating(source)){refreshRegion(source);updateRefreshStatus();}
    }
    private void showCurrent(){
        if(ChartCountries.world(source))worldRevision=WorldChampions.revision();
        chart=ChartRepository.cached(this,source);
        render();
        updateRefreshStatus();
    }
    private void refreshAll(){
        // Prioritize the visible region, then refresh the other three independently.
        refreshRegion(source);
        for(String region:ChartRegions.SOURCES)if(!region.equals(source))refreshRegion(region);
        updateRefreshStatus();
    }
    private void refreshRegion(String region){
        if(!refreshState.begin(region))return;
        final Context context=getApplicationContext();
        worker.submit(()->{
            String error=null;
            try{ChartRepository.refresh(context,region);}catch(Exception e){
                error=e.getClass().getSimpleName();
                if(e.getMessage()!=null&&!e.getMessage().isEmpty())error+=": "+e.getMessage();
            }
            final String failure=error;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                refreshState.complete(region,failure);
                if(source.equals(region))showCurrent();
                else updateRefreshStatus();
            });
        });
    }
    private void updateRefreshStatus(){
        if(status==null||refresh==null)return;
        boolean world=ChartCountries.world(source);
        StringBuilder label=new StringBuilder(world?"全球 · 各國冠軍":ChartRegions.label(source));
        java.time.ZoneId zone=java.time.ZoneId.of("Asia/Taipei");
        if(chart==null)label.append(" · 尚無有效榜單");
        else if(world){
            label.append(" · ").append(chart.songs.size()).append("/").append(WorldChampions.total()).append(" 地區");
            label.append(" · ").append(ChartParser.distinctCount(chart.songs)).append(" 首");
            if(!chart.date.isEmpty())label.append("\n最新榜單 ").append(chart.date).append(" · 各國日期見列表");
        }else{
            int known=ChartParser.distinctCount(chart.songs);
            long age=java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(chart.date),java.time.LocalDate.now(zone));
            if(age>2)label.append(" · 來源延遲 ").append(age).append(" 天");
            label.append(" · 榜單 ").append(chart.date).append(" · 已辨識 ").append(known).append("/10");
            if(known<10)label.append("（待更新遞補）");
        }
        if(chart!=null&&chart.fetchedAt>0){
            String checked=java.time.Instant.ofEpochMilli(chart.fetchedAt).atZone(zone)
                .format(java.time.format.DateTimeFormatter.ofPattern("MM/dd HH:mm"));
            label.append("\n最近").append(world?"掃描 ":"取得 ").append(checked);
        }
        if(refreshState.updating(source)){
            if(world&&WorldChampions.scanning())label.append("\n逐國更新 ").append(WorldChampions.done()).append("/").append(WorldChampions.total());
            else label.append(" · 自動更新中");
        }else{
            if(world){String summary=WorldChampions.summary(this);if(!summary.isEmpty())label.append("\n").append(summary);}
            if(refreshState.error(source)!=null){
                label.append("\n更新失敗：").append(refreshState.error(source));
                if(chart!=null)label.append("（保留上次資料）");
            }
        }
        int pending=refreshState.pending();
        if(pending>0)label.append("\n榜單更新中 · 剩餘 ").append(pending).append(" 個分類");
        status.setText(label.toString());refresh.setEnabled(pending==0);refresh.setText(pending==0?"更新榜單":"更新中");
    }
    private void render(){
        list.removeAllViews();
        if(chart==null){play.setEnabled(false);play.setText("▶ 播放榜單");list.addView(Ui.text(this,"首次成功更新後才會顯示實際排名。",15,Ui.MUTED,false));return;}
        boolean world=ChartCountries.world(source);
        int known=ChartParser.distinctCount(chart.songs);
        play.setEnabled(known>0);play.setText("▶ 播放 "+known+" 首");
        if(known==0){list.addView(Ui.text(this,"目前沒有可辨識影片，更新後再試。",15,Ui.MUTED,false));return;}
        for(int i=0;i<chart.songs.size();i++){
            final int position=i;final ChartParser.Song song=chart.songs.get(i);
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(10),dp(12),dp(10));
            row.setBackground(Ui.rounded(Ui.CARD,dp(14)));
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(7);list.addView(row,rp);
            TextView rank=Ui.text(this,world?"#1":String.format(Locale.ROOT,"%02d",i+1),23,world||i<3?Ui.ACCENT:Ui.MUTED,true);
            row.addView(rank,new LinearLayout.LayoutParams(dp(42),-2));
            LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);info.setPadding(dp(6),0,dp(6),0);
            row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            if(world)info.addView(Ui.text(this,song.country+" · "+song.chartDate,12,Ui.ACCENT,true));
            info.addView(Ui.text(this,song.title,16,Ui.TEXT,true));
            info.addView(Ui.text(this,world?song.artist:song.artist+" · 原榜 #"+song.rank,12,Ui.MUTED,false));
            Button b=Ui.button(this,"▶",false);row.addView(b,new LinearLayout.LayoutParams(dp(60),dp(44)));
            View.OnClickListener action=v->startQueue(position);
            row.setOnClickListener(action);b.setOnClickListener(action);
        }
    }
    private void startQueue(int selected){
        if(chart==null)return;
        ArrayList<StreamInfoItem> items=new ArrayList<>();Map<String,Integer> seen=new HashMap<>();int start=-1;
        for(int i=0;i<chart.songs.size();i++){
            ChartParser.Song s=chart.songs.get(i);if(!ChartParser.validId(s.videoId))continue;
            Integer existing=seen.get(s.videoId);
            if(existing!=null){if(i==selected)start=existing;continue;}
            seen.put(s.videoId,items.size());
            if(i==selected)start=items.size();
            StreamInfoItem item=new StreamInfoItem(ServiceList.YouTube.getServiceId(),"https://www.youtube.com/watch?v="+s.videoId,s.title,StreamType.VIDEO_STREAM);
            item.setUploaderName(s.artist);items.add(item);
        }
        if(items.isEmpty())return;
        if(start<0)start=0;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!getPreferences(MODE_PRIVATE).getBoolean("notification_asked",false)){
            pendingQueue=items;pendingIndex=start;getPreferences(MODE_PRIVATE).edit().putBoolean("notification_asked",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFICATION_PERMISSION);return;
        }
        playItems(items,start);
    }
    private void playItems(ArrayList<StreamInfoItem> items,int start){
        try{
            NavigationHelper.playOnBackgroundPlayer(this,new SinglePlayQueue(items,start),false);
            playbackRequestedAt=android.os.SystemClock.elapsedRealtime();
            nowPlaying.setText("正在啟動內建背景播放器 · "+items.size()+" 首");
            connectPlayer();
        }catch(RuntimeException e){
            nowPlaying.setText("啟動播放器失敗："+e.getClass().getSimpleName());
        }
    }
    // Bind to the existing service only; do not start a second player.
    private void connectPlayer(){
        if(!activityVisible||binding)return;
        Intent intent=new Intent(this,PlayerService.class).setAction(PlayerService.BIND_PLAYER_HOLDER_ACTION);
        try{binding=bindService(intent,playerConnection,0);}
        catch(RuntimeException e){binding=false;}
    }
    private void disconnectPlayer(){
        localService=null;
        if(binding){binding=false;try{unbindService(playerConnection);}catch(IllegalArgumentException ignored){}}
    }
    private Player activePlayer(){return localService==null?null:localService.getPlayer();}
    private void togglePlayback(){
        Player player=activePlayer();
        if(player==null||player.getPlayQueue()==null||player.getExoPlayer()==null)return;
        try{player.playPause();updatePlaybackControls();}
        catch(RuntimeException e){nowPlaying.setText("播放控制失敗："+e.getClass().getSimpleName());}
    }
    private void updatePlaybackControls(){
        if(pause==null||nowPlaying==null)return;
        Player player=activePlayer();
        boolean ready=player!=null&&player.getPlayQueue()!=null&&player.getExoPlayer()!=null;
        pause.setEnabled(ready);
        if(!ready){
            pause.setText("暫停");
            if(playbackRequestedAt==0||android.os.SystemClock.elapsedRealtime()-playbackRequestedAt>20000L)
                nowPlaying.setText("尚無可控制的播放佇列 · 選歌開始播放");
            return;
        }
        boolean ended=player.getExoPlayer().getPlaybackState()==ExoPlayer.STATE_ENDED;
        boolean wantsPlay=player.getPlayWhenReady()&&!ended;
        pause.setText(wantsPlay?"Ⅱ 暫停":"▶ 繼續");
        String state=ended?"播放完畢":player.isPlaying()?"播放中":wantsPlay?"緩衝／準備中":"已暫停";
        nowPlaying.setText(state+" · "+(player.getPlayQueue().getIndex()+1)+"/"+player.getPlayQueue().size()+" · 通知列可切歌");
    }
    @Override protected void onStart(){
        super.onStart();activityVisible=true;playerHandler.removeCallbacks(playerTick);playerHandler.post(playerTick);
        showCurrent();refreshAll();
    }
    @Override protected void onStop(){
        activityVisible=false;playerHandler.removeCallbacks(playerTick);disconnectPlayer();super.onStop();
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==NOTIFICATION_PERMISSION&&pendingQueue!=null){ArrayList<StreamInfoItem> items=pendingQueue;pendingQueue=null;playItems(items,pendingIndex);}
    }
    @Override protected void onResume(){
        super.onResume();if(list!=null){showCurrent();}
    }
    @Override protected void onDestroy(){activityVisible=false;playerHandler.removeCallbacks(playerTick);disconnectPlayer();worker.shutdownNow();super.onDestroy();}
}
