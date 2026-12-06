package tw.qqmaking.indexcapsule;
public class GeometryTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
 CapsuleGeometry.Frame p=CapsuleGeometry.calculate(1080,2400,0,96,0,72,3,0,88,0,2,true,100);
 check(p.mode==0&&p.y==102&&p.h==72&&Math.abs(2*p.x+p.w-1080)<=1);
 CapsuleGeometry.Frame l=CapsuleGeometry.calculate(2400,1080,96,72,60,60,3,90,88,300,6,true,100);
 check(l.mode==1&&l.y==78&&Math.abs(2*l.x+l.w-(96+2400-60))<=1&&l.w==2220&&l.h==54);
 CapsuleGeometry.Frame a=CapsuleGeometry.calculate(1080,2400,0,96,0,72,3,90,88,300,6,true,100);
 CapsuleGeometry.Frame b=CapsuleGeometry.calculate(1080,2400,0,96,0,72,3,270,88,-300,6,true,100);
 check(a.mode==2&&b.mode==3&&a.x==6&&b.x+b.w==1074&&a.w<=48&&a.h==2208&&a.y==108&&a.y==b.y);
 check(a.y+a.h<=2400-72-12&&b.x>=1080-54);
 CapsuleGeometry.Frame shorter=CapsuleGeometry.calculate(1080,2400,0,96,0,72,3,270,88,0,2,true,65);
 check(shorter.h<a.h&&shorter.y>a.y&&shorter.x==b.x);
 check(CapsuleGeometry.calculate(1080,2400,0,96,0,72,3,90,88,0,2,false,100).mode==0);
 // Screenshot-proportional display: side ticker stays in the outer 34px gutter.
 CapsuleGeometry.Frame example=CapsuleGeometry.calculate(691,1536,0,65,0,75,1.86f,270,88,0,2,true,100);
 check(example.x>=655&&example.x+example.w<=691&&example.y>=65&&example.y+example.h<=1461&&example.h>=1300);
 CapsuleGeometry.Frame news=CapsuleGeometry.news(691,1536,0,65,0,75,1.86f,96,86);
 check(news!=null&&news.y>=1240&&news.y+news.h<=1300&&news.x>=0&&news.x+news.w<=691);
 check(CapsuleGeometry.news(1536,691,0,0,0,0,1.86f,96,86)==null);
 System.out.println("Geometry tests passed: news gap and  portrait preserved, maximum safe landscape length, both locked edges, adjustable length, screenshot gutter");
 }
}