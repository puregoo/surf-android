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
}
