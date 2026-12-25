package org.surfandroid.app;
import org.json.*;
import java.util.*;
final class BookingIdentity {
 static String resolve(JSONObject row){
 Set<String> ids=new HashSet<>();
 scan(row,ids,0,new int[]{0});
 return ids.size()==1?ids.iterator().next():null;
 }
 private static void scan(Object value,Set<String> ids,int depth,int[] count){
 if(depth>8||++count[0]>2048)return;
 if(value instanceof JSONObject){
 JSONObject o=(JSONObject)value;
 for(Iterator<String> it=o.keys();it.hasNext();){
 String k=it.next();Object v=o.opt(k);
 if(("bookingId".equals(k)||"orderId".equals(k)||(depth==0&&"id".equals(k)))&&v!=null&&v.toString().matches("[0-9]{1,32}"))ids.add(v.toString());
 if(v instanceof String&&("url".equals(k)||"uri".equals(k)||"href".equals(k))){
 try{android.net.Uri u=android.net.Uri.parse((String)v);String host=u.getHost(),path=u.getPath();
 if(("www.avito.ru".equals(host)||"m.avito.ru".equals(host))&&"https".equals(u.getScheme())&&path!=null&&path.matches("/service/booking/[0-9]{1,32}/?"))ids.add(path.replaceAll("/$","").substring("/service/booking/".length()));
 }catch(RuntimeException ignored){}
 }
 if(v instanceof JSONObject||v instanceof JSONArray)scan(v,ids,depth+1,count);
 }
 }else if(value instanceof JSONArray){JSONArray a=(JSONArray)value;for(int i=0;i<a.length()&&count[0]<=2048;i++)scan(a.opt(i),ids,depth+1,count);}
 }
}
