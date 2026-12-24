package org.surfandroid.app;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
final class EventOutbox extends SQLiteOpenHelper {
 EventOutbox(Context c){super(c,"surf-outbox.db",null,1);}
 @Override public void onCreate(SQLiteDatabase db){
 db.execSQL("CREATE TABLE outbox (seq INTEGER PRIMARY KEY AUTOINCREMENT, account TEXT NOT NULL, event_key TEXT NOT NULL, payload TEXT NOT NULL, created INTEGER NOT NULL, UNIQUE(account,event_key))");
 db.execSQL("CREATE INDEX outbox_account_seq ON outbox(account,seq)");
 }
 @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){throw new IllegalStateException("Migration required");}
 private static void validate(String account){if(account==null||!account.matches("[A-Za-z0-9_-]{1,128}"))throw new IllegalArgumentException("Account required");}
 long enqueue(String account,String key,JSONObject payload){
 validate(account);if(key==null||key.isEmpty()||key.length()>256||payload==null)throw new IllegalArgumentException("Event required");
 String raw=payload.toString();if(raw.length()>262144)throw new IllegalArgumentException("Payload too large");
 ContentValues v=new ContentValues();v.put("account",account);v.put("event_key",key);v.put("payload",raw);v.put("created",System.currentTimeMillis());
 return getWritableDatabase().insertWithOnConflict("outbox",null,v,SQLiteDatabase.CONFLICT_IGNORE);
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
 return getWritableDatabase().delete("outbox","account=? AND seq=? AND event_key=?",new String[]{account,Long.toString(seq),key})==1;
 }
}
