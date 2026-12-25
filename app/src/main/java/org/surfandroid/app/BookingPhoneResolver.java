package org.surfandroid.app;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.webkit.WebView;
import org.json.*;
final class BookingPhoneResolver {

 private static boolean busy;
 private static String rereadAccount,rereadId;
 static void rereadObserved(Context c,String id,JSONObject payload){if(!id.equals(rereadId)||rereadAccount==null||!rereadAccount.equals(ObservedEvent.verifiedAccount()))return;try{observe(c,BookingDetailsParser.parse(payload,id));}catch(JSONException ignored){}}
 private static void reread(Context c,String account,long now){String id;try(SQLiteDatabase db=open(c);Cursor q=db.rawQuery("SELECT booking_id FROM booking_contacts WHERE account_id=? AND phone IS NULL AND state='awaiting_observation' AND retry_at<=? ORDER BY retry_at LIMIT 1",new String[]{account,Long.toString(now)})){if(!q.moveToFirst())return;id=q.getString(0);db.execSQL("UPDATE booking_contacts SET retry_at=? WHERE account_id=? AND booking_id=?",new Object[]{now+60000L,account,id});}if(!id.matches("[0-9]{1,32}"))return;rereadAccount=account;rereadId=id;busy=true;if(!BrowserSession.executeLocal(c,"https://www.avito.ru/service/booking/"+id,"new Promise(resolve=>setTimeout(()=>resolve(document.title),3000))",value->{rereadAccount=null;rereadId=null;busy=false;})){rereadAccount=null;rereadId=null;busy=false;}}

 private static SQLiteDatabase open(Context c){
 SQLiteDatabase db=c.openOrCreateDatabase("surf-booking-contacts.sqlite",Context.MODE_PRIVATE,null);
 db.execSQL("CREATE TABLE IF NOT EXISTS booking_contacts(account_id TEXT NOT NULL,booking_id TEXT NOT NULL,phone TEXT,verified_at INTEGER NOT NULL DEFAULT 0,retry_at INTEGER NOT NULL DEFAULT 0,attempts INTEGER NOT NULL DEFAULT 0,state TEXT NOT NULL DEFAULT 'pending',PRIMARY KEY(account_id,booking_id))");return db;
 }
 static String normalize(String s){if(s==null||!s.matches("[+0-9 ()\\s\\u00a0\\u202f-]+"))return null;String d=s.replaceAll("[^0-9]","");return d.length()==11&&(d.startsWith("7")||d.startsWith("8"))?"+7"+d.substring(1):null;}
 static void observe(Context c,JSONObject row){
 String account=ObservedEvent.verifiedAccount(),id=row.optString("id");if(account==null||!id.matches("[0-9]{1,32}"))return;
 String phone=null;JSONArray clients=row.optJSONArray("clients");if(clients!=null)for(int i=0;i<clients.length();i++){JSONObject client=clients.optJSONObject(i);if(client==null)continue;String n=normalize(client.optString("phone"));if(n!=null){if(phone!=null&&!phone.equals(n))return;phone=n;}}
 try(SQLiteDatabase db=open(c)){db.execSQL("INSERT OR IGNORE INTO booking_contacts(account_id,booking_id) VALUES(?,?)",new Object[]{account,id});if(phone!=null)save(db,account,id,phone);else db.execSQL("UPDATE booking_contacts SET attempts=0,retry_at=0,state='pending' WHERE account_id=? AND booking_id=? AND phone IS NULL AND attempts>=3 AND state='awaiting_observation'",new Object[]{account,id});}
 }
 private static void save(SQLiteDatabase db,String account,String id,String phone){db.execSQL("UPDATE booking_contacts SET phone=?,verified_at=?,retry_at=0,attempts=0,state='resolved' WHERE account_id=? AND booking_id=? AND phone IS NULL",new Object[]{phone,System.currentTimeMillis(),account,id});}
 static void tick(Context c){
 if(busy||BrowserSession.busy())return;String account=ObservedEvent.verifiedAccount();if(account==null)return;long token=ObservedEvent.generation(),now=System.currentTimeMillis();String id;int attempts;
 try(SQLiteDatabase db=open(c);Cursor q=db.rawQuery("SELECT booking_id,attempts FROM booking_contacts WHERE account_id=? AND retry_at<=? AND phone IS NULL AND attempts<3 ORDER BY retry_at,booking_id LIMIT 1",new String[]{account,Long.toString(now)})){if(!q.moveToFirst()){reread(c,account,now);return;}id=q.getString(0);attempts=q.getInt(1);db.execSQL("UPDATE booking_contacts SET retry_at=?,attempts=attempts+1,state=? WHERE account_id=? AND booking_id=?",new Object[]{now+(attempts==0?5000L:60000L),attempts>=2?"awaiting_observation":"pending",account,id});}
 WebView v=BrowserSession.get(c);String url=v.getUrl();if(url==null||!url.startsWith("https://www.avito.ru/"))return;
 busy=true;String slot="__surfPhone"+java.util.UUID.randomUUID().toString().replace("-","");
 String js="(()=>{const k="+JSONObject.quote(slot)+";window[k]=null;const ac=new AbortController();const timeout=setTimeout(()=>ac.abort(),8000);fetch('/api/2/serviceBooking/getPhoneNumber',{signal:ac.signal,method:'POST',credentials:'same-origin',headers:{'Content-Type':'application/json'},body:JSON.stringify({orderId:"+JSONObject.quote(id)+"})}).then(async r=>{if(!r.ok){window[k]={http:r.status};return}const t=await r.text();window[k]=t.length<=16384?JSON.parse(t):{error:true}}).catch(()=>window[k]={error:true}).finally(()=>clearTimeout(timeout));return true})()";
 android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 v.evaluateJavascript(js,ignored->{});
 h.postDelayed(new Runnable(){int polls;public void run(){if(!ObservedEvent.matchesSession(account,token)||++polls>20){busy=false;return;}v.evaluateJavascript("(()=>{const k="+JSONObject.quote(slot)+",r=window[k];if(r)delete window[k];return r||null})()",raw->{if(!ObservedEvent.matchesSession(account,token)){busy=false;return;}if(raw==null||"null".equals(raw)){h.postDelayed(this,500);return;}try{JSONObject o=new JSONObject(raw);JSONObject content=o.getJSONObject("success").getJSONObject("content");String phone=normalize(content.optString("phone"));if(id.equals(content.optString("orderId"))&&phone!=null)try(SQLiteDatabase db=open(c)){save(db,account,id,phone);}}catch(Exception ignored){}finally{busy=false;}});}},500);
 }
}
