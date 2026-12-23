package org.surfandroid.app;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class MergeRegressionTest {
 private JSONArray rows(JSONObject o){return new JSONArray().put(o);}
 private JSONObject message(String id,String text)throws Exception{return new JSONObject().put("id",id).put("conversation-id","u2i-test").put("text",text);}
 @Test public void ownershipAndUpdates()throws Exception{
 try{ObservedEvent.scope("A");ObservedEvent.logRows(rows(message("m","dom").put("sender-name","first")),false);
 JSONObject structured=new JSONObject().put("id","m").put("conversation_id","u2i-test").put("type","message.observed").put("text","authoritative");
 assertTrue(ObservedEvent.acceptStructured("A",ObservedEvent.generation(),new JSONObject().put("rows",rows(structured)),"messages"));
 DiagnosticLog.clear();ObservedEvent.logRows(rows(message("m","stale").put("sender-name","second")),false);
 String log=DiagnosticLog.snapshot("MSG");assertTrue(log.contains("authoritative"));assertTrue(log.contains("second"));assertFalse(log.contains("stale"));
 DiagnosticLog.clear();ObservedEvent.logRows(rows(message("m","stale").put("sender-name","second")),false);assertEquals("",DiagnosticLog.snapshot("MSG"));
 JSONObject ap=new JSONObject().put("id","a").put("conversation-id","u2i-test").put("status","pending");
 ObservedEvent.logRows(rows(ap),true);ap.put("status","cancelled_by_client");ObservedEvent.logRows(rows(ap),true);
 assertTrue(DiagnosticLog.snapshot("APPT").contains("cancelled_by_client"));
 }finally{ObservedEvent.reset();DiagnosticLog.clear();}
 }
 @Test public void boundedCache()throws Exception{
 try{ObservedEvent.scope("A");char[] chars=new char[4096];java.util.Arrays.fill(chars,'x');String body=new String(chars);
 for(int i=0;i<600;i++)ObservedEvent.logRows(rows(message("m"+i,body)),false);
 assertTrue(ObservedEvent.mergeSize()<=512);assertTrue(ObservedEvent.mergeChars()<=1048576);
 ObservedEvent.scope("B");assertEquals(0,ObservedEvent.mergeSize());assertEquals(0,ObservedEvent.mergeChars());
 }finally{ObservedEvent.reset();DiagnosticLog.clear();}
 }
}
