package org.surfandroid.app;

import android.content.Context;
import android.webkit.WebView;
import org.json.JSONObject;
import java.util.UUID;

// Use the normal authenticated booking card and its observed response, not an invented request.
final class BookingDetailsCollection {
 private static Run active;
 private static final class Run {
  final CollectionScheduler.Task task;
  final String url,signal;
  boolean saved,failed;
  int http;
  Run(CollectionScheduler.Task t){task=t;url="https://www.avito.ru/service/booking/"+t.target;signal="__surf_details_"+UUID.randomUUID().toString().replace("-","");}
 }
 static void start(Context c,CollectionScheduler.Task task){
  if(active!=null||!task.target.matches("[0-9]{1,32}"))return;
  Run r=new Run(task);active=r;
  String key=JSONObject.quote(r.signal);
  String script="(async()=>{const k="+key+",end=Date.now()+8000;while(Date.now()<end){if(window[k])return window[k];await new Promise(r=>setTimeout(r,200))}return 'not_observed'})()";
  try{
   if(!BrowserSession.executeLocal(c,r.url,script,20000L,value->finish(c,r)))finish(c,r);
  }catch(RuntimeException e){finish(c,r);}
 }
 private static void finish(Context c,Run r){
  if(active!=r)return;
  active=null;
  if(r.saved)return;
  if(!r.task.account.equals(ObservedEvent.verifiedAccount()))return;
  CollectionScheduler q=new CollectionScheduler(c);
  try{
   if(r.http==401||r.http==403||r.http==429)q.deferDetailsForAccount(r.task.account,r.http==429?System.currentTimeMillis()+3600000L:Long.MAX_VALUE);
   else q.defer(r.task,System.currentTimeMillis()+3600000L);
  }finally{q.close();}
  ResearchLog.add("LIFECYCLE","booking.details incomplete http="+r.http);
 }
 static void documentReady(WebView v){Run r=active;if(r!=null&&(r.saved||r.failed))publish(v,r);}
 private static void publish(WebView v,Run r){
  if(BrowserSession.isCurrentScenario(v,r.url))v.evaluateJavascript("window["+JSONObject.quote(r.signal)+"]="+JSONObject.quote(r.saved?"saved":"failed"),null);
 }
 static void observe(WebView v,String id,JSONObject response){
  Run r=active;
  if(r==null||r.saved||r.failed||!r.task.target.equals(id)||!BrowserSession.isCurrentScenario(v,r.url))return;
  if(!r.task.account.equals(ObservedEvent.verifiedAccount()))return;
  r.http=response.optInt("status",0);
  try{
   if(r.http!=200||response.optJSONObject("body")==null)throw new org.json.JSONException("Unusable detail response");
   JSONObject detail=BookingDetailsParser.parse(response.getJSONObject("body"),id);
   CollectionScheduler q=new CollectionScheduler(v.getContext());
   try{r.saved=q.saveBookingDetails(r.task,detail);}finally{q.close();}
   r.failed=!r.saved;
  }catch(Exception e){r.failed=true;}
  ResearchLog.add("LIFECYCLE","booking.details "+(r.saved?"saved":"failed")+" http="+r.http);
  publish(v,r);
 }
}
