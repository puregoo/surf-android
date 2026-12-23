package org.surfandroid.app;
import org.json.*;
import java.time.OffsetDateTime;
import java.time.Duration;
import java.util.*;
final class ObservedEvent {
 private static final int LIMIT=512;
 private static final LinkedHashMap<String,String> seen=new LinkedHashMap<>(16,0.75f,true);
 private static boolean showText;
 static synchronized void setShowText(boolean enabled){if(showText!=enabled){showText=enabled;seen.clear();DiagnosticLog.clear();}}
 static synchronized boolean showText(){return showText;}
 static synchronized void reset(){seen.clear();}
 static String date(String value){try{return OffsetDateTime.parse(value).toInstant().toString();}catch(java.time.DateTimeException e){return null;}}
 static String status(String value){
 switch(value.trim().toLowerCase(Locale.ROOT)){
 case "confirmed":case "подтверждена":return "confirmed";
 case "pending":case "ожидает подтверждения":return "pending";
 case "cancelled":case "canceled":case "отменена":return "cancelled";
 case "completed":case "завершена":return "completed";
 default:return "unknown";
 }}
 static JSONObject normalize(JSONObject row,boolean appointment) throws JSONException {
 JSONObject out=new JSONObject();
 String id=row.optString("id","").trim();
 if(id.isEmpty())return null;
 out.put("platform","avito");out.put("type",appointment?"appointment.observed":"message.observed");out.put("id",id);
 if(appointment){
 String start=date(row.optString("start","")),end=date(row.optString("end",""));
 if(start!=null)out.put("start",start);if(end!=null)out.put("end",end);
 if(start!=null&&end!=null){long seconds=Duration.between(java.time.Instant.parse(start),java.time.Instant.parse(end)).getSeconds();if(seconds>=0)out.put("duration_seconds",seconds);}
 String raw=row.optString("status","").trim();if(!raw.isEmpty())out.put("status",status(raw));
 }else{
 String direction=row.optString("direction","");if("incoming".equals(direction)||"outgoing".equals(direction))out.put("direction",direction);
 String conversation=row.optString("conversation-id","").trim();if(!conversation.isEmpty())out.put("conversation_id",conversation);
 String body=row.optString("text","");if(!body.isEmpty())out.put("text",body.substring(0,Math.min(512,body.length())));
 }
 return out;
 }
 static synchronized boolean changed(JSONObject event){
 String key=event.optString("type")+"\n"+event.optString("conversation_id")+"\n"+event.optString("id");
 String fingerprint=event.toString();
 if(fingerprint.equals(seen.put(key,fingerprint)))return false;
 if(seen.size()>LIMIT)seen.remove(seen.keySet().iterator().next());
 return true;
 }
 static synchronized void logRows(JSONArray rows,boolean appointment) throws JSONException {
 if(rows==null)return;
 for(int i=0;i<Math.min(100,rows.length());i++){
 JSONObject row=rows.optJSONObject(i);if(row==null)continue;JSONObject event=normalize(row,appointment);if(event==null)continue;
 if(!showText)event.remove("text");
 if(!changed(event))continue;
 String summary=event.optString("type")+" fields="+event.length();
 for(String field:new String[]{"direction","start","end","duration_seconds","status"})if(event.has(field))summary+=" "+field+"="+event.optString(field);
 if(showText&&event.has("text"))summary+=" text="+event.optString("text");
 DiagnosticLog.add(appointment?"APPT":"MSG",summary);
 }
 }
}
