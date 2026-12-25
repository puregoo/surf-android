package org.surfandroid.app;
import android.content.Context;
import android.os.SystemClock;
import org.json.*;
final class AccountResolver {
 private final Context context;
 private long nextProbe;
 private boolean pending;
 AccountResolver(Context c){context=c.getApplicationContext();}
 boolean tick(){
 if(!BuildConfig.DEBUG||pending||SystemClock.elapsedRealtime()<nextProbe)return false;
 nextProbe=SystemClock.elapsedRealtime()+300000L;
 pending=true;
 String script="(()=>{const out={path:location.pathname,storage:[],cookies:[],profile:[]};const safe=k=>/^[A-Za-z0-9_.-]{1,80}$/.test(k);const format=v=>({length:v.length,format:/^[0-9]+$/.test(v)?'numeric':/^[a-f0-9]+$/i.test(v)?'hex':'other'});for(const part of document.cookie.split(';')){const i=part.indexOf('=');if(i<1)continue;const k=part.slice(0,i).trim();if(safe(k)&&out.cookies.length<100)out.cookies.push({key:k,...format(part.slice(i+1))})}for(const name of ['localStorage','sessionStorage']){try{const store=window[name];for(let i=0;i<Math.min(store.length,100);i++){const k=store.key(i);if(safe(k))out.storage.push({store:name,key:k,...format(store.getItem(k)||'')})}}catch(e){}}for(const e of document.querySelectorAll('[data-user-id],[data-profile-id],[data-account-id]')){if(out.profile.length>=50)break;const row={tag:e.tagName};for(const k of ['data-user-id','data-profile-id','data-account-id']){const v=e.getAttribute(k);if(v&&/^[0-9]{1,32}$/.test(v))row[k]=v}out.profile.push(row)}return out})()";
 boolean accepted=BrowserSession.executeLocal(context,"https://www.avito.ru/profile",script,value->{
 pending=false;
 try{
 if(value==null)throw new JSONException("Profile unavailable");
 Object raw=new JSONTokener(new JSONArray(value).getString(0)).nextValue();
 JSONObject report=raw instanceof JSONObject?(JSONObject)raw:new JSONObject((String)raw);
 ResearchLog.add("RESEARCH",new JSONObject().put("scenario","profile.sync").put("verified",false).put("report",report).toString());
 }catch(Exception e){ResearchLog.add("RESEARCH","profile.sync failed");}
 });
 if(!accepted)pending=false;
 return accepted;
 }
}
