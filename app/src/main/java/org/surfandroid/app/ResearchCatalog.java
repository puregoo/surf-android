package org.surfandroid.app;
import org.json.*;
import java.util.*;
import java.io.*;
import java.util.zip.*;
final class ResearchCatalog {
 private static final String session=UUID.randomUUID().toString();
 private static final Map<String,JSONObject> fields=new LinkedHashMap<>(),entities=new LinkedHashMap<>(),edges=new LinkedHashMap<>(),scenarios=new LinkedHashMap<>();
 private static final Map<String,Integer> samples=new LinkedHashMap<>();
 private static final ArrayDeque<JSONObject> changes=new ArrayDeque<>(),timeline=new ArrayDeque<>();
 private static JSONObject lastAction;
 private static <T> void put(Map<String,T> map,String key,T value,int limit){map.put(key,value);while(map.size()>limit)map.remove(map.keySet().iterator().next());}
 private static void append(ArrayDeque<JSONObject> q,JSONObject row){q.addLast(row);while(q.size()>512)q.removeFirst();}
 static synchronized void action(JSONObject a){try{if(!"click".equals(a.optString("kind")))return;lastAction=new JSONObject(a.toString()).put("trace_id",UUID.randomUUID().toString()).put("session",session);append(timeline,lastAction);}catch(JSONException ignored){}}
 static synchronized void network(JSONObject e,Set<String> paths){try{
 String endpoint=e.getString("endpoint");put(samples,endpoint,samples.getOrDefault(endpoint,0)+1,128);
 for(String path:paths){String key=endpoint+" "+path;JSONObject f=fields.get(key);if(f==null)f=new JSONObject().put("endpoint",endpoint).put("path_type",path);f.put("samples_present",f.optInt("samples_present")+1);put(fields,key,f,4096);}
 if(lastAction==null)return;long delta=e.optLong("startedAt")-lastAction.optLong("at");if(delta<0||delta>15000)return;
 JSONObject link=new JSONObject().put("trace_id",lastAction.getString("trace_id")).put("endpoint",endpoint).put("generation",e.optInt("generation")).put("status",e.optInt("status")).put("delay_ms",delta);append(timeline,link);
 String marker=lastAction.optString("marker");if(marker.isEmpty()||!marker.matches("[A-Za-z0-9_/-]{1,80}"))return;
 String key=marker+" "+endpoint;JSONObject s=scenarios.get(key);if(s==null)s=new JSONObject().put("selector","[data-marker=\""+marker+"\"]").put("action","click").put("expected_endpoint",endpoint).put("trusted",false).put("executable",false);
 s.put("observations",s.optInt("observations")+1).put("validation","syntax_only").put("cross_document",lastAction.optInt("generation")!=e.optInt("generation"));put(scenarios,key,s,256);
 }catch(JSONException ignored){}}
 static synchronized void entity(String kind,JSONObject row){try{
 String account=ObservedEvent.verifiedAccount();boolean verified=account!=null;if(!verified)account="research:"+session;
 String id=row.getString("id");if(!id.matches("[A-Za-z0-9_-]{1,160}"))return;
 String key=account+":"+kind+":"+row.optString("conversation_id")+":"+id;
 JSONObject safe=new JSONObject().put("verified",verified);for(String f:new String[]{"id","conversation_id","listing_id","participant_id","sender_id","client_id","provider_id","status","start","end","duration_seconds","unread_count","last_message_id","sorting_timestamp","is_read","total_price","currency"}){Object v=row.opt(f);if(v instanceof Number||v instanceof Boolean||v instanceof String&&((String)v).length()<=160)safe.put(f,v);}
 JSONObject old=entities.get(key),merged=old==null?new JSONObject():new JSONObject(old.toString());Iterator<String> it=safe.keys();while(it.hasNext()){String f=it.next();Object v=safe.get(f);if(old!=null&&old.has(f)&&!Objects.equals(old.opt(f),v))append(changes,new JSONObject().put("entity",key).put("field",f).put("before",old.get(f)).put("after",v).put("time_ms",System.currentTimeMillis()));merged.put(f,v);}put(entities,key,merged,2048);
 for(String f:new String[]{"conversation_id","listing_id","participant_id","sender_id","client_id","provider_id","last_message_id"}){String v=safe.optString(f);if(v.matches("[A-Za-z0-9_-]{1,160}")){String edge=key+":"+f+":"+v;put(edges,edge,new JSONObject().put("from",key).put("relation",f).put("target_id",v).put("account_id",verified?account:JSONObject.NULL).put("research_scope",verified?JSONObject.NULL:session).put("confidence","candidate"),4096);}}
 }catch(JSONException ignored){}}
 static synchronized void clear(){fields.clear();samples.clear();entities.clear();edges.clear();scenarios.clear();changes.clear();timeline.clear();lastAction=null;}
 static synchronized void export(ZipOutputStream zip)throws IOException{
 try{write(zip,"manifest.json",new JSONObject().put("schema_version",2).put("session",session).put("scope","current_process_bounded").put("scenario_execution",false));
 JSONArray stats=new JSONArray();for(JSONObject f:fields.values())stats.put(new JSONObject(f.toString()).put("endpoint_samples",samples.getOrDefault(f.optString("endpoint"),0)));
 write(zip,"network/field_statistics.json",stats);write(zip,"entities/catalog.json",new JSONObject(entities));write(zip,"entities/relationships.json",new JSONArray(edges.values()));write(zip,"entities/changes.json",new JSONArray(changes));write(zip,"scenarios/candidates.json",new JSONArray(scenarios.values()));write(zip,"scenarios/timeline.json",new JSONArray(timeline));
 }catch(JSONException e){throw new IOException(e);}
 }
 private static void write(ZipOutputStream zip,String path,Object value)throws IOException{zip.putNextEntry(new ZipEntry(path));zip.write(value.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();}
}
