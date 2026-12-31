package org.surfandroid.app;
import org.json.*;
final class BookingDetailsParser {
 static String channelFromUrl(String url){
 if(url==null)return null;
 if(url.startsWith("https://www.avito.ru/"))url=url.substring("https://www.avito.ru".length());
 else if(url.startsWith("https://avito.ru/"))url=url.substring("https://avito.ru".length());
 String prefix="/profile/messenger/channel/";
 if(!url.startsWith(prefix))return null;
 String id=url.substring(prefix.length());
 return id.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}")?id:null;
 }
 static JSONObject client(JSONObject contact)throws JSONException{
 JSONObject n=new JSONObject();String name=contact.optString("name",contact.optString("title","")).trim();if(!name.isEmpty())n.put("name",name);
 String phone=contact.optString("phone","");String digits=phone.replaceAll("[^0-9]","");if(phone.matches("[+0-9 ()\\s\\u00a0\\u202f\\u2011-]+")&&digits.length()==11&&(digits.startsWith("7")||digits.startsWith("8")))n.put("phone","+7"+digits.substring(1));else if(!phone.isEmpty())n.put("phone_masked",true);
 String channel=channelFromUrl(contact.optString("url",""));if(channel!=null)n.put("conversation_id",channel);
 return n;
 }
 static JSONObject parse(JSONObject payload,String bookingId)throws JSONException{
 if(bookingId==null||!bookingId.matches("[0-9]{1,32}")||!"ok".equals(payload.optString("status")))throw new JSONException("Invalid details identity or status");
 JSONObject result=payload.getJSONObject("result"),n=new JSONObject().put("id",bookingId).put("type","appointment.observed").put("status_text",result.optString("title"));JSONArray params=result.getJSONArray("params"),services=new JSONArray(),clients=new JSONArray();
 for(int i=0;i<params.length();i++){JSONObject row=params.optJSONObject(i);if(row==null)continue;switch(row.optString("type")){case "text":if(!n.has("date_price_text"))n.put("date_price_text",row.optString("title"));break;case "priceList":JSONArray values=row.optJSONArray("values");if(values!=null)for(int j=0;j<values.length();j++){JSONObject v=values.optJSONObject(j);if(v!=null)services.put(new JSONObject().put("title",v.opt("title")).put("price",v.opt("price")));}break;case "contacts":JSONObject c=client(row);clients.put(c);if(c.has("name"))n.put("client_name",c.get("name"));if(c.has("conversation_id"))n.put("conversation_id",c.get("conversation_id"));break;}}
 // A participant link can also be present in the visible card's attributed name.
 // Use it only when the card identifies one contact and links do not conflict.
 java.util.Set<String> channels=new java.util.HashSet<>();
 for(int i=0;i<clients.length();i++){
 JSONObject contact=clients.optJSONObject(i);if(contact!=null&&contact.has("conversation_id"))channels.add(contact.getString("conversation_id"));
 }
 for(int i=0;i<params.length();i++){
 JSONObject row=params.optJSONObject(i);if(row==null||!"attributedText".equals(row.optString("type")))continue;
 JSONObject text=row.optJSONObject("text"),attributes=text==null?null:text.optJSONObject("attributes");
 JSONObject name=attributes==null?null:attributes.optJSONObject("name"),value=name==null?null:name.optJSONObject("value");
 String channel=value==null?null:channelFromUrl(value.optString("url",""));
 if(channel!=null)channels.add(channel);
 }
 n.remove("conversation_id");
 if(clients.length()==1&&channels.size()==1){
 String channel=channels.iterator().next();n.put("conversation_id",channel);clients.getJSONObject(0).put("conversation_id",channel);
 }else if(channels.size()>1||clients.length()>1){
 for(int i=0;i<clients.length();i++){JSONObject contact=clients.optJSONObject(i);if(contact!=null)contact.remove("conversation_id");}
 }
 n.put("services",services);DecemberExport.normalizeServices(n);
 return n.put("clients",clients);
 }
}
