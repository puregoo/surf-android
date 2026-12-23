package org.surfandroid.app;
import android.webkit.WebView;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
final class DomObserver {
 private final Handler handler=new Handler(Looper.getMainLooper());
 private WebView web;
 private int generation;
 private String activeScript;
 private AdapterStore store;
 private int messageRevision,appointmentRevision,failures;
 private static final String KEY="__surfDomObserver";
 static String installScript(){
 return "(()=>{if(window."+KEY+")return true;const s={dirty:true,changes:0};"+
 "s.observer=new MutationObserver(records=>{s.dirty=true;s.changes=Math.min(100000,s.changes+records.length)});"+
 "s.observer.observe(document.documentElement,{childList:true,subtree:true,characterData:true,attributes:true});window."+KEY+"=s;return true})()";
 }
 void start(WebView v){stop();try{store=new AdapterStore(v.getContext(),AdapterUpdates.trustedKey(v.getContext()));JSONObject m=store.load("messaging"),a=store.load("appointments");messageRevision=m.getInt("revision");appointmentRevision=a.getInt("revision");failures=0;activeScript=AdapterRuntime.script(m,a);DiagnosticLog.add("CORE","Adapters: messaging r"+messageRevision+", appointments r"+appointmentRevision);AdapterUpdates.check(v.getContext());}catch(Exception e){DiagnosticLog.add("WARN","Invalid adapter package");return;}web=v;int token=generation;v.evaluateJavascript(installScript(),raw->{if(token!=generation)return;if("true".equals(raw)){DiagnosticLog.add("DOM","Observer installed");schedule(token);}else DiagnosticLog.add("WARN","Observer installation failed");});}
 void stop(){generation++;handler.removeCallbacksAndMessages(null);WebView old=web;web=null;if(old!=null)old.evaluateJavascript("(()=>{const s=window."+KEY+";if(s){s.observer.disconnect();delete window."+KEY+"}})()",null);}
 void abandon(){ObservedEvent.reset();generation++;handler.removeCallbacksAndMessages(null);web=null;}
 private void schedule(int token){handler.postDelayed(()->drain(token),2000);}
 private void drain(int token){
 WebView v=web;if(token!=generation||v==null)return;
 AdapterUpdates.check(v.getContext());
 v.evaluateJavascript(activeScript,raw->{if(token!=generation||web!=v)return;
 try{JSONObject data=new JSONObject(raw);if(data.has("messages")){DiagnosticLog.add("DOM","Mutation records: "+data.optInt("changes"));DiagnosticLog.add("MSG","Candidate nodes: "+data.optInt("messages"));DiagnosticLog.add("APPT","Candidate nodes: "+data.optInt("appointments"));ObservedEvent.logRows(data.optJSONArray("messageRows"),false);ObservedEvent.logRows(data.optJSONArray("appointmentRows"),true);}}
 catch(Exception e){DiagnosticLog.add("WARN","Observer unavailable");if(++failures>=3){try{boolean reverted=store.rollbackIfCurrent("messaging",messageRevision)|store.rollbackIfCurrent("appointments",appointmentRevision);if(reverted){DiagnosticLog.add("WARN","Adapter rollback after runtime failures");start(v);return;}}catch(Exception ignored){}failures=0;}schedule(token);return;}
 failures=0;schedule(token);});
 }
}
