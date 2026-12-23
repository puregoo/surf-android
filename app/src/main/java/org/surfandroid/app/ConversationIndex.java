package org.surfandroid.app;
import org.json.*;
import java.util.*;
final class ConversationIndex {
 private static final int LIMIT=8192;
 private final LinkedHashMap<String,String> listings=new LinkedHashMap<>(16,.75f,true);
 private final LinkedHashMap<String,Integer> unread=new LinkedHashMap<>(16,.75f,true);
 private final Set<String> conflicts=new HashSet<>();
 private static <T> void put(Map<String,T> map,String key,T value){map.put(key,value);if(map.size()>LIMIT)map.remove(map.keySet().iterator().next());}
 void clear(){listings.clear();unread.clear();conflicts.clear();}
 JSONObject observe(JSONObject event)throws JSONException{
 String conversation=event.optString("conversation_id",""),listing=event.optString("listing_id","");
 if(conversation.isEmpty())return null;
 if(!listing.isEmpty()){
 String old=listings.get(conversation);
 if(old!=null&&!old.equals(listing)){listings.remove(conversation);if(conflicts.size()>=LIMIT)conflicts.clear();conflicts.add(conversation);DiagnosticLog.add("WARN","Conflicting conversation listing association");}
 else if(!conflicts.contains(conversation))put(listings,conversation,listing);
 }else if(!conflicts.contains(conversation)&&listings.containsKey(conversation))event.put("listing_id",listings.get(conversation));
 if(!"dialog.observed".equals(event.optString("type"))||!event.has("unread_count"))return null;
 int current=event.getInt("unread_count");Integer previous=unread.get(conversation);put(unread,conversation,current);
 if(previous==null||previous==current)return null;
 return new JSONObject().put("platform","avito").put("type","dialog.unread_changed").put("conversation_id",conversation).put("previous",previous).put("current",current).put("delta",current-previous);
 }
}
