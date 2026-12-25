package org.surfandroid.app;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.Cursor;
import android.webkit.WebView;
import android.webkit.ValueCallback;
import org.json.*;
final class AvailabilityCollector {
 private static boolean busy;
 private static long nextAttempt;
 private static SQLiteDatabase open(Context c){SQLiteDatabase db=c.openOrCreateDatabase("surf-availability.sqlite",Context.MODE_PRIVATE,null);db.execSQL("CREATE TABLE IF NOT EXISTS calendars(account_id TEXT PRIMARY KEY,observed_ms INTEGER NOT NULL,payload TEXT NOT NULL)");db.execSQL("CREATE TABLE IF NOT EXISTS service_catalog(account_id TEXT PRIMARY KEY,observed_ms INTEGER NOT NULL,payload TEXT NOT NULL)");db.execSQL("CREATE TABLE IF NOT EXISTS pending_sync(account_id TEXT NOT NULL,kind TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account_id,kind))");return db;}
 static JSONObject load(Context c,String account)throws JSONException{try(SQLiteDatabase db=open(c);Cursor q=db.rawQuery("SELECT payload FROM calendars WHERE account_id=?",new String[]{account})){return q.moveToFirst()?new JSONObject(q.getString(0)):null;}}
 static void tick(Context c){if(busy||BrowserSession.busy())return;String account=ObservedEvent.verifiedAccount();if(account==null)return;try{flush(c,account);if(android.os.SystemClock.elapsedRealtime()<nextAttempt)return;JSONObject old=load(c,account);if(old==null||System.currentTimeMillis()-old.getLong("observed_at_ms")>=14400000L)refresh(c,v->DiagnosticLog.add("CORE",v));}catch(Exception e){DiagnosticLog.add("WARN","Calendar read failed");}}
 static void flush(Context c,String account)throws JSONException{try(SQLiteDatabase db=open(c)){java.util.ArrayList<String[]> rows=new java.util.ArrayList<>();try(Cursor q=db.rawQuery("SELECT kind,payload FROM pending_sync WHERE account_id=? ORDER BY kind",new String[]{account})){while(q.moveToNext())rows.add(new String[]{q.getString(0),q.getString(1)});}for(String[] row:rows){ServiceCatalog.enqueue(c,account,new JSONObject(row[1]));db.delete("pending_sync","account_id=? AND kind=? AND payload=?",new String[]{account,row[0],row[1]});}}}
 static void refresh(Context c,ValueCallback<String> done){
 if(busy||BrowserSession.busy()){done.onReceiveValue("Календарь: браузер занят");return;}
 busy=true;
 final String expectedAccount=ObservedEvent.verifiedAccount();
 nextAttempt=android.os.SystemClock.elapsedRealtime()+60000L;
 String js="""
 (async()=>{const ac=new AbortController(),timer=setTimeout(()=>ac.abort(),12000);
 let stage='profile';try{const identity=()=>{const n=document.querySelectorAll('[data-marker="basic_info_v2/info/meta/1/left"]');if(location.pathname!=='/profile/extended'||n.length!==1)return null;const t=n[0].textContent.trim();return /^ID[ :]+[0-9 ]+$/.test(t.replace(/\\s/g,' '))?t.replace(/[^0-9]/g,''):null};let account=null;for(let i=0;i<20&&!account;i++){account=identity();if(!account)await new Promise(r=>setTimeout(r,250))}if(!account)throw Error('account');const post=async body=>{const r=await fetch('/api/2/serviceBooking/form',{method:'POST',credentials:'same-origin',signal:ac.signal,headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});if(!r.ok)throw Error('http');const t=await r.text();if(t.length>524288)throw Error('size');return JSON.parse(t)};
 stage='services_request';const s=(await post({stepId:'services_list_seller'})).success;if(s?.status!=='ok')throw Error('status');
 stage='services_parse';const encoded=new Map();for(const p of s.params||[]){const list=p.bookingParamCheckPriceList;if(!list)continue;for(const raw of [...(list.values||[]).map(v=>v.id),...(list.groups||[]).flatMap(g=>g.groupIds||[])]){if(typeof raw!=='string')continue;const service=JSON.parse(raw);if(service.e!=null)encoded.set(String(service.e),raw);}}
 const services=Array.from(encoded.values(),raw=>JSON.parse(raw));const ids=Array.from(encoded.values()).filter(raw=>JSON.parse(raw).d===900);
 if(ids.length===0)throw Error('service');
 stage='slots_request';const calendar=await post({stepId:'slots_list_seller',params:{service:[ids[0]]}});stage='profile_recheck';if(identity()!==account)throw Error('account changed');return {account,services,calendar};
 }catch(e){return {error_stage:stage,error_code:['account','http','size','status','service','account changed'].includes(e.message)?e.message:'request_or_parse'};}finally{clearTimeout(timer)}})()
 """;
 boolean accepted=BrowserSession.executeLocal(c,AccountResolver.URL,js,value->{try{
 if(value==null)throw new JSONException("scenario");
 JSONObject envelope=new JSONObject(new JSONArray(value).getString(0));if(envelope.has("error_stage")){String stage=envelope.getString("error_stage"),code=envelope.optString("error_code");ResearchLog.add("RESEARCH",new JSONObject().put("scenario","availability.refresh").put("stage",stage).put("error",code).toString());done.onReceiveValue("Календарь: "+stage+" / "+code);return;}String account=envelope.getString("account");if(!account.matches("[0-9]{1,32}")||expectedAccount==null||!expectedAccount.equals(account)||!account.equals(ObservedEvent.verifiedAccount()))throw new JSONException("account");
 String raw=envelope.toString();
 JSONObject response=new JSONObject(raw);long now=System.currentTimeMillis();JSONObject catalog=ServiceCatalog.parse(response.getJSONArray("services"),account,now);JSONObject calendar=AvailabilityEngine.parse(response.getJSONObject("calendar"),now).put("account_id",account).put("type","availability.observed");try(SQLiteDatabase db=open(c)){db.beginTransaction();try{db.execSQL("INSERT OR REPLACE INTO calendars VALUES(?,?,?)",new Object[]{account,now,calendar.toString()});db.execSQL("INSERT OR REPLACE INTO service_catalog VALUES(?,?,?)",new Object[]{account,now,catalog.toString()});for(JSONObject event:new JSONObject[]{catalog,calendar})db.execSQL("INSERT OR REPLACE INTO pending_sync VALUES(?,?,?)",new Object[]{account,event.getString("type"),event.toString()});db.setTransactionSuccessful();}finally{db.endTransaction();}}
 nextAttempt=android.os.SystemClock.elapsedRealtime()+14400000L;
 ResearchLog.add("RESEARCH",new JSONObject().put("scenario","availability.refresh").put("stage","saved").put("slot_count",calendar.getInt("slot_count")).put("service_count",catalog.getJSONArray("services").length()).toString());
 flush(c,account);
 done.onReceiveValue("Услуг: "+catalog.getJSONArray("services").length()+"; слотов: "+calendar.getInt("slot_count")+"; сохранено локально");
 }catch(Exception e){DiagnosticLog.add("WARN","Calendar scenario failed: "+e.getClass().getSimpleName());ResearchLog.add("RESEARCH","availability.refresh callback failure: "+e.getClass().getSimpleName());done.onReceiveValue("Календарь: не удалось проверить профиль или получить данные");}finally{busy=false;}});
 if(!accepted){busy=false;done.onReceiveValue("Календарь: очередь браузера занята");}
 }
}
