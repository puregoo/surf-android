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
 if(endpoint.equals("/api/2/serviceBooking/orders")){JSONObject success=payload.optJSONObject("success");JSONArray tabs=success==null?null:success.optJSONArray("tabs");if(tabs!=null)for(int t=0;t<tabs.length();t++){JSONObject tab=tabs.optJSONObject(t);JSONArray orders=tab==null?null:tab.optJSONArray("list");if(orders==null&&tab!=null)orders=tab.optJSONArray("orders");if(orders==null){rejected++;continue;}for(int j=0;j<orders.length();j++){JSONObject order=orders.optJSONObject(j);if(order==null){rejected++;continue;}String orderId=BookingIdentity.resolve(order);if(orderId==null){rejected++;JSONArray keys=new JSONArray();java.util.Iterator<String> it=order.keys();while(it.hasNext()&&keys.length()<40){String k=it.next();if(k.matches("[A-Za-z_][A-Za-z0-9_]{0,40}")&&!k.toLowerCase(java.util.Locale.ROOT).matches(".*(token|secret|password|cookie|auth|csrf|session).*"))keys.put(k);}ResearchLog.add("RESEARCH",new JSONObject().put("capture_id",id).put("reason","booking_id_missing_or_invalid").put("tab",t).put("index",j).put("keys",keys).toString());continue;}JSONObject n=new JSONObject().put("id",orderId);for(String k:new String[]{"status","start","end","services","total"})if(order.has(k))n.put(k,order.get(k));rows.put(n);}}}
 db.beginTransaction();try{
 db.execSQL("INSERT INTO observations VALUES(?,?,?,?,?)",new Object[]{id,System.currentTimeMillis(),endpoint,rows.length(),rejected});
 for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);ResearchCatalog.entity(endpoint.equals("/api/2/serviceBooking/orders")?"appointment":"dialog",row);db.execSQL("INSERT OR REPLACE INTO observation_objects VALUES(?,?,?,?)",new Object[]{id,endpoint,row.getString("id"),row.toString()});db.execSQL("INSERT OR REPLACE INTO "+(endpoint.equals("/api/2/serviceBooking/orders")?"appointments":"dialogs")+" VALUES(?,?,?)",new Object[]{row.getString("id"),id,row.toString()});}
 db.setTransactionSuccessful();
 }finally{db.endTransaction();}
 if(endpoint.equals("/web/2/messenger/getChannels")&&rejected==0)CollectionExecutor.observedDialogs(c,rows);
 ResearchLog.add("RESEARCH",event.put("capture_id",id).put("accepted",rows.length()).put("rejected",rejected).toString());
 }
 static synchronized void snapshot(Context c,java.io.OutputStream out)throws java.io.IOException{
 init(c);if(db==null)throw new java.io.IOException("No database");
 db.close();db=null;
 try(java.io.InputStream in=new java.io.FileInputStream(c.getDatabasePath("surf-research.sqlite"))){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}finally{init(c);}
 }
}
