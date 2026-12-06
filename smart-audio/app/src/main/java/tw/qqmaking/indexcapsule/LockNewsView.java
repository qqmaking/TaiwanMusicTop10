package tw.qqmaking.indexcapsule;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.View;
import java.util.*;
final class LockNewsView extends View {
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Rect bounds=new Rect();final float density;
 final String[] rows=new String[LockNewsGeometry.MAX_ROWS];
 final float[] widths=new float[LockNewsGeometry.MAX_ROWS],offsets=new float[LockNewsGeometry.MAX_ROWS],fonts=new float[LockNewsGeometry.MAX_ROWS],baselines=new float[LockNewsGeometry.MAX_ROWS],requestedPx=new float[LockNewsGeometry.MAX_ROWS];
 LockNewsGeometry.Frame frame;boolean running=false;long last=0;int speed=36,opacity=92;
 LockNewsView(Context c){super(c);density=getResources().getDisplayMetrics().density;p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));Arrays.fill(rows,"");int[] defaults=new int[LockNewsGeometry.MAX_ROWS];Arrays.fill(defaults,14);requestedSizes(defaults);}
 void settings(int s,int o){speed=Math.max(12,Math.min(100,s));opacity=Math.max(40,Math.min(100,o));invalidate();}
 void running(boolean on){if(running==on)return;running=on;last=0;invalidate();}
 void requestedSizes(int[] sizes){for(int i=0;i<requestedPx.length;i++)requestedPx[i]=TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,LockNewsGeometry.clamp(sizes[i],10,30),getResources().getDisplayMetrics());}
 void setNews(NewsFeed.Snapshot data,boolean failed){boolean stale=failed||System.currentTimeMillis()-data.fetchedAt>180000L;
 for(int i=0;i<rows.length;i++){String line="";if(i<data.items.size()){NewsFeed.Item n=data.items.get(i);line=(stale?"[快取] ":"")+n.title+(n.source.isEmpty()?"":" — "+n.source);}else if(i==0&&data.items.isEmpty())line=failed?"新聞連線失敗，稍後重試":"正在取得最新新聞";if(!line.equals(rows[i])){rows[i]=line;offsets[i]=0;}}
 invalidate();}
 String line(int row){return rows[row]+"     •     ";}
 // Measure actual font extents and headline glyph bounds at the requested size.
 int[] extents(int row,float scale){p.setTextSize(Math.max(1f,requestedPx[row]*scale));Paint.FontMetricsInt fm=p.getFontMetricsInt();String sample=line(row);p.getTextBounds(sample,0,sample.length(),bounds);return new int[]{Math.min(fm.top,bounds.top),Math.max(fm.bottom,bounds.bottom)};}
 int rowHeight(int row,float scale){int[] e=extents(row,scale);return Math.max(1,e[1]-e[0]+2*Math.max(1,Math.round(2*density)));}
 void applyFrame(LockNewsGeometry.Frame f){frame=f;StringBuilder desc=new StringBuilder();for(int i=0;i<f.count;i++){int[] e=extents(i,f.scale);fonts[i]=p.getTextSize();baselines[i]=f.rowY[i]+(f.rowHeight[i]-(e[1]-e[0]))/2f-e[0];widths[i]=p.measureText(line(i));offsets[i]=widths[i]>0?offsets[i]%widths[i]:0;if(!rows[i].isEmpty())desc.append(rows[i]).append("；");}setContentDescription(desc.toString());invalidate();}
 @Override protected void onDraw(Canvas c){super.onDraw(c);LockNewsGeometry.Frame f=frame;float w=getWidth();if(w<=0||getHeight()<=0||f==null)return;
 float pad=Math.max(1,5*density);if(w<=2*pad)return;
 long now=SystemClock.uptimeMillis();float dt=running&&last>0?Math.min(80,now-last)/1000f:0;last=running?now:0;
 for(int i=0;i<f.count;i++){if(rows[i].isEmpty()||widths[i]<=0)continue;float y=f.rowY[i],edge=y+f.rowHeight[i],radius=f.rowHeight[i]/2f;
 c.save();c.clipRect(0,y,w,edge);p.setColor(Color.argb(Math.round(255*opacity/100f),13,24,30));c.drawRoundRect(0,y,w,edge,radius,radius,p);p.setTextSize(fonts[i]);c.clipRect(pad,y,w-pad,edge);offsets[i]=(offsets[i]+density*speed*dt)%widths[i];p.setColor(0xfff2f7fa);String text=line(i);for(float x=pad-offsets[i];x<w-pad;x+=widths[i])c.drawText(text,x,baselines[i],p);c.restore();}
 if(running&&isShown())postInvalidateOnAnimation();}
}
