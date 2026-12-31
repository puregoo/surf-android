package org.surfandroid.app;
import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import java.time.*;
public class BookingExportTest {
 private JSONObject booking(String id,String channel,String date,String phone)throws Exception{
 JSONObject contact=new JSONObject().put("name","Fixture").put("conversation_id",channel);
 if(phone!=null)contact.put("phone",phone);
 return new JSONObject().put("id",id).put("date",date).put("status","completed").put("clients",new JSONArray().put(contact));
 }
 @Test public void exportJoinsClientsAndFiltersDates()throws Exception{
 Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account=java.util.UUID.randomUUID().toString(),other=java.util.UUID.randomUUID().toString();
 CollectionScheduler q=new CollectionScheduler(c);
 try{
 q.saveBookings(new CollectionScheduler.Task(account,"bookings","",1),new JSONArray()
 .put(booking("101","u2i-fixture-a","31 декабря в 12:00","+79000000001"))
 .put(booking("102","u2i-fixture-a","1 января в 12:00",null))
 .put(booking("103","u2i-fixture-b","2 января в 12:00",null)),false);
 q.saveBookings(new CollectionScheduler.Task(other,"bookings","",1),new JSONArray()
 .put(booking("101","u2i-fixture-a","31 декабря в 12:00","+79000000002")),false);
 }finally{q.close();}
 YearMonth jan=YearMonth.of(2027,1);
 JSONObject all=DecemberExport.snapshot(c,account,null,null,jan);
 assertEquals(3,all.getJSONArray("bookings").length());
 assertEquals(2,all.getJSONArray("clients").length());
 assertEquals(1,all.getInt("missing_contacts"));
 JSONObject first=all.getJSONArray("bookings").getJSONObject(0),second=all.getJSONArray("bookings").getJSONObject(1);
 assertEquals(first.getString("client_id"),second.getString("client_id"));
 assertFalse(first.has("phone"));assertTrue(second.getBoolean("contact_complete"));
 JSONObject range=DecemberExport.snapshot(c,account,LocalDate.of(2026,12,30),LocalDate.of(2027,1,1),jan);
 assertEquals(2,range.getJSONArray("bookings").length());
 assertEquals(1,range.getJSONArray("clients").length());
 assertEquals("+79000000001",range.getJSONArray("clients").getJSONObject(0).getString("phone"));
 assertEquals(0,range.getInt("missing_contacts"));
 }
 @Test public void detailsAndMessagesSurviveCatalogRefreshEvenWithKnownPhone()throws Exception{
 Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 String a=java.util.UUID.randomUUID().toString();
 CollectionScheduler q=new CollectionScheduler(c);
 try{
 CollectionScheduler.Task catalog=new CollectionScheduler.Task(a,"bookings","2026-12-01/2026-12-31",1);
 JSONObject first=new JSONObject().put("id","777").put("date","1 декабря").put("status","completed").put("services",new JSONArray().put(new JSONObject().put("title","Fixture service").put("price","700")));
 q.saveBookings(catalog,new JSONArray().put(first),false);
 CollectionScheduler.Task details=new CollectionScheduler.Task(a,"booking_details","777",1);
 JSONObject detail=booking("777","u2i-enrichment","1 декабря","+79000000011").put("date_price_text","Fixture");
 assertTrue(q.saveBookingDetails(details,detail));
 q.saveBookings(catalog,new JSONArray().put(new JSONObject(first.toString()).put("status","confirmed")),false);
 JSONObject partial=DecemberExport.snapshot(c,a,null,null,YearMonth.of(2026,12));
 assertEquals(1,partial.getJSONArray("bookings").length());
 assertEquals("u2i-enrichment",partial.getJSONArray("bookings").getJSONObject(0).getString("conversation_id"));
 assertEquals(0,partial.getInt("missing_booking_details"));assertEquals(1,partial.getInt("pending_message_tasks"));
 assertEquals(1,partial.getJSONArray("bookings").getJSONObject(0).getJSONArray("services").length());
 CollectionScheduler.Task history=new CollectionScheduler.Task(a,"messages","u2i-enrichment",1);
 JSONArray message=new JSONArray().put(new JSONObject().put("id","m1").put("conversation_id","u2i-enrichment").put("text","Fixture message"));
 q.saveMessagePage(history,message);
 JSONObject incomplete=DecemberExport.snapshot(c,a,null,null,YearMonth.of(2026,12));
 assertEquals(1,incomplete.getJSONArray("messages").length());assertEquals(1,incomplete.getInt("incomplete_dialog_histories"));
 q.commitMessages(history,message,"m1");
 JSONObject finished=DecemberExport.snapshot(c,a,null,null,YearMonth.of(2026,12));
 assertEquals(0,finished.getInt("incomplete_dialog_histories"));assertEquals(1,finished.getJSONArray("messages").length());
 assertEquals("+79000000011",finished.getJSONArray("clients").getJSONObject(0).getString("phone"));
 }finally{q.close();}
 }
 @Test public void stableDateAndCatalogCompletenessIndependentOfSync()throws Exception{
 Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account=java.util.UUID.randomUUID().toString();
 CollectionScheduler q=new CollectionScheduler(c);
 try{
 q.enqueue(account,"bookings","");
 CollectionScheduler.Task task=q.next(account);
 JSONObject row=booking("901","u2i-fixture-date","31 декабря в 12:00","+79000000011");
 row.put("booking_date","2026-12-31").put("services",new JSONArray().put(new JSONObject().put("title","Service").put("price","700")).put(new JSONObject().put("title","Итого").put("price","700")));
 q.saveBookings(task,new JSONArray().put(row),false);
 q.bookingProgress(task,"running",1,1,"");
 JSONObject partial=DecemberExport.snapshot(c,account,null,null,YearMonth.of(2028,1));
 assertFalse(partial.getBoolean("catalog_complete"));
 assertEquals(1,partial.getInt("pending_booking_sync"));
 assertEquals("2026-12-31",partial.getJSONArray("bookings").getJSONObject(0).getString("booking_date"));
 assertEquals(1,partial.getJSONArray("bookings").getJSONObject(0).getJSONArray("services").length());
 q.finishBookings(task,1,1);
 JSONObject finished=DecemberExport.snapshot(c,account,null,null,YearMonth.of(2028,1));
 assertTrue(finished.getBoolean("catalog_complete"));
 assertFalse(finished.getBoolean("complete")); // Card details and message history are still pending.
 assertTrue(finished.getBoolean("sync_pending"));
 assertEquals(1,q.flushBookingSync(account,20));
 assertEquals(0,q.flushBookingSync(account,20));
 JSONObject synced=DecemberExport.snapshot(c,account,null,null,YearMonth.of(2028,1));
 assertEquals(0,synced.getInt("pending_booking_sync"));assertFalse(synced.getBoolean("sync_pending"));
 try(EventOutbox box=new EventOutbox(c)){assertEquals(1,box.pending(account,10).length());}
 }finally{q.close();}
 }
}
