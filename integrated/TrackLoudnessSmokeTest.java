package tw.music.top10;
public final class TrackLoudnessSmokeTest {
 static void check(boolean c,String m){if(!c)throw new AssertionError(m);}
 static TrackLoudness tone(int rate,int ch,double amp){
  TrackLoudness t=new TrackLoudness(rate,ch);
  for(int i=0;i<rate*4;i++){float x=(float)(amp*Math.sin(2*Math.PI*1000*i/rate));t.accept(x,x);}
  return t;
 }
 public static void main(String[] args){
  for(int r:new int[]{16000,44100,48000,96000}){
   TrackLoudness a=tone(r,2,.5),b=tone(r,2,.08);
   check(a.fixedGain()<1,"loud attenuation");check(b.fixedGain()>1,"quiet boost");
   check(Math.abs(20*Math.log10(.5*a.fixedGain()/(.08*b.fixedGain())))<.1,"track gain match");
   check(Math.abs(a.integratedLufs()-b.integratedLufs()-20*Math.log10(.5/.08))<.01,"loudness scaling");
   TrackLoudness transientTrack=new TrackLoudness(r,2);
   for(int i=0;i<r*4;i++){float x=i==r?1:(float)(.02*Math.sin(2*Math.PI*1000*i/r));transientTrack.accept(x,x);}
   check(transientTrack.fixedGain()<=TrackLoudness.PEAK_CEILING+.00001,"whole-track peak constraint");
   TrackLoudness silent=new TrackLoudness(r,2);for(int i=0;i<r;i++)silent.accept(0,0);
   check(silent.fixedGain()==1,"silence unity");
  }
  System.out.println("Fixed track gain, gated loudness, sample peak headroom, silence PASSED");
 }
}
