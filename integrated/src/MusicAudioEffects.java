/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.Equalizer;
import android.os.Handler;
import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.Player;

/** Session-scoped optional EQ; no global audio session, no positive band gains. */
public final class MusicAudioEffects implements Player.Listener, SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String PREF="music_sound_settings", MODE="eq_mode";
    private static final String[] LABELS={"原音（不套用 EQ）","清晰人聲","低音相對加強"};
    private static volatile String state="尚未建立音訊工作階段";
    private final SharedPreferences prefs;
    private final ExoPlayer player;
    private final Handler handler;
    private Equalizer eq;
    private int session;
    private boolean closed;
    private MusicAudioEffects(Context context,ExoPlayer player){
        this.player=player;
        handler=new Handler(player.getApplicationLooper());
        prefs=context.getApplicationContext().getSharedPreferences(PREF,Context.MODE_PRIVATE);
        player.addListener(this);prefs.registerOnSharedPreferenceChangeListener(this);
        apply(player.getAudioSessionId());
    }
    public static MusicAudioEffects attach(Context context,ExoPlayer player){
        return new MusicAudioEffects(context,player);
    }
    public static void showSettings(Activity activity){
        SharedPreferences prefs=activity.getSharedPreferences(PREF,Context.MODE_PRIVATE);
        int selected=Math.max(0,Math.min(2,prefs.getInt(MODE,1)));
        new AlertDialog.Builder(activity).setTitle("音效 · 高音質優先")
            .setMessage("優先原始音軌與較高可用位元率。EQ 以衰減其他頻段調整音色，不額外提高音量。\n目前："+state+"\n實際支援依手機音訊硬體而定。")
            .setSingleChoiceItems(LABELS,selected,(dialog,which)->{
                prefs.edit().putInt(MODE,which).apply();dialog.dismiss();
            }).setNegativeButton("關閉",null).show();
    }
    @Override public void onAudioSessionIdChanged(int audioSessionId){apply(audioSessionId);}
    @Override public void onSharedPreferenceChanged(SharedPreferences preferences,String key){
        if(MODE.equals(key))handler.post(()->{if(!closed)apply(player.getAudioSessionId());});
    }
    private void releaseEq(){
        if(eq!=null){try{eq.setEnabled(false);}catch(RuntimeException ignored){}try{eq.release();}catch(RuntimeException ignored){}eq=null;}
    }
    private void apply(int audioSessionId){
        if(closed)return;
        releaseEq();session=audioSessionId;
        int mode=Math.max(0,Math.min(2,prefs.getInt(MODE,1)));
        if(mode==0){state="原音";return;}
        if(session<=0){state="等待音訊工作階段";return;}
        try{
            eq=new Equalizer(0,session);
            short[] range=eq.getBandLevelRange();
            for(short band=0;band<eq.getNumberOfBands();band++){
                int hz=eq.getCenterFreq(band)/1000;
                int mb;
                if(mode==1)mb=hz<90?-50:hz<700?-160:hz<2000?-70:hz<7000?0:-70;
                else mb=hz<180?0:hz<600?-60:hz<3000?-150:-120;
                eq.setBandLevel(band,(short)Math.max(range[0],Math.min(Math.min(range[1],0),mb)));
            }
            if(eq.setEnabled(true)!=android.media.audiofx.AudioEffect.SUCCESS)throw new IllegalStateException("EQ not enabled");
            state=LABELS[mode]+"（已套用）";
        }catch(RuntimeException e){releaseEq();state="此裝置 EQ 不可用，保留原音";}
    }
    public void close(){
        if(closed)return;closed=true;
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        player.removeListener(this);releaseEq();state="尚未建立音訊工作階段";
    }
}
