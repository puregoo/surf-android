package org.surfandroid.app;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayDeque;
final class TaskScheduler {
 interface Task { void start(Runnable done); }
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final ArrayDeque<Task> queue=new ArrayDeque<>();
 private boolean busy;
 boolean submit(Task task){
 if(Looper.myLooper()!=Looper.getMainLooper())throw new IllegalStateException("Main thread required");
 if(queue.size()>=16)return false;
 queue.add(task);next();return true;
 }
 boolean busy(){return busy;}
 private void next(){
 if(busy||queue.isEmpty())return;
 busy=true;Task task=queue.remove();
 final boolean[] finished={false};
 Runnable done=()->{if(finished[0])return;finished[0]=true;busy=false;handler.post(this::next);};
 try{task.start(done);}catch(RuntimeException e){done.run();android.util.Log.e("SurfTasks","Task failed",e);}
 }
}
