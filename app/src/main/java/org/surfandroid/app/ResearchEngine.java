package org.surfandroid.app;
import android.webkit.WebView;
import org.json.*;
final class ResearchEngine {
 private static final java.util.LinkedHashMap<String,String> seen=new java.util.LinkedHashMap<>();
 static void schema(JSONObject event){
 if(!BuildConfig.DEBUG)return;
 try{
 String path=event.getString("endpoint");
 JSONObject row=new JSONObject().put("kind","api_schema").put("endpoint",path).put("status",event.optInt("status")).put("shape",event.opt("shape")).put("request",event.opt("request"));
 String value=row.toString();if(value.length()>65536)return;
 if(value.equals(seen.get(path)))return;
 seen.put(path,value);if(seen.size()>128)seen.remove(seen.keySet().iterator().next());
 ResearchLog.add("RESEARCH",value);
 }catch(JSONException ignored){}
 }
 static String selectionScript(){return "(()=>{if(window.__surfPick)return false;const pick=e=>{e.preventDefault();e.stopImmediatePropagation();document.removeEventListener('click',pick,true);clearTimeout(window.__surfPick);delete window.__surfPick;const rows=[];let n=e.target;for(let i=0;n instanceof Element&&i<8;i++,n=n.parentElement){if(n.closest('input,textarea,select,[contenteditable],form'))break;const a={};for(const k of ['data-marker','role','id','class']){const v=n.getAttribute(k);if(v&&/^[A-Za-z0-9_ /.-]{1,160}$/.test(v))a[k]=v}const t=(n.textContent||'').trim();const m=t.length<512?t.match(/(?:^|\\\\s)ID[ :]+([0-9][0-9 \\u00a0\\u202f]{0,40})/):null;rows.push({tag:n.tagName,attrs:a,children:n.children.length,textLength:t.length,accountCandidate:m?m[1].replace(/[^0-9]/g,''):null})}window.__surfPicked={kind:'selected_element',path:location.pathname.replace(/[0-9]{5,}/g,':id'),rows}};document.addEventListener('click',pick,true);window.__surfPick=setTimeout(()=>{document.removeEventListener('click',pick,true);delete window.__surfPick},30000);return true})()";}
 static void select(WebView web){
 if(!BuildConfig.DEBUG||BrowserSession.busy())return;
 String url=web.getUrl();if(url==null||!new AvitoAdapter().allowsNavigation(android.net.Uri.parse(url)))return;
 web.evaluateJavascript(selectionScript(),raw->{if(!"true".equals(raw))return;android.widget.Toast.makeText(web.getContext(),"Нажмите исследуемый элемент (30 сек.)",android.widget.Toast.LENGTH_LONG).show();poll(web,url,30);});
 }
 private static void poll(WebView web,String url,int left){
 if(left<=0||!url.equals(web.getUrl())||BrowserSession.busy())return;
 web.evaluateJavascript("(()=>{const r=window.__surfPicked;delete window.__surfPicked;return r||null})()",raw->{if(!url.equals(web.getUrl()))return;if(raw!=null&&!"null".equals(raw)){try{JSONObject row=new JSONObject(raw);ResearchLog.add("RESEARCH",row.toString());DiagnosticLog.add("DOM",row.toString());}catch(JSONException ignored){}return;}new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->poll(web,url,left-1),1000);});
 }
}
