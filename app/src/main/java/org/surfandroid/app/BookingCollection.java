package org.surfandroid.app;
import android.content.Context;
import org.json.*;
final class BookingCollection {
 private static CollectionScheduler.Task active;
 private static long retryAt;
 private static final java.util.ArrayDeque<String> pages=new java.util.ArrayDeque<>();
 private static final java.util.HashSet<String> seen=new java.util.HashSet<>();
 private static boolean failed,received,initialResponse;
 private static void finish(Context c){
 if(active==null)return;
 if(failed||!received||!active.account.equals(ObservedEvent.verifiedAccount())){DiagnosticLog.add("WARN","Booking collection incomplete; task retained");active=null;return;}
 if(pages.isEmpty()){DiagnosticLog.add("CORE","Booking catalog traversal finished: "+seen.size()+" continuation pages");CollectionScheduler q=new CollectionScheduler(c);try{q.complete(active);}finally{q.close();active=null;}return;}
 String next=pages.removeFirst();received=false;initialResponse=false;
 String js="(async()=>{const r=await fetch("+JSONObject.quote(next)+",{credentials:'same-origin'});if(!r.ok)return {http:r.status};const t=await r.text();if(t.length>524288)return {error:'size'};return JSON.parse(t)})()";
 new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if(!BrowserSession.executeLocal(c,"https://www.avito.ru/service/bookings",js,value->{try{Object decoded=new JSONTokener(new JSONArray(value).getString(0)).nextValue();if(!(decoded instanceof JSONObject))throw new JSONException("Invalid page");accept(c,(JSONObject)decoded); }catch(Exception e){failed=true;DiagnosticLog.add("WARN","Booking pagination stopped");}finish(c);})){active=null;}});
 }
 static void start(Context c,CollectionScheduler.Task task){
 if(active!=null||android.os.SystemClock.elapsedRealtime()<retryAt)return;
 active=task;pages.clear();seen.clear();failed=false;received=false;initialResponse=true;retryAt=android.os.SystemClock.elapsedRealtime()+60000;
 if(!BrowserSession.executeLocal(c,"https://www.avito.ru/service/bookings","(async()=>{await new Promise(r=>setTimeout(r,5000));return document.readyState})()",v->{finish(c);}))active=null;
 }
 static void acceptInitial(Context c,JSONObject payload)throws Exception{
 if(!initialResponse||received||active==null)return;
 try{accept(c,payload);}catch(Exception e){failed=true;throw e;}
 }
 private static void accept(Context c,JSONObject payload)throws Exception{
 CollectionScheduler.Task task=active;
 if(task==null||!task.account.equals(ObservedEvent.verifiedAccount()))return;
 JSONObject parsed=BookingParser.parse(payload);
 if(parsed.getInt("rejected")!=0){failed=true;return;}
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
 DiagnosticLog.add("CORE","Booking catalog page saved: "+rows.length());
 try(VerifiedEventSink sink=new VerifiedEventSink(c)){
 for(int i=0;i<eventRows.length();i++){
 JSONObject row=eventRows.getJSONObject(i);
 String fingerprint=android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(row.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
 sink.submit(task.account,fingerprint,row);
 }}
 received=true;
 }
}
