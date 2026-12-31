package org.surfandroid.app;
import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class ContactLookupTest {
 private Context context(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
 private String account(){return java.util.UUID.randomUUID().toString();}
 private JSONObject booking(String id,String channel,String phone)throws Exception{
 JSONObject contact=new JSONObject().put("name","Fixture").put("conversation_id",channel);
 if(phone!=null)contact.put("phone",phone);
 return new JSONObject().put("id",id).put("clients",new JSONArray().put(contact));
 }
 @Test public void onlyCollectedMissingContactsAreRequestedAndSavedOnce()throws Exception{
 Context c=context();String a=account();long now=System.currentTimeMillis();
 String client=ClientStore.observe(c,a,booking("101","u2i-fixture",null));
 assertNotNull(client);assertNull(ClientStore.claimContact(c,a,now));
 assertEquals(client,ClientStore.observe(c,a,booking("102","u2i-fixture",null)));
 ClientStore.queueContact(c,a,"101");ClientStore.queueContact(c,a,"102");
 ClientStore.ContactTask task=ClientStore.claimContact(c,a,now);
 assertNotNull(task);assertEquals(client,task.client);assertEquals("101",task.booking);
 assertNull(ClientStore.claimContact(c,a,now));assertTrue(ClientStore.needsContact(c,task));
 BookingPhoneResolver.applyResult(c,task,new JSONObject().put("kind","ok").put("booking","101").put("phone","+79000000001"));
 assertEquals("+79000000001",ClientStore.phone(c,a,"101"));
 assertEquals("+79000000001",ClientStore.phone(c,a,"102"));
 assertFalse(ClientStore.needsContact(c,task));
 ClientStore.queueContact(c,a,"102");assertNull(ClientStore.claimContact(c,a,now+120000));
 }
 @Test public void invalidRequestDoesNotExhaustContact()throws Exception{
 Context c=context();String a=account();long now=System.currentTimeMillis();
 ClientStore.observe(c,a,booking("601","u2i-contract",null));ClientStore.queueContact(c,a,"601");
 ClientStore.ContactTask task=ClientStore.claimContact(c,a,now);assertNotNull(task);
 BookingPhoneResolver.applyResult(c,task,new JSONObject().put("kind","unavailable").put("http",400));
 assertNull(ClientStore.claimContact(c,a,now+120000));
 ClientStore.resumeContacts(c,a);
 ClientStore.ContactTask retry=ClientStore.claimContact(c,a,now+120000);assertNotNull(retry);assertEquals(2,retry.attempts);
 }
 @Test public void alreadyKnownPhoneNeverCreatesRequest()throws Exception{
 Context c=context();String a=account();
 ClientStore.observe(c,a,booking("201","u2i-known","+79000000002"));
 ClientStore.queueContact(c,a,"201");assertNull(ClientStore.claimContact(c,a,System.currentTimeMillis()));
 }
 @Test public void rateLimitStopsAccountQueueUntilExplicitRefresh()throws Exception{
 Context c=context();String a=account(),other=account();long now=System.currentTimeMillis();
 ClientStore.observe(c,a,booking("301","u2i-a",null));ClientStore.queueContact(c,a,"301");
 ClientStore.observe(c,a,booking("302","u2i-b",null));ClientStore.queueContact(c,a,"302");
 ClientStore.observe(c,other,booking("301","u2i-a",null));ClientStore.queueContact(c,other,"301");
 ClientStore.ContactTask task=ClientStore.claimContact(c,a,now);assertNotNull(task);
 BookingPhoneResolver.applyResult(c,task,new JSONObject().put("kind","blocked").put("http",429));
 assertNull(ClientStore.claimContact(c,a,now+120000));assertNull(ClientStore.phone(c,a,"301"));
 assertNotNull(ClientStore.claimContact(c,other,now));
 ClientStore.resumeContacts(c,a);assertNotNull(ClientStore.claimContact(c,a,now+120000));
 }
 @Test public void responseMustMatchBookingAndContainFullNumber()throws Exception{
 Context c=context();String a=account();long now=System.currentTimeMillis();
 ClientStore.observe(c,a,booking("401","u2i-mismatch",null));ClientStore.queueContact(c,a,"401");
 ClientStore.ContactTask task=ClientStore.claimContact(c,a,now);assertNotNull(task);
 BookingPhoneResolver.applyResult(c,task,new JSONObject().put("kind","ok").put("booking","999").put("phone","+79000000003"));
 assertNull(ClientStore.phone(c,a,"401"));assertNull(ClientStore.claimContact(c,a,now+120000));
 String b=account();ClientStore.observe(c,b,booking("402","u2i-empty",null));ClientStore.queueContact(c,b,"402");
 task=ClientStore.claimContact(c,b,now);assertNotNull(task);
 BookingPhoneResolver.applyResult(c,task,new JSONObject().put("kind","ok").put("booking","402").put("phone","+7***00003"));
 assertNull(ClientStore.phone(c,b,"402"));assertNull(ClientStore.claimContact(c,b,now+120000));
 }
 @Test public void knownPhoneMergesProvisionalBookingWithoutAnotherRequest()throws Exception{
 Context c=context();String a=account();long now=System.currentTimeMillis();
 String known=ClientStore.observe(c,a,booking("501","u2i-known-client","+79000000004"));
 String provisional=ClientStore.observe(c,a,booking("502","u2i-new-dialog",null));
 assertNotEquals(known,provisional);
 ClientStore.queueContact(c,a,"502");
 assertEquals(known,ClientStore.observe(c,a,booking("502","u2i-new-dialog","+79000000004")));
 assertEquals("+79000000004",ClientStore.phone(c,a,"502"));
 assertEquals(1,ClientStore.clients(c,a).length());
 assertNull(ClientStore.claimContact(c,a,now+120000));
 }
}
