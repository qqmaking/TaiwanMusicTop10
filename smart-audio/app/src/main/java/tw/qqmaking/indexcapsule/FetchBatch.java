package tw.qqmaking.indexcapsule;
import java.util.*;
import java.util.concurrent.*;
/** Bounded independent requests; never wait indefinitely for a failed source. */
final class FetchBatch {
 private static final ThreadPoolExecutor POOL=new ThreadPoolExecutor(4,4,20,TimeUnit.SECONDS,new ArrayBlockingQueue<>(8),r->{Thread t=new Thread(r,"Market-source");t.setDaemon(true);return t;});
 static { POOL.allowCoreThreadTimeOut(true); }
 private static final class Pair<T>{final String key;final T value;Pair(String k,T v){key=k;value=v;}}
 static <T> Map<String,T> run(Map<String,Callable<T>> tasks,long budgetMs){
  long end=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(Math.max(1,budgetMs));
  ExecutorCompletionService<Pair<T>> completion=new ExecutorCompletionService<>(POOL);
  ArrayList<Future<Pair<T>>> futures=new ArrayList<>();
  Map<String,T> out=new HashMap<>();
  try{
   for(Map.Entry<String,Callable<T>> e:tasks.entrySet()){
    if(Thread.currentThread().isInterrupted())break;
    try{futures.add(completion.submit(()->new Pair<>(e.getKey(),e.getValue().call())));}catch(RejectedExecutionException ignored){}
   }
   for(int n=0;n<futures.size();n++){
    long left=end-System.nanoTime();if(left<=0)break;
    Future<Pair<T>> f=completion.poll(left,TimeUnit.NANOSECONDS);if(f==null)break;
    try{Pair<T> pair=f.get();if(pair.value!=null)out.put(pair.key,pair.value);}catch(ExecutionException|CancellationException ignored){}
   }
  }catch(InterruptedException e){Thread.currentThread().interrupt();}
  finally{for(Future<?> f:futures)if(!f.isDone())f.cancel(true);POOL.purge();}
  return out;
 }
}
