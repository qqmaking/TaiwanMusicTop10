package tw.qqmaking.indexcapsule;
public class LockNewsGeometryTest {
 static void check(boolean v){if(!v)throw new AssertionError();}
 static LockNewsGeometry.Frame calc(int h,int count,int gap,int center,int[] font){return LockNewsGeometry.calculate(1080,h,0,96,0,72,3,count,gap,center,(i,scale)->(int)Math.ceil(font[i]*scale)+12);}
 static void validate(LockNewsGeometry.Frame f,int h){check(f!=null&&f.count>0&&f.h>0&&f.x>=0&&f.x+f.w<=1080&&f.y>=Math.ceil(h*.36)&&f.y+f.h<=Math.floor(h*.85));for(int i=1;i<f.count;i++)check(f.rowY[i]==f.rowY[i-1]+f.rowHeight[i-1]+f.gap);check(f.rowY[f.count-1]+f.rowHeight[f.count-1]==f.h);}
 public static void main(String[] args){
  int[] uniform={48,48,48,48,48,48,48,48,48,48},mixed={120,72,48,100,48,48,48,48,48,48};
  LockNewsGeometry.Frame a=calc(2400,10,0,50,uniform),b=calc(2400,10,0,50,mixed);validate(a,2400);validate(b,2400);
  check(a.count==10&&b.count==10&&a.gap==0&&b.gap==0&&b.scale==1f&&b.rowHeight[0]>a.rowHeight[0]&&b.rowY[1]>a.rowY[1]&&b.rowY[2]>b.rowY[1]&&Math.abs(2*b.y+b.h-(864+2040))<=1);
  LockNewsGeometry.Frame single=calc(2400,1,0,50,mixed);validate(single,2400);check(single.count==1&&single.rowY[0]==0&&single.scale==1f);
  int[] large={200,200,200,200,200,200,200,200,200,200};
  LockNewsGeometry.Frame fit=calc(2400,10,16,50,large);validate(fit,2400);check(fit.count==10&&fit.scale<1f&&fit.gap==0);
  LockNewsGeometry.Frame reduced=calc(1300,10,16,50,large);validate(reduced,1300);check(reduced.count<10);
  LockNewsGeometry.Frame gapFit=calc(2400,10,16,50,new int[]{95,95,95,95,95,95,95,95,95,95});validate(gapFit,2400);check(gapFit.count==10&&gapFit.scale==1f&&gapFit.gap<48);
  LockNewsGeometry.Frame shifted=calc(2400,3,0,100,mixed);validate(shifted,2400);check(shifted.y>calc(2400,3,0,0,mixed).y&&shifted.y+shifted.h==2040);
  check(LockNewsGeometry.calculate(1536,691,0,0,0,0,1.86f,10,0,50,(i,k)->40)==null);
  LockNewsGeometry.Frame screenshot=LockNewsGeometry.calculate(691,1536,0,52,0,90,1.86f,10,0,50,(i,k)->(int)Math.ceil((35+i*4)*k)+8);
  check(screenshot!=null&&screenshot.count==10&&screenshot.gap==0&&screenshot.y>=553&&screenshot.y+screenshot.h<=1305);
  for(int count=1;count<=10;count++)for(int gap=0;gap<=16;gap+=4)for(int center=0;center<=100;center+=25){LockNewsGeometry.Frame f=calc(2400,count,gap,center,mixed);validate(f,2400);check(f.count==count);}
  System.out.println("Lock news tests passed: 36-85% clock/fingerprint safe region, zero gap, variable heights, gap-first fitting, proportional shrink, count and centering");
 }
}