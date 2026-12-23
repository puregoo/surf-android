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
 "s.observer.observe(document.documentElement,{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['data-marker','data-message-id','data-appointment-id']});window."+KEY+"=s;return true})()";
 }
 static String drainScript(){
 return "(()=>{const s=window."+KEY+";if(!s)return null;if(!s.dirty)return {changes:0};s.dirty=false;const changes=s.changes;s.changes=0;"+
 "const count=(q)=>Math.min(1000,document.querySelectorAll(q).length);return {changes,messages:count("+JSONObject.quote(AvitoMessaging.SELECTOR)+"),appointments:count("+JSONObject.quote(AvitoAppointments.SELECTOR)+")}})()";
 }
 void start(WebView v){stop();web=v;int token=generation;v.evaluateJavascript(installScript(),raw->{if(token!=generation)return;if("true".equals(raw)){DiagnosticLog.add("DOM","Observer installed");schedule(token);}else DiagnosticLog.add("WARN","Observer installation failed");});}
 void stop(){generation++;handler.removeCallbacksAndMessages(null);WebView old=web;web=null;if(old!=null)old.evaluateJavascript("(()=>{const s=window."+KEY+";if(s){s.observer.disconnect();delete window."+KEY+"}})()",null);}
 void abandon(){generation++;handler.removeCallbacksAndMessages(null);web=null;}
 private void schedule(int token){handler.postDelayed(()->drain(token),2000);}
 private void drain(int token){
 WebView v=web;if(token!=generation||v==null)return;
 v.evaluateJavascript(drainScript(),raw->{if(token!=generation||web!=v)return;
 try{JSONObject data=new JSONObject(raw);if(data.has("messages")){DiagnosticLog.add("DOM","Mutation records: "+data.optInt("changes"));DiagnosticLog.add("MSG","Candidate nodes: "+data.optInt("messages"));DiagnosticLog.add("APPT","Candidate nodes: "+data.optInt("appointments"));}}
 catch(Exception e){DiagnosticLog.add("WARN","Observer unavailable");return;}
 schedule(token);});
 }
}
