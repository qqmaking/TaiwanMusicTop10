package tw.qqmaking.indexcapsule;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.service.wallpaper.WallpaperService;
import android.util.DisplayMetrics;
import android.view.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
public final class LockNewsWallpaper extends WallpaperService {
 // All engine lifecycle and drawing callbacks run on the main thread.
 private static final Set<Object> LOCK_ENGINES=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
 static boolean renderingLock(){return !LOCK_ENGINES.isEmpty();}
 static final long UPDATE_MS=60000L;
 @Override public Engine onCreateEngine(){return new NewsEngine();}
 private final class NewsEngine extends Engine implements SharedPreferences.OnSharedPreferenceChangeListener {
  final Handler ui=new Handler(Looper.getMainLooper());
  final ExecutorService worker=Executors.newSingleThreadExecutor();
  final Runnable tick=()->drawFrame();
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  final RectF dest=new RectF();SharedPreferences prefs;KeyguardManager keyguard;PowerManager power;
  LockNewsView view;NewsFeed.Snapshot data;LockNewsGeometry.Frame frame;Bitmap backdrop;
  long backdropVersion=Long.MIN_VALUE,lastAttempt;boolean failed,visible,surfaceReady,closed,dirty=true,fetching,wasShowing;
  int lastW,lastH;float xOffset=.5f;
  @Override public void onCreate(SurfaceHolder holder){super.onCreate(holder);NetworkTuning.init(LockNewsWallpaper.this);setTouchEventsEnabled(false);prefs=getSharedPreferences("ticker",MODE_PRIVATE);prefs.registerOnSharedPreferenceChangeListener(this);keyguard=getSystemService(KeyguardManager.class);power=getSystemService(PowerManager.class);data=NewsFeed.load(prefs);failed=prefs.getBoolean("news_failed",false);view=new LockNewsView(LockNewsWallpaper.this);view.setNews(data,failed);view.settings(prefs.getInt("news_speed",36),prefs.getInt("opacity",92));}
  @Override public void onSurfaceCreated(SurfaceHolder holder){super.onSurfaceCreated(holder);surfaceReady=true;reschedule();}
  @Override public void onSurfaceChanged(SurfaceHolder holder,int format,int width,int height){super.onSurfaceChanged(holder,format,width,height);surfaceReady=true;dirty=true;reschedule();}
  @Override public void onSurfaceRedrawNeeded(SurfaceHolder holder){super.onSurfaceRedrawNeeded(holder);dirty=true;if(visible)reschedule();}
  @Override public void onSurfaceDestroyed(SurfaceHolder holder){surfaceReady=false;stopDrawing();super.onSurfaceDestroyed(holder);}
  @Override public void onVisibilityChanged(boolean value){visible=value;if(visible){readNews();dirty=true;reschedule();}else stopDrawing();}
  @Override public void onOffsetsChanged(float x,float y,float xs,float ys,int xp,int yp){xOffset=Float.isNaN(x)? .5f:Math.max(0,Math.min(1,x));if(visible&&!wasShowing)reschedule();}
  void reschedule(){ui.removeCallbacks(tick);if(!closed&&visible&&surfaceReady)ui.post(tick);}
  void stopDrawing(){ui.removeCallbacks(tick);LOCK_ENGINES.remove(this);wasShowing=false;if(view!=null)view.running(false);}
  void readNews(){data=NewsFeed.load(prefs);failed=prefs.getBoolean("news_failed",false);if(view!=null)view.setNews(data,failed);dirty=true;}
  @Override public void onSharedPreferenceChanged(SharedPreferences p,String key){if(closed||key==null)return;
   if(key.equals("news_cache")||key.equals("news_failed")){readNews();}
   else if(key.startsWith("lock_")||key.equals("news_speed")||key.equals("opacity")){dirty=true;}
   else return;
   if(view!=null)view.settings(prefs.getInt("news_speed",36),prefs.getInt("opacity",92));if(visible&&!wasShowing)reschedule();
  }
  void updatePhoto(){File f=WallpaperBackdrop.file(LockNewsWallpaper.this);long stamp=f.exists()?f.lastModified():-1;if(stamp==backdropVersion)return;backdropVersion=stamp;
   Bitmap next=null;if(f.exists())try{next=BitmapFactory.decodeFile(f.getAbsolutePath());}catch(RuntimeException ignored){}
   if(backdrop!=null)backdrop.recycle();backdrop=next;
  }
  void backdrop(Canvas c,int x,int y,int w,int h){c.drawColor(0xff172129);if(backdrop!=null&&!backdrop.isRecycled()){float scale=Math.max(w/(float)backdrop.getWidth(),h/(float)backdrop.getHeight());float sw=backdrop.getWidth()*scale,sh=backdrop.getHeight()*scale;dest.set(x+(w-sw)/2,y+(h-sh)/2,x+(w+sw)/2,y+(h+sh)/2);c.save();c.clipRect(x,y,x+w,y+h);c.drawBitmap(backdrop,null,dest,paint);c.restore();}}
  void fetchIfNeeded(boolean show){if(!show||isPreview()||TickerService.active||fetching||closed)return;long now=SystemClock.elapsedRealtime(),age=System.currentTimeMillis()-data.fetchedAt;if(data.fetchedAt>0&&age>=0&&age<UPDATE_MS)return;if(lastAttempt>0&&now-lastAttempt<UPDATE_MS)return;
   fetching=true;lastAttempt=now;
   worker.execute(()->{NewsFeed.Snapshot result=null;try{result=NewsFeed.fetch();}catch(Exception ignored){}final NewsFeed.Snapshot next=result;
    ui.post(()->{fetching=false;if(closed||TickerService.active)return;if(next!=null&&next.fetchedAt>=NewsFeed.load(prefs).fetchedAt)NewsFeed.save(prefs,next);prefs.edit().putBoolean("news_failed",next==null).putString("news_status",next==null?"連線失敗，保留快取":"已更新 "+NewsFeed.time(next.fetchedAt)+"・"+next.items.size()+" 則").apply();readNews();});});
  }
  void drawFrame(){ui.removeCallbacks(tick);if(closed||!visible||!surfaceReady){stopDrawing();return;}
   boolean interactive=power!=null&&power.isInteractive();boolean show=(isPreview()||(interactive&&keyguard!=null&&keyguard.isKeyguardLocked()))&&prefs.getBoolean("lock_news_enabled",true);
   if(!interactive&&!isPreview()){stopDrawing();if(visible&&surfaceReady)ui.postDelayed(tick,500);return;}
   fetchIfNeeded(show);Canvas c=null;boolean drawn=false;SurfaceHolder holder=getSurfaceHolder();
   try{c=holder.lockCanvas();if(c!=null){DisplayMetrics dm=new DisplayMetrics();getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(dm);
    int w=Math.min(c.getWidth(),Math.max(1,dm.widthPixels)),h=Math.min(c.getHeight(),Math.max(1,dm.heightPixels));int x=Math.round((c.getWidth()-w)*(show?.5f:xOffset)),y=(c.getHeight()-h)/2;
    if(!wasShowing||dirty)updatePhoto();backdrop(c,x,y,w,h);
    if(show&&w<h){
     if(dirty||w!=lastW||h!=lastH){float d=getResources().getDisplayMetrics().density;view.requestedSizes(LockNewsStyle.sizes(prefs,data));frame=LockNewsGeometry.calculate(w,h,0,Math.round(28*d),0,Math.round(48*d),d,LockNewsStyle.count(prefs),prefs.getInt("lock_gap",0),prefs.getInt("lock_center",50),view::rowHeight);
      if(frame!=null){view.applyFrame(frame);view.measure(View.MeasureSpec.makeMeasureSpec(frame.w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(frame.h,View.MeasureSpec.EXACTLY));view.layout(0,0,frame.w,frame.h);}dirty=false;lastW=w;lastH=h;}
     if(frame!=null){view.running(true);c.save();c.translate(x+frame.x,y+frame.y);c.clipRect(0,0,frame.w,frame.h);view.draw(c);c.restore();drawn=true;}
    }else{view.running(false);}
   }}catch(RuntimeException ignored){drawn=false;}finally{if(c!=null)try{holder.unlockCanvasAndPost(c);}catch(RuntimeException e){drawn=false;}}
   if(drawn&&!isPreview())LOCK_ENGINES.add(this);else LOCK_ENGINES.remove(this);
   wasShowing=drawn;if(visible&&surfaceReady&&!closed)ui.postDelayed(tick,drawn?33:500);
  }
  @Override public void onDestroy(){closed=true;stopDrawing();prefs.unregisterOnSharedPreferenceChangeListener(this);worker.shutdownNow();ui.removeCallbacksAndMessages(null);if(backdrop!=null){backdrop.recycle();backdrop=null;}super.onDestroy();}
 }
}
