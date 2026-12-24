package org.surfandroid.app;
import org.json.*;
import java.util.*;
final class MessageCollector {
 static final int MAX_PAGES=32;
 private final String checkpoint;
 private final Set<String> seen=new HashSet<>();
 private final Set<String> cursors=new HashSet<>();
 private int pages;
 private boolean finished;
 MessageCollector(String checkpoint){this.checkpoint=checkpoint;}
 JSONArray accept(JSONObject page)throws JSONException{
 if(finished||++pages>MAX_PAGES)throw new JSONException("Collection limit");
 if(page.optInt("rejected",0)!=0)throw new JSONException("Rejected rows");
 JSONArray input=page.getJSONArray("rows"),out=new JSONArray();
 for(int i=0;i<input.length();i++){
 JSONObject row=input.getJSONObject(i);String id=row.getString("id");
 if(id.equals(checkpoint)){finished=true;break;}
 if(seen.add(id))out.put(row);
 }
 if(!finished){
 if(Boolean.FALSE.equals(page.opt("has_more"))){if(checkpoint!=null)throw new JSONException("Checkpoint not reached");finished=true;}
 else{String cursor=page.optString("cursor","");if(cursor.isEmpty()||page.isNull("cursor")||!cursors.add(cursor))throw new JSONException("Missing or repeated cursor");}
 }
 return out;
 }
 boolean finished(){return finished;}
}
