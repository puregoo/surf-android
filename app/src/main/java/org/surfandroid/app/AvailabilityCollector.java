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
 String account=ObservedEvent.verifiedAccount();if(account==null||busy||BrowserSession.busy()){done.onReceiveValue("Календарь: аккаунт не подтверждён или браузер занят");return;}
 WebView w=BrowserSession.get(c);String url=w.getUrl();if(url==null||!url.startsWith("https://www.avito.ru/")){done.onReceiveValue("Календарь: откройте Avito");return;}
 long generation=ObservedEvent.generation();busy=true;nextAttempt=android.os.SystemClock.elapsedRealtime()+14400000L;
 String slot="__surfCalendar"+java.util.UUID.randomUUID().toString().replace("-","");
 String js="""
 (async()=>{const ac=new AbortController(),timer=setTimeout(()=>ac.abort(),12000);
 try{const post=async body=>{const r=await fetch('/api/2/serviceBooking/form',{method:'POST',credentials:'same-origin',signal:ac.signal,headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});if(!r.ok)throw Error('http');const t=await r.text();if(t.length>524288)throw Error('size');return JSON.parse(t)};
 const s=(await post({stepId:'services_list_seller'})).success;if(s?.status!=='ok')throw Error('status');
 const services=(s.params||[]).flatMap(p=>p.bookingParamCheckPriceList?.values||[]).map(v=>JSON.parse(v.id)); const ids=(s.params||[]).flatMap(p=>p.bookingParamCheckPriceList?.values||[]).map(v=>v.id).filter(id=>{try{return JSON.parse(id).d===900}catch(e){return false}});
 if(ids.length===0)throw Error('service');
 return {services,calendar:await post({stepId:'slots_list_seller',params:{service:[ids[0]]}})};
 }finally{clearTimeout(timer)}})()
 """;
 w.evaluateJavascript("(()=>{const k="+JSONObject.quote(slot)+";window[k]=null;("+js+").then(v=>window[k]=v).catch(()=>window[k]={error:true});return true})()",v->{});
 android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 h.postDelayed(new Runnable(){int polls;public void run(){if(!ObservedEvent.matchesSession(account,generation)||++polls>30){busy=false;done.onReceiveValue("Календарь: прервано");return;}w.evaluateJavascript("(()=>{const k="+JSONObject.quote(slot)+",r=window[k];if(r)delete window[k];return r||null})()",raw->{if(raw==null||"null".equals(raw)){h.postDelayed(this,500);return;}try{if(!ObservedEvent.matchesSession(account,generation))throw new JSONException("session");JSONObject response=new JSONObject(raw);long now=System.currentTimeMillis();JSONObject catalog=ServiceCatalog.parse(response.getJSONArray("services"),account,now);JSONObject calendar=AvailabilityEngine.parse(response.getJSONObject("calendar"),now).put("account_id",account).put("type","availability.observed");try(SQLiteDatabase db=open(c)){db.beginTransaction();try{db.execSQL("INSERT OR REPLACE INTO calendars VALUES(?,?,?)",new Object[]{account,now,calendar.toString()});db.execSQL("INSERT OR REPLACE INTO service_catalog VALUES(?,?,?)",new Object[]{account,now,catalog.toString()});for(JSONObject event:new JSONObject[]{catalog,calendar})db.execSQL("INSERT OR REPLACE INTO pending_sync VALUES(?,?,?)",new Object[]{account,event.getString("type"),event.toString()});db.setTransactionSuccessful();}finally{db.endTransaction();}}flush(c,account);done.onReceiveValue("Услуг: "+catalog.getJSONArray("services").length()+"; календарь: "+calendar.getInt("slot_count")+" слотов, "+calendar.getJSONArray("intervals").length()+" интервалов");}catch(Exception e){done.onReceiveValue("Календарь: ответ не принят");}finally{busy=false;}});}},500);
 }
}
