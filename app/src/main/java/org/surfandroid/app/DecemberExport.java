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
 static JSONObject snapshot(Context c,String account,java.time.YearMonth end,boolean previous)throws Exception{
 java.time.YearMonth start=previous?end.minusMonths(1):end;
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
 if(month==null){unclassified.put(row);continue;}
 if(month.isBefore(start)||month.isAfter(end))continue;
 String phone=null;String source="local_contact";
 try(Cursor p=contacts.rawQuery("SELECT phone FROM booking_contacts WHERE account_id=? AND booking_id=?",new String[]{account,rows.getString(0)})){if(p.moveToFirst())phone=BookingPhoneResolver.normalize(p.getString(0));}
 if(phone==null){source="booking";JSONArray clients=row.optJSONArray("clients");if(clients!=null&&clients.length()==1){JSONObject client=clients.optJSONObject(0);if(client!=null)phone=BookingPhoneResolver.normalize(client.optString("phone"));}}
 row.put("phone_source",phone==null?"unavailable":source);row.put("phone",phone==null?JSONObject.NULL:phone);row.put("contact_complete",phone!=null);if(phone==null)missing++;bookings.put(row);
 }}
 }
 return new JSONObject().put("account_id",account).put("month_from",start.toString()).put("month_to",end.toString()).put("complete",false).put("source","local_catalog").put("bookings",bookings).put("unclassified_dates",unclassified).put("missing_contacts",missing);
 }
}
