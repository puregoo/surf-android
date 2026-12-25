package org.surfandroid.app;
import android.content.Context;
import org.json.*;
final class BookingCollection {
 private static CollectionScheduler.Task active;
 private static long retryAt;
 static void start(Context c,CollectionScheduler.Task task){
 if(active!=null||android.os.SystemClock.elapsedRealtime()<retryAt)return;
 active=task;retryAt=android.os.SystemClock.elapsedRealtime()+60000;
 if(!BrowserSession.executeLocal(c,"https://www.avito.ru/service/bookings","(async()=>{await new Promise(r=>setTimeout(r,5000));return document.readyState})()",v->{active=null;}))active=null;
 }
 static void accept(Context c,JSONObject payload)throws Exception{
 CollectionScheduler.Task task=active;
 if(task==null||!task.account.equals(ObservedEvent.verifiedAccount()))return;
 JSONObject parsed=BookingParser.parse(payload);
 if(parsed.getInt("rejected")!=0)return;
 JSONArray rows=parsed.getJSONArray("rows");
 try(VerifiedEventSink sink=new VerifiedEventSink(c)){
 for(int i=0;i<rows.length();i++){
 JSONObject row=rows.getJSONObject(i);
 row.put("account_id",task.account);
 String fingerprint=android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(row.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
 sink.submit(task.account,fingerprint,row);
 BookingPhoneResolver.observe(c,row);
 }}
 CollectionScheduler q=new CollectionScheduler(c);
 try{q.saveBookings(task,rows,parsed.getJSONArray("next_pages").length()==0);}finally{q.close();}
 DiagnosticLog.add("CORE","Booking catalog page saved: "+rows.length());
 }
}
