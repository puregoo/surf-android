package org.surfandroid.app;
import android.content.*;
import android.database.sqlite.*;
import org.json.*;
final class ResearchStore {
 private static SQLiteDatabase db;
 static synchronized void init(Context c){
 if(!BuildConfig.DEBUG||db!=null)return;
 db=c.openOrCreateDatabase("surf-research.sqlite",Context.MODE_PRIVATE,null);
 db.execSQL("CREATE TABLE IF NOT EXISTS observations(id TEXT PRIMARY KEY, time_ms INTEGER NOT NULL, endpoint TEXT NOT NULL, accepted INTEGER NOT NULL, rejected INTEGER NOT NULL)");
 db.execSQL("CREATE TABLE IF NOT EXISTS observation_objects(capture_id TEXT NOT NULL, entity_kind TEXT NOT NULL, entity_id TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(capture_id,entity_kind,entity_id))");
 db.execSQL("CREATE TABLE IF NOT EXISTS appointments(id TEXT PRIMARY KEY, observation_id TEXT NOT NULL, payload TEXT NOT NULL)");
 db.execSQL("CREATE TABLE IF NOT EXISTS booking_page_members(capture_id TEXT NOT NULL, kind TEXT NOT NULL, position INTEGER NOT NULL, booking_id TEXT NOT NULL, PRIMARY KEY(capture_id,kind,position))");
 db.execSQL("CREATE TABLE IF NOT EXISTS booking_details(booking_id TEXT PRIMARY KEY, payload TEXT NOT NULL, observed_ms INTEGER NOT NULL)");
 db.execSQL("CREATE TABLE IF NOT EXISTS dialogs(id TEXT PRIMARY KEY, observation_id TEXT NOT NULL, payload TEXT NOT NULL)");
 }
 static synchronized void accept(Context c,JSONObject event)throws Exception{
 init(c);if(db==null)return;
 String endpoint=event.getString("endpoint"),id=java.util.UUID.randomUUID().toString();
 JSONObject payload=event.optJSONObject("payload");event.remove("payload");
 if(payload==null)return;
 JSONArray rows=new JSONArray();int rejected=0;
 if(endpoint.equals("/web/2/messenger/getChannels")){
 JSONObject parsed=new StructuredRuntime(new AdapterStore(c,AdapterUpdates.trustedKey(c)).load("structured")).parse(payload,"dialogs",null);
 rows=DialogCollector.recent(parsed.getJSONArray("rows"));rejected=parsed.optInt("rejected");
 }
 if(endpoint.equals("/api/2/serviceBooking/orders")){JSONObject parsed=BookingParser.parse(payload);rows=parsed.getJSONArray("rows");rejected=parsed.getInt("rejected");event.put("ignored",parsed.getInt("ignored")).put("next_pages",parsed.getJSONArray("next_pages"));}
 db.beginTransaction();try{
 db.execSQL("INSERT INTO observations VALUES(?,?,?,?,?)",new Object[]{id,System.currentTimeMillis(),endpoint,rows.length(),rejected});
 for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);ResearchCatalog.entity(endpoint.equals("/api/2/serviceBooking/orders")?"appointment":"dialog",row);db.execSQL("INSERT OR REPLACE INTO observation_objects VALUES(?,?,?,?)",new Object[]{id,endpoint,row.getString("id"),row.toString()});db.execSQL("INSERT OR REPLACE INTO "+(endpoint.equals("/api/2/serviceBooking/orders")?"appointments":"dialogs")+" VALUES(?,?,?)",new Object[]{row.getString("id"),id,row.toString()});}
 if(endpoint.equals("/api/2/serviceBooking/orders")){int confirmed=0,completed=0;for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);String status=row.optString("status");if("confirmed".equals(status))db.execSQL("INSERT INTO booking_page_members VALUES(?,?,?,?)",new Object[]{id,"confirmed",confirmed++,row.getString("id")});else if("completed".equals(status)&&completed<10)db.execSQL("INSERT INTO booking_page_members VALUES(?,?,?,?)",new Object[]{id,"completed",completed++,row.getString("id")});}}
 db.setTransactionSuccessful();
 }finally{db.endTransaction();}
 if(endpoint.equals("/api/2/serviceBooking/orders"))for(int i=0;i<rows.length();i++)BookingPhoneResolver.observe(c,rows.getJSONObject(i));
 if(endpoint.equals("/web/2/messenger/getChannels")&&rejected==0)CollectionExecutor.observedDialogs(c,rows);
 ResearchLog.add("RESEARCH",event.put("capture_id",id).put("accepted",rows.length()).put("rejected",rejected).toString());
 }
 static synchronized void acceptDetails(Context c,String bookingId,JSONObject payload)throws JSONException{init(c);if(db==null)return;JSONObject row=BookingDetailsParser.parse(payload,bookingId);db.execSQL("INSERT OR REPLACE INTO booking_details VALUES(?,?,?)",new Object[]{bookingId,row.toString(),System.currentTimeMillis()});ResearchCatalog.entity("appointment.observed",row);BookingPhoneResolver.observe(c,row);}
 static synchronized void snapshot(Context c,java.io.OutputStream out)throws java.io.IOException{
 init(c);if(db==null)throw new java.io.IOException("No database");
 db.close();db=null;
 try(java.io.InputStream in=new java.io.FileInputStream(c.getDatabasePath("surf-research.sqlite"))){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}finally{init(c);}
 }
}
