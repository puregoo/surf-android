package org.surfandroid.app;
import android.content.Context;
import org.json.*;
final class BookingCollection {
 private static CollectionScheduler.Task active;
 private static final java.util.ArrayDeque<String> pages=new java.util.ArrayDeque<>();
 private static final java.util.HashSet<String> seen=new java.util.HashSet<>();
 private static boolean failed,received,initialResponse;
 private static void trace(String message){ResearchLog.add("LIFECYCLE","booking.collection "+message);}
 private static void finish(Context c){
 if(active==null)return;
 if(failed||!received||!active.account.equals(ObservedEvent.verifiedAccount())){trace("incomplete failed="+failed+" received="+received+" account_valid="+active.account.equals(ObservedEvent.verifiedAccount()));DiagnosticLog.add("WARN","Booking collection incomplete; task retained");active=null;return;}
 if(pages.isEmpty()){trace("finished continuation_pages="+seen.size());DiagnosticLog.add("CORE","Booking catalog traversal finished: "+seen.size()+" continuation pages");CollectionScheduler q=new CollectionScheduler(c);try{q.complete(active);}finally{q.close();active=null;}return;}
 String next=pages.removeFirst();received=false;initialResponse=false;trace("continuation.start remaining="+pages.size());
 String js=pageScript(next);
 new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if(!BrowserSession.executeLocal(c,"https://www.avito.ru/service/bookings",js,value->{try{Object decoded=new JSONTokener(new JSONArray(value).getString(0)).nextValue();if(!(decoded instanceof JSONObject))throw new JSONException("Invalid page");JSONObject response=(JSONObject)decoded;if(response.has("http")){trace("continuation.http="+response.optInt("http"));throw new JSONException("HTTP failure");}accept(c,response); }catch(Exception e){failed=true;trace("continuation.failed "+e.getClass().getSimpleName());DiagnosticLog.add("WARN","Booking pagination stopped");}finish(c);})){active=null;}});
 }
 // The observed catalog endpoint accepts POST, including its cursor URL.
 static String pageScript(String next){
 if(next==null||!next.startsWith("/api/2/serviceBooking/orders?")||next.length()>2048||next.contains("#"))throw new IllegalArgumentException("Invalid continuation");
 return "(async()=>{const r=await fetch("+JSONObject.quote(next)+",{method:'POST',credentials:'same-origin',redirect:'error'});if(!r.ok)return {http:r.status};const t=await r.text();if(t.length>524288)return {error:'size'};return JSON.parse(t)})()";
 }
 static void start(Context c,CollectionScheduler.Task task){
 if(active!=null)return;
 active=task;pages.clear();seen.clear();failed=false;received=false;initialResponse=true;trace("start scope="+(task.target.isEmpty()?"all":task.target));
 if(!BrowserSession.executeLocal(c,"https://www.avito.ru/service/bookings","(async()=>{await new Promise(r=>setTimeout(r,5000));return document.readyState})()",v->{if(v==null)failed=true;finish(c);}))active=null;
 }
 static void acceptInitial(Context c,JSONObject payload)throws Exception{
 if(!initialResponse||received||active==null)return;
 try{accept(c,payload);}catch(Exception e){failed=true;trace("initial.failed "+e.getClass().getSimpleName());throw e;}
 }
 private static void accept(Context c,JSONObject payload)throws Exception{
 CollectionScheduler.Task task=active;
 if(task==null||!task.account.equals(ObservedEvent.verifiedAccount()))return;
 JSONObject parsed=BookingParser.parse(payload);trace("parsed rows="+parsed.getJSONArray("rows").length()+" rejected="+parsed.getInt("rejected")+" links="+parsed.getJSONArray("next_pages").length());
 if(parsed.getInt("rejected")!=0){DiagnosticLog.add("WARN","Booking page validation rejected "+parsed.getInt("rejected")+" entries");failed=true;return;}
 JSONArray links=parsed.getJSONArray("next_pages");for(int i=0;i<links.length();i++){String link=links.getString(i);if(!link.startsWith("/api/2/serviceBooking/orders?")||link.length()>2048||link.contains("#")){failed=true;continue;}if(seen.add(link)){if(seen.size()>100){failed=true;break;}pages.add(link);}}
 JSONArray rows=parsed.getJSONArray("rows");
 if(!task.target.isEmpty()){
 String[] bounds=task.target.split("/",-1);if(bounds.length!=2)throw new JSONException("Invalid collection period");
 java.time.LocalDate from=java.time.LocalDate.parse(bounds[0]),to=java.time.LocalDate.parse(bounds[1]);
 if(from.isAfter(to))throw new JSONException("Invalid collection period");
 java.time.YearMonth reference=java.time.YearMonth.now(java.time.ZoneId.of("Europe/Moscow"));
 JSONArray selected=new JSONArray();int unknown=0;
 for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);String date=row.optString("date");
 java.time.YearMonth month=DecemberExport.bookingMonth(date,row.optString("status"),reference);
 java.time.LocalDate day=month==null?null:DecemberExport.bookingDay(date,month);
 if(day==null){unknown++;continue;}
 if(!day.isBefore(from)&&!day.isAfter(to))selected.put(row);
 }
 DiagnosticLog.add("CORE","Booking period "+task.target+": selected "+selected.length()+" of "+rows.length()+", unknown dates "+unknown);
 rows=selected;
 }
 // Keep local export independent from synchronization availability.
 for(int i=0;i<rows.length();i++)rows.getJSONObject(i).put("account_id",task.account);
 JSONArray eventRows=new JSONArray(rows.toString());
 CollectionScheduler q=new CollectionScheduler(c);
 try{q.saveBookings(task,rows,false);}finally{q.close();}
 trace("saved rows="+rows.length()+" queued_pages="+pages.size());DiagnosticLog.add("CORE","Booking catalog page saved: "+rows.length());
 try(VerifiedEventSink sink=new VerifiedEventSink(c)){
 for(int i=0;i<eventRows.length();i++){
 JSONObject row=eventRows.getJSONObject(i);
 String fingerprint=android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(row.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
 sink.submit(task.account,fingerprint,row);
 }}
 received=true;trace("outbox.saved rows="+eventRows.length());
 }
}
