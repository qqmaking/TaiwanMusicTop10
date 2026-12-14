package tw.music.top10;
public final class TrackLoudnessSmokeTest{
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static double wave(TrackLoudness n,int rate,double amp,int seconds){
  float[] frame=new float[2];double energy=0;int samples=0;
  for(int i=0;i<rate*seconds;i++){
   float x=(float)(amp*Math.sin(2*Math.PI*440*i/rate));
   frame[0]=x;frame[1]=x*.5f;n.process(frame);
   check(Math.abs(frame[0])<=TrackLoudness.CEILING+.00001&&Math.abs(frame[1])<=TrackLoudness.CEILING+.00001,"sample peak ceiling");
   check(Math.abs(frame[1]-frame[0]*.5)<.00001,"linked stereo");
   if(i>=rate*(seconds-1)){energy+=(double)frame[0]*frame[0];samples++;}
  }
  return Math.sqrt(energy/samples);
 }
 public static void main(String[] args){
  for(int rate:new int[]{16000,44100,48000,96000}){
   TrackLoudness loud=new TrackLoudness(rate,2),quiet=new TrackLoudness(rate,2);
   double a=wave(loud,rate,.7,6),b=wave(quiet,rate,.09,6);
   check(loud.gainDb()<-6,"loud track attenuated");
   check(quiet.gainDb()>3,"quiet track boosted");
   check(Math.abs(20*Math.log10(a/b))<1.2,"track levels converge: "+a+" "+b);
   double before=quiet.targetDb();float[] silent={0,0};
   for(int i=0;i<rate*2;i++){silent[0]=silent[1]=0;quiet.process(silent);check(silent[0]==0&&silent[1]==0,"silence remains silence");}
   check(Math.abs(quiet.targetDb()-before)<.001,"silence gate");
   float[] peak={1,.5f};quiet.process(peak);
   check(Math.abs(peak[0])<=TrackLoudness.CEILING+.00001&&Math.abs(peak[1]-peak[0]*.5)<.00001,"peak safety at positive gain");
   quiet.reset();check(quiet.gainDb()==0&&quiet.measuredBlocks()==0,"track reset");
   check(wave(quiet,rate,.7,5)<.25&&quiet.gainDb()<-6,"new track independent");
  }
  TrackLoudness n=new TrackLoudness(48000,2);wave(n,48000,.0001,2);
  check(n.measuredBlocks()==0&&n.gainDb()==0,"very quiet noise not amplified");
  n=new TrackLoudness(48000,2);wave(n,48000,.015,5);
  check(n.targetDb()<=9&&n.gainDb()<=9,"boost cap");
  System.out.println("Track leveling: loud attenuation, quiet boost, convergence, silence gate, linked peak ceiling, track reset and gain caps PASSED");
 }
}
