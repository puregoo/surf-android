package org.surfandroid.app;
import org.json.*;
final class ObservedEvent {
 static JSONObject normalize(JSONObject row,boolean appointment) throws JSONException {
 JSONObject out=new JSONObject();
 String id=row.optString("id","").trim();
 if(id.isEmpty())return null;
 out.put("platform","avito");out.put("type",appointment?"appointment.observed":"message.observed");out.put("id",id);
 String[] fields=appointment?new String[]{"start","end","status"}:new String[]{"direction","conversation-id"};
 for(String field:fields){String value=row.optString(field,"").trim();if(value.isEmpty())continue;
 if(field.equals("direction")&&!value.equals("incoming")&&!value.equals("outgoing"))continue;
 out.put(field.replace('-','_'),value);}
 return out;
 }
 static void logRows(JSONArray rows,boolean appointment) throws JSONException {
 if(rows==null)return;
 for(int i=0;i<Math.min(100,rows.length());i++){JSONObject row=rows.optJSONObject(i);if(row==null)continue;JSONObject event=normalize(row,appointment);if(event!=null)DiagnosticLog.add(appointment?"APPT":"MSG",event.optString("type")+" fields="+event.length());}
 }
}
