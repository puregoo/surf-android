package org.surfandroid.app;
import org.json.*;
import java.time.OffsetDateTime;
import java.time.Duration;
import java.util.*;
final class ObservedEvent {
 private static final int LIMIT=8192;
 private static final LinkedHashMap<String,String> seen=new LinkedHashMap<>(16,0.75f,true);
 private static boolean overflow;
 private static String account;
 private static long generation;
 private static boolean documentVerified;
 private static VerifiedEventSink sink;
 interface SessionListener{void changed(String account,long generation);}
 private static SessionListener listener;
 static synchronized void setSessionListener(SessionListener value){listener=value;notifySession();}
 private static void notifySession(){if(listener!=null)listener.changed(documentVerified?account:null,generation);}
 static synchronized void setSink(VerifiedEventSink value){sink=value;}
 static synchronized String verifiedAccount(){return documentVerified?account:null;}
 private static Integer unreadTotal;
 private static final int MERGE_CHAR_LIMIT=1048576;
 private static int mergeChars;
 private static final Map<String,Set<String>> authoritative=new HashMap<>();
 private static final LinkedHashMap<String,JSONObject> merged=new LinkedHashMap<>(16,.75f,true);
 static synchronized void scope(String verifiedAccount){if(!java.util.Objects.equals(verifiedAccount,account)){reset();DiagnosticLog.clear();}account=verifiedAccount;documentVerified=verifiedAccount!=null;notifySession();}
 static synchronized void documentChanged(){generation++;documentVerified=false;if(account==null){reset();}notifySession();}
 static synchronized boolean authenticated(){return documentVerified&&account!=null;}
 static synchronized boolean applyAccount(String candidate){String valid=candidate!=null&&candidate.matches("[A-Za-z0-9_-]{1,128}")?candidate:null;boolean changed=!java.util.Objects.equals(valid,account);scope(valid);if(changed)DiagnosticLog.add("CORE",valid==null?"Account identity unavailable":"Account context established or changed");return valid!=null;}
 private static final ConversationIndex index=new ConversationIndex();
 static synchronized void reset(){generation++;documentVerified=false;account=null;unreadTotal=null;merged.clear();mergeChars=0;authoritative.clear();seen.clear();overflow=false;index.clear();notifySession();}
 static String date(String value){try{return OffsetDateTime.parse(value).toInstant().toString();}catch(java.time.DateTimeException e){return null;}}
 static String status(String value){
 switch(value.trim().toLowerCase(Locale.ROOT)){
 case "confirmed":case "подтверждена":return "confirmed";
 case "pending":case "ожидает подтверждения":return "pending";
 case "cancelled_by_provider":case "отменена вами":case "отменена нами":return "cancelled_by_provider";
 case "cancelled_by_client":case "отменена клиентом":return "cancelled_by_client";
 case "cancelled":case "canceled":case "отменена":return "cancelled";
 case "completed":case "завершена":return "completed";
 default:return "unknown";
 }}
 static JSONObject normalize(JSONObject row,boolean appointment) throws JSONException {
 JSONObject out=new JSONObject();
 String id=row.optString("id","").trim();
 if(id.isEmpty())return null;
 out.put("platform","avito");out.put("type",appointment?"appointment.observed":"message.observed");out.put("id",id);
 for(String f:new String[]{"listing-id","conversation-id"}){String v=row.optString(f,"").trim();if(!v.isEmpty())out.put(f.replace('-','_'),v);}
 for(String field:appointment?new String[]{"client-id","client-name","provider-id","provider-name","total-price","currency","conversation-id"}:new String[]{"sender-id","sender-name"}){String value=row.optString(field,"").trim();if(!value.isEmpty())out.put(field.replace('-','_'),value);}
 if(!appointment){String timestamp=date(row.optString("timestamp",""));if(timestamp!=null)out.put("timestamp",timestamp);}
 if(appointment){
 String start=date(row.optString("start","")),end=date(row.optString("end",""));
 if(start!=null)out.put("start",start);if(end!=null)out.put("end",end);
 if(start!=null&&end!=null){long seconds=Duration.between(java.time.Instant.parse(start),java.time.Instant.parse(end)).getSeconds();if(seconds>=0)out.put("duration_seconds",seconds);}
 JSONArray services=row.optJSONArray("services");if(services!=null){JSONArray normalized=new JSONArray();for(int i=0;i<services.length();i++){JSONObject service=services.optJSONObject(i);if(service==null)continue;JSONObject item=new JSONObject();for(String field:new String[]{"id","name","price","currency","quantity","duration_seconds"})if(service.has(field)&&!service.isNull(field))item.put(field,service.get(field));if(item.length()>0)normalized.put(item);}out.put("services",normalized);}
 String raw=row.optString("status","").trim();if(!raw.isEmpty())out.put("status",status(raw));
 }else{
 String direction=row.optString("direction","");if("incoming".equals(direction)||"outgoing".equals(direction))out.put("direction",direction);
 String conversation=row.optString("conversation-id","").trim();if(!conversation.isEmpty())out.put("conversation_id",conversation);
 String body=row.optString("text","");if(!body.isEmpty())out.put("text",body);
 }
 return out;
 }
 private static String canonical(Object v)throws JSONException{
 if(v instanceof JSONObject){JSONObject o=(JSONObject)v;TreeSet<String> keys=new TreeSet<>();o.keys().forEachRemaining(keys::add);StringJoiner j=new StringJoiner(",","{","}");for(String k:keys)j.add(JSONObject.quote(k)+":"+canonical(o.get(k)));return j.toString();}
 if(v instanceof JSONArray){JSONArray a=(JSONArray)v;StringJoiner j=new StringJoiner(",","[","]");for(int i=0;i<a.length();i++)j.add(canonical(a.get(i)));return j.toString();}
 if(v==null||v==JSONObject.NULL)return "null";
 if(v instanceof Number)return JSONObject.numberToString((Number)v);
 if(v instanceof Boolean)return v.toString();
 return JSONObject.quote(v.toString());
 }
 static synchronized boolean changed(JSONObject event){
 String key=new JSONArray().put(event.optString("type")).put(event.optString("conversation_id")).put(event.optString("id")).toString();
 String fingerprint;try{fingerprint=android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(canonical(event).getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);}catch(java.security.NoSuchAlgorithmException|JSONException e){throw new IllegalStateException(e); }
 if(fingerprint.equals(seen.put(key,fingerprint)))return false;
 if(seen.size()>LIMIT){seen.remove(seen.keySet().iterator().next());if(!overflow){overflow=true;DiagnosticLog.add("WARN","Deduplication capacity exceeded; repeats possible");}}
 return true;
 }
 static JSONObject normalizeDialog(JSONObject row)throws JSONException{
 String id=row.optString("id","").trim();if(id.isEmpty())return null;
 JSONObject out=new JSONObject().put("platform","avito").put("type","dialog.observed").put("id",id).put("conversation_id",id);
 for(String f:new String[]{"listing-id","listing-title","participant-name","last-message","listing-price","timestamp"})if(row.has(f))out.put(f.replace('-','_'),row.optString(f));
 String timestamp=date(row.optString("timestamp",""));if(timestamp!=null)out.put("timestamp",timestamp);
 try{int unread=Integer.parseInt(row.optString("unread-count",""));if(unread>=0)out.put("unread_count",unread);}catch(NumberFormatException ignored){}
 return out;
 }
 static synchronized long generation(){return generation;}
 static synchronized boolean matchesSession(String verifiedAccount,long token){return documentVerified&&account!=null&&account.equals(verifiedAccount)&&token==generation;}
 static synchronized boolean acceptStructured(String verifiedAccount,long token,JSONObject page,String kind)throws JSONException{
 if(!matchesSession(verifiedAccount,token))return false;
 JSONArray rows=page.getJSONArray("rows");
 for(int i=0;i<rows.length();i++){JSONObject event=rows.getJSONObject(i);
 if("counters".equals(kind)){if(event.has("unread_count")){int current=event.getInt("unread_count");if(unreadTotal==null)DiagnosticLog.add("MSG","Unread baseline: "+current);else if(unreadTotal!=current)DiagnosticLog.add("MSG","Unread total changed: "+unreadTotal+" -> "+current);unreadTotal=current;}continue;}
 event.put("platform","avito");publish(event,true);
 }
 DiagnosticLog.add("DOM","Structured "+kind+": accepted="+rows.length()+" rejected="+page.optInt("rejected")+" hasMore="+page.optString("has_more","unknown"));
 return true;
 }
 private static void publish(JSONObject event,boolean structured)throws JSONException{
 if(BuildConfig.DEBUG&&structured)ResearchCatalog.entity(event.optString("type"),event);
 if(structured&&documentVerified&&account!=null&&sink!=null){try{String key=android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(canonical(event).getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);sink.submit(account,key,event);}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
 if(authenticated()&&!event.optString("conversation_id").isEmpty()&&event.toString().length()<=MERGE_CHAR_LIMIT){
 String key=new JSONArray().put(event.optString("type")).put(event.optString("conversation_id")).put(event.optString("id")).toString();
 JSONObject old=merged.get(key),next=old==null?new JSONObject():new JSONObject(old.toString());
 Set<String> owned=authoritative.computeIfAbsent(key,k->new HashSet<>());Iterator<String> fields=event.keys();while(fields.hasNext()){String f=fields.next();if(!event.isNull(f)&&(structured||!owned.contains(f)||f.equals("unread_count"))){next.put(f,event.get(f));if(structured)owned.add(f);}}
 if(old!=null)mergeChars-=old.toString().length()+key.length();
 merged.put(key,next);mergeChars+=next.toString().length()+key.length();while(merged.size()>512||mergeChars>MERGE_CHAR_LIMIT){String evicted=merged.keySet().iterator().next();mergeChars-=merged.remove(evicted).toString().length()+evicted.length();authoritative.remove(evicted);}event=next;
 }
 JSONObject transition=authenticated()?index.observe(event):null;
 if(changed(event))DiagnosticLog.add(event.optString("type").startsWith("appointment")?"APPT":"MSG",event.toString());
 if(transition!=null)DiagnosticLog.add("MSG",transition.toString());
 }
 static synchronized int mergeSize(){return merged.size();}
 static synchronized int mergeChars(){return mergeChars;}
 static synchronized void logDialogs(JSONArray rows)throws JSONException{
 if(rows==null)return;for(int i=0;i<rows.length();i++){JSONObject row=rows.optJSONObject(i);if(row==null)continue;JSONObject event=normalizeDialog(row);if(event!=null){publish(event,false);}}
 }
 static synchronized void logRows(JSONArray rows,boolean appointment) throws JSONException {
 if(rows==null)return;
 for(int i=0;i<rows.length();i++){
 JSONObject row=rows.optJSONObject(i);if(row==null)continue;JSONObject event=normalize(row,appointment);if(event==null)continue;
 
 publish(event,false);
 }
 }
}
