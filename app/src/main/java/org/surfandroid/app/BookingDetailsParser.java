package org.surfandroid.app;
import org.json.*;
final class BookingDetailsParser {
 static JSONObject client(JSONObject contact)throws JSONException{
 JSONObject n=new JSONObject();String name=contact.optString("name",contact.optString("title","")).trim();if(!name.isEmpty())n.put("name",name);
 String phone=contact.optString("phone","");String digits=phone.replaceAll("[^0-9]","");if(phone.matches("[+0-9 ()\\s\\u00a0\\u202f\\u2011-]+")&&digits.length()==11&&(digits.startsWith("7")||digits.startsWith("8")))n.put("phone","+7"+digits.substring(1));else if(!phone.isEmpty())n.put("phone_masked",true);
 String url=contact.optString("url","");if(url.startsWith("https://www.avito.ru/"))url=url.substring("https://www.avito.ru".length());else if(url.startsWith("https://avito.ru/"))url=url.substring("https://avito.ru".length());String prefix="/profile/messenger/channel/";if(url.startsWith(prefix)){String id=url.substring(prefix.length());if(id.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}"))n.put("conversation_id",id);}
 return n;
 }
 static JSONObject parse(JSONObject payload,String bookingId)throws JSONException{
 if(bookingId==null||!bookingId.matches("[0-9]{1,32}")||!"ok".equals(payload.optString("status")))throw new JSONException("Invalid details identity or status");
 JSONObject result=payload.getJSONObject("result"),n=new JSONObject().put("id",bookingId).put("type","appointment.observed").put("status_text",result.optString("title"));JSONArray params=result.getJSONArray("params"),services=new JSONArray(),clients=new JSONArray();
 for(int i=0;i<params.length();i++){JSONObject row=params.optJSONObject(i);if(row==null)continue;switch(row.optString("type")){case "text":if(!n.has("date_price_text"))n.put("date_price_text",row.optString("title"));break;case "priceList":JSONArray values=row.optJSONArray("values");if(values!=null)for(int j=0;j<values.length();j++){JSONObject v=values.optJSONObject(j);if(v!=null)services.put(new JSONObject().put("title",v.opt("title")).put("price",v.opt("price")));}break;case "contacts":JSONObject c=client(row);clients.put(c);if(c.has("name"))n.put("client_name",c.get("name"));if(c.has("conversation_id"))n.put("conversation_id",c.get("conversation_id"));break;}}
 return n.put("services",services).put("clients",clients);
 }
}
