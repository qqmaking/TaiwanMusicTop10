package tw.qqmaking.indexcapsule;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.*;
final class TickerView extends View {
 static final int RED=0xffff6b70,GREEN=0xff49dfa4,WHITE=0xfff2f7fa,MUTED=0xffb9c6ce;
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final ArrayList<Part> parts=new ArrayList<>();float offset=0,cycle=0,speed=36;long last=0;boolean running=true;int opacity=92;final float density;int rotationMode=0;float textDp=14;
 static final class Part{final String text;final int color;Part(String t,int c){text=t;color=c;}}
 TickerView(Context c){super(c);density=getResources().getDisplayMetrics().density;p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));setQuotes(null,null,true,true);}
 float dp(float n){return n*density;}
 void settings(int s,int o){speed=Math.max(12,Math.min(100,s));opacity=Math.max(40,Math.min(100,o));invalidate();}
 void setRunning(boolean b){running=b;last=0;invalidate();}
 void layoutMode(int mode){if(rotationMode==mode)return;rotationMode=mode;textDp=mode==CapsuleGeometry.LEFT_UP||mode==CapsuleGeometry.RIGHT_UP?11:mode==CapsuleGeometry.LANDSCAPE?12:14;measureParts();invalidate();}
 void measureParts(){p.setTextSize(dp(textDp));cycle=0;for(Part s:parts)cycle+=p.measureText(s.text);offset=cycle>0?offset%cycle:0;}
 void add(String s,int color){parts.add(new Part(s,color));}
 void setQuotes(Market.Quote a,Market.Quote b,boolean ba,boolean bb){parts.clear();append("上市",a,ba);add("     •     ",MUTED);append("上櫃",b,bb);add("      │      ",MUTED);measureParts();StringBuilder desc=new StringBuilder();for(Part s:parts)desc.append(s.text);setContentDescription(desc.toString());invalidate();}
 void append(String name,Market.Quote q,boolean bad){add(name+"  ",WHITE);if(!Market.displayable(q)){add("等待有效行情／未取得",MUTED);return;}double change=q.delta();add(String.format(Locale.US,"%,.2f  ",q.value),WHITE);add(String.format(Locale.US,"%s %+.2f (%+.2f%%)",change>0?"▲":change<0?"▼":"–",change,q.pct()),change>0?RED:change<0?GREEN:WHITE);long age=System.currentTimeMillis()-q.stamp();add("  "+q.shortTime()+(q.daily()?" "+q.source+(bad?" 快取":"")+(q.date.compareTo(QuotePolicy.expectedClose(System.currentTimeMillis()))<0?" 較早資料":""):bad?" 更新異常":age>120000||age< -60000?" 非即時":" MIS"),MUTED);}
 @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;c.save();if(rotationMode==CapsuleGeometry.LEFT_UP){c.translate(0,h);c.rotate(-90);float old=w;w=h;h=old;}else if(rotationMode==CapsuleGeometry.RIGHT_UP){c.translate(w,0);c.rotate(90);float old=w;w=h;h=old;}p.setColor(Color.argb((int)(255*opacity/100f),13,24,30));c.drawRoundRect(0,0,w,h,h/2,h/2,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(.65f));p.setColor(0x667cdac2);c.drawRoundRect(dp(.5f),dp(.5f),w-dp(.5f),h-dp(.5f),h/2,h/2,p);p.setStyle(Paint.Style.FILL);p.setTextSize(dp(textDp));float y=h/2-(p.ascent()+p.descent())/2;c.save();c.clipRect(dp(12),0,w-dp(12),h);long now=SystemClock.uptimeMillis();if(running&&last>0&&cycle>0)offset=(offset+dp(speed)*Math.min(80,now-last)/1000f)%cycle;last=running?now:0;if(cycle>0){float x=dp(12)-offset;while(x<w){for(Part s:parts){p.setColor(s.color);c.drawText(s.text,x,y,p);x+=p.measureText(s.text);}}}c.restore();c.restore();if(running&&isShown())postInvalidateOnAnimation();}
}