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
 private static SQLiteDatabase open(Context c){SQLiteDatabase db=c.openOrCreateDatabase("surf-availability.sqlite",Context.MODE_PRIVATE,null);db.execSQL("CREATE TABLE IF NOT EXISTS calendars(account_id TEXT PRIMARY KEY,observed_ms INTEGER NOT NULL,payload TEXT NOT NULL)");return db;}
 static JSONObject load(Context c,String account)throws JSONException{try(SQLiteDatabase db=open(c);Cursor q=db.rawQuery("SELECT payload FROM calendars WHERE account_id=?",new String[]{account})){return q.moveToFirst()?new JSONObject(q.getString(0)):null;}}
 static void tick(Context c){if(busy||BrowserSession.busy()||android.os.SystemClock.elapsedRealtime()<nextAttempt)return;String account=ObservedEvent.verifiedAccount();if(account==null)return;try{JSONObject old=load(c,account);if(old==null||System.currentTimeMillis()-old.getLong("observed_at_ms")>=14400000L)refresh(c,v->DiagnosticLog.add("CORE",v));}catch(Exception e){DiagnosticLog.add("WARN","Calendar read failed");}}
 static void refresh(Context c,ValueCallback<String> done){
 String account=ObservedEvent.verifiedAccount();if(account==null||busy||BrowserSession.busy()){done.onReceiveValue("Календарь: аккаунт не подтверждён или браузер занят");return;}
 WebView w=BrowserSession.get(c);String url=w.getUrl();if(url==null||!url.startsWith("https://www.avito.ru/")){done.onReceiveValue("Календарь: откройте Avito");return;}
 long generation=ObservedEvent.generation();busy=true;nextAttempt=android.os.SystemClock.elapsedRealtime()+14400000L;
 String slot="__surfCalendar"+java.util.UUID.randomUUID().toString().replace("-","");
 String js="""
 (async()=>{const ac=new AbortController(),timer=setTimeout(()=>ac.abort(),12000);
 try{const post=async body=>{const r=await fetch('/api/2/serviceBooking/form',{method:'POST',credentials:'same-origin',signal:ac.signal,headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});if(!r.ok)throw Error('http');const t=await r.text();if(t.length>524288)throw Error('size');return JSON.parse(t)};
 const s=(await post({stepId:'services_list_seller'})).success;if(s?.status!=='ok')throw Error('status');
 const ids=(s.params||[]).flatMap(p=>p.bookingParamCheckPriceList?.values||[]).map(v=>v.id).filter(id=>{try{return JSON.parse(id).d===900}catch(e){return false}});
 if(ids.length!==1)throw Error('service');
 return await post({stepId:'slots_list_seller',params:{service:[ids[0]]}});
 }finally{clearTimeout(timer)}})()
 """;
 w.evaluateJavascript("(()=>{const k="+JSONObject.quote(slot)+";window[k]=null;("+js+").then(v=>window[k]=v).catch(()=>window[k]={error:true});return true})()",v->{});
 android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 h.postDelayed(new Runnable(){int polls;public void run(){if(!ObservedEvent.matchesSession(account,generation)||++polls>30){busy=false;done.onReceiveValue("Календарь: прервано");return;}w.evaluateJavascript("(()=>{const k="+JSONObject.quote(slot)+",r=window[k];if(r)delete window[k];return r||null})()",raw->{if(raw==null||"null".equals(raw)){h.postDelayed(this,500);return;}try{if(!ObservedEvent.matchesSession(account,generation))throw new JSONException("session");JSONObject calendar=AvailabilityEngine.parse(new JSONObject(raw),System.currentTimeMillis()).put("account_id",account).put("type","availability.observed");try(SQLiteDatabase db=open(c)){db.execSQL("INSERT OR REPLACE INTO calendars VALUES(?,?,?)",new Object[]{account,calendar.getLong("observed_at_ms"),calendar.toString()});}done.onReceiveValue("Календарь: "+calendar.getInt("slot_count")+" слотов, "+calendar.getJSONArray("intervals").length()+" интервалов");}catch(Exception e){done.onReceiveValue("Календарь: ответ не принят");}finally{busy=false;}});}},500);
 }
}
