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
 if(!java.util.Arrays.asList("completed","canceled","canceledByClient").contains(status))return null;
 return java.time.YearMonth.of(now.getYear()-(month>now.getMonthValue()?1:0),month);
 }
 static java.time.LocalDate bookingDay(String date,java.time.YearMonth month){
 java.util.regex.Matcher iso=java.util.regex.Pattern.compile("20[0-9]{2}-[0-9]{2}-([0-9]{2})").matcher(date);
 java.util.regex.Matcher ru=java.util.regex.Pattern.compile("(?iu)(?<![0-9])([0-9]{1,2})\\s+(?:январ|феврал|март|апрел|мая|июн|июл|август|сентябр|октябр|ноябр|декабр)").matcher(date);
 try{return month.atDay(Integer.parseInt(iso.find()?iso.group(1):ru.find()?ru.group(1):"0"));}catch(java.time.DateTimeException|NumberFormatException e){return null;}
 }
 static String clientChannel(JSONObject row){
 JSONArray clients=row.optJSONArray("clients");if(clients!=null&&clients.length()>1)return "";
 String channel=row.optString("conversation_id");if(channel.isEmpty()&&clients!=null&&clients.length()==1&&clients.optJSONObject(0)!=null)channel=clients.optJSONObject(0).optString("conversation_id");
 return channel.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}")?channel:"";
 }
 static String linkedPhone(SQLiteDatabase db,SQLiteDatabase contacts,String account,String channel)throws JSONException{
 java.util.Set<String> phones=new java.util.HashSet<>();
 try(Cursor rows=db.rawQuery("SELECT id,payload FROM bookings WHERE account=?",new String[]{account})){
 while(rows.moveToNext()){JSONObject row=new JSONObject(rows.getString(1));if(!channel.equals(clientChannel(row)))continue;
 try(Cursor p=contacts.rawQuery("SELECT phone FROM booking_contacts WHERE account_id=? AND booking_id=?",new String[]{account,rows.getString(0)})){if(p.moveToFirst()){String n=BookingPhoneResolver.normalize(p.getString(0));if(n!=null)phones.add(n);}}
 JSONArray clients=row.optJSONArray("clients");if(clients!=null&&clients.length()==1&&clients.optJSONObject(0)!=null){String n=BookingPhoneResolver.normalize(clients.optJSONObject(0).optString("phone"));if(n!=null)phones.add(n);}
 }}
 return phones.size()==1?phones.iterator().next():null;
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
 java.time.YearMonth start=all?end:java.time.YearMonth.from(from);
 boolean partial=!all&&(from.getDayOfMonth()!=1||!to.equals(java.time.YearMonth.from(to).atEndOfMonth()));
 if(account==null)throw new IllegalStateException("Account not verified");
 JSONArray bookings=new JSONArray(),unclassified=new JSONArray();
 int missing=0;
 try(SQLiteDatabase db=c.openOrCreateDatabase("surf-collection.sqlite",Context.MODE_PRIVATE,null);
 SQLiteDatabase contacts=c.openOrCreateDatabase("surf-booking-contacts.sqlite",Context.MODE_PRIVATE,null)){
 db.execSQL("CREATE TABLE IF NOT EXISTS bookings(account TEXT NOT NULL,id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,id))");
 contacts.execSQL("CREATE TABLE IF NOT EXISTS booking_contacts(account_id TEXT NOT NULL,booking_id TEXT NOT NULL,phone TEXT,verified_at INTEGER NOT NULL DEFAULT 0,retry_at INTEGER NOT NULL DEFAULT 0,attempts INTEGER NOT NULL DEFAULT 0,state TEXT NOT NULL DEFAULT 'pending',PRIMARY KEY(account_id,booking_id))");
 try(Cursor rows=db.rawQuery("SELECT id,payload FROM bookings WHERE account=? ORDER BY id",new String[]{account})){
 while(rows.moveToNext()){
 JSONObject row=new JSONObject(rows.getString(1));
 String date=row.optString("date");
 java.time.YearMonth month=bookingMonth(date,row.optString("status"),end);
 if(!all&&month==null){unclassified.put(row);continue;}
 if(!all&&(month.isBefore(start)||month.isAfter(java.time.YearMonth.from(to))))continue;
 if(partial){java.time.LocalDate day=bookingDay(date,month);if(day==null){unclassified.put(row);continue;}if(day.isBefore(from)||day.isAfter(to))continue;}
 String phone=ClientStore.phone(c,account,rows.getString(0));String source="client_store";
 if(phone==null){source="local_contact";try(Cursor p=contacts.rawQuery("SELECT phone FROM booking_contacts WHERE account_id=? AND booking_id=?",new String[]{account,rows.getString(0)})){if(p.moveToFirst())phone=BookingPhoneResolver.normalize(p.getString(0));}}
 if(phone==null){String channel=clientChannel(row);if(!channel.isEmpty()){phone=linkedPhone(db,contacts,account,channel);if(phone!=null)source="linked_client";}}
 if(phone==null){source="booking";JSONArray clients=row.optJSONArray("clients");if(clients!=null&&clients.length()==1){JSONObject client=clients.optJSONObject(0);if(client!=null)phone=BookingPhoneResolver.normalize(client.optString("phone"));}}
 if(phone==null){String channel=row.optString("conversation_id");JSONArray clients=row.optJSONArray("clients");if(channel.isEmpty()&&clients!=null&&clients.length()==1&&clients.optJSONObject(0)!=null)channel=clients.optJSONObject(0).optString("conversation_id");phone=dialogPhone(db,account,channel);if(phone!=null)source="cached_dialog";}
 row.put("phone_source",phone==null?"unavailable":source);row.put("phone",phone==null?JSONObject.NULL:phone);row.put("contact_complete",phone!=null);if(phone==null)missing++;bookings.put(row);
 }}
 }
 return new JSONObject().put("account_id",account).put("scope",all?"all_saved":"date_range").put("date_from",all?JSONObject.NULL:from.toString()).put("date_to",all?JSONObject.NULL:to.toString()).put("complete",false).put("source","local_catalog").put("bookings",bookings).put("unclassified_dates",unclassified).put("missing_contacts",missing);
 }
}
