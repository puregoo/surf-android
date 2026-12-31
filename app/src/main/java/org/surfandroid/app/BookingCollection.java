package org.surfandroid.app;

import android.content.Context;
import android.webkit.WebView;
import org.json.*;
import java.time.*;
import java.util.*;

final class BookingCollection {
 static final String URL="https://www.avito.ru/service/bookings";
 private static Run active;
 private static final class Run {
  final CollectionScheduler.Task task;
  final String signal="__surf_catalog_"+UUID.randomUUID().toString().replace("-","");
  final Set<String> ids=new HashSet<>(),cursors=new HashSet<>();
  final YearMonth reference=YearMonth.now(ZoneId.of("Europe/Moscow"));
  String document,failure="";
  long generation;
  int pages,unknown;
  boolean terminal,syncFailed;
  Run(CollectionScheduler.Task t){task=t;}
 }
 private static void trace(String message){ResearchLog.add("LIFECYCLE","booking.collection "+message);}
 static boolean busy(){return active!=null;}

 // The request shape of the continuation is not established (HTTP 400).
 // Drive only the existing visible list and observe the site's own response.
 // No synthesized requests, header changes or repeated requests after a failure.
 static String traversalScript(String signal){
  if(signal==null||!signal.matches("__surf_catalog_[a-z0-9]{32}"))throw new IllegalArgumentException("Invalid signal");
  return "(async()=>{const key="+JSONObject.quote(signal)+";const sleep=ms=>new Promise(r=>setTimeout(r,ms));"+
   "const until=async(test,ms)=>{const end=Date.now()+ms;while(Date.now()<end){if(test())return true;await sleep(250)}return !!test()};"+
   "if(location.origin!=='https://www.avito.ru'||location.pathname!=='/service/bookings')return {reason:'wrong_page'};"+
   "if(!await until(()=>window[key],12000))return {reason:'initial_not_observed'};"+
   "const deadline=Date.now()+80000;"+
   "for(let i=0;i<100&&Date.now()<deadline;i++){const p=window[key];if(p.state==='complete'||p.state==='failed')return {reason:p.state};"+
   "if(p.state!=='more')return {reason:'invalid_state'};"+
   "const cards=[...document.querySelectorAll('[data-marker=\\\"card-cell\\\"]')].filter(n=>n.getClientRects().length>0);"+
   "if(!cards.length)return {reason:'list_not_visible'};"+
   "const last=cards[cards.length-1];last.scrollIntoView({block:'end',inline:'nearest',behavior:'auto'});"+
   "let box=last.parentElement;while(box&&box!==document.body){const style=getComputedStyle(box);if(/auto|scroll/.test(style.overflowY)&&box.scrollHeight>box.clientHeight+1)break;box=box.parentElement;}"+
   "if(box&&box!==document.body)box.scrollTop=box.scrollHeight;else window.scrollTo(0,document.documentElement.scrollHeight);"+
   "if(!await until(()=>window[key]&&(window[key].pages!==p.pages||window[key].state!=='more'),8000))return {reason:'no_continuation_observed'};"+
   "}return {reason:'traversal_limit'}})()";
 }

 static void start(Context c,CollectionScheduler.Task task){
  if(active!=null)return;
  Run run=new Run(task);active=run;
  try{
   CollectionScheduler q=new CollectionScheduler(c);
   try{q.bookingProgress(task,"running",0,0,"");}finally{q.close();}
   trace("start scope="+(task.target.isEmpty()?"all":task.target));
   if(!BrowserSession.executeLocal(c,URL,traversalScript(run.signal),110000L,value->finish(c,run,value))){
    run.failure="browser_unavailable";finish(c,run,null);
   }
  }catch(RuntimeException e){run.failure="start_failed";finish(c,run,null);}
 }

 private static void publish(WebView v,Run run){
  if(!BrowserSession.isCurrentScenario(v,URL))return;
  String state=!run.failure.isEmpty()?"failed":run.terminal?"complete":"more";
  v.evaluateJavascript("window["+JSONObject.quote(run.signal)+"]={state:"+JSONObject.quote(state)+",pages:"+run.pages+"}",null);
 }

 static void acceptObservedPage(WebView v,String document,JSONObject data){
  Run run=active;
  if(run==null||!run.failure.isEmpty()||run.terminal||!BrowserSession.isCurrentScenario(v,URL))return;
  if(!run.task.account.equals(ObservedEvent.verifiedAccount())){run.failure="account_changed";publish(v,run);return;}
  if(document==null||document.isEmpty())return;
  JSONArray query=data.optJSONArray("query");
  boolean continuation=false;
  if(query!=null)for(int i=0;i<query.length();i++)if("page".equals(query.optString(i)))continuation=true;
  if(run.pages==0&&continuation||run.pages>0&&!continuation)return;
  if(run.document!=null&&(!run.document.equals(document)||run.generation!=ObservedEvent.generation()))return;
  run.document=document;run.generation=ObservedEvent.generation();
  int http=data.optInt("status",0);
  if(http!=200){run.failure="http_"+http;trace("http="+http);publish(v,run);return;}
  try{
   JSONObject body=data.optJSONObject("body");if(body==null)throw new JSONException("Missing body");
   accept(v.getContext(),run,body);
  }catch(Exception e){run.failure="invalid_or_unsaved_page";trace("page.failed "+e.getClass().getSimpleName());}
  publish(v,run);
 }

 private static void accept(Context c,Run run,JSONObject payload)throws Exception{
  JSONObject parsed=BookingParser.parse(payload);
  JSONArray links=parsed.getJSONArray("next_pages"),rows=parsed.getJSONArray("rows");
  trace("parsed rows="+rows.length()+" rejected="+parsed.getInt("rejected")+" links="+links.length());
  if(parsed.getInt("rejected")!=0||links.length()>1)throw new JSONException("Unsupported catalog page");
  if(links.length()==1&&!run.cursors.add(links.getString(0)))throw new JSONException("Repeated continuation");
  JSONArray selected=new JSONArray();
  LocalDate from=null,to=null;
  if(!run.task.target.isEmpty()){
   String[] bounds=run.task.target.split("/",-1);if(bounds.length!=2)throw new JSONException("Invalid collection period");
   from=LocalDate.parse(bounds[0]);to=LocalDate.parse(bounds[1]);if(from.isAfter(to))throw new JSONException("Invalid period");
  }
  for(int i=0;i<rows.length();i++){
   JSONObject row=rows.getJSONObject(i);
   run.ids.add(row.getString("id"));
   YearMonth month=DecemberExport.bookingMonth(row.optString("date"),row.optString("status"),run.reference);
   LocalDate day=month==null?null:DecemberExport.bookingDay(row.optString("date"),month);
   if(day==null){run.unknown++;if(from!=null)continue;}
   else{
    row.put("booking_date",day.toString());
    if(from!=null&&(day.isBefore(from)||day.isAfter(to)))continue;
   }
   row.put("account_id",run.task.account);selected.put(row);
  }
  JSONArray eventRows=new JSONArray(selected.toString());
  CollectionScheduler q=new CollectionScheduler(c);
  try{
   q.saveBookings(run.task,selected,false);
   run.pages++;
   run.terminal=links.length()==0;
   q.bookingProgress(run.task,"running",run.pages,run.ids.size(),"");
  }finally{q.close();}
  trace("saved rows="+selected.length()+" pages="+run.pages+" unknown_dates="+run.unknown);
  try(VerifiedEventSink sink=new VerifiedEventSink(c)){
   for(int i=0;i<eventRows.length();i++){
    JSONObject row=eventRows.getJSONObject(i);
    String fingerprint=android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(row.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
    sink.submit(run.task.account,fingerprint,row);
   }
  }catch(Exception e){run.syncFailed=true;trace("outbox.failed "+e.getClass().getSimpleName());}
 }

 private static void finish(Context c,Run run,String value){
  if(active!=run)return;
  try{
   String reason=run.failure;
   if(!run.task.account.equals(ObservedEvent.verifiedAccount()))reason="account_changed";
   else if(reason.isEmpty()&&value==null)reason="scenario_interrupted";
   else if(reason.isEmpty()&&run.terminal&&run.unknown>0&&!run.task.target.isEmpty())reason="unclassified_dates";
   else if(reason.isEmpty()&&!run.terminal){
    try{reason=new JSONObject(new JSONArray(value).getString(0)).optString("reason","incomplete");}
    catch(Exception e){reason="incomplete";}
    if(!Arrays.asList("wrong_page","initial_not_observed","invalid_state","list_not_visible","no_continuation_observed","traversal_limit").contains(reason))reason="incomplete";
   }
   CollectionScheduler q=new CollectionScheduler(c);
   try{
    if(reason.isEmpty()&&run.terminal&&!run.syncFailed){
     q.finishBookings(run.task,run.pages,run.ids.size());trace("finished pages="+run.pages+" unique_rows="+run.ids.size());
    }else{
     boolean syncOnly=reason.isEmpty()&&run.terminal&&run.syncFailed;
     if(syncOnly)reason="outbox_pending";
     q.bookingProgress(run.task,syncOnly?"sync_pending":"partial",run.pages,run.ids.size(),reason);
     // A failed contract or unobserved continuation is not retried automatically.
     q.defer(run.task,syncOnly||"scenario_interrupted".equals(reason)||"initial_not_observed".equals(reason)?System.currentTimeMillis()+300000L:Long.MAX_VALUE);
     trace("incomplete reason="+reason+" pages="+run.pages);
     DiagnosticLog.add("WARN","Booking collection incomplete: "+reason);
    }
   }finally{q.close();}
  }catch(RuntimeException e){trace("finish.failed "+e.getClass().getSimpleName());}
  finally{active=null;}
 }
}
