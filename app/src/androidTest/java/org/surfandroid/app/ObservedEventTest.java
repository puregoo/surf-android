package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;
public class ObservedEventTest {
 @Test public void datesAndStatus() throws Exception {
 JSONObject row=new JSONObject().put("id","a1").put("start","2026-12-25T14:00:00+03:00").put("end","2026-12-25T15:00:00+03:00").put("status","Подтверждена");
 JSONObject event=ObservedEvent.normalize(row,true);
 assertEquals("2026-12-25T11:00:00Z",event.getString("start"));assertEquals(3600,event.getLong("duration_seconds"));assertEquals("confirmed",event.getString("status"));
 row.put("start","2026-12-25T14:00:00").put("status","unrecognized");
 event=ObservedEvent.normalize(row,true);assertFalse(event.has("start"));assertFalse(event.has("duration_seconds"));assertEquals("unknown",event.getString("status"));
 }
 @Test public void duplicatesAndUpdates() throws Exception {
 ObservedEvent.reset();
 JSONObject row=new JSONObject().put("id","a1").put("status","pending");
 assertTrue(ObservedEvent.changed(ObservedEvent.normalize(row,true)));
 assertFalse(ObservedEvent.changed(ObservedEvent.normalize(row,true)));
 row.put("status","confirmed");assertTrue(ObservedEvent.changed(ObservedEvent.normalize(row,true)));
 ObservedEvent.reset();assertTrue(ObservedEvent.changed(ObservedEvent.normalize(row,true)));
 }
 @Test public void cancellationAndServices() throws Exception {
 JSONObject row=new JSONObject().put("id","a1").put("status","Отменена нами").put("services",new JSONArray().put(new JSONObject().put("name","Service A").put("price","1000")).put(new JSONObject().put("name","Service B")));
 JSONObject event=ObservedEvent.normalize(row,true);
 assertEquals("cancelled_by_provider",event.getString("status"));assertEquals(2,event.getJSONArray("services").length());
 row.put("status","Отменена клиентом");assertEquals("cancelled_by_client",ObservedEvent.normalize(row,true).getString("status"));
 row.put("status","Отменена");assertEquals("cancelled",ObservedEvent.normalize(row,true).getString("status"));
 }
 @Test public void captureIndependentOfDisplay() throws Exception {
 
 StringBuilder body=new StringBuilder();for(int i=0;i<2000;i++)body.append('x');
 assertEquals(body.toString(),ObservedEvent.normalize(new JSONObject().put("id","m1").put("text",body.toString()),false).getString("text"));
 }
 @Test public void textAndFilter() throws Exception {
 try{
 ObservedEvent.reset();DiagnosticLog.clear();
 JSONArray rows=new JSONArray().put(new JSONObject().put("id","m1").put("text","synthetic private text"));
 ObservedEvent.logRows(rows,false);assertTrue(DiagnosticLog.snapshot().contains("synthetic private text"));
 ObservedEvent.logRows(rows,false);assertTrue(DiagnosticLog.snapshot("MSG").contains("synthetic private text"));assertEquals("",DiagnosticLog.snapshot("APPT"));
 DiagnosticLog.clear();assertFalse(DiagnosticLog.snapshot().contains("synthetic private text"));
 }finally{ObservedEvent.reset();DiagnosticLog.clear();}
 }
 @Test public void largeDeduplication()throws Exception{
 ObservedEvent.reset();try{
 for(int i=0;i<2000;i++)assertTrue(ObservedEvent.changed(new JSONObject().put("type","message.observed").put("id","bulk"+i)));
 for(int i=0;i<2000;i++)assertFalse(ObservedEvent.changed(new JSONObject().put("type","message.observed").put("id","bulk"+i)));
 assertTrue(ObservedEvent.changed(new JSONObject().put("type","message.observed").put("id","bulk0").put("text","edited")));
 }finally{ObservedEvent.reset();}
 }
}
