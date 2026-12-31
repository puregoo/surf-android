package org.surfandroid.app;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
final class ClientStore {
 static SQLiteDatabase open(Context c){
 SQLiteDatabase db=c.openOrCreateDatabase("surf-clients.sqlite",Context.MODE_PRIVATE,null);
 db.execSQL("CREATE TABLE IF NOT EXISTS clients(account TEXT NOT NULL,id TEXT NOT NULL,name TEXT,phone TEXT,PRIMARY KEY(account,id),UNIQUE(account,phone))");
 db.execSQL("CREATE TABLE IF NOT EXISTS booking_clients(account TEXT NOT NULL,booking TEXT NOT NULL,client TEXT NOT NULL,PRIMARY KEY(account,booking))");
 db.execSQL("CREATE TABLE IF NOT EXISTS client_dialogs(account TEXT NOT NULL,channel TEXT NOT NULL,client TEXT NOT NULL,PRIMARY KEY(account,channel))");
 db.execSQL("CREATE TABLE IF NOT EXISTS contact_tasks(account TEXT NOT NULL,client TEXT NOT NULL,booking TEXT NOT NULL,attempts INTEGER NOT NULL DEFAULT 0,retry_at INTEGER NOT NULL DEFAULT 0,PRIMARY KEY(account,client))");
 db.execSQL("CREATE TABLE IF NOT EXISTS contact_pause(account TEXT PRIMARY KEY NOT NULL,reason TEXT NOT NULL)");
 return db;
 }
 private static String one(SQLiteDatabase db,String sql,String... args){try(Cursor cur=db.rawQuery(sql,args)){return cur.moveToFirst()?cur.getString(0):null;}}
 static String phone(Context c,String account,String booking){
 try(SQLiteDatabase db=open(c)){return one(db,"SELECT c.phone FROM clients c JOIN booking_clients b ON c.account=b.account AND c.id=b.client WHERE b.account=? AND b.booking=?",account,booking);}
 }
 static boolean contactsPaused(Context c,String account){
 try(SQLiteDatabase db=open(c)){return one(db,"SELECT reason FROM contact_pause WHERE account=?",account)!=null;}
 }
 static String clientId(Context c,String account,String booking){
 try(SQLiteDatabase db=open(c)){return one(db,"SELECT client FROM booking_clients WHERE account=? AND booking=?",account,booking);}
 }
 static JSONArray clients(Context c,String account)throws JSONException{
 JSONArray result=new JSONArray();try(SQLiteDatabase db=open(c);Cursor cur=db.rawQuery("SELECT id,name,phone FROM clients WHERE account=? ORDER BY id",new String[]{account})){
 while(cur.moveToNext())result.put(new JSONObject().put("client_id",cur.getString(0)).put("name",cur.isNull(1)?JSONObject.NULL:cur.getString(1)).put("phone",cur.isNull(2)?JSONObject.NULL:cur.getString(2)));
 }return result;
 }
 static void savePhone(Context c,String account,String booking,String raw){
 String phone=BookingPhoneResolver.normalize(raw);if(phone==null)return;
 try(SQLiteDatabase db=open(c)){db.beginTransaction();try{
 String id=one(db,"SELECT client FROM booking_clients WHERE account=? AND booking=?",account,booking);
 if(id==null)return;
 String current=one(db,"SELECT phone FROM clients WHERE account=? AND id=?",account,id);
 if(current!=null&&!current.equals(phone))return;
 String owner=one(db,"SELECT id FROM clients WHERE account=? AND phone=?",account,phone);
 if(owner!=null&&!owner.equals(id)){
 db.execSQL("UPDATE booking_clients SET client=? WHERE account=? AND client=?",new Object[]{owner,account,id});
 db.execSQL("UPDATE client_dialogs SET client=? WHERE account=? AND client=?",new Object[]{owner,account,id});
 db.execSQL("DELETE FROM contact_tasks WHERE account=? AND client=?",new Object[]{account,id});
 db.execSQL("DELETE FROM clients WHERE account=? AND id=?",new Object[]{account,id});id=owner;
 }
 db.execSQL("UPDATE clients SET phone=? WHERE account=? AND id=? AND phone IS NULL",new Object[]{phone,account,id});
 db.execSQL("DELETE FROM contact_tasks WHERE account=? AND client=?",new Object[]{account,id});
 db.setTransactionSuccessful();
 }finally{db.endTransaction();}}
 }
 static String observeDialog(Context c,String account,JSONObject row){
 String channel=row.optString("id");if(account==null||!channel.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}"))return null;
 try(SQLiteDatabase db=open(c)){db.beginTransaction();try{
 String id=one(db,"SELECT client FROM client_dialogs WHERE account=? AND channel=?",account,channel);
 if(id==null){id=java.util.UUID.randomUUID().toString();db.execSQL("INSERT INTO clients(account,id,name) VALUES(?,?,?)",new Object[]{account,id,row.optString("participant_name")});db.execSQL("INSERT INTO client_dialogs VALUES(?,?,?)",new Object[]{account,channel,id});}
 db.setTransactionSuccessful();return id;
 }finally{db.endTransaction();}}
 }
 static void saveDialogPhone(Context c,String account,String channel,String raw){
 String booking;try(SQLiteDatabase db=open(c)){booking=one(db,"SELECT b.booking FROM booking_clients b JOIN client_dialogs d ON b.account=d.account AND b.client=d.client WHERE d.account=? AND d.channel=? LIMIT 1",account,channel);}
 if(booking!=null)savePhone(c,account,booking,raw);
 }
 static String observe(Context c,String account,JSONObject row){
 String booking=row.optString("id");if(account==null||!booking.matches("[0-9]{1,32}"))return null;
 JSONArray list=row.optJSONArray("clients");JSONObject contact=list!=null&&list.length()==1?list.optJSONObject(0):null;
 String phone=contact==null?null:BookingPhoneResolver.normalize(contact.optString("phone"));
 String channel=DecemberExport.clientChannel(row);
 try(SQLiteDatabase db=open(c)){db.beginTransaction();try{
 String id=one(db,"SELECT client FROM booking_clients WHERE account=? AND booking=?",account,booking);
 String linked=channel.isEmpty()?null:one(db,"SELECT client FROM client_dialogs WHERE account=? AND channel=?",account,channel);
 String byPhone=phone==null?null:one(db,"SELECT id FROM clients WHERE account=? AND phone=?",account,phone);
 // Resolve identity before modifying relations; never merge conflicting known phones.
 String canonical=byPhone,known=phone;
 for(String candidate:new String[]{id,linked}){
 if(candidate==null)continue;
 String stored=one(db,"SELECT phone FROM clients WHERE account=? AND id=?",account,candidate);
 if(stored==null)continue;
 if(known!=null&&!known.equals(stored)){DiagnosticLog.add("WARN","Conflicting client contacts; existing identities retained");return null;}
 known=stored;canonical=candidate;
 }
 if(canonical==null)canonical=linked!=null?linked:id;
 if(canonical==null)canonical=java.util.UUID.randomUUID().toString();
 db.execSQL("INSERT OR IGNORE INTO clients(account,id,name) VALUES(?,?,?)",new Object[]{account,canonical,contact==null?row.optString("client_name"):contact.optString("name")});
 for(String candidate:new String[]{id,linked}){
 if(candidate==null||canonical.equals(candidate))continue;
 db.execSQL("UPDATE booking_clients SET client=? WHERE account=? AND client=?",new Object[]{canonical,account,candidate});
 db.execSQL("UPDATE client_dialogs SET client=? WHERE account=? AND client=?",new Object[]{canonical,account,candidate});
 db.execSQL("INSERT OR IGNORE INTO contact_tasks(account,client,booking,attempts,retry_at) SELECT account,?,booking,attempts,retry_at FROM contact_tasks WHERE account=? AND client=?",new Object[]{canonical,account,candidate});
 db.execSQL("DELETE FROM contact_tasks WHERE account=? AND client=?",new Object[]{account,candidate});
 db.execSQL("DELETE FROM clients WHERE account=? AND id=?",new Object[]{account,candidate});
 }
 id=canonical;
 db.execSQL("INSERT OR IGNORE INTO booking_clients VALUES(?,?,?)",new Object[]{account,booking,id});
 if(!channel.isEmpty())db.execSQL("INSERT OR IGNORE INTO client_dialogs VALUES(?,?,?)",new Object[]{account,channel,id});
 if(phone!=null)db.execSQL("UPDATE clients SET phone=? WHERE account=? AND id=? AND phone IS NULL",new Object[]{phone,account,id});
 if(one(db,"SELECT phone FROM clients WHERE account=? AND id=?",account,id)!=null)db.execSQL("DELETE FROM contact_tasks WHERE account=? AND client=?",new Object[]{account,id});
 db.setTransactionSuccessful();return id;
 }finally{db.endTransaction();}}
 }

 // Only the catalog collector schedules contact lookups; passive observations never enqueue them.
 static void queueContact(Context c,String account,String booking){
 if(account==null||booking==null||!booking.matches("[0-9]{1,32}"))return;
 try(SQLiteDatabase db=open(c)){
 db.execSQL("INSERT OR IGNORE INTO contact_tasks(account,client,booking) SELECT b.account,b.client,b.booking FROM booking_clients b JOIN clients c ON c.account=b.account AND c.id=b.client WHERE b.account=? AND b.booking=? AND c.phone IS NULL",new Object[]{account,booking});
 }
 }
 static final class ContactTask {
 final String account,client,booking;final int attempts;
 ContactTask(String account,String client,String booking,int attempts){this.account=account;this.client=client;this.booking=booking;this.attempts=attempts;}
 }
 static ContactTask claimContact(Context c,String account,long now){
 if(account==null)return null;
 try(SQLiteDatabase db=open(c)){db.beginTransaction();try{
 ContactTask task=null;
 try(Cursor q=db.rawQuery("SELECT t.client,t.booking,t.attempts FROM contact_tasks t JOIN clients c ON c.account=t.account AND c.id=t.client JOIN booking_clients b ON b.account=t.account AND b.booking=t.booking AND b.client=t.client WHERE t.account=? AND c.phone IS NULL AND t.attempts<3 AND t.retry_at<=? AND NOT EXISTS(SELECT 1 FROM contact_pause p WHERE p.account=t.account) ORDER BY t.retry_at,t.booking LIMIT 1",new String[]{account,Long.toString(now)})){
 if(q.moveToFirst())task=new ContactTask(account,q.getString(0),q.getString(1),q.getInt(2)+1);
 }
 if(task!=null)db.execSQL("UPDATE contact_tasks SET attempts=?,retry_at=? WHERE account=? AND client=?",new Object[]{task.attempts,now+(task.attempts==1?5000L:60000L),account,task.client});
 db.setTransactionSuccessful();return task;
 }finally{db.endTransaction();}}
 }
 static boolean needsContact(Context c,ContactTask task){
 try(SQLiteDatabase db=open(c);Cursor q=db.rawQuery("SELECT 1 FROM contact_tasks t JOIN clients c ON c.account=t.account AND c.id=t.client JOIN booking_clients b ON b.account=t.account AND b.booking=t.booking AND b.client=t.client WHERE t.account=? AND t.client=? AND t.booking=? AND c.phone IS NULL AND NOT EXISTS(SELECT 1 FROM contact_pause p WHERE p.account=t.account)",new String[]{task.account,task.client,task.booking})){return q.moveToFirst();}
 }
 static void finishWithoutPhone(Context c,ContactTask task){
 try(SQLiteDatabase db=open(c)){db.execSQL("UPDATE contact_tasks SET attempts=3,retry_at=0 WHERE account=? AND client=? AND booking=?",new Object[]{task.account,task.client,task.booking});}
 }
 static void pauseContacts(Context c,String account,String reason){
 try(SQLiteDatabase db=open(c)){db.execSQL("INSERT OR REPLACE INTO contact_pause VALUES(?,?)",new Object[]{account,reason});}
 }
 // Explicit user-initiated catalog refresh is the only way to clear an access-error pause.
 static void resumeContacts(Context c,String account){
 try(SQLiteDatabase db=open(c)){db.execSQL("DELETE FROM contact_pause WHERE account=?",new Object[]{account});db.execSQL("DELETE FROM contact_tasks WHERE account=? AND attempts>=3",new Object[]{account});}
 }
}
