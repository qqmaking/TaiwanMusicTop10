package tw.qqmaking.indexcapsule;
import android.content.SharedPreferences;
final class LockNewsStyle {
 static int count(SharedPreferences p){return LockNewsGeometry.clamp(p.getInt("lock_count",10),1,10);}
 static int[] sizes(SharedPreferences p,NewsFeed.Snapshot news){
  if(p.getBoolean("lock_font_random",true))return LockRandomFonts.generate(news.fetchedAt>0?news.fetchedAt:1L,p.getInt("lock_font_random_min",10),p.getInt("lock_font_random_max",30),count(p));
  int[] s=new int[10];int all=p.getInt("lock_font_all",14);for(int i=0;i<s.length;i++)s[i]=LockNewsGeometry.clamp(p.getInt("lock_font_"+(i+1),all),10,30);return s;
 }
}
