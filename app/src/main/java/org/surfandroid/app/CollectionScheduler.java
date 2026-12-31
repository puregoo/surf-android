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
 // A stalled task must not starve unrelated catalog work. Revision changes make a new task immediately eligible.
 private void dispatchSchema(){db.execSQL("CREATE TABLE IF NOT EXISTS task_dispatch(account TEXT NOT NULL,kind TEXT NOT NULL,target TEXT NOT NULL,revision INTEGER NOT NULL,retry_at INTEGER NOT NULL,PRIMARY KEY(account,kind,target))");}
 synchronized Task next(String account){return next(account,System.currentTimeMillis());}
 synchronized Task next(String account,long now){
 dispatchSchema();
 try(Cursor c=db.rawQuery("SELECT t.kind,t.target,t.revision FROM tasks t LEFT JOIN task_dispatch d ON d.account=t.account AND d.kind=t.kind AND d.target=t.target AND d.revision=t.revision WHERE t.account=? AND (d.retry_at IS NULL OR d.retry_at<=?) ORDER BY CASE WHEN d.retry_at IS NULL THEN 0 ELSE 1 END,COALESCE(d.retry_at,0),CASE WHEN t.kind='bookings' AND t.target<>'' THEN 0 WHEN t.kind='bookings' THEN 1 WHEN t.kind='dialogs' THEN 2 ELSE 3 END,t.rowid LIMIT 1",new String[]{account,Long.toString(now)})){return c.moveToFirst()?new Task(account,c.getString(0),c.getString(1),c.getLong(2)):null;}
 }
 synchronized Task pendingDialogs(String account){
 try(Cursor c=db.rawQuery("SELECT revision FROM tasks WHERE account=? AND kind='dialogs' AND target=''",new String[]{account})){return c.moveToFirst()?new Task(account,"dialogs","",c.getLong(0)):null;}
 }
 synchronized void defer(Task t,long until){
 dispatchSchema();db.execSQL("INSERT OR REPLACE INTO task_dispatch VALUES(?,?,?,?,?)",new Object[]{t.account,t.kind,t.target,t.revision,until});
 }
 synchronized void complete(Task t){db.execSQL("DELETE FROM tasks WHERE account=? AND kind=? AND target=? AND revision=?",new Object[]{t.account,t.kind,t.target,t.revision});dispatchSchema();db.execSQL("DELETE FROM task_dispatch WHERE account=? AND kind=? AND target=? AND revision=?",new Object[]{t.account,t.kind,t.target,t.revision});}
 static void createBookingProgress(SQLiteDatabase db){
 db.execSQL("CREATE TABLE IF NOT EXISTS booking_progress(account TEXT NOT NULL,target TEXT NOT NULL,revision INTEGER NOT NULL,state TEXT NOT NULL,pages INTEGER NOT NULL,rows_seen INTEGER NOT NULL,reason TEXT NOT NULL,updated_ms INTEGER NOT NULL,PRIMARY KEY(account,target))");
 }
 synchronized void bookingProgress(Task t,String state,int pages,int rows,String reason){
 createBookingProgress(db);
 db.execSQL("INSERT OR REPLACE INTO booking_progress VALUES(?,?,?,?,?,?,?,?)",new Object[]{t.account,t.target,t.revision,state,pages,rows,reason,System.currentTimeMillis()});
 }
 synchronized void finishBookings(Task t,int pages,int rows){
 db.beginTransaction();try{bookingProgress(t,"complete",pages,rows,"");complete(t);db.setTransactionSuccessful();}finally{db.endTransaction();}
 }
 synchronized String checkpoint(String account,String channel){try(Cursor c=db.rawQuery("SELECT message_id FROM checkpoints WHERE account=? AND channel=?",new String[]{account,channel})){return c.moveToFirst()?c.getString(0):null;}}
 synchronized void commitMessages(Task task,org.json.JSONArray rows,String head)throws org.json.JSONException{
 if(!"messages".equals(task.kind)||head==null||head.isEmpty())throw new IllegalArgumentException("Invalid checkpoint");
 db.beginTransaction();try{
 for(int i=0;i<rows.length();i++){org.json.JSONObject row=rows.getJSONObject(i);if(!task.target.equals(row.getString("conversation_id")))throw new org.json.JSONException("Channel mismatch");db.execSQL("INSERT OR REPLACE INTO messages VALUES(?,?,?,?)",new Object[]{task.account,task.target,row.getString("id"),row.toString()});}
 try(Cursor c=db.rawQuery("SELECT 1 FROM messages WHERE account=? AND channel=? AND message_id=?",new String[]{task.account,task.target,head})){if(!c.moveToFirst())throw new org.json.JSONException("Checkpoint missing");}
 db.execSQL("INSERT OR REPLACE INTO checkpoints VALUES(?,?,?)",new Object[]{task.account,task.target,head});String phone=DecemberExport.dialogPhone(db,task.account,task.target);if(phone!=null)ClientStore.saveDialogPhone(context,task.account,task.target,phone);complete(task);db.setTransactionSuccessful();
 }finally{db.endTransaction();}
 }
 synchronized void commitDialogs(Task task,org.json.JSONArray rows)throws org.json.JSONException{
 db.beginTransaction();try{for(int i=0;i<rows.length();i++){org.json.JSONObject row=rows.getJSONObject(i);String channel=row.getString("id"),head=row.optString("last_message_id","");if(!head.isEmpty()&&!row.isNull("last_message_id")&&!head.equals(checkpoint(task.account,channel)))enqueue(task.account,"messages",channel);}complete(task);db.setTransactionSuccessful();}finally{db.endTransaction();}
 }
 static void export(Context c,java.util.zip.ZipOutputStream zip)throws java.io.IOException{
 CollectionScheduler q=new CollectionScheduler(c);
 try{q.dispatchSchema();createBookingProgress(q.db);q.db.beginTransaction();try{
 zip.putNextEntry(new java.util.zip.ZipEntry("collection.jsonl"));
 for(String table:new String[]{"tasks","messages","checkpoints","counters","task_dispatch","booking_progress"})try(Cursor cur=q.db.rawQuery("SELECT * FROM "+table+" ORDER BY rowid",null)){while(cur.moveToNext()){org.json.JSONObject row=new org.json.JSONObject();try{row.put("table",table);for(int i=0;i<cur.getColumnCount();i++)row.put(cur.getColumnName(i),cur.getType(i)==Cursor.FIELD_TYPE_INTEGER?cur.getLong(i):cur.getString(i));}catch(org.json.JSONException e){throw new java.io.IOException(e);}zip.write((row.toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));}}
 zip.closeEntry();q.db.setTransactionSuccessful();
 }finally{q.db.endTransaction();}}finally{q.close();}
 }
 // Local catalog and pending synchronization share a single transaction.
 static void createBookingSync(SQLiteDatabase db){
 db.execSQL("CREATE TABLE IF NOT EXISTS booking_sync_pending(account TEXT NOT NULL,id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,id))");
 }
 synchronized int flushBookingSync(String account,int limit){
 if(account==null||limit<1||limit>50)return 0;
 createBookingSync(db);
 java.util.List<String[]> batch=new java.util.ArrayList<>();
 try(Cursor cur=db.rawQuery("SELECT id,payload FROM booking_sync_pending WHERE account=? ORDER BY rowid LIMIT ?",new String[]{account,Integer.toString(limit)})){
 while(cur.moveToNext())batch.add(new String[]{cur.getString(0),cur.getString(1)});
 }
 if(batch.isEmpty())return 0;
 int sent=0;
 try(VerifiedEventSink sink=new VerifiedEventSink(context)){
 for(String[] entry:batch){
 org.json.JSONObject event=new org.json.JSONObject(entry[1]);
 String fingerprint=android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(entry[1].getBytes(java.nio.charset.StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
 sink.submit(account,fingerprint,event);
 db.execSQL("DELETE FROM booking_sync_pending WHERE account=? AND id=? AND payload=?",new Object[]{account,entry[0],entry[1]});
 sent++;
 }
 }catch(Exception e){ResearchLog.add("LIFECYCLE","booking.outbox.pending "+e.getClass().getSimpleName());}
 return sent;
 }
 private boolean knownPhone(String account,org.json.JSONObject row){return ClientStore.phone(context,account,row.optString("id"))!=null;}
 synchronized void saveBookings(Task task,org.json.JSONArray rows,boolean completePage)throws org.json.JSONException{
 db.execSQL("CREATE TABLE IF NOT EXISTS bookings(account TEXT NOT NULL,id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,id))");
 createBookingSync(db);
 java.util.Set<String> contactCandidates=new java.util.LinkedHashSet<>();
 db.beginTransaction();try{
 for(int i=0;i<rows.length();i++){
 org.json.JSONObject row=rows.getJSONObject(i);
 String id=row.getString("id"),channel=DecemberExport.clientChannel(row);
 if(!id.matches("[0-9]{1,32}"))throw new org.json.JSONException("Invalid booking ID");
 if(row.has("account_id")&&!task.account.equals(row.optString("account_id")))throw new org.json.JSONException("Booking account mismatch");
 row.put("account_id",task.account);
 org.json.JSONObject event=new org.json.JSONObject(row.toString());
 db.execSQL("INSERT OR REPLACE INTO booking_sync_pending VALUES(?,?,?)",new Object[]{task.account,id,event.toString()});
 org.json.JSONArray people=row.optJSONArray("clients");
 String client=ClientStore.observe(context,task.account,row);
 if(client!=null){row.put("client_id",client);if(people==null||people.length()<=1)contactCandidates.add(id);}
 if(!channel.isEmpty())row.put("conversation_id",channel);
 row.remove("clients");row.remove("phone");
 db.execSQL("INSERT OR REPLACE INTO bookings VALUES(?,?,?)",new Object[]{task.account,id,row.toString()});
 }
 for(int i=0;i<rows.length();i++){
 org.json.JSONObject row=rows.getJSONObject(i);
 if(!contactCandidates.contains(row.getString("id"))||knownPhone(task.account,row))continue;
 String channel=DecemberExport.clientChannel(row);
 if(!channel.isEmpty()){
 String phone=DecemberExport.dialogPhone(db,task.account,channel);
 if(phone!=null)ClientStore.saveDialogPhone(context,task.account,channel,phone);
 else enqueue(task.account,"messages",channel);
 }
 }
 if(completePage)complete(task);
 db.setTransactionSuccessful();
 }finally{db.endTransaction();}
 // Only successfully persisted catalog records can create a network contact task.
 for(String id:contactCandidates)ClientStore.queueContact(context,task.account,id);
 }
 synchronized void close(){db.close();}
 static final class Task{final String account,kind,target;final long revision;Task(String a,String k,String t,long r){account=a;kind=k;target=t;revision=r;}}
}
