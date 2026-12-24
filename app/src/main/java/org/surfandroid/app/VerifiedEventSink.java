package org.surfandroid.app;
import android.content.Context;
import org.json.*;
final class VerifiedEventSink implements AutoCloseable {
 private final EventOutbox box;
 VerifiedEventSink(Context c){box=new EventOutbox(c.getApplicationContext());}
 synchronized void submit(String account,String key,JSONObject event)throws JSONException{
 try{box.observe(account,new JSONArray().put(event.optString("type")).put(event.optString("conversation_id")).put(event.optString("id")).toString(),key,event);}catch(RuntimeException e){DiagnosticLog.add("WARN","Durable event write failed");throw new JSONException("Durable event write failed");}
 }
 @Override public synchronized void close(){box.close();}
}
