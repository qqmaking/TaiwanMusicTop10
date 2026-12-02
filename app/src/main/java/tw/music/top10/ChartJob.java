package tw.music.top10;
import android.app.job.*;
import android.content.*;
import java.util.concurrent.*;

public final class ChartJob extends JobService {
    private static final int JOB_ID=12010;
    private final ExecutorService pool=Executors.newSingleThreadExecutor(); private Future<?> work; private volatile boolean stopped;
    static void schedule(Context c){JobScheduler s=c.getSystemService(JobScheduler.class);if(s==null||s.getPendingJob(JOB_ID)!=null)return;
        s.schedule(new JobInfo.Builder(JOB_ID,new ComponentName(c,ChartJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(24L*60*60*1000,2L*60*60*1000).build());}
    @Override public boolean onStartJob(JobParameters p){stopped=false;work=pool.submit(()->{boolean fail=false;for(String src:ChartRepository.SOURCES){if(stopped)break;try{ChartRepository.refresh(this,src);}catch(Exception e){fail=true;}}if(!stopped)jobFinished(p,fail);});return true;}
    @Override public boolean onStopJob(JobParameters p){stopped=true;if(work!=null)work.cancel(true);return true;}
    @Override public void onDestroy(){pool.shutdownNow();super.onDestroy();}
}
