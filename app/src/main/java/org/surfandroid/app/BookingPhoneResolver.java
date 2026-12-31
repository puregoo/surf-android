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
 // Contact tasks navigate to the normal card and use its visible action.
 static void tick(Context c){
 if(BrowserSession.busy()||!BrowserSession.detached())return;
 String account=ObservedEvent.verifiedAccount();if(account==null)return;
 ClientStore.ContactTask task=ClientStore.claimContact(c,account,System.currentTimeMillis());
 if(task==null||!task.booking.matches("[0-9]{1,32}")||!ClientStore.needsContact(c,task))return;
 String url="https://www.avito.ru/service/booking/"+task.booking;
 BrowserSession.executeLocal(c,url,visiblePhoneScript(task.booking),20000L,value->{
 if(!account.equals(ObservedEvent.verifiedAccount())||value==null)return;
 try{applyResult(c,task,new JSONObject(new JSONArray(value).getString(0)));}catch(Exception e){DiagnosticLog.add("WARN","Contact result could not be saved");}
 });
 }
 static String visiblePhoneScript(String booking){
 if(!booking.matches("[0-9]{1,32}"))throw new IllegalArgumentException("Invalid booking");
 return "(async()=>{const id="+JSONObject.quote(booking)+",end=Date.now()+8000;let clicked=false;"+
 "const read=()=>{const fields=[...document.querySelectorAll('[data-marker=\"booking-card-contact-phone\"]')].filter(e=>e.getClientRects().length);return fields.length===1?fields[0]:null};"+
 "while(Date.now()<end){if(location.pathname!=='/service/booking/'+id)return {kind:'retry'};const field=read();if(field){const text=field.textContent.trim();if(/^[+78][0-9 ()\\s-]+$/.test(text)&&text.replace(/[^0-9]/g,'').length===11)return {kind:'ok',booking:id,phone:text};if(!clicked){const links=[field,...field.querySelectorAll('a,button,[role=button]')].filter(e=>e.matches('a,button,[role=button]')&&e.getClientRects().length&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&/^(Показать номер|Показать телефон)$/i.test(e.textContent.trim()));if(links.length===1){clicked=true;links[0].click();}}}await new Promise(r=>setTimeout(r,200));}return {kind:'retry'}})()";
 }
 static void observedPhone(WebView v,String booking,JSONObject data){
 String account=ObservedEvent.verifiedAccount();if(account==null||!booking.matches("[0-9]{1,32}")||!("https://www.avito.ru/service/booking/"+booking).equals(v.getUrl()))return;
 int status=data.optInt("status");if(status==401||status==403||status==429){ClientStore.pauseContacts(v.getContext(),account,"access_"+status);return;}if(status!=200)return;
 JSONObject body=data.optJSONObject("body"),success=body==null?null:body.optJSONObject("success"),content=success==null?null:success.optJSONObject("content");
 if(content==null||!booking.equals(content.optString("orderId")))return;
 String phone=normalize(content.optString("phone"));if(phone!=null)ClientStore.savePhone(v.getContext(),account,booking,phone);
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
