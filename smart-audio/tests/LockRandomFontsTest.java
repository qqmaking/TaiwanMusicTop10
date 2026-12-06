package tw.qqmaking.indexcapsule;
import java.util.Arrays;
public class LockRandomFontsTest{
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  int[] a=LockRandomFonts.generate(123456L,10,30,10),b=LockRandomFonts.generate(123456L,10,30,10);
  check(Arrays.equals(a,b));
  boolean changed=false;for(long seed=123457L;seed<123470L;seed++)if(!Arrays.equals(a,LockRandomFonts.generate(seed,10,30,10)))changed=true;
  check(changed);
  for(int count=1;count<=10;count++)for(int seed=0;seed<100;seed++){
   int[] sizes=LockRandomFonts.generate(seed,10,30,count);boolean varied=false;
   for(int i=0;i<sizes.length;i++){check(sizes[i]>=10&&sizes[i]<=30);if(i<count&&sizes[i]!=sizes[0])varied=true;}
   if(count>1)check(varied);
  }
  for(int s:LockRandomFonts.generate(15,19,19,10))check(s==19);
  for(int s:LockRandomFonts.generate(15,25,12,10))check(s>=12&&s<=25);
  for(int s:LockRandomFonts.generate(15,-5,100,10))check(s>=10&&s<=30);
  System.out.println("Random lock font tests passed: stable seed, varied rows, configurable bounds");
 }
}