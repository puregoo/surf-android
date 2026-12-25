package org.surfandroid.app;
import org.json.*;
import java.util.*;
final class AvailabilityEngine {
 static JSONObject parse(JSONObject payload,long observed)throws JSONException{
 JSONObject s=payload.getJSONObject("success");if(!"ok".equals(s.optString("status")))throw new JSONException("status");
 JSONArray params=s.getJSONArray("params");JSONObject date=null;
 for(int i=0;i<params.length();i++){JSONObject d=params.getJSONObject(i).optJSONObject("bookingParamDate");if(d!=null){if(date!=null)throw new JSONException("duplicate date");date=d;}}
 if(date==null||!"date".equals(date.optString("id")))throw new JSONException("date");
 long end=date.getLong("endDate");long start=observed/1000;
 if(end<=start||end-start>366L*86400)throw new JSONException("horizon");
 JSONArray values=date.getJSONArray("values");if(values.length()>40000)throw new JSONException("size");
 TreeSet<Long> slots=new TreeSet<>();for(int i=0;i<values.length();i++){long t=values.getLong(i);if(t%900!=0||t+900>end||t<start-900)throw new JSONException("slot");slots.add(t);}
 JSONArray intervals=new JSONArray();long a=-1,z=-1;for(long t:slots){if(t<start)continue;if(t!=z){if(a>=0)intervals.put(new JSONArray().put(a).put(z));a=t;}z=t+900;}if(a>=0)intervals.put(new JSONArray().put(a).put(z));
 return new JSONObject().put("observed_at_ms",observed).put("from",start).put("to",end).put("slot_seconds",900).put("intervals",intervals).put("slot_count",slots.size());
 }
 static JSONArray get(JSONObject calendar,long from,long to,int durationMinutes)throws JSONException{
 if(durationMinutes<=0||durationMinutes>1440||from>=to)throw new JSONException("range");
 long length=durationMinutes*60L;JSONArray out=new JSONArray(),ranges=calendar.getJSONArray("intervals");
 for(int i=0;i<ranges.length();i++){JSONArray r=ranges.getJSONArray(i);long a=Math.max(from,r.getLong(0));a=((a+899)/900)*900;long z=Math.min(to,r.getLong(1));for(long t=a;t+length<=z;t+=900)out.put(t);}return out;
 }
}
