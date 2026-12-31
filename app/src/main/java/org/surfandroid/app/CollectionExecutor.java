package org.surfandroid.app;
import android.content.Context;
import org.json.*;
final class CollectionExecutor {
 private final Context context;
 private boolean collecting;
 private final AccountResolver resolver;
 CollectionExecutor(Context c){context=c.getApplicationContext();resolver=new AccountResolver(context);}
 void tick(){
 String account=ObservedEvent.verifiedAccount();
 if(collecting||BrowserSession.busy()||!BrowserSession.detached())return;
 if(account==null){resolver.tick();return;}
 CollectionScheduler.Task task;
 CollectionScheduler q=new CollectionScheduler(context);
 try{task=q.next(account);if(task!=null)q.defer(task,System.currentTimeMillis()+60000L);}finally{q.close();}
 if(task==null)return;
 DiagnosticLog.add("CORE","Collection dispatch: "+task.kind);
 if("bookings".equals(task.kind)){BookingCollection.start(context,task);return;}
 if("booking_details".equals(task.kind)){BookingDetailsCollection.start(context,task);return;}
 if("messages".equals(task.kind)){startMessages(task);return;}
 if("dialogs".equals(task.kind)){
 BrowserSession.executeLocal(context,"https://www.avito.ru/profile/messenger","document.readyState",value->{if(value==null)DiagnosticLog.add("WARN","Dialog navigation failed; task retained");});
 }
 }
 private void startMessages(CollectionScheduler.Task task){
 if(!task.target.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}"))return;
 CollectionScheduler q=new CollectionScheduler(context);
 String checkpoint;
 try{checkpoint=q.checkpoint(task.account,task.target);}finally{q.close();}
 collecting=true;
 fetchPage(task,new MessageCollector(checkpoint),new JSONArray(),null,0);
 }
 private void fetchPage(CollectionScheduler.Task task,MessageCollector collector,JSONArray rows,String cursor,int bytes){
 if(!task.account.equals(ObservedEvent.verifiedAccount())){collecting=false;return;}
 try{
 JSONObject request=new JSONObject().put("channelId",task.target).put("order",0).put("limit",100);
 if(cursor!=null)request.put("cursor",cursor);
 String script="(async()=>{const r=await fetch('/web/2/messenger/getUserVisibleMessages',{method:'POST',credentials:'same-origin',headers:{'Content-Type':'application/json'},body:JSON.stringify("+request.toString()+")});if(!r.ok)throw Error('HTTP '+r.status);const t=await r.text();if(t.length>262144)throw Error('Page limit');return t})()";
 boolean accepted=BrowserSession.executeLocal(context,"https://www.avito.ru/profile/messenger",script,value->{
 try{
 if(value==null||!task.account.equals(ObservedEvent.verifiedAccount()))throw new JSONException("Session interrupted");
 String raw=new JSONArray(value).getString(0);
 Object decoded=new JSONTokener(raw).nextValue();
 JSONObject payload=decoded instanceof JSONObject?(JSONObject)decoded:new JSONObject((String)decoded);
 int total=bytes+raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
 if(total>1048576)throw new JSONException("History byte limit");
 JSONObject page=new StructuredRuntime(new AdapterStore(context,AdapterUpdates.trustedKey(context)).load("structured")).parse(payload,"messages",task.target);
 JSONArray added=collector.accept(page);
 CollectionScheduler partial=new CollectionScheduler(context);try{partial.saveMessagePage(task,added);}finally{partial.close();}
 for(int i=0;i<added.length();i++)rows.put(added.getJSONObject(i));
 if(collector.finished()){
 CollectionScheduler q=new CollectionScheduler(context);
 try{if(rows.length()>0)q.commitMessages(task,rows,rows.getJSONObject(0).getString("id"));else q.finishEmptyMessages(task);}finally{q.close();}
 collecting=false;
 }else{
 String next=page.getString("cursor");
 new android.os.Handler(android.os.Looper.getMainLooper()).post(()->fetchPage(task,collector,rows,next,total));
 }
 }catch(Exception e){collecting=false;DiagnosticLog.add("WARN","Message collection failed; task retained");}
 });
 if(!accepted)collecting=false;
 }catch(Exception e){collecting=false;DiagnosticLog.add("WARN","Message request failed; task retained");}
 }
 static void observedDialogs(Context c,JSONArray rows)throws JSONException{
 String account=ObservedEvent.verifiedAccount();if(account==null)return;
 CollectionScheduler q=new CollectionScheduler(c);
 try{CollectionScheduler.Task task=q.pendingDialogs(account);if(task!=null)q.commitDialogs(task,rows);else q.saveDialogs(account,rows);}finally{q.close();}
 }
}
