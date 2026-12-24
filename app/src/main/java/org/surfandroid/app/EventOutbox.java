package org.surfandroid.app;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
final class EventOutbox extends SQLiteOpenHelper {
 EventOutbox(Context c){super(c,"surf-outbox.db",null,2);}
 @Override public void onCreate(SQLiteDatabase db){
 db.execSQL("CREATE TABLE outbox (seq INTEGER PRIMARY KEY AUTOINCREMENT, account TEXT NOT NULL, event_key TEXT NOT NULL, payload TEXT NOT NULL, created INTEGER NOT NULL, UNIQUE(account,event_key))");
 db.execSQL("CREATE INDEX outbox_account_seq ON outbox(account,seq)");
 createLedger(db);
 }
 private static void createLedger(SQLiteDatabase db){db.execSQL("CREATE TABLE delivered (account TEXT NOT NULL,event_key TEXT NOT NULL, acknowledged INTEGER NOT NULL, PRIMARY KEY(account,event_key))");}
 @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){if(oldVersion==1&&newVersion==2)createLedger(db);else throw new IllegalStateException("Migration required");}
 private static void validate(String account){if(account==null||!account.matches("[A-Za-z0-9_-]{1,128}"))throw new IllegalArgumentException("Account required");}
 long enqueue(String account,String key,JSONObject payload){
 validate(account);if(key==null||key.isEmpty()||key.length()>256||payload==null)throw new IllegalArgumentException("Event required");
 String raw=payload.toString();if(raw.length()>262144)throw new IllegalArgumentException("Payload too large");
 ContentValues v=new ContentValues();v.put("account",account);v.put("event_key",key);v.put("payload",raw);v.put("created",System.currentTimeMillis());
 SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
 try(Cursor c=db.rawQuery("SELECT 1 FROM delivered WHERE account=? AND event_key=? UNION ALL SELECT 1 FROM outbox WHERE account=? AND event_key=?",new String[]{account,key,account,key})){if(c.moveToFirst()){db.setTransactionSuccessful();return -1;}}
 try(Cursor c=db.rawQuery("SELECT count(*),coalesce(sum(length(payload)),0) FROM outbox",null)){c.moveToFirst();if(c.getLong(0)>=10000||c.getLong(1)+raw.length()>16777216)throw new IllegalStateException("Outbox capacity reached");}
 long seq=db.insertOrThrow("outbox",null,v);db.setTransactionSuccessful();return seq;
 }finally{db.endTransaction();}
 }
 JSONArray pending(String account,int limit)throws JSONException{
 validate(account);if(limit<1||limit>100)throw new IllegalArgumentException("Batch limit");
 JSONArray rows=new JSONArray();
 try(Cursor c=getReadableDatabase().query("outbox",new String[]{"seq","event_key","payload"},"account=?",new String[]{account},null,null,"seq ASC",Integer.toString(limit))){
 while(c.moveToNext())rows.put(new JSONObject().put("seq",c.getLong(0)).put("event_key",c.getString(1)).put("payload",new JSONObject(c.getString(2))));
 }return rows;
 }
 boolean acknowledge(String account,long seq,String key){
 validate(account);if(key==null)throw new IllegalArgumentException("Key required");
 SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
 boolean removed=db.delete("outbox","account=? AND seq=? AND event_key=?",new String[]{account,Long.toString(seq),key})==1;
 if(removed){ContentValues v=new ContentValues();v.put("account",account);v.put("event_key",key);v.put("acknowledged",System.currentTimeMillis());db.insertOrThrow("delivered",null,v);}
 db.setTransactionSuccessful();return removed;
 }finally{db.endTransaction();}
 }
}
