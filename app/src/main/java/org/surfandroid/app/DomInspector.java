package org.surfandroid.app;
import android.webkit.WebView;
import org.json.*;
final class DomInspector {
 static String script(){
 return "(()=>{const counts=Object.create(null),tags=Object.create(null);const w=document.createTreeWalker(document.documentElement,NodeFilter.SHOW_ELEMENT);let n=w.currentNode,i=0;while(n&&i++<5000){const tag=n.tagName;if(Object.keys(tags).length<40||Object.prototype.hasOwnProperty.call(tags,tag))tags[tag]=(tags[tag]||0)+1;const attrs=Array.from(n.attributes).map(a=>a.name).filter(a=>/^data-[a-z0-9-]{1,60}$/.test(a)).sort().slice(0,12);if(attrs.length){const marker=n.getAttribute('data-marker');const suffix=marker&&/^[A-Za-z][A-Za-z0-9_/-]{0,79}$/.test(marker)?' marker='+marker:'';const key=(n.parentElement?n.parentElement.tagName+'>':'')+n.tagName+' '+attrs.join(' ')+suffix;if(Object.keys(counts).length<80||Object.prototype.hasOwnProperty.call(counts,key))counts[key]=(counts[key]||0)+1}n=w.nextNode()}const booking=Array.from(document.querySelectorAll('booking-calendar-mfe-mobiletransactionsapp,booking-calendar-mfe-mobilecardapp')).map(e=>({tag:e.tagName,children:e.querySelectorAll('*').length,shadow:!!e.shadowRoot,cards:e.querySelectorAll('[data-marker=card-cell]').length,frames:e.querySelectorAll('iframe').length,markers:Array.from(new Set(Array.from(e.querySelectorAll('[data-marker]')).map(n=>n.getAttribute('data-marker')).filter(v=>/^[A-Za-z][A-Za-z0-9_/-]{0,79}$/.test(v)))).slice(0,100)}));return {scanned:Math.min(i,5000),patterns:counts,tags,truncated:!!n,booking,ready:document.readyState}})()";
 }
 static void inspect(WebView web){
 String url=web.getUrl();if(url==null||!new AvitoAdapter().allowsNavigation(android.net.Uri.parse(url))||BrowserSession.busy())return;
 web.evaluateJavascript(script(),raw->{if(!url.equals(web.getUrl())||BrowserSession.busy())return;
 try{JSONObject data=new JSONObject(raw);data.put("page_kind",url.contains("/profile/messenger")?"messenger":url.contains("/service/booking")?"booking":"other");ResearchLog.add("RESEARCH",data.toString());JSONObject patterns=data.getJSONObject("patterns");DiagnosticLog.add("DOM","Inspector scanned "+data.optInt("scanned")+" nodes; truncated="+data.optBoolean("truncated")+"; tags="+data.optJSONObject("tags"));java.util.Iterator<String> keys=patterns.keys();while(keys.hasNext()){String key=keys.next();DiagnosticLog.add("DOM",key+" count="+patterns.optInt(key));}}catch(JSONException e){DiagnosticLog.add("WARN","DOM inspection failed");}});
 }
}
