package org.surfandroid.app;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import android.content.*;
import android.webkit.WebView;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
public class SurfSmokeTest {
 private android.app.Instrumentation getInstrumentation(){return InstrumentationRegistry.getInstrumentation();}
 @Test public void testProfilePersistence() {
 Context c=getInstrumentation().getTargetContext();
 ProfileManager p=new ProfileManager(c);
 try {p.save(true,true,true,15);p.setWakeLock(true);
 ProfileManager q=new ProfileManager(c);
 assertTrue(q.active());assertTrue(q.wakeLock());assertEquals(15,q.interval());
 } finally {p.save(false,true,true,60);p.setWakeLock(false);}
 }
 @Test public void testLocalWebHeartbeat() throws Exception {
 CountDownLatch done=new CountDownLatch(1);AtomicBoolean ok=new AtomicBoolean();
 WebView[] web=new WebView[1];WebHealthMonitor[] monitor=new WebHealthMonitor[1];
 try {
 getInstrumentation().runOnMainSync(()->{web[0]=new WebView(getInstrumentation().getTargetContext());web[0].getSettings().setJavaScriptEnabled(true);monitor[0]=new WebHealthMonitor();monitor[0].probe(web[0],result->{ok.set(result);done.countDown();});});
 assertTrue("JS callback timeout",done.await(15,TimeUnit.SECONDS));assertTrue("JS result mismatch",ok.get());
 } finally {getInstrumentation().runOnMainSync(()->{if(monitor[0]!=null)monitor[0].cancel();if(web[0]!=null)web[0].destroy();});}
 }
 @Test public void testForegroundLifecycle() throws Exception {
 android.app.Instrumentation ins=getInstrumentation();
 Context c=ins.getTargetContext();
 ProfileManager p=new ProfileManager(c);
 Intent service=new Intent(c,SurfCoreService.class);
 android.app.Activity activity=null;
 try {
 p.save(true,true,true,15);
 if(android.os.Build.VERSION.SDK_INT>=33)ins.getUiAutomation().grantRuntimePermission(c.getPackageName(),android.Manifest.permission.POST_NOTIFICATIONS);
 activity=ins.startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
 awaitState(true);
 ins.runOnMainSync(()->{BrowserSession.health="CI waiting";});
 try(android.os.ParcelFileDescriptor fd=ins.getUiAutomation().executeShellCommand("input keyevent KEYCODE_HOME")){try(java.io.InputStream stream=new android.os.ParcelFileDescriptor.AutoCloseInputStream(fd)){while(stream.read()!=-1){}}}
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
 @Test public void testWakeLockRelease() {
 PowerPolicyManager p=new PowerPolicyManager(getInstrumentation().getTargetContext());
 try {p.apply(true);assertTrue(p.held());}finally{p.release();}
 assertFalse(p.held());
 }
}
