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
 static String script(){return "(async()=>{for(let i=0;i<40;i++){const n=document.querySelectorAll('[data-marker=\\\"basic_info_v2/info/meta/1/left\\\"]');if(location.pathname==='/profile/extended'&&n.length===1){const t=n[0].textContent.trim();if(/^ID[ :]+[0-9 \\u00a0\\u202f]+$/.test(t))return {id:t.replace(/[^0-9]/g,''),path:location.pathname}}await new Promise(r=>setTimeout(r,250))}return null})()";}
 static String extract(String value)throws JSONException{if(value==null)throw new JSONException("Profile unavailable");JSONObject o=new JSONObject(new JSONArray(value).getString(0));String id=o.getString("id");if(!"/profile/extended".equals(o.optString("path"))||!id.matches("[0-9]{1,32}"))throw new JSONException("Invalid account");return id;}
 static boolean resolve(Context c,android.webkit.ValueCallback<String> callback){return BrowserSession.executeLocal(c,URL,script(),value->{String id=null;try{id=extract(value);ResearchLog.add("RESEARCH",new JSONObject().put("scenario","profile.sync").put("account_id",id).put("profile_verified",true).put("restored_document_verified",false).toString());DiagnosticLog.add("CORE","Account ID: "+id);}catch(Exception e){DiagnosticLog.add("WARN","Profile ID unavailable");}callback.onReceiveValue(id);});}
 boolean tick(){if(pending||SystemClock.elapsedRealtime()<nextProbe)return false;nextProbe=SystemClock.elapsedRealtime()+300000L;pending=true;boolean accepted=resolve(context,id->pending=false);if(!accepted)pending=false;return accepted;}
}
