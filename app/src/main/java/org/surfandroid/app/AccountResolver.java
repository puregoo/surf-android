package org.surfandroid.app;
import android.content.Context;
import android.os.SystemClock;
import org.json.*;
final class AccountResolver {
 private final Context context;
 private long nextProbe;
 private boolean pending;
 AccountResolver(Context c){context=c.getApplicationContext();}
 static final String URL="https://www.avito.ru/profile/extended";
 static String script(){return "(async()=>{for(let i=0;i<40;i++){const n=document.querySelectorAll('[data-marker=\\\"basic_info_v2/info/meta/1/left\\\"]');if(location.pathname==='/profile/extended'&&n.length===1){const t=n[0].textContent.trim();if(/^ID[ :]+[0-9 \\u00a0\\u202f]+$/.test(t)){const id=t.replace(/[^0-9]/g,'');return {id,path:location.pathname,identity_matches:("+AccountIdentityResearch.script()+")(id)}}}await new Promise(r=>setTimeout(r,250))}return null})()";}
 static void observeComponent(android.webkit.WebView v){
 final long generation=ObservedEvent.generation();final String url=v.getUrl();
 v.evaluateJavascript("""
 (()=>{const nodes=document.querySelectorAll('messenger-mfe-c2cprofile[data-props]');if(nodes.length!==1)return null;const raw=nodes[0].getAttribute('data-props');if(!raw||raw.length>65536)return null;try{let p;try{p=JSON.parse(raw)}catch(e){p=JSON.parse(decodeURIComponent(raw))}return Number.isSafeInteger(p.userId)&&p.userId>0?String(p.userId):null}catch(e){return null}})()
 """,raw->{try{if(generation!=ObservedEvent.generation()||!java.util.Objects.equals(url,v.getUrl())||raw==null)return;Object value=new JSONTokener(raw).nextValue();if(!(value instanceof String)||!((String)value).matches("[0-9]{1,32}"))return;String current=ObservedEvent.verifiedAccount();if(current!=null&&!current.equals(value)){ObservedEvent.reset();DiagnosticLog.add("WARN","Profile component identity mismatch; verification required");}else if(current!=null){ObservedEvent.applyAccount(current);}}catch(Exception ignored){}});
 }
 static void observeProfile(android.webkit.WebView v){
 long generation=ObservedEvent.generation();
 v.evaluateJavascript("(function(){const n=document.querySelectorAll('[data-marker=\\\"basic_info_v2/info/meta/1/left\\\"]');if(location.pathname!=='/profile/extended'||n.length!==1)return null;return {id:n[0].textContent.trim(),path:location.pathname}})()",raw->{try{if(!URL.equals(v.getUrl())||generation!=ObservedEvent.generation()||raw==null||"null".equals(raw))return;JSONObject o=new JSONObject(raw);String t=o.getString("id");if(!t.matches("^ID[ :]+[0-9 \\u00a0\\u202f]+$"))return;String id=t.replaceAll("[^0-9]","");if(!id.matches("[0-9]{1,32}"))return;try(android.database.sqlite.SQLiteDatabase db=v.getContext().openOrCreateDatabase("surf-accounts.sqlite",Context.MODE_PRIVATE,null)){db.execSQL("CREATE TABLE IF NOT EXISTS accounts(account_id TEXT PRIMARY KEY,verified_ms INTEGER NOT NULL)");db.execSQL("INSERT OR REPLACE INTO accounts VALUES(?,?)",new Object[]{id,System.currentTimeMillis()});}if(!id.equals(ObservedEvent.verifiedAccount()))ObservedEvent.applyAccount(id);}catch(Exception e){DiagnosticLog.add("WARN","Profile verification failed");}});
 }
 static String extract(String value)throws JSONException{if(value==null)throw new JSONException("Profile unavailable");JSONObject o=new JSONObject(new JSONArray(value).getString(0));String id=o.getString("id");if(!"/profile/extended".equals(o.optString("path"))||!id.matches("[0-9]{1,32}"))throw new JSONException("Invalid account");return id;}
 static boolean resolve(Context c,android.webkit.ValueCallback<String> callback){return BrowserSession.executeLocal(c,URL,script(),value->{String id=null;try{id=extract(value);AccountIdentityResearch.record(new JSONObject(new JSONArray(value).getString(0)));ResearchLog.add("RESEARCH",new JSONObject().put("scenario","profile.sync").put("account_id",id).put("profile_verified",true).put("session_identity_observed",true).toString());DiagnosticLog.add("CORE","Account ID: "+id);}catch(Exception e){DiagnosticLog.add("WARN","Profile ID unavailable");}ObservedEvent.applyAccount(id);callback.onReceiveValue(id);});}
 boolean tick(){if(pending||SystemClock.elapsedRealtime()<nextProbe)return false;nextProbe=SystemClock.elapsedRealtime()+300000L;pending=true;boolean accepted=resolve(context,id->pending=false);if(!accepted)pending=false;return accepted;}
}
