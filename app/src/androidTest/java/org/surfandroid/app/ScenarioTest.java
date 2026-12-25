package org.surfandroid.app;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import android.webkit.WebView;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
public class ScenarioTest {
 @Test public void rejectedPromiseDoesNotBlockQueue() throws Exception {
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 CountDownLatch done=new CountDownLatch(2);
 String[] values=new String[2];
 try{
 ins.runOnMainSync(()->{
 BrowserSession.localFixture=true;
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/reject",Arrays.asList("Promise.reject(new Error('test'))"),v->{values[0]=v;done.countDown();}));
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/recover",Arrays.asList("21*2"),v->{values[1]=v;done.countDown();}));
 });
 assertTrue(done.await(90,TimeUnit.SECONDS));
 assertNull(values[0]);assertNotNull(values[1]);
 assertEquals("42",new org.json.JSONArray(values[1]).getString(0));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
 @Test public void pendingPromiseTimesOut() throws Exception {
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 CountDownLatch done=new CountDownLatch(2);
 String[] values=new String[2];
 try{
 ins.runOnMainSync(()->{
 BrowserSession.localFixture=true;BrowserSession.scenarioTimeoutMs=3000;
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/pending",Arrays.asList("new Promise(()=>{})"),v->{values[0]=v;BrowserSession.scenarioTimeoutMs=20000;done.countDown();}));
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/after",Arrays.asList("42"),v->{values[1]=v;done.countDown();}));
 });
 assertTrue(done.await(60,TimeUnit.SECONDS));assertNull(values[0]);assertNotNull(values[1]);
 assertEquals("42",new org.json.JSONArray(values[1]).getString(0));
 }finally{ins.runOnMainSync(()->{BrowserSession.scenarioTimeoutMs=20000;BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
 @Test public void simulatedRendererLoss() throws Exception {
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 CountDownLatch done=new CountDownLatch(2);
 WebView[] original=new WebView[1];String[] values=new String[2];
 try{
 ins.runOnMainSync(()->{
 BrowserSession.localFixture=true;
 original[0]=BrowserSession.get(ins.getTargetContext());
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/crash",Arrays.asList("new Promise(()=>{})"),v->{values[0]=v;done.countDown();}));
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/recovered",Arrays.asList("42"),v->{values[1]=v;done.countDown();}));
 BrowserSession.recoverRenderer(original[0]);
 });
 assertTrue(done.await(60,TimeUnit.SECONDS));assertNull(values[0]);assertNotNull(values[1]);
 assertEquals("42",new org.json.JSONArray(values[1]).getString(0));
 ins.runOnMainSync(()->assertNotSame(original[0],BrowserSession.get(ins.getTargetContext())));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
 @Test public void scenarioAndQueue() throws Exception {
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 CountDownLatch done=new CountDownLatch(2);
 String[] values=new String[2];WebView[] original=new WebView[1];
 boolean[] restored=new boolean[2];
 String[] initialUrl=new String[1];
 try{
 ins.runOnMainSync(()->{
 BrowserSession.localFixture=true;
 original[0]=BrowserSession.get(ins.getTargetContext());
 });
 long deadline=android.os.SystemClock.elapsedRealtime()+15000;
 do {ins.runOnMainSync(()->initialUrl[0]=original[0].getUrl());if(BrowserSession.HOME.equals(initialUrl[0]))break;Thread.sleep(100);}while(android.os.SystemClock.elapsedRealtime()<deadline);
 assertEquals("Fixture startup URL",BrowserSession.HOME,initialUrl[0]);
 ins.runOnMainSync(()->{
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/task",Arrays.asList("document.getElementById('value').textContent='42'","Number(document.getElementById('value').textContent)"),v->{values[0]=v;restored[0]=BrowserSession.HOME.equals(original[0].getUrl());done.countDown();}));
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/next",Arrays.asList("new Promise(resolve=>setTimeout(()=>resolve(42),200))"),v->{values[1]=v;restored[1]=BrowserSession.HOME.equals(original[0].getUrl());done.countDown();}));
 });
 assertTrue("Scenario timeout",done.await(90,TimeUnit.SECONDS));
 assertNotNull(values[0]);assertNotNull(values[1]);
 assertEquals("42",new org.json.JSONArray(values[0]).getString(1));
 assertEquals("42",new org.json.JSONArray(values[1]).getString(0));
 assertTrue("First scenario must restore HOME",restored[0]);assertTrue("Second scenario must restore HOME",restored[1]);
 ins.runOnMainSync(()->assertSame(original[0],BrowserSession.get(ins.getTargetContext())));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
}
