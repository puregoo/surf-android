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
 return db;
 }
 private static String one(SQLiteDatabase db,String sql,String... args){try(Cursor cur=db.rawQuery(sql,args)){return cur.moveToFirst()?cur.getString(0):null;}}
 static String phone(Context c,String account,String booking){
 try(SQLiteDatabase db=open(c)){return one(db,"SELECT c.phone FROM clients c JOIN booking_clients b ON c.account=b.account AND c.id=b.client WHERE b.account=? AND b.booking=?",account,booking);}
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
 if(id!=null&&linked!=null&&!id.equals(linked)&&one(db,"SELECT phone FROM clients WHERE account=? AND id=?",account,id)==null){
 db.execSQL("UPDATE booking_clients SET client=? WHERE account=? AND client=?",new Object[]{linked,account,id});
 db.execSQL("UPDATE client_dialogs SET client=? WHERE account=? AND client=?",new Object[]{linked,account,id});
 db.execSQL("DELETE FROM contact_tasks WHERE account=? AND client=?",new Object[]{account,id});
 db.execSQL("DELETE FROM clients WHERE account=? AND id=?",new Object[]{account,id});id=linked;
 }
 if(id==null)id=linked!=null?linked:byPhone;
 if(id==null)id=java.util.UUID.randomUUID().toString();
 if(linked!=null&&!id.equals(linked)||byPhone!=null&&!id.equals(byPhone)){db.setTransactionSuccessful();return null;}
 db.execSQL("INSERT OR IGNORE INTO clients(account,id,name) VALUES(?,?,?)",new Object[]{account,id,contact==null?row.optString("client_name"):contact.optString("name")});
 db.execSQL("INSERT OR IGNORE INTO booking_clients VALUES(?,?,?)",new Object[]{account,booking,id});
 if(!channel.isEmpty())db.execSQL("INSERT OR IGNORE INTO client_dialogs VALUES(?,?,?)",new Object[]{account,channel,id});
 if(phone!=null)db.execSQL("UPDATE clients SET phone=? WHERE account=? AND id=? AND phone IS NULL",new Object[]{phone,account,id});
 if(one(db,"SELECT phone FROM clients WHERE account=? AND id=?",account,id)==null)db.execSQL("INSERT OR IGNORE INTO contact_tasks(account,client,booking) VALUES(?,?,?)",new Object[]{account,id,booking});else db.execSQL("DELETE FROM contact_tasks WHERE account=? AND client=?",new Object[]{account,id});
 db.setTransactionSuccessful();return id;
 }finally{db.endTransaction();}}
 }
}
