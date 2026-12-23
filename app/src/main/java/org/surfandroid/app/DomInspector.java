package org.surfandroid.app;
import android.webkit.WebView;
import org.json.*;
final class DomInspector {
 static String script(){
 return "(()=>{const counts={};const w=document.createTreeWalker(document.documentElement,NodeFilter.SHOW_ELEMENT);let n=w.currentNode,i=0;while(n&&i++<5000){const attrs=Array.from(n.attributes).map(a=>a.name).filter(a=>/^data-[a-z0-9-]{1,60}$/.test(a)).sort().slice(0,12);if(attrs.length){const key=n.tagName+' '+attrs.join(' ');if(Object.keys(counts).length<80||Object.prototype.hasOwnProperty.call(counts,key))counts[key]=(counts[key]||0)+1}n=w.nextNode()}return {scanned:Math.min(i,5000),patterns:counts}})()";
 }
 static void inspect(WebView web){
 String url=web.getUrl();if(url==null||!new AvitoAdapter().allowsNavigation(android.net.Uri.parse(url))||BrowserSession.busy())return;
 web.evaluateJavascript(script(),raw->{if(!url.equals(web.getUrl())||BrowserSession.busy())return;
 try{JSONObject data=new JSONObject(raw);JSONObject patterns=data.getJSONObject("patterns");DiagnosticLog.add("DOM","Inspector scanned "+data.optInt("scanned")+" nodes");java.util.Iterator<String> keys=patterns.keys();while(keys.hasNext()){String key=keys.next();DiagnosticLog.add("DOM",key+" count="+patterns.optInt(key));}}catch(JSONException e){DiagnosticLog.add("WARN","DOM inspection failed");}});
 }
}
