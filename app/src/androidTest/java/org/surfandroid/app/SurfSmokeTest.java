package org.surfandroid.app;
import android.test.InstrumentationTestCase;
import android.content.*;
import android.webkit.WebView;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
public class SurfSmokeTest extends InstrumentationTestCase {
 public void testProfilePersistence() {
 Context c=getInstrumentation().getTargetContext();
 ProfileManager p=new ProfileManager(c);
 try {p.save(true,true,true,15);p.setWakeLock(true);
 ProfileManager q=new ProfileManager(c);
 assertTrue(q.active());assertTrue(q.wakeLock());assertEquals(15,q.interval());
 } finally {p.save(false,true,true,60);p.setWakeLock(false);}
 }
 public void testLocalWebHeartbeat() throws Exception {
 CountDownLatch done=new CountDownLatch(1);AtomicBoolean ok=new AtomicBoolean();
 WebView[] web=new WebView[1];WebHealthMonitor[] monitor=new WebHealthMonitor[1];
 try {
 getInstrumentation().runOnMainSync(()->{web[0]=new WebView(getInstrumentation().getTargetContext());web[0].getSettings().setJavaScriptEnabled(true);monitor[0]=new WebHealthMonitor();monitor[0].probe(web[0],result->{ok.set(result);done.countDown();});});
 assertTrue("JS callback timeout",done.await(15,TimeUnit.SECONDS));assertTrue("JS result mismatch",ok.get());
 } finally {getInstrumentation().runOnMainSync(()->{if(monitor[0]!=null)monitor[0].cancel();if(web[0]!=null)web[0].destroy();});}
 }
 public void testForegroundLifecycle() throws Exception {
 android.app.Instrumentation ins=getInstrumentation();
 Context c=ins.getTargetContext();
 ProfileManager p=new ProfileManager(c);
 Intent service=new Intent(c,SurfCoreService.class);
 android.app.Activity activity=null;
 try {
 p.save(true,true,true,15);
 activity=ins.startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
 awaitState(true);
 ins.runOnMainSync(()->{BrowserSession.health="CI waiting";});
 ins.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_HOME);
 Thread.sleep(1000);
 assertTrue("Service stopped after Home",SurfCoreService.running);
 long deadline=android.os.SystemClock.elapsedRealtime()+35000;
 while(!"JS OK".equals(BrowserSession.health)&&android.os.SystemClock.elapsedRealtime()<deadline){ins.waitForIdleSync();Thread.sleep(250);}
 assertEquals("Background heartbeat","JS OK",BrowserSession.health);
 p.save(false,true,true,60);
 c.stopService(service);
 awaitState(false);
 } finally {
 p.save(false,true,true,60);c.stopService(service);
 if(activity!=null){android.app.Activity a=activity;ins.runOnMainSync(a::finish);}
 }
 }
 private void awaitState(boolean expected) throws Exception {
 long deadline=android.os.SystemClock.elapsedRealtime()+10000;
 while(android.os.SystemClock.elapsedRealtime()<deadline){getInstrumentation().waitForIdleSync();if(SurfCoreService.running==expected)return;Thread.sleep(100);}
 assertEquals("Foreground service state",expected,SurfCoreService.running);
 }
 public void testWakeLockRelease() {
 PowerPolicyManager p=new PowerPolicyManager(getInstrumentation().getTargetContext());
 try {p.apply(true);assertTrue(p.held());}finally{p.release();}
 assertFalse(p.held());
 }
}
