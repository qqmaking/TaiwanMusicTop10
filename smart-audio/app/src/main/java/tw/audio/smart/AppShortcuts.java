/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.widget.*;
import java.util.*;

final class AppShortcuts {
 static final int LIMIT=12;
 static final class Entry {
  final String pkg,label;
  Entry(String pkg,String label){this.pkg=pkg;this.label=label;}
 }
 static List<Entry> available(Context c){
  PackageManager pm=c.getPackageManager();
  LinkedHashMap<String,Entry> seen=new LinkedHashMap<>();
  Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  for(ResolveInfo r:pm.queryIntentActivities(query,0)){
   if(r.activityInfo==null||!r.activityInfo.enabled||!r.activityInfo.exported)continue;
   String pkg=r.activityInfo.packageName;
   if(c.getPackageName().equals(pkg)||seen.containsKey(pkg))continue;
   CharSequence l=r.loadLabel(pm);seen.put(pkg,new Entry(pkg,l==null?pkg:l.toString()));
  }
  ArrayList<Entry> result=new ArrayList<>(seen.values());
  result.sort(Comparator.comparing((Entry e)->e.label,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.pkg));
  return result;
 }
 static void select(Activity a,Runnable done){
  List<Entry> list;
  try{list=available(a);}catch(RuntimeException e){Toast.makeText(a,"無法讀取可啟動 App",Toast.LENGTH_LONG).show();return;}
  if(list.isEmpty()){Toast.makeText(a,"找不到可啟動的 App",Toast.LENGTH_LONG).show();return;}
  Set<String> saved=BootPrefs.apps(a);
  String[] names=new String[list.size()];boolean[] checked=new boolean[list.size()];
  Set<String> chosen=new HashSet<>();
  for(int i=0;i<list.size();i++){
   Entry e=list.get(i);names[i]=e.label+"\n"+e.pkg;
   checked[i]=saved.contains(e.pkg);if(checked[i])chosen.add(e.pkg);
  }
  new AlertDialog.Builder(a).setTitle("選擇開機捷徑（最多 12 個）")
   .setMultiChoiceItems(names,checked,(d,which,on)->{
    String pkg=list.get(which).pkg;
    if(on&&chosen.size()>=LIMIT&&!chosen.contains(pkg)){
     ((AlertDialog)d).getListView().setItemChecked(which,false);
     Toast.makeText(a,"最多 12 個捷徑",Toast.LENGTH_SHORT).show();return;
    }
    if(on)chosen.add(pkg);else chosen.remove(pkg);
   }).setNegativeButton("取消",null).setPositiveButton("儲存",(d,w)->{BootPrefs.apps(a,chosen);done.run();}).show();
 }
 static void launch(Activity a,String pkg){
  if(!BootPrefs.apps(a).contains(pkg))return;
  try{
   Intent i=a.getPackageManager().getLaunchIntentForPackage(pkg);
   if(i==null)throw new ActivityNotFoundException();
   // Called exclusively from a visible UI button; never from the boot receiver.
   a.startActivity(i);
  }catch(RuntimeException e){Toast.makeText(a,"無法開啟，可能已移除或受系統限制",Toast.LENGTH_LONG).show();}
 }
}
