package org.surfandroid.app;
import android.content.Context;
import org.json.*;
final class ProactiveActions {
 static void profile(Context c,android.webkit.ValueCallback<String> done){if(!AccountResolver.resolve(c,id->done.onReceiveValue(id==null?"ID не найден":"ID аккаунта: "+id)))done.onReceiveValue("Браузер занят");}
 static void dialogs(Context c,android.webkit.ValueCallback<String> done){
 String js="(async()=>{const r=await fetch('/web/2/messenger/getChannels',{method:'POST',credentials:'same-origin',headers:{'Content-Type':'application/json'},body:JSON.stringify({limit:10})});if(!r.ok)throw Error('HTTP '+r.status);const t=await r.text();if(t.length>262144)throw Error('size');return JSON.parse(t)})()";
 if(!BrowserSession.executeLocal(c,"https://www.avito.ru/profile/messenger",js,value->{try{JSONObject payload=new JSONObject(new JSONArray(value).getString(0));JSONObject parsed=new StructuredRuntime(new AdapterStore(c,AdapterUpdates.trustedKey(c)).load("structured")).parse(payload,"dialogs",null);JSONArray rows=DialogCollector.recent(parsed.getJSONArray("rows"));for(int i=0;i<rows.length();i++)ResearchCatalog.entity("dialog.observed",rows.getJSONObject(i));ResearchLog.add("RESEARCH",new JSONObject().put("scenario","dialogs.manual").put("rows",rows).put("rejected",parsed.optInt("rejected")).toString());done.onReceiveValue("Диалоги: "+rows.length()+"; отклонено: "+parsed.optInt("rejected"));}catch(Exception e){done.onReceiveValue("Не удалось получить диалоги");}}))done.onReceiveValue("Браузер занят");
 }
 static void bookings(Context c,android.webkit.ValueCallback<String> done){
 String js="(async()=>{const r=await fetch('/api/2/serviceBooking/orders',{method:'POST',credentials:'same-origin',headers:{'Content-Type':'application/json'},body:'{}'});if(!r.ok)throw Error('HTTP '+r.status);const t=await r.text();if(t.length>262144)throw Error('size');return JSON.parse(t)})()";
 if(!BrowserSession.executeLocal(c,"https://www.avito.ru/service/booking",js,value->{try{JSONObject payload=new JSONObject(new JSONArray(value).getString(0));ResearchStore.accept(c,new JSONObject().put("endpoint","/api/2/serviceBooking/orders").put("payload",payload).put("scenario","bookings.manual"));done.onReceiveValue("Ответ бронирований сохранён; полнота и статусы требуют проверки");}catch(Exception e){done.onReceiveValue("Не удалось получить бронирования");}}))done.onReceiveValue("Браузер занят");
 }
}
