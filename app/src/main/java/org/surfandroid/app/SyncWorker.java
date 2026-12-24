package org.surfandroid.app;
import java.net.URL;
import java.util.concurrent.*;
final class SyncWorker implements AutoCloseable {
 private final ScheduledExecutorService executor=Executors.newSingleThreadScheduledExecutor();
 private final SyncEngine engine;
 private final DeviceCredentialStore credentials;
 private ScheduledFuture<?> task;
 SyncWorker(SyncEngine engine,DeviceCredentialStore credentials){this.engine=engine;this.credentials=credentials;}
 synchronized void start(URL endpoint,String assignedHost,String account){
 stop();
 task=executor.scheduleWithFixedDelay(()->{
 try{
 String token=credentials.load(account,assignedHost);if(token==null)return;
 int result=engine.send(endpoint,assignedHost,account,token);
 if(result==-401||result==-403){credentials.revoke(account,assignedHost);DiagnosticLog.add("WARN","Sync authorization required");}
 }catch(Exception e){DiagnosticLog.add("WARN","Sync attempt failed: "+e.getClass().getSimpleName());}
 },0,60,TimeUnit.SECONDS);
 }
 synchronized void stop(){if(task!=null){task.cancel(false);task=null;}}
 @Override public synchronized void close(){stop();executor.shutdown();}
}
