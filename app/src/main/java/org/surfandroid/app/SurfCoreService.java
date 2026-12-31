package org.surfandroid.app;
import android.app.*;
import android.content.*;
import android.os.*;
import android.webkit.*;
public final class SurfCoreService extends Service {
 static final String STOP="org.surfandroid.STOP";
 static boolean running;
 private PowerPolicyManager power;
 private VerifiedEventSink eventSink;
 private SyncCoordinator sync;
 private static byte[] readBounded(java.io.InputStream in,int max)throws java.io.IOException{java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>max)throw new java.io.IOException("Configuration too large");out.write(buf,0,n);}return out.toByteArray();}
 private SyncCoordinator configuredSync(){
 try(java.io.InputStream config=getAssets().open("sync-bootstrap.json");java.io.InputStream pub=getAssets().open("sync-bootstrap.der")){
 byte[] raw=readBounded(config,16384),der=readBounded(pub,8192);if(raw.length>16384||der.length>8192)throw new java.io.IOException("Configuration too large");
 org.json.JSONObject o=new org.json.JSONObject(new String(raw,java.nio.charset.StandardCharsets.UTF_8));
 java.security.PublicKey key=java.security.KeyFactory.getInstance("RSA").generatePublic(new java.security.spec.X509EncodedKeySpec(der));
 return new SyncCoordinator(this,new BootstrapClient(this,new java.net.URL(o.getString("endpoint")),key));
 }catch(Exception e){DiagnosticLog.add("CORE","Sync disabled: trusted bootstrap configuration unavailable");return null;}
 }
 private final Handler h=new Handler(Looper.getMainLooper());
 private static SurfCoreService instance;
 static void browserDetached(){
 SurfCoreService service=instance;
 if(service!=null&&running)service.h.post(service::collect);
 }
 private final Runnable collectionPump=new Runnable(){public void run(){
 if(!running)return;
 try{collect();reportQueue();}finally{if(running)h.postDelayed(this,5000L);}
 }};
 private String queueStatus="",lastQueueAccount="";
 private void reportQueue(){
 String account=ObservedEvent.verifiedAccount();
 if(account==null){queueStatus="Аккаунт не подтверждён";lastQueueAccount="";return;}
 try{
 String status=CollectionQueueStatus.read(this,account);
 if(!status.equals(queueStatus)||!account.equals(lastQueueAccount)){
 queueStatus=status;lastQueueAccount=account;DiagnosticLog.add("CORE",status);ResearchLog.add("LIFECYCLE",status);notifyState();
 }
 }catch(Exception e){ResearchLog.add("LIFECYCLE","queue.status.failed "+e.getClass().getSimpleName());}
 }
 private long nextCollection,lastTick,lastUptime;
 private void lifecycle(String detail){ResearchLog.add("LIFECYCLE",detail);}
 @Override public void onTrimMemory(int level){super.onTrimMemory(level);lifecycle("service.trim_memory level="+level);}
 @Override public void onLowMemory(){super.onLowMemory();lifecycle("service.low_memory");}
 @Override public void onTaskRemoved(Intent root){lifecycle("service.task_removed");super.onTaskRemoved(root);}
 private void previousExit(){if(android.os.Build.VERSION.SDK_INT>=30){try{for(ApplicationExitInfo e:getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(getPackageName(),0,3))lifecycle("process.exit pid="+e.getPid()+" reason="+e.getReason()+" time="+e.getTimestamp()+" pss_kb="+e.getPss());}catch(Exception ignored){}}}
 private CollectionExecutor collector;
 static void unreadChanged(){}
 static void newBooking(){}
 private void collect(){
 if(!running||!BrowserSession.detached()||BrowserSession.busy())return;
 long now=SystemClock.elapsedRealtime();if(now<nextCollection)return;
 nextCollection=now+15000;
 String account=ObservedEvent.verifiedAccount();
 if(account!=null){
 try{CollectionScheduler q=new CollectionScheduler(this);try{q.flushBookingSync(account,20);}finally{q.close();}}
 catch(RuntimeException e){ResearchLog.add("LIFECYCLE","booking.outbox.flush_failed "+e.getClass().getSimpleName());}
 }
 try{collector.tick();BookingPhoneResolver.tick(this);AvailabilityCollector.tick(this);}catch(RuntimeException e){ResearchLog.add("LIFECYCLE","collection.tick_failed "+e.getClass().getSimpleName());DiagnosticLog.add("WARN","Collection tick failed: "+e.getClass().getSimpleName());}
 }
 private final WebHealthMonitor monitor=new WebHealthMonitor();
 private final Runnable tick=new Runnable(){public void run(){
 if(!running)return;
 ProfileManager p=new ProfileManager(SurfCoreService.this);
 long elapsed=SystemClock.elapsedRealtime(),uptime=SystemClock.uptimeMillis();PowerManager pm=getSystemService(PowerManager.class);
 power.apply(p.wakeLock()&&p.heartbeat()&&!BrowserSession.busy());
 lifecycle("service.tick elapsed_gap="+(lastTick==0?0:elapsed-lastTick)+" sleep_gap="+(lastTick==0?0:Math.max(0,elapsed-lastTick-(uptime-lastUptime)))+" interactive="+pm.isInteractive()+" idle="+pm.isDeviceIdleMode()+" wake_lock="+power.held()+" detached="+BrowserSession.detached()+" pss_kb="+android.os.Debug.getPss());lastTick=elapsed;lastUptime=uptime;
 if(p.heartbeat()&&!BrowserSession.busy())monitor.probe(BrowserSession.get(SurfCoreService.this),ok->{lifecycle("webview.probe ok="+ok+" wake_lock="+power.held());power.release();BrowserSession.health=ok?"JS OK":"JS timeout/error";notifyState();});
 h.postDelayed(this,Math.max(1000L,p.interval()*1000L));
 }};
 @Override public void onCreate(){super.onCreate();ResearchLog.init(this);lifecycle("service.create");previousExit();try(ActionQueue q=new ActionQueue(this)){q.recoverInterrupted();}collector=new CollectionExecutor(this);sync=configuredSync();eventSink=new VerifiedEventSink(this);ObservedEvent.setSink(eventSink);power=new PowerPolicyManager(this);getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("surf_core","Surf background",NotificationManager.IMPORTANCE_LOW));}
 private Notification notification(){
 PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,SurfCoreService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 return new Notification.Builder(this,"surf_core").setSmallIcon(android.R.drawable.ic_menu_compass).setContentTitle("Surf Android — active").setContentText(queueStatus.isEmpty()?BrowserSession.health:queueStatus).setStyle(new Notification.BigTextStyle().bigText(queueStatus.isEmpty()?BrowserSession.health:queueStatus)).setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Passive",stop).build()).build();
 }
 private void notifyState(){if(running)getSystemService(NotificationManager.class).notify(1,notification());}
 @Override public int onStartCommand(Intent intent,int flags,int id){
 lifecycle("service.start restart="+(intent==null)+" flags="+flags);ProfileManager p=new ProfileManager(this);
 if(intent!=null&&STOP.equals(intent.getAction())){p.save(false,p.heartbeat(),p.recovery(),p.interval());stopSelf();return START_NOT_STICKY;}
 if(!p.active()){stopSelf();return START_NOT_STICKY;}
 running=true;instance=this;startForeground(1,notification());BrowserSession.get(this);h.removeCallbacks(tick);h.post(tick);h.removeCallbacks(collectionPump);h.post(collectionPump);if(sync!=null)ObservedEvent.setSessionListener(sync::session);return START_STICKY;
 }
 @Override public void onDestroy(){lifecycle("service.destroy");running=false;if(instance==this)instance=null;ObservedEvent.setSessionListener(null);if(sync!=null)sync.close();ObservedEvent.setSink(null);if(eventSink!=null)eventSink.close();power.release();h.removeCallbacksAndMessages(null);monitor.cancel();BrowserSession.releaseIfDetached();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
