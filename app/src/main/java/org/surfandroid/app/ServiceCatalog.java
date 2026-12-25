package org.surfandroid.app;
import android.content.Context;
import org.json.*;
import java.util.HashSet;
final class ServiceCatalog {
 static JSONObject parse(JSONArray raw,String account,long now)throws JSONException{
 if(raw.length()==0||raw.length()>1000)throw new JSONException("catalog size");
 JSONArray rows=new JSONArray();HashSet<String> seen=new HashSet<>();
 for(int i=0;i<raw.length();i++){JSONObject s=raw.getJSONObject(i);String id=s.getString("e"),title=s.getString("t");long duration=s.getLong("d"),price=s.getLong("p");if(!id.matches("[0-9]{1,32}")||!seen.add(id)||title.isEmpty()||title.length()>4096||duration<=0||duration>604800||price<0)throw new JSONException("service");rows.put(new JSONObject().put("id",id).put("title",title).put("duration_seconds",duration).put("price_raw",price).put("i",s.optBoolean("i")));}
 return new JSONObject().put("type","services.observed").put("account_id",account).put("observed_at_ms",now).put("services",rows);
 }
 static void enqueue(Context c,String account,JSONObject event)throws JSONException{
 if(!account.equals(ObservedEvent.verifiedAccount()))throw new JSONException("account");
 String key;try{key=android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(event.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
 try(VerifiedEventSink sink=new VerifiedEventSink(c)){sink.submit(account,key,event);}
 }
}
