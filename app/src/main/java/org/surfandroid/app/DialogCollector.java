package org.surfandroid.app;
import org.json.*;
import java.util.*;
final class DialogCollector {
 static final int RECENT_DIALOGS_LIMIT=10;
 static JSONArray recent(JSONArray rows)throws JSONException{
 List<JSONObject> sorted=new ArrayList<>();
 for(int i=0;i<rows.length();i++)sorted.add(rows.getJSONObject(i));
 sorted.sort((a,b)->Long.compare(b.optLong("sorting_timestamp",0),a.optLong("sorting_timestamp",0)));
 JSONArray result=new JSONArray();
 for(int i=0;i<Math.min(RECENT_DIALOGS_LIMIT,sorted.size());i++)result.put(sorted.get(i));
 return result;
 }
}
