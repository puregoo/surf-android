package org.surfandroid.app;
import android.webkit.WebView;
import androidx.webkit.*;
import org.json.*;
final class BookingResearch {
 private static boolean active;
 private static String session;
 static void start(WebView web){if(!BuildConfig.DEBUG)return;active=true;session=java.util.UUID.randomUUID().toString();ResearchLog.add("RESEARCH","booking research started "+session);web.loadUrl("https://www.avito.ru/service/bookings");}
 static void install(WebView web){
 if(!BuildConfig.DEBUG)return;
 if(!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)||!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)){ResearchLog.add("RESEARCH","Early capture unsupported");return;}
 java.util.Set<String> origins=new java.util.HashSet<>(java.util.Arrays.asList("https://www.avito.ru","https://m.avito.ru"));
 WebViewCompat.addWebMessageListener(web,"surfBookingResearch",origins,(view,message,origin,main,reply)->{if(!active||!main)return;String raw=message.getData();if(raw==null||raw.length()>524288)return;try{JSONObject row=new JSONObject(raw);row.put("research_session",session);ResearchLog.add("RESEARCH",row.toString());JSONObject data=row.optJSONObject("data");if("booking_response".equals(row.optString("kind"))&&data!=null&&data.optInt("status")==200&&"/api/2/serviceBooking/orders".equals(data.optString("path"))&&data.optJSONObject("body")!=null){try{ResearchStore.accept(view.getContext(),new JSONObject().put("endpoint",data.getString("path")).put("payload",data.getJSONObject("body")));}catch(Exception e){DiagnosticLog.add("WARN","Booking normalization failed");}}}catch(JSONException ignored){}});
 WebViewCompat.addDocumentStartJavaScript(web,script(),origins);
 }
 static String script(){return """
 (()=>{if(window.top!==window||!location.pathname.startsWith('/service/booking'))return;
 const doc=crypto.randomUUID(),secret=/token|secret|password|cookie|authorization|csrf|session|credential/i;
 const clean=(v,d=0)=>{if(d>30)return '[depth limit]';if(Array.isArray(v))return v.slice(0,2000).map(x=>clean(x,d+1));if(v&&typeof v==='object'){const o=Object.create(null);for(const k of Object.keys(v))if(!secret.test(k))o[k]=clean(v[k],d+1);return o}return typeof v==='string'?v.slice(0,16384):v};
 const send=(kind,data)=>{try{const s=JSON.stringify({kind,document:doc,path:location.pathname,at:Date.now(),data:clean(data)});surfBookingResearch.postMessage(s.length<=500000?s:JSON.stringify({kind:'capture_limit',document:doc,source:kind,length:s.length}))}catch(e){}};
 const route=u=>{try{const x=new URL(u,location.href);return x.origin===location.origin?{path:x.pathname,query:[...x.searchParams.keys()]}:null}catch(e){return null}};
 const body=v=>{try{return typeof v==='string'?JSON.parse(v):v instanceof URLSearchParams?Object.fromEntries(v):null}catch(e){return null}};
 const fetch0=window.fetch;window.fetch=function(...a){const u=route(a[0]?.url||a[0]),id=crypto.randomUUID();if(u)send('booking_request',{id,...u,method:a[1]?.method||a[0]?.method||'GET',body:body(a[1]?.body)});const p=fetch0.apply(this,a);p.then(async r=>{try{if(!u||!r.headers.get('content-type')?.includes('json'))return;const reader=r.clone().body.getReader();let n=0,parts=[];while(true){const q=await reader.read();if(q.done)break;n+=q.value.byteLength;if(n>400000){reader.cancel();send('capture_limit',{id,source:'fetch'});return}parts.push(q.value)}const bytes=new Uint8Array(n);let off=0;for(const part of parts){bytes.set(part,off);off+=part.length}send('booking_response',{id,status:r.status,...u,body:JSON.parse(new TextDecoder().decode(bytes))})}catch(e){}},()=>{});return p};
 const open=XMLHttpRequest.prototype.open,send0=XMLHttpRequest.prototype.send,meta=new WeakMap();XMLHttpRequest.prototype.open=function(m,u,...a){meta.set(this,{method:m,route:route(u)});return open.call(this,m,u,...a)};XMLHttpRequest.prototype.send=function(v){const m=meta.get(this),id=crypto.randomUUID();if(m?.route){send('booking_request',{id,...m.route,method:m.method,body:body(v)});this.addEventListener('loadend',()=>{try{if(!this.getResponseHeader('content-type')?.includes('json'))return;const b=this.responseType==='json'?this.response:!this.responseType||this.responseType==='text'?JSON.parse(this.responseText):null;send('booking_response',{id,...m.route,status:this.status,body:b})}catch(e){}},{once:true})}return send0.call(this,v)};
 let timer;const snapshot=()=>{const rows=[];const root=document.body;if(!root)return;const walker=document.createTreeWalker(root,NodeFilter.SHOW_ELEMENT);let n=root;while(n&&rows.length<6000){const attrs={};for(const k of ['data-marker','id','class','role','aria-label','aria-selected','aria-expanded','type','disabled'])if(n.hasAttribute(k))attrs[k]=n.getAttribute(k);if(n.tagName==='A')attrs.href=route(n.href);const text=[...n.childNodes].filter(x=>x.nodeType===3).map(x=>x.textContent.trim()).join(' ').slice(0,2000);rows.push({tag:n.tagName,parent:n.parentElement?Array.prototype.indexOf.call(n.parentElement.children,n):-1,depth:(()=>{let d=0,p=n;while(p.parentElement){d++;p=p.parentElement}return d})(),attrs,text});n=walker.nextNode()}send('booking_dom',{rows,truncated:!!n,scrollY:window.scrollY})};
 const schedule=()=>{clearTimeout(timer);timer=setTimeout(snapshot,700)};
 document.addEventListener('click',e=>{if(!e.isTrusted)return;const n=e.target.closest('[data-marker],button,a,[role=tab]')||e.target;send('booking_action',{tag:n.tagName,marker:n.getAttribute('data-marker'),text:n.textContent.slice(0,500)});schedule()},true);
 document.addEventListener('scroll',schedule,true);document.addEventListener('DOMContentLoaded',()=>{snapshot();new MutationObserver(schedule).observe(document.body,{subtree:true,childList:true,attributes:true,characterData:true})},{once:true});
 })()
 """;}
}
