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
 private static JSONObject fixture(android.content.Context c,String module)throws Exception{
 JSONObject p=AdapterRuntime.load(c,module),f=new JSONObject();
 String selector;
 switch(module){
 case "messaging": selector="[data-marker=message]";f.put("id",new JSONArray().put(new JSONObject().put("attribute","data-message-id")).put(new JSONObject().put("attribute","data-id")));for(String k:new String[]{"direction","sender-name"})f.put(k,attribute("data-"+k));f.put("text",new JSONArray().put(new JSONObject().put("selector","[data-marker=messageText]").put("text",true)));break;
 case "appointments": selector="[data-appointment-id]";f.put("id",attribute("data-appointment-id"));for(String k:new String[]{"status","client-name","provider-name","total-price","currency","conversation-id"})f.put(k,attribute("data-"+k));p.put("services",new JSONObject().put("selectors",new JSONArray().put("[data-service-name]")).put("fields",new JSONObject().put("name",attribute("data-service-name"))));break;
 case "dialogs": selector="[data-dialog-row]";f.put("id",attribute("data-conversation-id"));for(String k:new String[]{"listing-id","unread-count"})f.put(k,attribute("data-"+k));break;
 case "account": selector="[data-surf-account-state=authenticated][data-account-id]";f.put("id",attribute("data-account-id"));break;
 default: throw new IllegalArgumentException(module);
 }
 p.put("selectors",new JSONArray().put(selector)).put("fields",f);return AdapterRuntime.parse(p.toString(),module);
 }
 private static JSONArray attribute(String name)throws Exception{return new JSONArray().put(new JSONObject().put("attribute",name));}

 @Test public void initialAndChangedDom() throws Exception {
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 String extraction=AdapterRuntime.script(fixture(ins.getTargetContext(),"messaging"),fixture(ins.getTargetContext(),"appointments"),fixture(ins.getTargetContext(),"dialogs"));
 CountDownLatch done=new CountDownLatch(1);
 String[] result=new String[1];
 try{
 ins.runOnMainSync(()->{
 BrowserSession.localFixture=true;
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/dom",Arrays.asList(
 SelectorConfig.validationScript(new String[]{"[",".appointment",".body",".service"}),
 SelectorConfig.validationScript(new String[]{".message",".appointment",".body",".service"}),
 DomObserver.installScript(),
 extraction,
 "document.body.insertAdjacentHTML('beforeend','<div data-dialog-row data-conversation-id=\"c1\" data-listing-id=\"l1\" data-unread-count=\"3\"></div><div data-marker=\"message\" data-id=\"m1\" data-direction=\"incoming\" data-sender-name=\"Fixture sender\"><span data-marker=\"messageText\">Fixture message</span></div><div data-appointment-id=\"a1\" data-status=\"confirmed\" data-client-name=\"Fixture client\" data-provider-name=\"Fixture provider\" data-total-price=\"1500\" data-currency=\"RUB\" data-conversation-id=\"c1\"><span data-service-name=\"Service A\"></span></div>');true",
 "new Promise(resolve=>setTimeout(()=>resolve(true),100))",
 extraction,
 extraction,
 "for(let i=0;i<250;i++){const e=document.createElement('div');e.setAttribute('data-marker','message');e.setAttribute('data-message-id','bulk'+i);document.body.appendChild(e)};true",
 extraction,extraction,extraction,extraction
 ),v->{result[0]=v;done.countDown();}));
 });
 assertTrue(done.await(60,TimeUnit.SECONDS));assertNotNull(result[0]);
 JSONArray steps=new JSONArray(result[0]);assertEquals("false",steps.getString(0));assertEquals("true",steps.getString(1));
 JSONObject initial=new JSONObject(steps.getString(3));
 assertEquals(0,initial.getInt("messages"));
 JSONObject changed=new JSONObject(steps.getString(6));
 JSONObject dialog=ObservedEvent.normalizeDialog(changed.getJSONArray("dialogRows").getJSONObject(0));assertEquals("l1",dialog.getString("listing_id"));assertEquals(3,dialog.getInt("unread_count"));assertEquals("c1",dialog.getString("conversation_id"));assertEquals(1,changed.getInt("messages"));assertEquals(1,changed.getInt("appointments"));assertTrue(changed.getInt("changes")>0);
 JSONObject msg=ObservedEvent.normalize(changed.getJSONArray("messageRows").getJSONObject(0),false);
 assertEquals("message.observed",msg.getString("type"));assertEquals("incoming",msg.getString("direction"));assertEquals("Fixture message",msg.getString("text"));assertEquals("Fixture sender",msg.getString("sender_name"));
 JSONObject appt=ObservedEvent.normalize(changed.getJSONArray("appointmentRows").getJSONObject(0),true);
 assertEquals("appointment.observed",appt.getString("type"));assertEquals("confirmed",appt.getString("status"));assertFalse(appt.has("start"));assertEquals("Fixture client",appt.getString("client_name"));assertEquals("Fixture provider",appt.getString("provider_name"));assertEquals("1500",appt.getString("total_price"));assertEquals("c1",appt.getString("conversation_id"));assertEquals("Service A",appt.getJSONArray("services").getJSONObject(0).getString("name"));
 assertFalse(new JSONObject(steps.getString(7)).has("messages"));
 java.util.Set<String> ids=new java.util.HashSet<>();for(int i=9;i<=11;i++){JSONObject batch=new JSONObject(steps.getString(i));assertEquals(i<11,batch.getBoolean("more"));JSONArray rows=batch.getJSONArray("messageRows");for(int j=0;j<rows.length();j++)assertTrue(ids.add(rows.getJSONObject(j).getString("id")));}assertEquals(251,ids.size());assertEquals(0,changed.getJSONObject("messageQuality").getInt("missingId"));assertFalse(changed.getJSONObject("appointmentQuality").getBoolean("error"));assertFalse(new JSONObject(steps.getString(12)).has("messages"));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
 @Test public void switchDictionaryOnSameDocument()throws Exception{
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 JSONObject m=fixture(ins.getTargetContext(),"messaging"),a=fixture(ins.getTargetContext(),"appointments"),d=fixture(ins.getTargetContext(),"dialogs");
 String before=AdapterRuntime.script(m,a,d);
 d.put("revision",2).put("selectors",new JSONArray().put(".new-dialog"));
 String after=AdapterRuntime.script(m,a,d);
 CountDownLatch done=new CountDownLatch(1);String[] result=new String[1];
 try{
 ins.runOnMainSync(()->{BrowserSession.localFixture=true;assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/hot",Arrays.asList(
 DomObserver.installScript(),
 "window.surfFixtureSentinel=42;document.body.innerHTML='<div class=new-dialog data-conversation-id=c2 data-unread-count=0></div>';true",
 before,
 "window.__surfDomObserver.observer.disconnect();delete window.__surfDomObserver;true",
 DomObserver.installScript(),after,"window.surfFixtureSentinel"
 ),v->{result[0]=v;done.countDown();}));});
 assertTrue(done.await(60,TimeUnit.SECONDS));assertNotNull(result[0]);JSONArray steps=new JSONArray(result[0]);
 assertEquals(0,new JSONObject(steps.getString(2)).getInt("dialogs"));
 JSONObject row=new JSONObject(steps.getString(5)).getJSONArray("dialogRows").getJSONObject(0);
 assertEquals(0,ObservedEvent.normalizeDialog(row).getInt("unread_count"));assertEquals("42",steps.getString(6));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
 @Test public void recycledVirtualRow()throws Exception{
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 String extraction=AdapterRuntime.script(fixture(ins.getTargetContext(),"messaging"),fixture(ins.getTargetContext(),"appointments"));
 CountDownLatch done=new CountDownLatch(1);String[] result=new String[1];
 try{
 ins.runOnMainSync(()->{BrowserSession.localFixture=true;assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),"https://fixture.invalid/recycle",Arrays.asList(
 DomObserver.installScript(),
 "for(let i=0;i<101;i++){let e=document.createElement('div');e.setAttribute('data-marker','message');e.setAttribute('data-message-id','m'+i);document.body.appendChild(e)};true",
 extraction,
 "document.querySelector('[data-message-id=m100]').setAttribute('data-message-id','replacement');true",
 extraction,extraction,extraction
 ),v->{result[0]=v;done.countDown();}));});
 assertTrue(done.await(60,TimeUnit.SECONDS));assertNotNull(result[0]);JSONArray steps=new JSONArray(result[0]);
 assertEquals(1,new JSONObject(steps.getString(4)).getInt("recycled"));
 JSONArray rows=new JSONObject(steps.getString(6)).getJSONArray("messageRows");assertEquals("replacement",rows.getJSONObject(0).getString("id"));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
 @Test public void accountChangesOnSameDocument()throws Exception{
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 android.content.Context c=ins.getTargetContext();
 String extraction=AdapterRuntime.script(fixture(c,"messaging"),fixture(c,"appointments"),fixture(c,"dialogs"),fixture(c,"account"));
 CountDownLatch done=new CountDownLatch(1);String[] result=new String[1];
 try{
 ins.runOnMainSync(()->{BrowserSession.localFixture=true;assertTrue(BrowserSession.executeScenario(c,"https://fixture.invalid/account",Arrays.asList(
 DomObserver.installScript(),
 "document.body.innerHTML='<div id=account data-surf-account-state=authenticated data-account-id=A></div>';true",
 extraction,
 "document.getElementById('account').setAttribute('data-account-id','B');true",
 extraction,
 "document.body.insertAdjacentHTML('beforeend','<div data-surf-account-state=authenticated data-account-id=C></div>');true",
 extraction,
 "document.body.innerHTML='';true",
 extraction
 ),v->{result[0]=v;done.countDown();}));});
 assertTrue(done.await(60,TimeUnit.SECONDS));assertNotNull(result[0]);JSONArray steps=new JSONArray(result[0]);
 assertEquals("A",new JSONObject(steps.getString(2)).getString("account"));
 assertEquals("B",new JSONObject(steps.getString(4)).getString("account"));
 assertTrue(new JSONObject(steps.getString(6)).isNull("account"));
 assertTrue(new JSONObject(steps.getString(8)).isNull("account"));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
}
