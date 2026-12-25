package org.surfandroid.app;
import android.webkit.WebView;
import org.json.*;
/** Debug-only structural inspection of the observed notification component. */
final class NotificationResearch {
 private NotificationResearch(){}
 static void inspect(WebView v){
 if(!BuildConfig.DEBUG)return;
 final String url=v.getUrl(); final long generation=ObservedEvent.generation();
 v.evaluateJavascript("""
 (()=>{const el=document.querySelector('notification-center-frontend-notificationlistmav');if(!el)return null;
 const raw=el.getAttribute('data-props');const report={present:true,props_present:raw!==null,fields:[],limited:false,errors:0};
 if(!raw)return report;if(raw.length>524288){report.limited=true;return report;}
 let data;try{data=JSON.parse(raw)}catch(e){try{data=JSON.parse(decodeURIComponent(raw))}catch(e2){report.errors++;return report;}}
 const seen=new Set();let nodes=0;
 const walk=(x,path,depth)=>{if(++nodes>10000||depth>10||seen.size>=200){report.limited=true;return;}
 if(!x||typeof x!=='object')return;
 if(Array.isArray(x)){seen.add(path+'[]');for(const item of x.slice(0,20))walk(item,path+'[]',depth+1);if(x.length>20)report.limited=true;return;}
 for(const k of Object.keys(x)){if(/token|secret|password|cookie|authorization|csrf|session|credential|auth|jwt/i.test(k))continue;
 const safe=/^[A-Za-z_][A-Za-z0-9_-]{0,63}$/.test(k)?k:'[field]';const p=path+'.'+safe;seen.add(p+':'+(Array.isArray(x[k])?'array':typeof x[k]));walk(x[k],p,depth+1);if(seen.size>=200)break;}
 };walk(data,'props',0);report.fields=Array.from(seen).slice(0,200);return report;})()
 """,raw->{try{if(raw==null||"null".equals(raw)||!java.util.Objects.equals(url,v.getUrl())||generation!=ObservedEvent.generation())return;
 ResearchLog.add("RESEARCH",new JSONObject(raw).put("scenario","notifications.structure").toString());
 }catch(Exception e){DiagnosticLog.add("WARN","Notification structure unavailable");}});
 }
}
