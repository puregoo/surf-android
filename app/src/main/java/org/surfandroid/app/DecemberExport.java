package org.surfandroid.app;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
final class DecemberExport {
 static java.time.YearMonth bookingMonth(String date,String status,java.time.YearMonth now){
 java.util.regex.Matcher iso=java.util.regex.Pattern.compile("(20[0-9]{2})-(0[1-9]|1[0-2])-[0-9]{2}").matcher(date);
 if(iso.find())return java.time.YearMonth.of(Integer.parseInt(iso.group(1)),Integer.parseInt(iso.group(2)));
 String[] months={"январ","феврал","март","апрел","мая","июн","июл","август","сентябр","октябр","ноябр","декабр"};
 String lower=date.toLowerCase(java.util.Locale.ROOT);int month=0;
 for(int i=0;i<months.length;i++)if(lower.contains(months[i])){month=i+1;break;}
 if(month==0)return null;
 java.util.regex.Matcher year=java.util.regex.Pattern.compile("(?<![0-9])20[0-9]{2}(?![0-9])").matcher(date);
 if(year.find())return java.time.YearMonth.of(Integer.parseInt(year.group()),month);
 // Explicit years win. Historical rows use the most recent occurrence of the month.
 if(java.util.Arrays.asList("confirmed","pending").contains(status)){
 java.time.YearMonth candidate=java.time.YearMonth.of(now.getYear(),month);
 if(candidate.equals(now))return candidate;
 // The live catalog can contain upcoming appointments across the New Year.
 java.time.YearMonth next=now.plusMonths(1),following=now.plusMonths(2);
 if(month==next.getMonthValue())return next;
 if(month==following.getMonthValue())return following;
 }
 if(!java.util.Arrays.asList("completed","canceled","canceledByClient","cancelled","cancelled_by_client","cancelled_by_provider").contains(status))return null;
 return java.time.YearMonth.of(now.getYear()-(month>now.getMonthValue()?1:0),month);
 }
 static java.time.LocalDate bookingDay(String date,java.time.YearMonth month){
 date=date.replace('\u00a0',' ').replace('\u202f',' ');
 java.util.regex.Matcher iso=java.util.regex.Pattern.compile("20[0-9]{2}-[0-9]{2}-([0-9]{2})").matcher(date);
 java.util.regex.Matcher ru=java.util.regex.Pattern.compile("(?iu)(?<![0-9])([0-9]{1,2})\\s+(?:январ|феврал|март|апрел|мая|июн|июл|август|сентябр|октябр|ноябр|декабр)").matcher(date);
 try{return month.atDay(Integer.parseInt(iso.find()?iso.group(1):ru.find()?ru.group(1):"0"));}catch(java.time.DateTimeException|NumberFormatException e){return null;}
 }
 static java.time.LocalDate storedDay(JSONObject row,java.time.YearMonth fallback){
 String saved=row.optString("booking_date","");
 if(!saved.isEmpty())try{return java.time.LocalDate.parse(saved);}catch(java.time.DateTimeException ignored){}
 return fallback==null?null:bookingDay(row.optString("date"),fallback);
 }
 static void normalizeServices(JSONObject row)throws JSONException{
 JSONArray input=row.optJSONArray("services");if(input==null)return;
 JSONArray result=new JSONArray();
 for(int i=0;i<input.length();i++){
 JSONObject service=input.optJSONObject(i);
 if(service!=null&&"Итого".equalsIgnoreCase(service.optString("title").trim())){if(!row.has("total_price"))row.put("total_price",service.opt("price"));continue;}
 result.put(input.get(i));
 }
 row.put("services",result);
 }
 static String clientChannel(JSONObject row){
 JSONArray clients=row.optJSONArray("clients");if(clients!=null&&clients.length()>1)return "";
 String channel=row.optString("conversation_id");if(channel.isEmpty()&&clients!=null&&clients.length()==1&&clients.optJSONObject(0)!=null)channel=clients.optJSONObject(0).optString("conversation_id");
 return channel.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}")?channel:"";
 }
 static String dialogPhone(SQLiteDatabase db,String account,String channel)throws JSONException{
 if(!channel.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}"))return null;
 db.execSQL("CREATE TABLE IF NOT EXISTS messages(account TEXT NOT NULL, channel TEXT NOT NULL, message_id TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(account,channel,message_id))");
 java.util.Set<String> phones=new java.util.HashSet<>();
 try(Cursor cur=db.rawQuery("SELECT payload FROM messages WHERE account=? AND channel=? ORDER BY rowid DESC LIMIT 50",new String[]{account,channel})){
 while(cur.moveToNext()){JSONObject msg=new JSONObject(cur.getString(0));String text=msg.optString("text");java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?iu)(?:телефон|номер телефона)\\s*[:：]\\s*([+78][0-9 ()-]{10,22})(?![0-9])").matcher(text);while(m.find()){String phone=BookingPhoneResolver.normalize(m.group(1).trim());if(phone!=null)phones.add(phone);}}
 }
 return phones.size()==1?phones.iterator().next():null;
 }
 static JSONObject snapshot(Context c,String account,java.time.YearMonth end,boolean previous)throws Exception{
 return snapshot(c,account,(previous?end.minusMonths(1):end).atDay(1),end.atEndOfMonth(),end);
 }
 static JSONObject snapshot(Context c,String account,java.time.LocalDate from,java.time.LocalDate to,java.time.YearMonth end)throws Exception{
 boolean all=from==null&&to==null;
 if(account==null||account.isEmpty())throw new IllegalStateException("Account not verified");
 if(!all&&(from==null||to==null||from.isAfter(to)))throw new IllegalArgumentException("Invalid period");
 JSONArray bookings=new JSONArray(),unclassified=new JSONArray(),clients=new JSONArray(),progress=new JSONArray(),dialogs=new JSONArray(),messages=new JSONArray();
 java.util.Set<String> channels=new java.util.LinkedHashSet<>();
 int missingDetails=0,missingDialogs=0,pendingDetails=0,pendingMessages=0,incompleteHistories=0;
 java.util.Map<String,JSONObject> directory=new java.util.LinkedHashMap<>();
 int missing=0,pending=0,pendingBookings=0,pendingDialogs=0,pendingContacts=0,exhaustedContacts=0,unknownDates=0,pendingSync=0;boolean contactsPaused=false,catalogComplete=false,syncPending=false;
 try(SQLiteDatabase db=c.openOrCreateDatabase("surf-collection.sqlite",Context.MODE_PRIVATE,null);
 SQLiteDatabase contacts=ClientStore.open(c)){
 db.execSQL("CREATE TABLE IF NOT EXISTS bookings(account TEXT NOT NULL,id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,id))");
 db.execSQL("CREATE TABLE IF NOT EXISTS tasks(account TEXT NOT NULL,kind TEXT NOT NULL,target TEXT NOT NULL,revision INTEGER NOT NULL,PRIMARY KEY(account,kind,target))");
 CollectionScheduler.createBookingProgress(db);CollectionScheduler.createBookingSync(db);CollectionScheduler.createDetailSchema(db);
 db.execSQL("CREATE TABLE IF NOT EXISTS messages(account TEXT NOT NULL,channel TEXT NOT NULL,message_id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,channel,message_id))");
 db.execSQL("CREATE TABLE IF NOT EXISTS checkpoints(account TEXT NOT NULL,channel TEXT NOT NULL,message_id TEXT NOT NULL,PRIMARY KEY(account,channel))");
 // Same lock order as CollectionScheduler: catalog first, client store second.
 db.beginTransaction();try{
 contacts.beginTransaction();try{
 try(Cursor q=db.rawQuery("SELECT COUNT(*),COUNT(CASE WHEN kind='bookings' THEN 1 END),COUNT(CASE WHEN kind='dialogs' THEN 1 END),COUNT(CASE WHEN kind='booking_details' THEN 1 END),COUNT(CASE WHEN kind='messages' THEN 1 END) FROM tasks WHERE account=? AND kind IN ('bookings','messages','dialogs','booking_details')",new String[]{account})){if(q.moveToFirst()){pending=q.getInt(0);pendingBookings=q.getInt(1);pendingDialogs=q.getInt(2);pendingDetails=q.getInt(3);pendingMessages=q.getInt(4);}}
 try(Cursor q=contacts.rawQuery("SELECT COUNT(CASE WHEN t.attempts<3 THEN 1 END),COUNT(CASE WHEN t.attempts>=3 THEN 1 END) FROM contact_tasks t JOIN clients c ON c.account=t.account AND c.id=t.client WHERE t.account=? AND c.phone IS NULL",new String[]{account})){if(q.moveToFirst()){pendingContacts=q.getInt(0);exhaustedContacts=q.getInt(1);}}
 try(Cursor q=contacts.rawQuery("SELECT 1 FROM contact_pause WHERE account=?",new String[]{account})){contactsPaused=q.moveToFirst();}
 try(Cursor q=db.rawQuery("SELECT COUNT(*) FROM booking_sync_pending WHERE account=?",new String[]{account})){if(q.moveToFirst())pendingSync=q.getInt(0);}
 try(Cursor q=db.rawQuery("SELECT target,revision,state,pages,rows_seen,reason,updated_ms FROM booking_progress WHERE account=? ORDER BY updated_ms DESC",new String[]{account})){
 while(q.moveToNext()){
 String scope=q.getString(0);String state=q.getString(2);
 progress.put(new JSONObject().put("target",scope).put("revision",q.getLong(1)).put("state",state).put("pages",q.getInt(3)).put("rows_seen",q.getInt(4)).put("reason",q.getString(5)).put("updated_ms",q.getLong(6)));
 if("sync_pending".equals(state))syncPending=true;
 if(("complete".equals(state)||"sync_pending".equals(state))&&(all?scope.isEmpty():scope.isEmpty()||scope.equals(from+"/"+to)))catalogComplete=true;
 }}
 try(Cursor q=db.rawQuery("SELECT 1 FROM tasks WHERE account=? AND kind='bookings' LIMIT 1",new String[]{account})){if(q.moveToFirst())catalogComplete=false;}
 try(Cursor rows=db.rawQuery("SELECT id,payload FROM bookings WHERE account=? ORDER BY id",new String[]{account})){
 while(rows.moveToNext()){
 JSONObject row=new JSONObject(rows.getString(1));
 String date=row.optString("date");
 java.time.YearMonth month=bookingMonth(date,row.optString("status"),end);
 java.time.LocalDate day=storedDay(row,month);if(day==null)unknownDates++;
 if(!all&&day!=null&&(day.isBefore(from)||day.isAfter(to)))continue;
 String id=null,phone=null;
 try(Cursor q=contacts.rawQuery("SELECT c.id,c.name,c.phone FROM booking_clients b JOIN clients c ON c.account=b.account AND c.id=b.client WHERE b.account=? AND b.booking=?",new String[]{account,rows.getString(0)})){
 if(q.moveToFirst()){
 id=q.getString(0);phone=q.getString(2);
 if(!directory.containsKey(id))directory.put(id,new JSONObject().put("client_id",id).put("name",q.isNull(1)?JSONObject.NULL:q.getString(1)).put("phone",phone==null?JSONObject.NULL:phone));
 }}
 row.put("client_id",id==null?JSONObject.NULL:id);row.remove("clients");row.remove("phone");row.remove("phone_source");
 row.put("contact_complete",phone!=null);row.put("booking_date",day==null?JSONObject.NULL:day.toString());
 normalizeServices(row);
 if(!all&&day==null){unclassified.put(row);continue;}
 try(Cursor detail=db.rawQuery("SELECT payload FROM booking_details WHERE account=? AND booking=?",new String[]{account,rows.getString(0)})){
 boolean found=detail.moveToFirst();row.put("details_observed",found);
 if(found){JSONObject d=new JSONObject(detail.getString(0));JSONArray detailServices=d.optJSONArray("services");if(detailServices!=null)row.put("detail_services",detailServices);}else missingDetails++;
 }
 String channel=clientChannel(row);
 if(channel.isEmpty())missingDialogs++;else{channels.add(channel);row.put("conversation_url","https://www.avito.ru/profile/messenger/channel/"+channel);}
 if(phone==null)missing++;bookings.put(row);
 }}
 if(all){
 try(Cursor q=db.rawQuery("SELECT channel FROM dialogs WHERE account=? UNION SELECT channel FROM messages WHERE account=?",new String[]{account,account})){while(q.moveToNext())channels.add(q.getString(0));}
 }
 for(String channel:channels){
 boolean history;
 try(Cursor q=db.rawQuery("SELECT 1 FROM message_history WHERE account=? AND channel=? UNION SELECT 1 FROM checkpoints WHERE account=? AND channel=?",new String[]{account,channel,account,channel})){history=q.moveToFirst();}
 try(Cursor q=db.rawQuery("SELECT 1 FROM tasks WHERE account=? AND kind='messages' AND target=?",new String[]{account,channel})){if(q.moveToFirst())history=false;}
 if(!history)incompleteHistories++;
 int count=0;
 try(Cursor q=db.rawQuery("SELECT payload FROM messages WHERE account=? AND channel=? ORDER BY rowid",new String[]{account,channel})){while(q.moveToNext()){messages.put(new JSONObject(q.getString(0)));count++;}}
 JSONObject dialog=new JSONObject();
 try(Cursor q=db.rawQuery("SELECT payload FROM dialogs WHERE account=? AND channel=?",new String[]{account,channel})){if(q.moveToFirst())dialog=new JSONObject(q.getString(0));}
 try(Cursor q=contacts.rawQuery("SELECT c.id,c.name,c.phone FROM client_dialogs d JOIN clients c ON c.account=d.account AND c.id=d.client WHERE d.account=? AND d.channel=?",new String[]{account,channel})){if(q.moveToFirst()){String id=q.getString(0);dialog.put("client_id",id);if(!directory.containsKey(id))directory.put(id,new JSONObject().put("client_id",id).put("name",q.isNull(1)?JSONObject.NULL:q.getString(1)).put("phone",q.isNull(2)?JSONObject.NULL:q.getString(2)));}}
 dialogs.put(dialog.put("conversation_id",channel).put("url","https://www.avito.ru/profile/messenger/channel/"+channel).put("messages_complete",history).put("message_count",count));
 }
 for(JSONObject client:directory.values())clients.put(client);
 contacts.setTransactionSuccessful();
 }finally{contacts.endTransaction();}
 db.setTransactionSuccessful();
 }finally{db.endTransaction();}
 }
 return new JSONObject().put("account_id",account).put("scope",all?"all_saved":"date_range")
 .put("date_from",all?JSONObject.NULL:from.toString()).put("date_to",all?JSONObject.NULL:to.toString())
 .put("complete",catalogComplete&&unknownDates==0&&missing==0&&missingDetails==0&&missingDialogs==0&&incompleteHistories==0).put("catalog_complete",catalogComplete&&unknownDates==0).put("contacts_complete",missing==0&&bookings.length()>0).put("booking_progress",progress).put("source","local_catalog").put("exported_at_ms",System.currentTimeMillis())
 .put("clients",clients).put("bookings",bookings).put("dialogs",dialogs).put("messages",messages).put("unclassified_dates",unclassified)
 .put("missing_booking_details",missingDetails).put("missing_dialog_links",missingDialogs).put("incomplete_dialog_histories",incompleteHistories).put("pending_detail_tasks",pendingDetails).put("pending_message_tasks",pendingMessages)
 .put("missing_contacts",missing).put("pending_collection_tasks",pending).put("pending_booking_tasks",pendingBookings).put("pending_dialog_tasks",pendingDialogs).put("unknown_date_count",unknownDates).put("sync_pending",syncPending||pendingSync>0).put("pending_booking_sync",pendingSync)
 .put("pending_contact_tasks",pendingContacts).put("exhausted_contact_tasks",exhaustedContacts).put("contact_collection_paused",contactsPaused);
 }
}
