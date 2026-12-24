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
 private final Handler h=new Handler(Looper.getMainLooper());
 private final WebHealthMonitor monitor=new WebHealthMonitor();
 private final Runnable tick=new Runnable(){public void run(){
 if(!running)return;
 ProfileManager p=new ProfileManager(SurfCoreService.this);
 power.apply(p.wakeLock()&&p.heartbeat()&&!BrowserSession.busy());
 if(p.heartbeat()&&!BrowserSession.busy())monitor.probe(BrowserSession.get(SurfCoreService.this),ok->{power.release();BrowserSession.health=ok?"JS OK":"JS timeout/error";notifyState();});
 h.postDelayed(this,p.interval()*1000L);
 }};
 @Override public void onCreate(){super.onCreate();eventSink=new VerifiedEventSink(this);ObservedEvent.setSink(eventSink);power=new PowerPolicyManager(this);getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("surf_core","Surf background",NotificationManager.IMPORTANCE_LOW));}
 private Notification notification(){
 PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,SurfCoreService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 return new Notification.Builder(this,"surf_core").setSmallIcon(android.R.drawable.ic_menu_compass).setContentTitle("Surf Android — active").setContentText(BrowserSession.health).setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Passive",stop).build()).build();
 }
 private void notifyState(){if(running)getSystemService(NotificationManager.class).notify(1,notification());}
 @Override public int onStartCommand(Intent intent,int flags,int id){
 ProfileManager p=new ProfileManager(this);
 if(intent!=null&&STOP.equals(intent.getAction())){p.save(false,p.heartbeat(),p.recovery(),p.interval());stopSelf();return START_NOT_STICKY;}
 if(!p.active()){stopSelf();return START_NOT_STICKY;}
 running=true;startForeground(1,notification());BrowserSession.get(this);h.removeCallbacks(tick);h.post(tick);return START_STICKY;
 }
 @Override public void onDestroy(){running=false;ObservedEvent.setSink(null);if(eventSink!=null)eventSink.close();power.release();h.removeCallbacksAndMessages(null);monitor.cancel();BrowserSession.releaseIfDetached();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
