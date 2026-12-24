package org.surfandroid.app;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
final class EventOutbox extends SQLiteOpenHelper {
 EventOutbox(Context c){this(c,"surf-outbox.db");}
 EventOutbox(Context c,String name){super(c,name,null,4);}
 @Override public void onCreate(SQLiteDatabase db){
 db.execSQL("CREATE TABLE outbox (seq INTEGER PRIMARY KEY AUTOINCREMENT, account TEXT NOT NULL, event_key TEXT NOT NULL, payload TEXT NOT NULL, created INTEGER NOT NULL, UNIQUE(account,event_key))");
 db.execSQL("CREATE INDEX outbox_account_seq ON outbox(account,seq)");
 createLedger(db);addRetry(db);createRevisions(db);
 }
 private static void createLedger(SQLiteDatabase db){db.execSQL("CREATE TABLE delivered (account TEXT NOT NULL,event_key TEXT NOT NULL, acknowledged INTEGER NOT NULL, PRIMARY KEY(account,event_key))");}
 @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){if(oldVersion<1||newVersion!=4)throw new IllegalStateException("Migration required");if(oldVersion==1)createLedger(db);if(oldVersion<3)addRetry(db);if(oldVersion<4)createRevisions(db);}
 private static void addRetry(SQLiteDatabase db){db.execSQL("ALTER TABLE outbox ADD COLUMN attempts INTEGER NOT NULL DEFAULT 0");db.execSQL("ALTER TABLE outbox ADD COLUMN next_attempt INTEGER NOT NULL DEFAULT 0");}
 private static void createRevisions(SQLiteDatabase db){db.execSQL("CREATE TABLE revisions (account TEXT NOT NULL, entity TEXT NOT NULL, fingerprint TEXT NOT NULL, revision INTEGER NOT NULL, PRIMARY KEY(account,entity))");}
 synchronized long observe(String account,String entity,String fingerprint,JSONObject payload)throws JSONException{
 validate(account);SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
 long revision=0;
 try(Cursor c=db.rawQuery("SELECT fingerprint,revision FROM revisions WHERE account=? AND entity=?",new String[]{account,entity})){if(c.moveToFirst()){if(fingerprint.equals(c.getString(0))){db.setTransactionSuccessful();return -1;}revision=c.getLong(1);}}
 if(revision==Long.MAX_VALUE)throw new IllegalStateException("Revision exhausted");
 revision++;
 String key;
 try{key=android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(new JSONArray().put(entity).put(revision).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
 JSONObject copy=new JSONObject(payload.toString()).put("observation_revision",revision);
 long seq=enqueue(account,key,copy);
 if(seq<0)throw new IllegalStateException("Revision key collision");
 ContentValues v=new ContentValues();v.put("account",account);v.put("entity",entity);v.put("fingerprint",fingerprint);v.put("revision",revision);
 if(db.insertWithOnConflict("revisions",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IllegalStateException("Revision persistence failed");
 db.setTransactionSuccessful();return seq;
 }finally{db.endTransaction();}
 }
 private static void validate(String account){if(account==null||!account.matches("[A-Za-z0-9_-]{1,128}"))throw new IllegalArgumentException("Account required");}
 long enqueue(String account,String key,JSONObject payload){
 validate(account);if(key==null||key.isEmpty()||key.length()>256||payload==null)throw new IllegalArgumentException("Event required");
 String raw=payload.toString();int bytes=raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;if(bytes>262144)throw new IllegalArgumentException("Payload too large");
 ContentValues v=new ContentValues();v.put("account",account);v.put("event_key",key);v.put("payload",raw);v.put("created",System.currentTimeMillis());
 SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
 try(Cursor c=db.rawQuery("SELECT 1 FROM delivered WHERE account=? AND event_key=? UNION ALL SELECT 1 FROM outbox WHERE account=? AND event_key=?",new String[]{account,key,account,key})){if(c.moveToFirst()){db.setTransactionSuccessful();return -1;}}
 try(Cursor c=db.rawQuery("SELECT count(*),coalesce(sum(length(CAST(payload AS BLOB))),0) FROM outbox",null)){c.moveToFirst();if(c.getLong(0)>=10000||c.getLong(1)+bytes>16777216)throw new IllegalStateException("Outbox capacity reached");}
 long seq=db.insertOrThrow("outbox",null,v);db.setTransactionSuccessful();return seq;
 }finally{db.endTransaction();}
 }
 JSONArray pending(String account,int limit)throws JSONException{
 validate(account);if(limit<1||limit>100)throw new IllegalArgumentException("Batch limit");
 JSONArray rows=new JSONArray();
 try(Cursor c=getReadableDatabase().query("outbox",new String[]{"seq","event_key","payload"},"account=? AND next_attempt<=?",new String[]{account,Long.toString(System.currentTimeMillis())},null,null,"seq ASC",Integer.toString(limit))){
 while(c.moveToNext())rows.put(new JSONObject().put("seq",c.getLong(0)).put("event_key",c.getString(1)).put("payload",new JSONObject(c.getString(2))));
 }return rows;
 }
 boolean acknowledge(String account,long seq,String key){
 validate(account);if(key==null)throw new IllegalArgumentException("Key required");
 SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
 boolean removed=db.delete("outbox","account=? AND seq=? AND event_key=?",new String[]{account,Long.toString(seq),key})==1;
 if(removed){ContentValues v=new ContentValues();v.put("account",account);v.put("event_key",key);v.put("acknowledged",System.currentTimeMillis());db.insertOrThrow("delivered",null,v);db.execSQL("DELETE FROM delivered WHERE rowid IN (SELECT rowid FROM delivered ORDER BY acknowledged DESC,rowid DESC LIMIT -1 OFFSET 100000)");}
 db.setTransactionSuccessful();return removed;
 }finally{db.endTransaction();}
 }
 boolean retry(String account,long seq,String key,long now){
 validate(account);SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
 String where="account=? AND seq=? AND event_key=?";String[] args={account,Long.toString(seq),key};int attempts;
 try(Cursor c=db.query("outbox",new String[]{"attempts"},where,args,null,null,null)){if(!c.moveToFirst())return false;attempts=Math.min(30,c.getInt(0)+1);}
 long delay=Math.min(3600000L,5000L*(1L<<Math.min(20,attempts-1)));
 ContentValues v=new ContentValues();v.put("attempts",attempts);v.put("next_attempt",now+delay);boolean ok=db.update("outbox",v,where,args)==1;db.setTransactionSuccessful();return ok;
 }finally{db.endTransaction();}
 }
}
