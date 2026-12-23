package org.surfandroid.app;
import android.webkit.WebView;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
final class DomObserver {
 private final Handler handler=new Handler(Looper.getMainLooper());
 private WebView web;
 private int generation;
 private static final String KEY="__surfDomObserver";
 static String installScript(){
 return "(()=>{if(window."+KEY+")return true;const s={dirty:true,changes:0};"+
 "s.observer=new MutationObserver(records=>{s.dirty=true;s.changes=Math.min(100000,s.changes+records.length)});"+
 "s.observer.observe(document.documentElement,{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['data-marker','data-message-id','data-appointment-id','data-direction','data-status','data-start','data-end','data-conversation-id','data-service-id','data-service-name','data-service-price','data-service-currency','data-service-quantity','data-service-duration-seconds']});window."+KEY+"=s;return true})()";
 }
 static String drainScript(){return drainScript(false);}
 static String drainScript(boolean includeText){
 return "(()=>{const s=window."+KEY+";if(!s)return null;if(!s.dirty)return {changes:0};s.dirty=false;const changes=s.changes;s.changes=0;"+
 "const count=(q)=>Math.min(1000,document.querySelectorAll(q).length);const read=(q,id,fields)=>Array.from(document.querySelectorAll(q)).slice(0,100).filter(e=>e.hasAttribute(id)).map(e=>{const o={id:e.getAttribute(id).slice(0,128)};for(const f of fields){const v=e.getAttribute(f);if(v!==null)o[f.slice(5)]=v.slice(0,128)}if(id==='data-message-id'){const body=e.querySelector('[data-message-text]');if(body)o.text=(body.textContent||'')}if(id==='data-appointment-id'){const nodes=e.querySelectorAll('[data-service-id],[data-service-name]');if(nodes.length)o.services=Array.from(nodes).slice(0,100).map(n=>{const item={};for(const f of ['id','name','price','currency','quantity','duration-seconds']){const v=n.getAttribute('data-service-'+f);if(v!==null)item[f.replace('-','_')]=v}return item})}return o});return {messageRows:read("+JSONObject.quote(AvitoMessaging.SELECTOR)+",\'data-message-id\',[\'data-direction\',\'data-conversation-id\']),appointmentRows:read("+JSONObject.quote(AvitoAppointments.SELECTOR)+",\'data-appointment-id\',[\'data-start\',\'data-end\',\'data-status\']),changes,messages:count("+JSONObject.quote(AvitoMessaging.SELECTOR)+"),appointments:count("+JSONObject.quote(AvitoAppointments.SELECTOR)+")}})()";
 }
 void start(WebView v){stop();web=v;int token=generation;v.evaluateJavascript(installScript(),raw->{if(token!=generation)return;if("true".equals(raw)){DiagnosticLog.add("DOM","Observer installed");schedule(token);}else DiagnosticLog.add("WARN","Observer installation failed");});}
 void stop(){generation++;handler.removeCallbacksAndMessages(null);WebView old=web;web=null;if(old!=null)old.evaluateJavascript("(()=>{const s=window."+KEY+";if(s){s.observer.disconnect();delete window."+KEY+"}})()",null);}
 void abandon(){ObservedEvent.reset();generation++;handler.removeCallbacksAndMessages(null);web=null;}
 private void schedule(int token){handler.postDelayed(()->drain(token),2000);}
 private void drain(int token){
 WebView v=web;if(token!=generation||v==null)return;
 v.evaluateJavascript(drainScript(ObservedEvent.showText()),raw->{if(token!=generation||web!=v)return;
 try{JSONObject data=new JSONObject(raw);if(data.has("messages")){DiagnosticLog.add("DOM","Mutation records: "+data.optInt("changes"));DiagnosticLog.add("MSG","Candidate nodes: "+data.optInt("messages"));DiagnosticLog.add("APPT","Candidate nodes: "+data.optInt("appointments"));ObservedEvent.logRows(data.optJSONArray("messageRows"),false);ObservedEvent.logRows(data.optJSONArray("appointmentRows"),true);}}
 catch(Exception e){DiagnosticLog.add("WARN","Observer unavailable");return;}
 schedule(token);});
 }
}
