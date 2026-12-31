package org.surfandroid.app;
import org.json.*;
final class BookingParser {
 static JSONObject parse(JSONObject payload)throws JSONException{
 JSONArray tabs=payload.getJSONObject("success").getJSONArray("tabs"),rows=new JSONArray(),pages=new JSONArray();int rejected=0,ignored=0,sellerTabs=0;
 java.util.Set<String> seen=new java.util.HashSet<>();
 for(int i=0;i<tabs.length();i++){JSONObject tab=tabs.getJSONObject(i);JSONObject meta=tab.optJSONObject("tab");if(meta==null||!"seller".equals(meta.optString("type")))continue;sellerTabs++;
 String next=tab.optString("loadMoreUrl","");if(!next.isEmpty()&&!tab.isNull("loadMoreUrl")){if(next.startsWith("/api/2/serviceBooking/orders?")&&next.length()<=2048&&!next.contains("#"))pages.put(next);else rejected++;}
 JSONArray list=tab.getJSONArray("list");for(int j=0;j<list.length();j++){JSONObject wrapper=list.optJSONObject(j);JSONObject item=wrapper==null?null:wrapper.optJSONObject("ordersOrderItemV3");if(item==null){ignored++;continue;}
 String id=item.optString("id",""),url=item.optString("cardUrl","");if(!id.matches("[0-9]{1,32}")||!url.equals("/service/booking/"+id)){rejected++;continue;}if(!seen.add(id)){ignored++;continue;}
 JSONObject n=new JSONObject().put("id",id).put("type","appointment.observed").put("card_url",url);
 for(String k:new String[]{"status","statusText","date","priceListValues"})if(item.has(k))n.put(k,item.get(k));
 JSONObject contacts=item.optJSONObject("contacts");if(contacts!=null)n.put("client_name",contacts.opt("name"));
 JSONArray services=new JSONArray();JSONArray prices=item.optJSONArray("priceListValues");if(prices!=null)for(int k=0;k<prices.length();k++){JSONObject service=prices.optJSONObject(k);if(service!=null){if("Итого".equalsIgnoreCase(service.optString("title").trim())){n.put("total_price",service.opt("price"));continue;}services.put(new JSONObject().put("title",service.opt("title")).put("price",service.opt("price")));}}if(!n.has("total_price")&&services.length()==1){JSONObject only=services.getJSONObject(0);if(!only.isNull("price"))n.put("total_price",only.get("price"));}n.put("services",services);n.put("status_known",java.util.Arrays.asList("confirmed","completed","canceled","canceledByClient").contains(n.optString("status")));JSONArray clients=new JSONArray();JSONArray contactsList=item.optJSONArray("contactsList");if(contactsList!=null)for(int j2=0;j2<contactsList.length();j2++){JSONObject contact=contactsList.optJSONObject(j2);if(contact!=null)clients.put(BookingDetailsParser.client(contact));}if(clients.length()==0&&contacts!=null)clients.put(BookingDetailsParser.client(contacts));n.put("clients",clients);rows.put(n);
 }}
 if(sellerTabs==0)throw new JSONException("Seller tab missing");
 JSONArray confirmed=new JSONArray(),completed=new JSONArray();for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);if("confirmed".equals(row.optString("status")))confirmed.put(row);if("completed".equals(row.optString("status"))&&completed.length()<10)completed.put(row);}return new JSONObject().put("confirmed_on_page",confirmed).put("completed_first_10",completed).put("rows",rows).put("rejected",rejected).put("ignored",ignored).put("next_pages",pages);
 }
}
