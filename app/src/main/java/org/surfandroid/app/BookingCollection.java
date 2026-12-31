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
  final Set<String> ids=new HashSet<>(),cursors=new HashSet<>(),missingPhones=new HashSet<>();
  final YearMonth reference=YearMonth.now(ZoneId.of("Europe/Moscow"));
  String document,failure="";
  long generation;
  int pages,unknown;
  boolean terminal;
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
   "if(!await until(()=>window[key],20000))return {reason:'initial_not_observed'};"+
   "const deadline=Date.now()+80000;"+
   "const attempted=new Set();const reveal=async()=>{const p=window[key];if(!p||p.phonePaused)return;for(const id of (p.missingPhones||[])){if(Date.now()>=deadline||window[key]?.phonePaused||attempted.has(id))continue;const card=[...document.querySelectorAll('[data-marker=\\\"card-cell\\\"]')].filter(n=>n.getClientRects().length&&[...n.querySelectorAll('a[href]')].some(a=>{try{const u=new URL(a.href,location.href);return u.origin===location.origin&&u.pathname==='/service/booking/'+id}catch(e){return false}}));if(card.length!==1)continue;const links=[...card[0].querySelectorAll('a,button,[role=button]')].filter(e=>e.getClientRects().length&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&/^(Показать номер|Показать телефон)$/i.test(e.textContent.trim()));if(links.length!==1)continue;attempted.add(id);links[0].click();await until(()=>window[key]?.phonePaused||!(window[key]?.missingPhones||[]).includes(id)||!links[0].isConnected||! /^(Показать номер|Показать телефон)$/i.test(links[0].textContent.trim()),Math.min(800,Math.max(0,deadline-Date.now())));}};"+
   "for(let i=0;i<100&&Date.now()<deadline;i++){await reveal();const p=window[key];if(p.state==='complete'||p.state==='failed')return {reason:p.state};"+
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

 // Re-publish persisted state after the document is ready, including early responses.
 static void documentReady(WebView v){
 Run run=active;
 if(run!=null&&(run.pages>0||!run.failure.isEmpty()))publish(v,run);
 }
 private static void publish(WebView v,Run run){
  if(!BrowserSession.isCurrentScenario(v,URL))return;
  String state=!run.failure.isEmpty()?"failed":run.terminal?"complete":"more";
  boolean paused=ClientStore.contactsPaused(v.getContext(),run.task.account);
  v.evaluateJavascript("window["+JSONObject.quote(run.signal)+"]={state:"+JSONObject.quote(state)+",pages:"+run.pages+",phonePaused:"+paused+",missingPhones:"+new JSONArray(run.missingPhones)+"}",null);
 }

 static void acceptObservedPhone(WebView v,String document,JSONObject data){
  Run run=active;
  if(run==null||!BrowserSession.isCurrentScenario(v,URL)||!run.task.account.equals(ObservedEvent.verifiedAccount())||!Objects.equals(run.document,document)||run.generation!=ObservedEvent.generation())return;
  int status=data.optInt("status",0);
  if(status==401||status==403||status==429){ClientStore.pauseContacts(v.getContext(),run.task.account,"access_"+status);publish(v,run);return;}
  if(status!=200||ClientStore.contactsPaused(v.getContext(),run.task.account))return;
  JSONObject body=data.optJSONObject("body"),success=body==null?null:body.optJSONObject("success"),content=success==null?null:success.optJSONObject("content");
  if(content==null)return;
  String id=content.optString("orderId"),phone=BookingPhoneResolver.normalize(content.optString("phone"));
  if(!run.missingPhones.contains(id)||phone==null)return;
  ClientStore.savePhone(v.getContext(),run.task.account,id,phone);
  if(phone.equals(ClientStore.phone(v.getContext(),run.task.account,id))){run.missingPhones.remove(id);trace("phone.saved source=list");publish(v,run);}
 }
 static void acceptObservedPage(WebView v,String document,JSONObject data){
  Run run=active;
  if(run==null||!run.failure.isEmpty()||run.terminal)return;
 if(!BrowserSession.isCurrentScenario(v,URL)){trace("response_ignored scenario_mismatch");return;}
  if(!run.task.account.equals(ObservedEvent.verifiedAccount())){run.failure="account_changed";publish(v,run);return;}
  if(document==null||document.isEmpty())return;
  JSONArray query=data.optJSONArray("query");
  boolean continuation=false;
  if(query!=null)for(int i=0;i<query.length();i++)if("page".equals(query.optString(i)))continuation=true;
  if(run.pages==0&&continuation){trace("response_ignored initial_missing");return;}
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

 static boolean hasNewRows(JSONArray rows,Set<String> seen)throws JSONException{
  for(int i=0;i<rows.length();i++)if(!seen.contains(rows.getJSONObject(i).getString("id")))return true;
  return false;
 }

 private static void accept(Context c,Run run,JSONObject payload)throws Exception{
  JSONObject parsed=BookingParser.parse(payload);
  JSONArray links=parsed.getJSONArray("next_pages"),rows=parsed.getJSONArray("rows");
  trace("parsed rows="+rows.length()+" rejected="+parsed.getInt("rejected")+" links="+links.length());
  if(parsed.getInt("rejected")!=0||links.length()>1)throw new JSONException("Unsupported catalog page");
  if(links.length()==1&&run.cursors.contains(links.getString(0))){trace("response_ignored repeated_cursor");return;}
  if(run.pages>0&&!hasNewRows(rows,run.ids)){trace("response_ignored no_new_rows");return;}
  JSONArray selected=new JSONArray();
  // Collection always retains every observed booking; date ranges belong to export only.
  for(int i=0;i<rows.length();i++){
   JSONObject row=rows.getJSONObject(i);
   run.ids.add(row.getString("id"));
   YearMonth month=DecemberExport.bookingMonth(row.optString("date"),row.optString("status"),run.reference);
   LocalDate day=month==null?null:DecemberExport.bookingDay(row.optString("date"),month);
   if(day==null)run.unknown++;
   else row.put("booking_date",day.toString());
   row.put("account_id",run.task.account);selected.put(row);
  }
  CollectionScheduler q=new CollectionScheduler(c);
  try{
   q.saveBookings(run.task,selected,false);
   for(int i=0;i<selected.length();i++){String id=selected.getJSONObject(i).getString("id");if(ClientStore.phone(c,run.task.account,id)==null)run.missingPhones.add(id);else run.missingPhones.remove(id);}
   if(links.length()==1)run.cursors.add(links.getString(0));
   run.pages++;
   run.terminal=links.length()==0;
   q.bookingProgress(run.task,"running",run.pages,run.ids.size(),"");
  }finally{q.close();}
  trace("saved rows="+selected.length()+" pages="+run.pages+" unknown_dates="+run.unknown);

 }

 private static void finish(Context c,Run run,String value){
  if(active!=run)return;
  try{
   String reason=run.failure;
   if(!run.task.account.equals(ObservedEvent.verifiedAccount()))reason="account_changed";
   else if(reason.isEmpty()&&value==null)reason="scenario_interrupted";
    else if(reason.isEmpty()&&!run.terminal){
    try{reason=new JSONObject(new JSONArray(value).getString(0)).optString("reason","incomplete");}
    catch(Exception e){reason="incomplete";}
    if(!Arrays.asList("wrong_page","initial_not_observed","invalid_state","list_not_visible","no_continuation_observed","traversal_limit").contains(reason))reason="incomplete";
   }
   CollectionScheduler q=new CollectionScheduler(c);
   try{
    if(reason.isEmpty()&&run.terminal){
     q.finishBookings(run.task,run.pages,run.ids.size());trace("finished pages="+run.pages+" unique_rows="+run.ids.size());
    }else{
     q.bookingProgress(run.task,"partial",run.pages,run.ids.size(),reason);
     // Retry observation timeouts conservatively; keep contract failures paused.
     q.defer(run.task,("scenario_interrupted".equals(reason)||"initial_not_observed".equals(reason))?System.currentTimeMillis()+300000L:"no_continuation_observed".equals(reason)?System.currentTimeMillis()+3600000L:Long.MAX_VALUE);
     trace("incomplete reason="+reason+" pages="+run.pages);
     DiagnosticLog.add("WARN","Booking collection incomplete: "+reason);
    }
   }finally{q.close();}
  }catch(RuntimeException e){trace("finish.failed "+e.getClass().getSimpleName());}
  finally{active=null;}
 }
}
