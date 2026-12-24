package org.surfandroid.app;
import android.content.Context;
import java.util.concurrent.*;
final class SyncCoordinator implements AutoCloseable {
 private final BootstrapClient bootstrap;
 private final DeviceCredentialStore credentials;
 private final EventOutbox box;
 private final SyncWorker worker;
 private final ScheduledExecutorService executor=Executors.newSingleThreadScheduledExecutor();
 private Future<?> task;
 private String account;
 private long generation=-1;
 private boolean closed;
 SyncCoordinator(Context c,BootstrapClient bootstrap){
 this.bootstrap=bootstrap;credentials=new DeviceCredentialStore(c);box=new EventOutbox(c);worker=new SyncWorker(new SyncEngine(box),credentials);
 }
 synchronized void session(String verified,long token){
 if(closed)return;
 if(java.util.Objects.equals(account,verified)&&generation==token)return;
 if(task!=null)task.cancel(true);bootstrap.cancel();worker.stop();account=verified;generation=token;
 if(verified==null)return;
 task=executor.scheduleWithFixedDelay(()->{
 try{
 if(!ObservedEvent.matchesSession(verified,token))return;
 String credential=credentials.load(verified,bootstrap.host(),DeviceCredentialStore.Purpose.BOOTSTRAP);if(credential==null)return;
 ServerAssignment assignment=bootstrap.fetch(verified,credential);
 if(!ObservedEvent.matchesSession(verified,token))return;
 synchronized(this){if(!closed&&generation==token&&verified.equals(account))worker.start(assignment,token);}
 }catch(Exception e){if(!Thread.currentThread().isInterrupted())DiagnosticLog.add("WARN","Bootstrap unavailable: "+e.getClass().getSimpleName());}
 },0,300,TimeUnit.SECONDS);
 }
 @Override public synchronized void close(){closed=true;if(task!=null)task.cancel(true);bootstrap.cancel();worker.close();executor.shutdownNow();new Thread(()->{try{while(!executor.awaitTermination(1,TimeUnit.SECONDS)){}worker.awaitStopped();box.close();}catch(InterruptedException e){Thread.currentThread().interrupt();}},"surf-sync-close").start();}
}
