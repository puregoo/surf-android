package org.surfandroid.app;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.webkit.WebView;
import org.json.*;
final class BookingPhoneResolver {

 static String normalize(String s){if(s==null||!s.matches("[+0-9 ()\\s\\u00a0\\u202f-]+"))return null;String d=s.replaceAll("[^0-9]","");return d.length()==11&&(d.startsWith("7")||d.startsWith("8"))?"+7"+d.substring(1):null;}
 static void observe(Context c,JSONObject row){
 String account=ObservedEvent.verifiedAccount();if(account!=null)ClientStore.observe(c,account,row);
 }
 static void rereadObserved(Context c,String id,JSONObject payload){
 try{observe(c,BookingDetailsParser.parse(payload,id));}catch(JSONException ignored){}
 }
 // The only request source is a missing-contact task created by catalog persistence.
 static void tick(Context c){
 if(BrowserSession.busy()||!BrowserSession.detached())return;
 String account=ObservedEvent.verifiedAccount();if(account==null)return;
 BrowserSession.runExclusive(done->{
 boolean started=false;
 try{
 if(!account.equals(ObservedEvent.verifiedAccount())||!BrowserSession.detached())return;
 WebView v=BrowserSession.get(c);String url=v.getUrl();
 if(url==null)return;
 android.net.Uri uri=android.net.Uri.parse(url);
 if(!"https".equals(uri.getScheme())||!"www.avito.ru".equals(uri.getHost())||uri.getUserInfo()!=null||(uri.getPort()!=-1&&uri.getPort()!=443))return;
 long generation=ObservedEvent.generation();
 ClientStore.ContactTask task=ClientStore.claimContact(c,account,System.currentTimeMillis());
 if(task==null||!task.booking.matches("[0-9]{1,32}")||!ClientStore.needsContact(c,task)||!ObservedEvent.matchesSession(account,generation))return;
 request(c,v,task,generation,done);started=true;
 }catch(RuntimeException e){DiagnosticLog.add("WARN","Contact task could not start");}
 finally{if(!started)done.run();}
 });
 }
 private static void request(Context c,WebView v,ClientStore.ContactTask task,long generation,Runnable done){
 android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 final boolean[] finished={false};
 Runnable finish=()->{if(!finished[0]){finished[0]=true;done.run();}};
 Runnable watchdog=()->{if(!finished[0]){DiagnosticLog.add("WARN","Contact request timed out");finish.run();}};
 String slot="__surfPhone"+java.util.UUID.randomUUID().toString().replace("-","");
 String key=JSONObject.quote(slot);
 // Reuse the booking contact method from the previous resolver, on the same authenticated origin.
 String js="(()=>{const k="+key+";window[k]=null;const put=v=>window[k]=v;if(location.origin!=='https://www.avito.ru'){put({kind:'blocked'});return true;}const ac=new AbortController();const timeout=setTimeout(()=>ac.abort(),8000);fetch('/api/2/serviceBooking/getPhoneNumber',{signal:ac.signal,method:'POST',credentials:'same-origin',redirect:'manual',headers:{'Content-Type':'application/json'},body:JSON.stringify({orderId:"+JSONObject.quote(task.booking)+"})}).then(async r=>{const http=r.status;if(r.type==='opaqueredirect'||http===0||(http>=300&&http<400)||http===401||http===403||http===429){put({kind:'blocked',http});return;}if(!r.ok){put({kind:http>=500?'retry':'unavailable',http});return;}const t=await r.text();if(t.length>16384){put({kind:'unexpected'});return;}let body;try{body=JSON.parse(t)}catch(e){put({kind:'unexpected'});return;}const p=body?.success?.content;if(!p||typeof p!=='object'){put({kind:'unexpected'});return;}put({kind:'ok',booking:String(p.orderId??''),phone:typeof p.phone==='string'?p.phone:''});}).catch(()=>put({kind:'retry'})).finally(()=>clearTimeout(timeout));return true;})()";
 h.postDelayed(watchdog,12000);
 Runnable poll=new Runnable(){public void run(){
 if(finished[0])return;
 if(!ObservedEvent.matchesSession(task.account,generation)){h.removeCallbacks(watchdog);finish.run();return;}
 try{v.evaluateJavascript("(()=>{const k="+key+",r=window[k];if(r)delete window[k];return r||null})()",raw->{
 if(finished[0])return;
 if(!ObservedEvent.matchesSession(task.account,generation)){h.removeCallbacks(watchdog);finish.run();return;}
 if(raw==null||"null".equals(raw)){h.postDelayed(this,500);return;}
 try{applyResult(c,task,new JSONObject(raw));}
 catch(Exception e){DiagnosticLog.add("WARN","Contact result could not be saved");}
 finally{h.removeCallbacks(watchdog);finish.run();}
 });}catch(RuntimeException e){h.removeCallbacks(watchdog);finish.run();}
 }};
 try{v.evaluateJavascript(js,ignored->{if(!finished[0])h.postDelayed(poll,250);});}
 catch(RuntimeException e){h.removeCallbacks(watchdog);finish.run();throw e;}
 }
 // Package-visible to verify persistence and error handling with synthetic responses in CI.
 static void applyResult(Context c,ClientStore.ContactTask task,JSONObject result){
 if(!ClientStore.needsContact(c,task))return;
 String kind=result.optString("kind","");
 if("ok".equals(kind)){
 if(!task.booking.equals(result.optString("booking"))){
 ClientStore.pauseContacts(c,task.account,"identity_mismatch");DiagnosticLog.add("WARN","Contact lookup paused: response identity mismatch");return;
 }
 String phone=normalize(result.optString("phone"));
 if(phone==null){ClientStore.finishWithoutPhone(c,task);DiagnosticLog.add("CORE","Contact unavailable");return;}
 ClientStore.savePhone(c,task.account,task.booking,phone);
 if(phone.equals(ClientStore.phone(c,task.account,task.booking)))DiagnosticLog.add("CORE","Client contact saved");
 else{ClientStore.finishWithoutPhone(c,task);DiagnosticLog.add("WARN","Contact conflict; existing value retained");}
 return;
 }
 if("blocked".equals(kind)||"unexpected".equals(kind)){
 String reason="blocked".equals(kind)?"access_"+result.optInt("http",0):"unexpected_response";
 ClientStore.pauseContacts(c,task.account,reason);DiagnosticLog.add("WARN","Contact lookup paused: "+reason);return;
 }
 if("unavailable".equals(kind)&&result.optInt("http",0)==400){
 ClientStore.pauseContacts(c,task.account,"invalid_request_contract");DiagnosticLog.add("WARN","Contact lookup paused: HTTP 400 request contract");return;
 }
 if("unavailable".equals(kind)){
 ClientStore.finishWithoutPhone(c,task);DiagnosticLog.add("CORE","Contact unavailable: HTTP "+result.optInt("http",0));return;
 }
 DiagnosticLog.add("WARN","Contact request failed; attempt "+task.attempts+" of 3");
 }
}
