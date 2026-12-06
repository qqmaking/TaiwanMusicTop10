package tw.qqmaking.indexcapsule;
import tw.audio.smart.R;
import android.app.*;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.view.*;
import java.util.Arrays;
final class LockNewsOverlay {
 static final String CHANNEL="lock_news";static final int NOTIFICATION=411;
 final Context context,windowContext;final WindowManager wm;final SharedPreferences prefs;final NotificationManager nm;
 LockNewsView view;WindowManager.LayoutParams params;LockNewsGeometry.Frame frame;int[] previousMetrics;float previousDensity;
 NewsFeed.Snapshot news;boolean failed,notified,dirty=true,attached;String notificationKey="";long retryAfter;
 LockNewsOverlay(Context c,Context wc,WindowManager manager,SharedPreferences p,NewsFeed.Snapshot initial,boolean bad){context=c;windowContext=wc;wm=manager;prefs=p;news=initial;failed=bad;nm=c.getSystemService(NotificationManager.class);NotificationChannel channel=new NotificationChannel(CHANNEL,"鎖屏新聞備援",NotificationManager.IMPORTANCE_LOW);channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);channel.setSound(null,null);channel.enableVibration(false);channel.setShowBadge(false);nm.createNotificationChannel(channel);}
 int count(){return LockNewsStyle.count(prefs);}
 int[] sizes(){return LockNewsStyle.sizes(prefs,news);}
 void data(NewsFeed.Snapshot d,boolean bad){news=d;failed=bad;dirty=true;if(view!=null)view.setNews(d,bad);}
 void invalidateGeometry(){dirty=true;}
 void hideViews(){if(view!=null){view.running(false);if(attached)try{wm.removeViewImmediate(view);}catch(RuntimeException ignored){}view=null;params=null;frame=null;attached=false;previousMetrics=null;dirty=true;}}
 void hideNotice(){if(notified){nm.cancel(NOTIFICATION);notified=false;notificationKey="";}}
 void close(){hideViews();hideNotice();}
 void update(boolean locked,int[] b,float density){
  if(!locked||!prefs.getBoolean("lock_news_enabled",true)||LockNewsWallpaper.renderingLock()){close();return;}
  if(prefs.getBoolean("lock_news_notification",false)){hideViews();notice();return;}
  hideNotice();
  if(b[0]>=b[1]){hideViews();return;}
  if(SystemClock.elapsedRealtime()<retryAfter)return;
  if(!dirty&&attached&&Arrays.equals(previousMetrics,b)&&previousDensity==density)return;
  try{
   if(view==null){view=new LockNewsView(windowContext);view.settings(prefs.getInt("news_speed",36),prefs.getInt("opacity",92));view.setNews(news,failed);}
   view.requestedSizes(sizes());
   LockNewsGeometry.Frame f=LockNewsGeometry.calculate(b[0],b[1],b[2],b[3],b[4],b[5],density,count(),prefs.getInt("lock_gap",0),prefs.getInt("lock_center",50),view::rowHeight);
   if(f==null){hideViews();retryAfter=SystemClock.elapsedRealtime()+5000L;return;}
   view.applyFrame(f);
   if(!attached){
    params=new WindowManager.LayoutParams(f.w,f.h,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,PixelFormat.TRANSLUCENT);
    params.gravity=Gravity.TOP|Gravity.LEFT;params.x=f.x;params.y=f.y;params.alpha=.72f;
    if(Build.VERSION.SDK_INT>=30){params.setFitInsetsTypes(0);params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;}
    wm.addView(view,params);attached=true;view.running(true);
   }else if(!f.sameBounds(frame)){params.x=f.x;params.y=f.y;params.width=f.w;params.height=f.h;wm.updateViewLayout(view,params);}
   frame=f;previousMetrics=b.clone();previousDensity=density;dirty=false;
  }catch(RuntimeException e){hideViews();retryAfter=SystemClock.elapsedRealtime()+5000L;}
 }
 void settings(){if(view!=null)view.settings(prefs.getInt("news_speed",36),prefs.getInt("opacity",92));}
 void notice(){
  if(!nm.areNotificationsEnabled()){hideNotice();return;}
  StringBuilder body=new StringBuilder();for(int i=0;i<Math.min(count(),news.items.size());i++){NewsFeed.Item n=news.items.get(i);if(i>0)body.append('\n');body.append(i+1).append(". ").append(n.title);}
  String lines=body.length()==0?(failed?"新聞連線失敗，稍後重試":"正在取得新聞"):body.toString();
  String key=lines+failed;if(notified&&key.equals(notificationKey))return;
  Notification n=new Notification.Builder(context,CHANNEL).setSmallIcon(R.drawable.ic_capsule).setContentTitle(failed?"最新新聞（快取）":"最新新聞").setContentText(news.items.isEmpty()?lines:news.items.get(0).title).setStyle(new Notification.BigTextStyle().bigText(lines)).setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).setShowWhen(false).setOngoing(true).build();
  try{nm.notify(NOTIFICATION,n);notificationKey=key;notified=true;}catch(RuntimeException ignored){}
 }
}
