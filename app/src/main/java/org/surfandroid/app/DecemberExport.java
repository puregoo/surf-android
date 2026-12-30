package org.surfandroid.app;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
final class DecemberExport {
 static JSONObject snapshot(Context c,String account)throws Exception{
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
 if(!date.matches(".*2026.*")&&!date.matches(".*2027.*")){unclassified.put(row);continue;}
 if(!date.matches("(?iu).*(декабр|2026-12-).*")||!date.contains("2026"))continue;
 String phone=null;
 try(Cursor p=contacts.rawQuery("SELECT phone FROM booking_contacts WHERE account_id=? AND booking_id=?",new String[]{account,rows.getString(0)})){if(p.moveToFirst())phone=BookingPhoneResolver.normalize(p.getString(0));}
 if(phone==null){JSONArray clients=row.optJSONArray("clients");if(clients!=null&&clients.length()==1){JSONObject client=clients.optJSONObject(0);if(client!=null)phone=BookingPhoneResolver.normalize(client.optString("phone"));}}
 row.put("phone",phone==null?JSONObject.NULL:phone);row.put("contact_complete",phone!=null);if(phone==null)missing++;bookings.put(row);
 }}
 }
 return new JSONObject().put("account_id",account).put("month","2026-12").put("complete",false).put("source","local_catalog").put("bookings",bookings).put("unclassified_dates",unclassified).put("missing_contacts",missing);
 }
}
