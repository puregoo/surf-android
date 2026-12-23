package org.surfandroid.app;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;
public class DomObserverTest {
 @Test public void initialAndChangedDom() throws Exception {
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 CountDownLatch done=new CountDownLatch(1);
 String[] result=new String[1];
 try{
 ins.runOnMainSync(()->{
 BrowserSession.localFixture=true;
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/dom",Arrays.asList(
 DomObserver.installScript(),
 DomObserver.drainScript(),
 "document.body.insertAdjacentHTML('beforeend','<div data-message-id=\"m1\" data-direction=\"incoming\"><span data-message-text>Fixture message</span></div><div data-appointment-id=\"a1\" data-status=\"confirmed\"></div>');true",
 "new Promise(resolve=>setTimeout(()=>resolve(true),100))",
 DomObserver.drainScript(true),
 DomObserver.drainScript()
 ),v->{result[0]=v;done.countDown();}));
 });
 assertTrue(done.await(60,TimeUnit.SECONDS));assertNotNull(result[0]);
 JSONArray steps=new JSONArray(result[0]);
 JSONObject initial=new JSONObject(steps.getString(1));
 assertEquals(0,initial.getInt("messages"));
 JSONObject changed=new JSONObject(steps.getString(4));
 assertEquals(1,changed.getInt("messages"));assertEquals(1,changed.getInt("appointments"));assertTrue(changed.getInt("changes")>0);
 JSONObject msg=ObservedEvent.normalize(changed.getJSONArray("messageRows").getJSONObject(0),false);
 assertEquals("message.observed",msg.getString("type"));assertEquals("incoming",msg.getString("direction"));assertEquals("Fixture message",msg.getString("text"));
 JSONObject appt=ObservedEvent.normalize(changed.getJSONArray("appointmentRows").getJSONObject(0),true);
 assertEquals("appointment.observed",appt.getString("type"));assertEquals("confirmed",appt.getString("status"));assertFalse(appt.has("start"));
 assertFalse(new JSONObject(steps.getString(5)).has("messages"));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
}
