package tw.qqmaking.indexcapsule;
import java.util.Random;
final class LockRandomFonts {
 static final int MIN=10,MAX=30;
 static int limit(int size){return Math.max(MIN,Math.min(MAX,size));}
 static int[] generate(long seed,int first,int second,int count){
  int lo=Math.min(limit(first),limit(second)),hi=Math.max(limit(first),limit(second));
  int[] sizes=new int[10];Random random=new Random(seed);
  for(int i=0;i<sizes.length;i++)sizes[i]=lo+random.nextInt(hi-lo+1);
  int visible=Math.max(1,Math.min(count,sizes.length));
  if(visible>1&&hi>lo){
   boolean varied=false;for(int i=1;i<visible;i++)if(sizes[i]!=sizes[0]){varied=true;break;}
   if(!varied)sizes[visible-1]=sizes[0]==hi?lo:hi;
  }
  return sizes;
 }
}
