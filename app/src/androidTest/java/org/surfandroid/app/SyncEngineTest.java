package org.surfandroid.app;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class SyncEngineTest {
 @Test public void partialAcknowledgement()throws Exception{
 JSONObject response=new JSONObject().put("accepted",new JSONArray().put("a")).put("duplicates",new JSONArray().put("b")).put("rejected",new JSONArray().put(new JSONObject().put("event_key","c")));
 java.util.Set<String> keys=SyncEngine.acknowledged(response);
 assertEquals(2,keys.size());assertTrue(keys.contains("a"));assertTrue(keys.contains("b"));assertFalse(keys.contains("c"));
 response.getJSONArray("rejected").put(new JSONObject().put("event_key","a"));
 try{SyncEngine.acknowledged(response);fail("Conflicting acknowledgement");}catch(JSONException expected){}
 }
 @Test public void retryAfter(){
 assertEquals(31000L,SyncEngine.retryBase("30",1000L));
 assertEquals(1000L,SyncEngine.retryBase("-1",1000L));
 assertEquals(86401000L,SyncEngine.retryBase("999999",1000L));
 assertEquals(1000L,SyncEngine.retryBase("invalid",1000L));
 assertEquals(60000L,SyncEngine.retryBase("Thu, 01 Jan 1970 00:01:00 GMT",0L));
 }
}
