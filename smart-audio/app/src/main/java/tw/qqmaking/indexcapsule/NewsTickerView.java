package tw.qqmaking.indexcapsule;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.*;
final class NewsTickerView extends View {
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final float density;final ArrayList<String> text=new ArrayList<>();
 float speed=36,cycle=0,offset=0;long last=0;boolean running=false;int opacity=92;
 NewsTickerView(Context c){super(c);density=getResources().getDisplayMetrics().density;p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));setNews(new NewsFeed.Snapshot(Collections.emptyList(),0),false);}
 float dp(float n){return density*n;}
 void settings(int s,int o){speed=Math.max(12,Math.min(100,s));opacity=Math.max(40,Math.min(100,o));invalidate();}
 void running(boolean value){if(running!=value){running=value;last=0;invalidate();}}
 void setNews(NewsFeed.Snapshot data,boolean failed){text.clear();if(data.items.isEmpty())text.add(failed?"暫無新聞，稍後重試":"正在取得最新新聞");else{if(failed)text.add("連線異常・以下為上次新聞");else if(System.currentTimeMillis()-data.fetchedAt>600000L)text.add("以下為快取新聞");for(NewsFeed.Item n:data.items)text.add(NewsFeed.time(n.published)+"  "+n.title+(n.source.isEmpty()?"":"  — "+n.source));}p.setTextSize(dp(12));cycle=0;for(String s:text)cycle+=p.measureText(s+"     •     ");offset=cycle>0?offset%cycle:0;setContentDescription("Google 新聞，"+String.join("；",text));invalidate();}
 @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;float size=dp(12);p.setTextSize(size);p.setColor(Color.argb(Math.round(255*opacity/100f),13,24,30));c.drawRoundRect(0,0,w,h,h/2,h/2,p);float baseline=h/2-(p.ascent()+p.descent())/2;float start=dp(10),end=w-dp(10);if(start>=end)return;c.save();c.clipRect(start,0,end,h);long now=SystemClock.uptimeMillis();if(running&&last>0&&cycle>0)offset=(offset+dp(speed)*Math.min(80,now-last)/1000f)%cycle;last=running?now:0;p.setColor(0xfff2f7fa);if(cycle>0){float x=start-offset;while(x<end){for(String s:text){String line=s+"     •     ";c.drawText(line,x,baseline,p);x+=p.measureText(line);}}}c.restore();if(running&&isShown())postInvalidateOnAnimation();}
}
