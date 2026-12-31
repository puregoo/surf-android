package org.surfandroid.app;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
final class CollectionScheduler {
 private final SQLiteDatabase db;
 private final Context context;
 CollectionScheduler(Context c){context=c.getApplicationContext();db=c.openOrCreateDatabase("surf-collection.sqlite",Context.MODE_PRIVATE,null);db.execSQL("CREATE TABLE IF NOT EXISTS tasks(account TEXT NOT NULL, kind TEXT NOT NULL, target TEXT NOT NULL, revision INTEGER NOT NULL, PRIMARY KEY(account,kind,target))");db.execSQL("CREATE TABLE IF NOT EXISTS messages(account TEXT NOT NULL, channel TEXT NOT NULL, message_id TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(account,channel,message_id))");db.execSQL("CREATE TABLE IF NOT EXISTS checkpoints(account TEXT NOT NULL, channel TEXT NOT NULL, message_id TEXT NOT NULL, PRIMARY KEY(account,channel))");db.execSQL("CREATE TABLE IF NOT EXISTS counters(account TEXT NOT NULL, source TEXT NOT NULL, value INTEGER NOT NULL, PRIMARY KEY(account,source))");}
 synchronized void enqueue(String account,String kind,String target){db.execSQL("INSERT OR IGNORE INTO tasks VALUES(?,?,?,0)",new Object[]{account,kind,target});db.execSQL("UPDATE tasks SET revision=revision+1 WHERE account=? AND kind=? AND target=?",new Object[]{account,kind,target});}
 static void createDetailSchema(SQLiteDatabase db){
 db.execSQL("CREATE TABLE IF NOT EXISTS dialogs(account TEXT NOT NULL,channel TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,channel))");
 db.execSQL("CREATE TABLE IF NOT EXISTS booking_details(account TEXT NOT NULL,booking TEXT NOT NULL,payload TEXT NOT NULL,observed_ms INTEGER NOT NULL,PRIMARY KEY(account,booking))");
 db.execSQL("CREATE TABLE IF NOT EXISTS message_history(account TEXT NOT NULL,channel TEXT NOT NULL,completed_ms INTEGER NOT NULL,PRIMARY KEY(account,channel))");
 }
 private void enqueueOnce(String account,String kind,String target){
 db.execSQL("INSERT OR IGNORE INTO tasks VALUES(?,?,?,1)",new Object[]{account,kind,target});
 }
 synchronized void requestFullCatalog(String account){
 dispatchSchema();createBookingProgress(db);createDetailSchema(db);
 db.execSQL("CREATE TABLE IF NOT EXISTS bookings(account TEXT NOT NULL,id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,id))");
 db.beginTransaction();try{
 db.execSQL("DELETE FROM task_dispatch WHERE account=? AND kind='bookings' AND target<>''",new Object[]{account});
 db.execSQL("DELETE FROM tasks WHERE account=? AND kind='bookings' AND target<>''",new Object[]{account});
 db.execSQL("UPDATE booking_progress SET state='superseded',reason='full_catalog_refresh' WHERE account=? AND target<>''",new Object[]{account});
 enqueue(account,"bookings","");
 db.execSQL("INSERT OR IGNORE INTO tasks(account,kind,target,revision) SELECT account,'booking_details',id,1 FROM bookings WHERE account=? AND NOT EXISTS(SELECT 1 FROM booking_details d WHERE d.account=bookings.account AND d.booking=bookings.id)",new Object[]{account});
 db.setTransactionSuccessful();
 }finally{db.endTransaction();}
 }
 private JSONObject storedBooking(String account,String id)throws JSONException{
 try(Cursor q=db.rawQuery("SELECT payload FROM bookings WHERE account=? AND id=?",new String[]{account,id})){return q.moveToFirst()?new JSONObject(q.getString(0)):null;}
 }
 private boolean detailsKnown(String account,String id){
 try(Cursor q=db.rawQuery("SELECT 1 FROM booking_details WHERE account=? AND booking=?",new String[]{account,id})){return q.moveToFirst();}
 }
 private void ensureMessages(String account,String channel){
 if(channel.isEmpty())return;
 // Initial history is needed even when a telephone is already known.
 try(Cursor q=db.rawQuery("SELECT 1 FROM message_history WHERE account=? AND channel=? UNION SELECT 1 FROM checkpoints WHERE account=? AND channel=?",new String[]{account,channel,account,channel})){
 if(!q.moveToFirst())enqueueOnce(account,"messages",channel);
 }
 }
 private void markHistory(Task task){
 createDetailSchema(db);
 db.execSQL("INSERT OR REPLACE INTO message_history VALUES(?,?,?)",new Object[]{task.account,task.target,System.currentTimeMillis()});
 }
 synchronized void saveMessagePage(Task task,JSONArray rows)throws JSONException{
 if(!"messages".equals(task.kind))throw new IllegalArgumentException("Invalid message task");
 db.beginTransaction();try{
 for(int i=0;i<rows.length();i++){
 JSONObject row=rows.getJSONObject(i);
 if(!task.target.equals(row.getString("conversation_id")))throw new JSONException("Channel mismatch");
 db.execSQL("INSERT OR REPLACE INTO messages VALUES(?,?,?,?)",new Object[]{task.account,task.target,row.getString("id"),row.toString()});
 }
 db.setTransactionSuccessful();
 }finally{db.endTransaction();}
 }
 synchronized void finishEmptyMessages(Task task){
 db.beginTransaction();try{markHistory(task);complete(task);db.setTransactionSuccessful();}finally{db.endTransaction();}
 }
 synchronized void deferDetailsForAccount(String account,long until){
 dispatchSchema();
 db.execSQL("INSERT OR REPLACE INTO task_dispatch(account,kind,target,revision,retry_at) SELECT account,kind,target,revision,? FROM tasks WHERE account=? AND kind='booking_details'",new Object[]{until,account});
 }
 synchronized boolean saveBookingDetails(Task task,JSONObject detail)throws JSONException{
 if(!"booking_details".equals(task.kind)||!task.target.equals(detail.optString("id")))throw new JSONException("Booking identity mismatch");
 createDetailSchema(db);createBookingSync(db);
 db.execSQL("CREATE TABLE IF NOT EXISTS bookings(account TEXT NOT NULL,id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,id))");
 db.beginTransaction();try{
 JSONObject row=storedBooking(task.account,task.target);if(row==null)return false;
 String before=DecemberExport.clientChannel(row),channel=DecemberExport.clientChannel(detail);
 if(!before.isEmpty()&&!channel.isEmpty()&&!before.equals(channel))throw new JSONException("Conflicting booking conversation");
 String client=ClientStore.observe(context,task.account,detail);
 if(client==null)throw new JSONException("Conflicting client identity");
 row.put("client_id",client);
 if(!channel.isEmpty())row.put("conversation_id",channel);
 for(String key:new String[]{"date_price_text","status_text"})if(!detail.isNull(key))row.put(key,detail.get(key));
 for(String key:new String[]{"client_name","total_price"})if(row.isNull(key)&&!detail.isNull(key))row.put(key,detail.get(key));
 JSONArray list=row.optJSONArray("services"),extra=detail.optJSONArray("services");
 if((list==null||list.length()==0)&&extra!=null&&extra.length()>0)row.put("services",extra);
 db.execSQL("INSERT OR REPLACE INTO booking_details VALUES(?,?,?,?)",new Object[]{task.account,task.target,detail.toString(),System.currentTimeMillis()});
 db.execSQL("INSERT OR REPLACE INTO bookings VALUES(?,?,?)",new Object[]{task.account,task.target,row.toString()});
 ensureMessages(task.account,DecemberExport.clientChannel(row));
 String linked=DecemberExport.clientChannel(row);
 if(!linked.isEmpty()&&ClientStore.phone(context,task.account,task.target)==null){String phone=DecemberExport.dialogPhone(db,task.account,linked);if(phone!=null)ClientStore.saveDialogPhone(context,task.account,linked,phone);}
 // Preserve the established outbox contract; the local detail row is separately available for later protocol integration.
 complete(task);db.setTransactionSuccessful();return true;
 }finally{db.endTransaction();}
 }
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
 db.execSQL("INSERT OR REPLACE INTO checkpoints VALUES(?,?,?)",new Object[]{task.account,task.target,head});markHistory(task);String phone=DecemberExport.dialogPhone(db,task.account,task.target);if(phone!=null)ClientStore.saveDialogPhone(context,task.account,task.target,phone);complete(task);db.setTransactionSuccessful();
 }finally{db.endTransaction();}
 }
 synchronized void saveDialogs(String account,JSONArray rows)throws JSONException{
 createDetailSchema(db);db.beginTransaction();try{
 for(int i=0;i<rows.length();i++){
 JSONObject row=rows.getJSONObject(i);String channel=row.getString("id");
 if(!channel.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}"))throw new JSONException("Invalid channel");
 ClientStore.observeDialog(context,account,row);
 db.execSQL("INSERT OR REPLACE INTO dialogs VALUES(?,?,?)",new Object[]{account,channel,row.toString()});
 String head=row.optString("last_message_id","");
 if(!head.isEmpty()&&!head.equals(checkpoint(account,channel)))enqueueOnce(account,"messages",channel);
 else ensureMessages(account,channel);
 }
 db.setTransactionSuccessful();}finally{db.endTransaction();}
 }
 synchronized void commitDialogs(Task task,JSONArray rows)throws JSONException{saveDialogs(task.account,rows);complete(task);}
 static void export(Context c,java.util.zip.ZipOutputStream zip)throws java.io.IOException{
 CollectionScheduler q=new CollectionScheduler(c);
 try{q.dispatchSchema();createBookingProgress(q.db);createDetailSchema(q.db);q.db.beginTransaction();try{
 zip.putNextEntry(new java.util.zip.ZipEntry("collection.jsonl"));
 for(String table:new String[]{"tasks","messages","checkpoints","counters","task_dispatch","booking_progress","booking_details","message_history","dialogs"})try(Cursor cur=q.db.rawQuery("SELECT * FROM "+table+" ORDER BY rowid",null)){while(cur.moveToNext()){org.json.JSONObject row=new org.json.JSONObject();try{row.put("table",table);for(int i=0;i<cur.getColumnCount();i++)row.put(cur.getColumnName(i),cur.getType(i)==Cursor.FIELD_TYPE_INTEGER?cur.getLong(i):cur.getString(i));}catch(org.json.JSONException e){throw new java.io.IOException(e);}zip.write((row.toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));}}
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
 createBookingSync(db);createDetailSchema(db);
 java.util.Set<String> contactCandidates=new java.util.LinkedHashSet<>();
 db.beginTransaction();try{
 for(int i=0;i<rows.length();i++){
 org.json.JSONObject row=rows.getJSONObject(i);
 String id=row.getString("id"),channel=DecemberExport.clientChannel(row);
 if(!id.matches("[0-9]{1,32}"))throw new org.json.JSONException("Invalid booking ID");
 if(row.has("account_id")&&!task.account.equals(row.optString("account_id")))throw new org.json.JSONException("Booking account mismatch");
 JSONObject previous=storedBooking(task.account,id);
 if(previous!=null){
 String previousChannel=DecemberExport.clientChannel(previous);
 if(!previousChannel.isEmpty()){
 if(!channel.isEmpty()&&!channel.equals(previousChannel))throw new JSONException("Conflicting booking conversation");
 if(channel.isEmpty()){channel=previousChannel;row.put("conversation_id",channel);}
 }
 for(String key:new String[]{"booking_date","date_price_text","status_text","client_name","total_price"})if(row.isNull(key)&&!previous.isNull(key))row.put(key,previous.get(key));
 JSONArray services=row.optJSONArray("services");
 if((services==null||services.length()==0)&&previous.optJSONArray("services")!=null)row.put("services",previous.getJSONArray("services"));
 }
 row.put("account_id",task.account);
 org.json.JSONObject event=new org.json.JSONObject(row.toString());
 db.execSQL("INSERT OR REPLACE INTO booking_sync_pending VALUES(?,?,?)",new Object[]{task.account,id,event.toString()});
 org.json.JSONArray people=row.optJSONArray("clients");
 String client=ClientStore.observe(context,task.account,row);
 if(client!=null){row.put("client_id",client);if(people==null||people.length()<=1)contactCandidates.add(id);}
 if(!channel.isEmpty())row.put("conversation_id",channel);
 row.remove("clients");row.remove("phone");
 db.execSQL("INSERT OR REPLACE INTO bookings VALUES(?,?,?)",new Object[]{task.account,id,row.toString()});
 if(!detailsKnown(task.account,id))enqueueOnce(task.account,"booking_details",id);
 }
 for(int i=0;i<rows.length();i++){
 org.json.JSONObject row=rows.getJSONObject(i);
 String channel=DecemberExport.clientChannel(row);
 if(!channel.isEmpty()){
 ensureMessages(task.account,channel);
 if(contactCandidates.contains(row.getString("id"))&&!knownPhone(task.account,row)){
 String phone=DecemberExport.dialogPhone(db,task.account,channel);
 if(phone!=null)ClientStore.saveDialogPhone(context,task.account,channel,phone);
 }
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
