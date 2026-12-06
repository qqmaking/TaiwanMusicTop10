package tw.qqmaking.indexcapsule;
import android.app.AppOpsManager;
import android.app.KeyguardManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageEventsQuery;
import android.app.usage.UsageStatsManager;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import java.util.Objects;
final class HomeGate {
 final Context context;
 final UsageStatsManager stats;
 final KeyguardManager keyguard;
 String homePackage="",homeClass="",homeAlias="",frontPackage="",frontClass="";
 long lastQuery=0,lastResolve=0;
 HomeGate(Context c){context=c;stats=c.getSystemService(UsageStatsManager.class);keyguard=c.getSystemService(KeyguardManager.class);}
 static boolean allowed(Context c){try{AppOpsManager ops=c.getSystemService(AppOpsManager.class);int mode=Build.VERSION.SDK_INT>=29?ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.getPackageName()):ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.getPackageName());return mode==AppOpsManager.MODE_ALLOWED||(mode==AppOpsManager.MODE_DEFAULT&&c.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS)==PackageManager.PERMISSION_GRANTED);}catch(Exception e){return false;}}
 void reset(){lastQuery=0;lastResolve=0;frontPackage="";frontClass="";}
 void resolve(){ResolveInfo r=context.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);if(r==null||r.activityInfo==null){homePackage="";homeClass="";homeAlias="";return;}ActivityInfo a=r.activityInfo;homePackage=a.packageName;homeClass=full(a.packageName,a.name);homeAlias=full(a.packageName,a.targetActivity);}
 static String full(String pkg,String c){return c==null?"":c.startsWith(".")?pkg+c:c;}
 boolean isDesktop(){try{
 if(stats==null||keyguard==null||keyguard.isKeyguardLocked()||!allowed(context)){reset();return false;}
 long elapsed=SystemClock.elapsedRealtime(),now=System.currentTimeMillis();
 if(lastResolve==0||elapsed-lastResolve>10000){resolve();lastResolve=elapsed;}
 if(homePackage.isEmpty())return false;
 if(lastQuery>now||lastQuery==0||now-lastQuery>60000){frontPackage="";frontClass="";lastQuery=0;}
 long begin=lastQuery==0?now-12L*60*60*1000:Math.max(0,lastQuery-1000);
 UsageEvents events;
 if(Build.VERSION.SDK_INT>=35){UsageEventsQuery q=new UsageEventsQuery.Builder(begin,now).setEventTypes(UsageEvents.Event.ACTIVITY_RESUMED,UsageEvents.Event.ACTIVITY_PAUSED,UsageEvents.Event.ACTIVITY_STOPPED).build();events=stats.queryEvents(q);}else events=stats.queryEvents(begin,now);
 if(events==null){reset();return false;}
 UsageEvents.Event e=new UsageEvents.Event();
 while(events.hasNextEvent()){if(!events.getNextEvent(e))break;String p=e.getPackageName(),cls=full(p,e.getClassName());if(p==null||cls.isEmpty())continue;int type=e.getEventType();
 if(type==UsageEvents.Event.ACTIVITY_RESUMED){frontPackage=p;frontClass=cls;}
 else if((type==UsageEvents.Event.ACTIVITY_PAUSED||type==UsageEvents.Event.ACTIVITY_STOPPED)&&Objects.equals(frontPackage,p)&&Objects.equals(frontClass,cls)){frontPackage="";frontClass="";}
 }
 lastQuery=now;
 return homePackage.equals(frontPackage)&&(!frontClass.isEmpty())&&(frontClass.equals(homeClass)||frontClass.equals(homeAlias));
 }catch(Exception e){reset();return false;}}
}
