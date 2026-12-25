package org.surfandroid.app;
import org.json.*;
final class StructuredRuntime {
 static void validate(JSONObject p)throws JSONException{
 for(String k:new String[]{"roots","message_id","author","text","channel","unread","cursor"}){
 JSONArray a=p.getJSONArray(k);if(a.length()<1||a.length()>8)throw new JSONException("Path count");
 for(int i=0;i<a.length();i++){String v=a.getString(i);if(!(k.equals("roots")&&v.isEmpty())&&!v.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*){0,5}"))throw new JSONException("Invalid path");}}
 for(String k:new String[]{"messages","dialogs","counters","chunks","image","more"})if(!p.getString(k).matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*){0,5}"))throw new JSONException("Invalid path");
 }
 private final JSONObject rules;
 StructuredRuntime(JSONObject rules){this.rules=rules;}
 private static Object at(JSONObject o,String path){
 Object v=o;for(String k:path.split("\\.")){if(!(v instanceof JSONObject))return null;v=((JSONObject)v).opt(k);}return v==JSONObject.NULL?null:v;
 }
 private Object first(JSONObject o,String key)throws JSONException{
 JSONArray a=rules.getJSONArray(key);for(int i=0;i<a.length();i++){Object v=at(o,a.getString(i));if(key.equals("unread")?count(v)!=null:(key.equals("message_id")||key.equals("author"))?identifier(v)!=null:str(v)!=null)return v;}return null;
 }
 private JSONObject root(JSONObject payload,String key)throws JSONException{
 JSONArray roots=rules.getJSONArray("roots");String field=rules.getString(key);
 for(int i=0;i<roots.length();i++){String p=roots.getString(i);Object o=p.isEmpty()?payload:at(payload,p);if(o instanceof JSONObject&&((JSONObject)o).optJSONArray(field)!=null)return (JSONObject)o;}
 throw new JSONException("Unknown response shape");
 }
 private Object pageMore(JSONObject o)throws JSONException{for(String path:new String[]{rules.getString("more"),"has_more","pagination.hasMore","pagination.has_more","pageInfo.hasNextPage","page_info.has_next_page"}){Object v=at(o,path);if(v instanceof Boolean)return v;}return null;}
 private static String str(Object v){return v instanceof String&&!((String)v).isEmpty()?(String)v:null;}
 private static String identifier(Object v){if(v instanceof Integer||v instanceof Long)return v.toString();return str(v);}
 private static boolean channel(String s){return s!=null&&s.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}");}
 private static Integer count(Object v){if(!(v instanceof Number))return null;double n=((Number)v).doubleValue();return n>=0&&n<=Integer.MAX_VALUE&&n==Math.floor(n)?(int)n:null;}
 JSONObject parse(JSONObject payload,String kind,String channelId)throws JSONException{
 if(!kind.equals("messages")&&!kind.equals("dialogs")&&!kind.equals("counters"))throw new JSONException("Kind");
 if(kind.equals("messages")&&!channel(channelId))throw new JSONException("Channel required");
 JSONObject r=root(payload,kind);JSONArray input=r.getJSONArray(rules.getString(kind)),out=new JSONArray();if(input.length()>1000)throw new JSONException("Page too large");
 int rejected=0;java.util.Set<String> ids=new java.util.HashSet<>();
 for(int i=0;i<input.length();i++){JSONObject row=input.optJSONObject(i);if(row==null){rejected++;continue;}
 JSONObject n=new JSONObject();
 if(kind.equals("messages")){
 String id=identifier(first(row,"message_id"));if(id==null||!ids.add(id)){rejected++;continue;}
 n.put("id",id).put("conversation_id",channelId).put("type","message.observed").put("sender_id",identifier(first(row,"author")));
 String t=str(first(row,"text"));Object chunks=at(row,rules.getString("chunks"));if(t==null&&chunks instanceof JSONArray){StringBuilder b=new StringBuilder();JSONArray a=(JSONArray)chunks;for(int j=0;j<a.length();j++){JSONObject c=a.optJSONObject(j);String s=c==null?null:str(at(c,"text.text"));if(s!=null){if(b.length()>0)b.append(' ');b.append(s);}}if(b.length()>0)t=b.toString();}
 n.put("text",t).put("image_id",str(at(row,rules.getString("image"))));
 }else if(kind.equals("dialogs")){
 String id=null;JSONArray paths=rules.getJSONArray("channel");for(int j=0;j<paths.length();j++){String candidate=str(at(row,paths.getString(j)));if(channel(candidate)){id=candidate;break;}}if(!channel(id)||!ids.add(id)){rejected++;continue;}n.put("id",id).put("conversation_id",id).put("type","dialog.observed").put("unread_count",count(first(row,"unread")));n.put("participant_name",str(at(row,"info.name"))).put("participant_id",identifier(at(row,"info.userId"))).put("last_message_id",identifier(at(row,"lastMessage.id"))).put("last_message",str(at(row,"lastMessage.body.text.text"))).put("listing_id",identifier(at(row,"context.item.id"))).put("listing_title",str(at(row,"context.item.title"))).put("sorting_timestamp",at(row,"sortingTimestamp"));if(row.opt("isRead") instanceof Boolean)n.put("is_read",row.optBoolean("isRead"));
 }else{if(!"TOTAL".equals(row.optString("counterType"))||count(row.opt("count"))==null){rejected++;continue;}n.put("unread_count",count(row.opt("count")));}
 out.put(n);
 }
 Object more=pageMore(r);if(!(more instanceof Boolean))more=pageMore(payload);
 String cursor=str(first(r,"cursor"));if(cursor==null)cursor=str(first(payload,"cursor"));
 return new JSONObject().put("rows",out).put("rejected",rejected).put("has_more",more instanceof Boolean?more:JSONObject.NULL).put("cursor",cursor==null?JSONObject.NULL:cursor);
 }
}
