package tw.qqmaking.indexcapsule;
final class LockNewsGeometry {
 static final int MAX_ROWS=10;
 interface RowSizer {int height(int row,float scale);}
 static int clamp(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}
 static final class Frame {
 final int x,y,w,h,gap,count;final int[] rowY,rowHeight;final float scale;
 Frame(int x,int y,int w,int h,int gap,int count,int[] rowY,int[] rowHeight,float scale){this.x=x;this.y=y;this.w=w;this.h=h;this.gap=gap;this.count=count;this.rowY=rowY;this.rowHeight=rowHeight;this.scale=scale;}
 boolean sameBounds(Frame a){return a!=null&&x==a.x&&y==a.y&&w==a.w&&h==a.h;}
 }
 static int[] heights(int count,float scale,RowSizer sizer){int[] result=new int[count];for(int i=0;i<count;i++)result[i]=Math.max(1,sizer.height(i,scale));return result;}
 static long sum(int[] heights,int gap){long n=0;for(int h:heights)n+=h;return n+(long)Math.max(0,heights.length-1)*gap;}
 static Frame calculate(int w,int h,int l,int t,int r,int b,float density,int requestedCount,int gapDp,int centerPercent,RowSizer sizer){
  if(w>=h||density<=0||sizer==null)return null;
  int aw=w-l-r,ah=h-t-b;if(aw<=0||ah<=0)return null;
  int pad=Math.max(1,Math.round(5*density));if(aw<=pad*2)return null;
  // HyperOS screenshot calibration: clock/date/weather end near 33% of display, fingerprint starts near 87%.
  // Use full visible display coordinates, not a fraction of the wallpaper bitmap or inset-adjusted height.
  int safeTop=Math.max(t,(int)Math.ceil(h*.36)),safeBottom=Math.min(h-b,(int)Math.floor(h*.85)),available=safeBottom-safeTop;
  if(available<1)return null;
  int count=clamp(requestedCount,1,MAX_ROWS),desiredGap=Math.max(0,Math.round(clamp(gapDp,0,16)*density)),minGap=0;
  final float minScale=.45f;float scale=1f;int gap=desiredGap;
  while(count>0&&sum(heights(count,minScale,sizer),minGap)>available)count--;
  if(count==0)return null;
  int[] row=heights(count,1f,sizer);
  if(sum(row,gap)>available){
   if(count>1&&sum(row,minGap)<=available){gap=Math.max(minGap,Math.min(desiredGap,(int)((available-sum(row,0))/(count-1))));}
   else{
    gap=minGap;float low=minScale,high=1f;
    for(int i=0;i<18;i++){float mid=(low+high)/2;if(sum(heights(count,mid,sizer),gap)<=available)low=mid;else high=mid;}
    scale=low;row=heights(count,scale,sizer);
   }
  }
  int total=(int)sum(row,gap);if(total>available)return null;
  int center=safeTop+Math.round(available*clamp(centerPercent,0,100)/100f);
  int y=clamp(center-total/2,safeTop,safeBottom-total);
  int[] offsets=new int[count];for(int i=1;i<count;i++)offsets[i]=offsets[i-1]+row[i-1]+gap;
  return new Frame(l+pad,y,aw-pad*2,total,gap,count,offsets,row,scale);
 }
}
