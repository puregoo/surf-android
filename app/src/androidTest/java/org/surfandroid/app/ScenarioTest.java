package org.surfandroid.app;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import android.webkit.WebView;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
public class ScenarioTest {
 @Test public void scenarioAndQueue() throws Exception {
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 CountDownLatch done=new CountDownLatch(2);
 String[] values=new String[2];WebView[] original=new WebView[1];
 boolean[] restored=new boolean[2];
 try{
 ins.runOnMainSync(()->{
 BrowserSession.localFixture=true;
 original[0]=BrowserSession.get(ins.getTargetContext());
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/task",Arrays.asList("document.getElementById('value').textContent='42'","Number(document.getElementById('value').textContent)"),v->{values[0]=v;restored[0]=BrowserSession.HOME.equals(original[0].getUrl());done.countDown();}));
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/next",Arrays.asList("6*7"),v->{values[1]=v;restored[1]=BrowserSession.HOME.equals(original[0].getUrl());done.countDown();}));
 });
 assertTrue("Scenario timeout",done.await(90,TimeUnit.SECONDS));
 assertNotNull(values[0]);assertNotNull(values[1]);
 assertEquals("42",new org.json.JSONArray(values[0]).getString(1));
 assertEquals("42",new org.json.JSONArray(values[1]).getString(0));
 assertTrue(restored[0]);assertTrue(restored[1]);
 ins.runOnMainSync(()->assertSame(original[0],BrowserSession.get(ins.getTargetContext())));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
}
