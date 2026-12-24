package org.surfandroid.app;
import android.content.Context;
import org.json.*;
import java.util.concurrent.*;
final class VerifiedEventSink implements AutoCloseable {
 private final EventOutbox box;
 private final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(128));
 VerifiedEventSink(Context c){box=new EventOutbox(c.getApplicationContext());}
 void submit(String account,String key,JSONObject event)throws JSONException{
 final String snapshot=event.toString();
 try{worker.execute(()->{try{box.enqueue(account,key,new JSONObject(snapshot));}catch(Exception e){DiagnosticLog.add("WARN","Durable event write failed");}});}
 catch(RejectedExecutionException e){DiagnosticLog.add("WARN","Durable event queue unavailable");}
 }
 @Override public void close(){worker.shutdown();new Thread(()->{try{while(!worker.awaitTermination(1,TimeUnit.SECONDS)){}box.close();}catch(InterruptedException e){Thread.currentThread().interrupt();}},"surf-outbox-close").start();}
}
