package tw.qqmaking.indexcapsule;
final class CapsuleGeometry {
 static final int PORTRAIT=0, LANDSCAPE=1, LEFT_UP=2, RIGHT_UP=3;
 static final class Frame {
 final int mode,x,y,w,h; Frame(int mode,int x,int y,int w,int h){this.mode=mode;this.x=x;this.y=y;this.w=w;this.h=h;}
 }
 static int clamp(int v,int min,int max){return Math.max(min,Math.min(max,v));}
 static int longLength(int available,int pad,int percent){
  int safe=Math.max(1,available-2*pad);
  return clamp(Math.round(safe*clamp(percent,55,100)/100f),1,safe);
 }
 static Frame news(int screenW,int screenH,int left,int top,int right,int bottom,float density,int percent,int vertical){
  int aw=Math.max(1,screenW-left-right),ah=Math.max(1,screenH-top-bottom);
  if(screenW>=screenH)return null;
  int h=Math.min(ah,Math.max(1,Math.round(22*density))),w=longLength(aw,Math.max(1,Math.round(4*density)),percent);
  int center=top+Math.round(ah*clamp(vertical,80,90)/100f);
  return new Frame(PORTRAIT,left+(aw-w)/2,clamp(center-h/2,top,Math.max(top,screenH-bottom-h)),w,h);
 }
 static Frame calculate(int screenW,int screenH,int left,int top,int right,int bottom,float density,int physical,int percent,int savedX,int savedY,boolean lockedFallback,int horizontalPercent){
  int margin=Math.max(1,Math.round(2*density)), longMargin=Math.max(1,Math.round(4*density)), p=clamp(percent,55,96);
  int aw=Math.max(1,screenW-left-right),ah=Math.max(1,screenH-top-bottom);
  boolean landscape=screenW>screenH;
  if(!landscape&&lockedFallback&&(physical==90||physical==270)){
   // Thin outer gutter; length may span the whole safe edge, independent of portrait width.
   int thickness=Math.min(aw,Math.max(1,Math.min(Math.round(17*density),Math.round(aw*.044f))));
   int length=longLength(ah,longMargin,horizontalPercent);
   int x=physical==90?left+margin:screenW-right-margin-thickness;
   return new Frame(physical==90?LEFT_UP:RIGHT_UP,clamp(x,left,Math.max(left,screenW-right-thickness)),top+(ah-length)/2,thickness,length);
  }
  int h=Math.min(ah,Math.max(1,Math.round((landscape?18:24)*density)));
  int w=landscape?longLength(aw,longMargin,horizontalPercent):Math.min(Math.max(1,aw-2*margin),Math.round(aw*p/100f));
  w=Math.max(1,w);
  int center=left+(aw-w)/2;
  int x=landscape?center:clamp(center+Math.round(savedX*density),left+Math.min(margin,(aw-w)/2),Math.max(left,screenW-right-w-Math.min(margin,(aw-w)/2)));
  int y=clamp(top+(landscape?margin:Math.round(clamp(savedY,0,6)*density)),top,Math.max(top,screenH-bottom-h));
  return new Frame(landscape?LANDSCAPE:PORTRAIT,x,y,w,h);
 }
}
