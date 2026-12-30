package org.surfandroid.app;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
final class CollectionScheduler {
 private final SQLiteDatabase db;
 private final Context context;
 CollectionScheduler(Context c){context=c.getApplicationContext();db=c.openOrCreateDatabase("surf-collection.sqlite",Context.MODE_PRIVATE,null);db.execSQL("CREATE TABLE IF NOT EXISTS tasks(account TEXT NOT NULL, kind TEXT NOT NULL, target TEXT NOT NULL, revision INTEGER NOT NULL, PRIMARY KEY(account,kind,target))");db.execSQL("CREATE TABLE IF NOT EXISTS messages(account TEXT NOT NULL, channel TEXT NOT NULL, message_id TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(account,channel,message_id))");db.execSQL("CREATE TABLE IF NOT EXISTS checkpoints(account TEXT NOT NULL, channel TEXT NOT NULL, message_id TEXT NOT NULL, PRIMARY KEY(account,channel))");db.execSQL("CREATE TABLE IF NOT EXISTS counters(account TEXT NOT NULL, source TEXT NOT NULL, value INTEGER NOT NULL, PRIMARY KEY(account,source))");}
 synchronized void enqueue(String account,String kind,String target){db.execSQL("INSERT OR IGNORE INTO tasks VALUES(?,?,?,0)",new Object[]{account,kind,target});db.execSQL("UPDATE tasks SET revision=revision+1 WHERE account=? AND kind=? AND target=?",new Object[]{account,kind,target});}
 synchronized void signal(String account,String source,int value){if(account==null||value<0)return;db.beginTransaction();try{Integer old=null;try(Cursor c=db.rawQuery("SELECT value FROM counters WHERE account=? AND source=?",new String[]{account,source})){if(c.moveToFirst())old=c.getInt(0);}db.execSQL("INSERT OR REPLACE INTO counters VALUES(?,?,?)",new Object[]{account,source,value});if(old==null||old!=value)enqueue(account,"profile_settings_badge".equals(source)?"bookings":"dialogs","");db.setTransactionSuccessful();}finally{db.endTransaction();}}
 synchronized void timestampSignal(String account,String source,String value){
 if(account==null||value==null||!value.matches("[0-9TtZz:+. -]{1,80}"))return;
 db.execSQL("CREATE TABLE IF NOT EXISTS signal_versions(account TEXT NOT NULL,source TEXT NOT NULL,value TEXT NOT NULL,PRIMARY KEY(account,source))");
 db.beginTransaction();try{String old=null;try(Cursor c=db.rawQuery("SELECT value FROM signal_versions WHERE account=? AND source=?",new String[]{account,source})){if(c.moveToFirst())old=c.getString(0);}
 if(!value.equals(old)){db.execSQL("INSERT OR REPLACE INTO signal_versions VALUES(?,?,?)",new Object[]{account,source,value});enqueue(account,"dialogs","");}db.setTransactionSuccessful();}finally{db.endTransaction();}
 }
 synchronized Task next(String account){try(Cursor c=db.rawQuery("SELECT kind,target,revision FROM tasks WHERE account=? ORDER BY CASE kind WHEN 'dialogs' THEN 0 WHEN 'messages' THEN 1 ELSE 2 END,rowid LIMIT 1",new String[]{account})){return c.moveToFirst()?new Task(account,c.getString(0),c.getString(1),c.getLong(2)):null;}}
 synchronized void complete(Task t){db.execSQL("DELETE FROM tasks WHERE account=? AND kind=? AND target=? AND revision=?",new Object[]{t.account,t.kind,t.target,t.revision});}
 synchronized String checkpoint(String account,String channel){try(Cursor c=db.rawQuery("SELECT message_id FROM checkpoints WHERE account=? AND channel=?",new String[]{account,channel})){return c.moveToFirst()?c.getString(0):null;}}
 synchronized void commitMessages(Task task,org.json.JSONArray rows,String head)throws org.json.JSONException{
 if(!"messages".equals(task.kind)||head==null||head.isEmpty())throw new IllegalArgumentException("Invalid checkpoint");
 db.beginTransaction();try{
 for(int i=0;i<rows.length();i++){org.json.JSONObject row=rows.getJSONObject(i);if(!task.target.equals(row.getString("conversation_id")))throw new org.json.JSONException("Channel mismatch");db.execSQL("INSERT OR REPLACE INTO messages VALUES(?,?,?,?)",new Object[]{task.account,task.target,row.getString("id"),row.toString()});}
 try(Cursor c=db.rawQuery("SELECT 1 FROM messages WHERE account=? AND channel=? AND message_id=?",new String[]{task.account,task.target,head})){if(!c.moveToFirst())throw new org.json.JSONException("Checkpoint missing");}
 db.execSQL("INSERT OR REPLACE INTO checkpoints VALUES(?,?,?)",new Object[]{task.account,task.target,head});complete(task);db.setTransactionSuccessful();
 }finally{db.endTransaction();}
 }
 synchronized void commitDialogs(Task task,org.json.JSONArray rows)throws org.json.JSONException{
 db.beginTransaction();try{for(int i=0;i<rows.length();i++){org.json.JSONObject row=rows.getJSONObject(i);String channel=row.getString("id"),head=row.optString("last_message_id","");if(!head.isEmpty()&&!row.isNull("last_message_id")&&!head.equals(checkpoint(task.account,channel)))enqueue(task.account,"messages",channel);}complete(task);db.setTransactionSuccessful();}finally{db.endTransaction();}
 }
 static void export(Context c,java.util.zip.ZipOutputStream zip)throws java.io.IOException{
 CollectionScheduler q=new CollectionScheduler(c);
 try{q.db.beginTransaction();try{
 zip.putNextEntry(new java.util.zip.ZipEntry("collection.jsonl"));
 for(String table:new String[]{"tasks","messages","checkpoints","counters"})try(Cursor cur=q.db.rawQuery("SELECT * FROM "+table+" ORDER BY rowid",null)){while(cur.moveToNext()){org.json.JSONObject row=new org.json.JSONObject();try{row.put("table",table);for(int i=0;i<cur.getColumnCount();i++)row.put(cur.getColumnName(i),cur.getType(i)==Cursor.FIELD_TYPE_INTEGER?cur.getLong(i):cur.getString(i));}catch(org.json.JSONException e){throw new java.io.IOException(e);}zip.write((row.toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));}}
 zip.closeEntry();q.db.setTransactionSuccessful();
 }finally{q.db.endTransaction();}}finally{q.close();}
 }
 private boolean knownPhone(String account,org.json.JSONObject row){
 if(ClientStore.phone(context,account,row.optString("id"))!=null)return true;
 org.json.JSONArray clients=row.optJSONArray("clients");
 if(clients!=null&&clients.length()==1&&clients.optJSONObject(0)!=null&&BookingPhoneResolver.normalize(clients.optJSONObject(0).optString("phone"))!=null)return true;
 java.io.File file=context.getDatabasePath("surf-booking-contacts.sqlite");if(!file.exists())return false;
 try(SQLiteDatabase contacts=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);Cursor cur=contacts.rawQuery("SELECT phone FROM booking_contacts WHERE account_id=? AND booking_id=?",new String[]{account,row.optString("id")})){return cur.moveToFirst()&&BookingPhoneResolver.normalize(cur.getString(0))!=null;}catch(android.database.sqlite.SQLiteException e){return false;}
 }
 synchronized void saveBookings(Task task,org.json.JSONArray rows,boolean completePage)throws org.json.JSONException{
 db.execSQL("CREATE TABLE IF NOT EXISTS bookings(account TEXT NOT NULL,id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,id))");
 db.beginTransaction();try{for(int i=0;i<rows.length();i++){org.json.JSONObject row=rows.getJSONObject(i);String client=ClientStore.observe(context,task.account,row);if(client!=null)row.put("client_id",client);db.execSQL("INSERT OR REPLACE INTO bookings VALUES(?,?,?)",new Object[]{task.account,row.getString("id"),row.toString()});}for(int i=0;i<rows.length();i++){org.json.JSONObject row=rows.getJSONObject(i);String channel=row.optString("conversation_id");org.json.JSONArray clients=row.optJSONArray("clients");if(channel.isEmpty()&&clients!=null&&clients.length()==1&&clients.optJSONObject(0)!=null)channel=clients.optJSONObject(0).optString("conversation_id");if(channel.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}")&&!knownPhone(task.account,row)&&DecemberExport.dialogPhone(db,task.account,channel)==null)enqueue(task.account,"messages",channel);}if(completePage)complete(task);db.setTransactionSuccessful();}finally{db.endTransaction();}
 }
 synchronized void close(){db.close();}
 static final class Task{final String account,kind,target;final long revision;Task(String a,String k,String t,long r){account=a;kind=k;target=t;revision=r;}}
}
