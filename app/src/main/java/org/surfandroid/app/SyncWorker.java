package org.surfandroid.app;
import java.net.URL;
import java.util.concurrent.*;
final class SyncWorker implements AutoCloseable {
 private final ScheduledExecutorService executor=Executors.newSingleThreadScheduledExecutor();
 private final SyncEngine engine;
 private final DeviceCredentialStore credentials;
 private ScheduledFuture<?> task;
 SyncWorker(SyncEngine engine,DeviceCredentialStore credentials){this.engine=engine;this.credentials=credentials;}
 synchronized void start(ServerAssignment assignment,long generation){
 URL endpoint=assignment.endpoint;String assignedHost=assignment.host,account=assignment.account;
 stop();
 task=executor.scheduleWithFixedDelay(()->{
 try{
 if(System.currentTimeMillis()>=assignment.expires||!ObservedEvent.matchesSession(account,generation))return;
 String token=credentials.load(account,assignedHost,DeviceCredentialStore.Purpose.DATA);if(token==null)return;
 if(!ObservedEvent.matchesSession(account,generation))return;
 int result=engine.send(endpoint,assignedHost,account,token,generation);
 if(result==-401||result==-403){credentials.revokeIfCurrent(account,assignedHost,DeviceCredentialStore.Purpose.DATA,token);DiagnosticLog.add("WARN","Sync authorization required");}
 }catch(Exception e){DiagnosticLog.add("WARN","Sync attempt failed: "+e.getClass().getSimpleName());}
 },0,60,TimeUnit.SECONDS);
 }
 synchronized void stop(){if(task!=null){task.cancel(true);task=null;engine.cancel();}}
 void awaitStopped()throws InterruptedException{while(!executor.awaitTermination(1,TimeUnit.SECONDS)){}}
 @Override public synchronized void close(){stop();executor.shutdown();}
}
