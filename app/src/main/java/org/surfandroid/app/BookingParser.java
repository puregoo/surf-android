package org.surfandroid.app;
import org.json.*;
final class BookingParser {
 static JSONObject parse(JSONObject payload)throws JSONException{
 JSONArray tabs=payload.getJSONObject("success").getJSONArray("tabs"),rows=new JSONArray(),pages=new JSONArray();int rejected=0,ignored=0;
 java.util.Set<String> seen=new java.util.HashSet<>();
 for(int i=0;i<tabs.length();i++){JSONObject tab=tabs.getJSONObject(i);JSONObject meta=tab.optJSONObject("tab");if(meta==null||!"seller".equals(meta.optString("type")))continue;
 String next=tab.optString("loadMoreUrl","");if(next.startsWith("/api/2/serviceBooking/orders?"))pages.put(next);
 JSONArray list=tab.getJSONArray("list");for(int j=0;j<list.length();j++){JSONObject wrapper=list.optJSONObject(j);JSONObject item=wrapper==null?null:wrapper.optJSONObject("ordersOrderItemV3");if(item==null){ignored++;continue;}
 String id=item.optString("id",""),url=item.optString("cardUrl","");if(!id.matches("[0-9]{1,32}")||!url.equals("/service/booking/"+id)||!seen.add(id)){rejected++;continue;}
 JSONObject n=new JSONObject().put("id",id).put("type","appointment.observed").put("card_url",url);
 for(String k:new String[]{"status","statusText","date","priceListValues"})if(item.has(k))n.put(k,item.get(k));
 JSONObject contacts=item.optJSONObject("contacts");if(contacts!=null)n.put("client_name",contacts.opt("name"));
 rows.put(n);
 }}
 return new JSONObject().put("rows",rows).put("rejected",rejected).put("ignored",ignored).put("next_pages",pages);
 }
}
