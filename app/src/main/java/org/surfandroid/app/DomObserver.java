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
 private int messageRevision,appointmentRevision,dialogRevision,messageFailures,appointmentFailures,dialogFailures;
 private long epoch;
 private boolean more;
 private Runnable watchdog;
 private void arm(WebView v,int token){disarm();watchdog=()->{if(token!=generation||web!=v)return;DiagnosticLog.add("WARN","Observer callback timeout; reinstalling");ObservedEvent.documentChanged();start(v);};handler.postDelayed(watchdog,15000);}
 private void disarm(){if(watchdog!=null){handler.removeCallbacks(watchdog);watchdog=null;}}
 private String lastQuality;
 private final java.util.LinkedHashSet<String> previews=new java.util.LinkedHashSet<>();
 private String previewAccount;
 private boolean preview(String kind,String body){if(body.isEmpty())return false;String key=kind+"\n"+web.getUrl()+"\n"+digest(body); if(!previews.add(key))return false;if(previews.size()>512)previews.remove(previews.iterator().next());return true;}
 private static String digest(String body){try{return android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(body.getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
 void clearPreviews(){previews.clear();previewAccount=null;}
 private static final String KEY="__surfDomObserver";
 static String installScript(){
 return "(()=>{if(window."+KEY+")return true;const s={dirty:true,changes:0};"+
 "s.observer=new MutationObserver(records=>{s.dirty=true;s.totalChanges=(s.totalChanges||0)+records.length;s.changes=Math.min(100000,s.changes+records.length)});"+
 "s.observer.observe(document.documentElement,{childList:true,subtree:true,characterData:true,attributes:true});window."+KEY+"=s;"+(BuildConfig.DEBUG?recorderScript()+networkScript():"")+"return true})()";
 }
 static String networkScript(){return "s.network=[];s.originalFetch=window.fetch;s.fetchWrapper=function(...args){const p=s.originalFetch.apply(this,args);p.then(r=>{try{const u=new URL(r.url);if(u.origin!==location.origin||!['/web/2/messenger/getUserVisibleMessages','/web/2/messenger/getUnreadCount'].includes(u.pathname))return;const size=Number(r.headers.get('content-length'));if(!size||size>262144||!(r.headers.get('content-type')||'').includes('json'))return;r.clone().json().then(o=>{const shape=(v,d)=>{if(d>4)return typeof v;if(Array.isArray(v))return v.length?[shape(v[0],d+1)]:[];if(v&&typeof v==='object'){const a=Object.create(null);for(const k of Object.keys(v).slice(0,40))if(/^[A-Za-z_][A-Za-z_0-9]{0,40}$/.test(k))a[k]=shape(v[k],d+1);return a;}return typeof v;};s.network.push({endpoint:u.pathname,status:r.status,shape:shape(o,0)});if(s.network.length>16)s.network.shift();}).catch(()=>{});}catch(e){}},()=>{});return p;};window.fetch=s.fetchWrapper;";}
 static String recorderScript(){return "s.actions=[];s.targets=new Map();s.seq=0;s.totalChanges=0;s.lastScroll=0;s.record=e=>{if(!e.isTrusted)return;if(e.type==='scroll'){if(Date.now()-s.lastScroll<500)return;s.lastScroll=Date.now();}const n=e.target===document?document.documentElement:e.target;if(!(n instanceof Element)||n.closest('input,textarea,select,[contenteditable],form'))return;const t=n.closest('button,a,[role=button]')||n;const marker=t.getAttribute('data-marker')||'';const root=t.closest('[data-marker=card-cell]');const card=!!root;const label=(t.textContent||'').trim();const kind=label==='Показать номер'||label==='Посмотреть телефон'?'reveal':label==='Перейти к записи'?'booking-link':'other';const id=++s.seq;if(root)s.targets.set(id,{node:root,before:root.textContent});s.actions.push({id:id,kind:e.type,target:t.tagName,marker:/^[a-zA-Z_-]{1,64}$/.test(marker)?marker:'',card:card,operation:kind,before:s.totalChanges,at:Date.now()});if(s.actions.length>64)s.targets.delete(s.actions.shift().id);};document.addEventListener('click',s.record,true);document.addEventListener('scroll',s.record,true);";}
 private void recordActions(WebView v,int token){if(!BuildConfig.DEBUG)return;v.evaluateJavascript("(()=>{const s=window.__surfDomObserver;if(!s||!s.actions)return [];return s.actions.splice(0,64).map(a=>{const t=s.targets.get(a.id);s.targets.delete(a.id);return Object.assign(a,{targetConnected:t? t.node.isConnected:null,targetChanged:t&&t.node.isConnected?t.before!==t.node.textContent:null,observedChanges:s.totalChanges,delta:s.totalChanges-a.before,elapsedMs:Date.now()-a.at})})})()",raw->{if(token!=generation||web!=v)return;try{org.json.JSONArray a=new org.json.JSONArray(raw);for(int i=0;i<a.length();i++)DiagnosticLog.add("ACTION",a.getJSONObject(i).put("generation",token).toString());}catch(Exception ignored){}});}
 void start(WebView v){stop();try{store=new AdapterStore(v.getContext(),AdapterUpdates.trustedKey(v.getContext()));long loadedEpoch=AdapterUpdates.epoch();JSONObject m=store.load("messaging"),a=store.load("appointments"),d=store.load("dialogs"),account=store.load("account");dialogRevision=d.getInt("revision");dialogFailures=0;messageRevision=m.getInt("revision");appointmentRevision=a.getInt("revision");messageFailures=appointmentFailures=0;more=false;lastQuality=null;epoch=loadedEpoch;activeScript=AdapterRuntime.script(m,a,d,account);DiagnosticLog.add("CORE","Adapters: messaging r"+messageRevision+", appointments r"+appointmentRevision+", dialogs r"+dialogRevision+", account r"+account.getInt("revision"));AdapterUpdates.check(v.getContext());}catch(Exception e){DiagnosticLog.add("WARN","Invalid adapter package");return;}web=v;int token=generation;arm(v,token);v.evaluateJavascript(installScript(),raw->{if(token!=generation)return;disarm();if("true".equals(raw)){DiagnosticLog.add("DOM","Observer installed");schedule(token);}else {DiagnosticLog.add("WARN","Observer installation failed");handler.postDelayed(()->{if(token==generation&&web==v)start(v);},5000); }});}
 void stop(){generation++;handler.removeCallbacksAndMessages(null);WebView old=web;web=null;if(old!=null)old.evaluateJavascript("(()=>{const s=window."+KEY+";if(s){s.observer.disconnect();if(window.fetch===s.fetchWrapper)window.fetch=s.originalFetch;if(s.record){document.removeEventListener('click',s.record,true);document.removeEventListener('scroll',s.record,true);}delete window."+KEY+"}})()",null);}
 void abandon(){clearPreviews();ObservedEvent.documentChanged();generation++;handler.removeCallbacksAndMessages(null);web=null;}
 private boolean quality(JSONObject q,boolean appointment)throws Exception{
 if(q==null)return false;
 String module=appointment?"appointments":"messaging";
 int missing=q.optInt("missingId"),content=q.optInt("missingContent");
 
 int count=q.optBoolean("error")?(appointment?appointmentFailures:messageFailures)+1:0;
 if(appointment)appointmentFailures=count;else messageFailures=count;
 if(count>=3&&store.rollbackIfCurrent(module,appointment?appointmentRevision:messageRevision)){DiagnosticLog.add("WARN","Rolled back "+module);return true;}
 return false;
 }
 private void schedule(int token){handler.postDelayed(()->drain(token),more?50:2000);}
 private void drain(int token){
 WebView v=web;if(token!=generation||v==null)return;
 AdapterUpdates.check(v.getContext());
 if(!more&&epoch!=AdapterUpdates.epoch()){start(v);return;}
 if(BuildConfig.DEBUG)v.evaluateJavascript("(()=>{const s=window.__surfDomObserver;return s&&s.network?s.network.splice(0,16):[]})()",raw->{if(token==generation&&web==v&&raw!=null&&!"[]".equals(raw))ResearchLog.add("RESEARCH",raw);});recordActions(v,token);arm(v,token);v.evaluateJavascript(activeScript,raw->{if(token!=generation||web!=v)return;disarm();
 try{if(raw==null||"null".equals(raw)){DiagnosticLog.add("WARN","Observer state lost; reinstalling");ObservedEvent.documentChanged();start(v);return;}JSONObject data=new JSONObject(raw);String account=data.isNull("account")?null:data.optString("account",null);if(!java.util.Objects.equals(previewAccount,account)){clearPreviews();previewAccount=account;}ObservedEvent.applyAccount(account);more=data.optBoolean("more");if(data.has("messages")){StringBuilder summary=new StringBuilder();for(String module:new String[]{"message","appointment","dialog"}){org.json.JSONArray rows=data.optJSONArray(module+"Rows");JSONObject q=data.optJSONObject(module+"Quality");if(rows!=null&&q!=null)summary.append(module).append(": found=").append(data.optInt(module.equals("message")?"messages":module.equals("appointment")?"appointments":"dialogs")).append(", accepted=").append(rows.length()).append(", missing ID=").append(q.optInt("missingId")).append(", missing content=").append(q.optInt("missingContent")).append(", error=").append(q.optBoolean("error")).append("; ");}String quality=summary.toString();if(!quality.equals(lastQuality)){DiagnosticLog.add("DOM",quality);lastQuality=quality;ResearchLog.add("RESEARCH",quality);}org.json.JSONArray pending=data.optJSONArray("messagePreviews");if(pending!=null)for(int i=0;i<pending.length();i++){JSONObject item=pending.optJSONObject(i);if(item==null)continue;String body=item.optString("text");if(preview("message",body)){DiagnosticLog.add("PREVIEW","Сообщение без ID: "+body);}}org.json.JSONArray ap=data.optJSONArray("appointmentPreviews");if(ap!=null)for(int i=0;i<ap.length();i++){JSONObject item=ap.optJSONObject(i);if(item==null)continue;String body=item.optString("text");if(preview("appointment",body)){DiagnosticLog.add("PREVIEW","Онлайн-запись без ID: "+body);}}ObservedEvent.logDialogs(data.optJSONArray("dialogRows"));ObservedEvent.logRows(data.optJSONArray("messageRows"),false);ObservedEvent.logRows(data.optJSONArray("appointmentRows"),true);JSONObject dq=data.optJSONObject("dialogQuality");if(dq!=null){dialogFailures=dq.optBoolean("error")?dialogFailures+1:0;if(dialogFailures>=3&&store.rollbackIfCurrent("dialogs",dialogRevision)){start(v);return;}}boolean m=quality(data.optJSONObject("messageQuality"),false),a=quality(data.optJSONObject("appointmentQuality"),true);if(m||a){start(v);return;}}}
 catch(Exception e){ObservedEvent.applyAccount(null);more=false;DiagnosticLog.add("WARN","Observer unavailable; retrying");}
 schedule(token);});
 }
}
