package org.surfandroid.app;
import android.webkit.WebView;
import org.json.*;
import java.util.*;
final class ResearchDiscovery {
 private static long next;
 private static String previous;
 private static int previousGeneration=-1;
 private static final Map<String,Set<String>> paths=new LinkedHashMap<>();
 static void action(JSONObject a){
 if(!BuildConfig.DEBUG)return;
 ResearchCatalog.action(a);
 try{ResearchLog.add("RESEARCH",new JSONObject().put("kind","scenario_step_candidate").put("action",a).put("trusted",false).toString());}catch(JSONException ignored){}
 }
 static void network(JSONObject e){
 if(!BuildConfig.DEBUG)return;
 try{
 String endpoint=e.getString("endpoint");
 Set<String> current=new TreeSet<>();walk(e.opt("shape"),"$",current,0);ResearchCatalog.network(e,current);
 Set<String> old=paths.get(endpoint);
 if(old==null||!old.equals(current)){
 JSONObject report=new JSONObject().put("kind","schema_variant").put("endpoint",endpoint).put("paths",new JSONArray(current));
 if(old!=null){Set<String> added=new TreeSet<>(current);added.removeAll(old);Set<String> missing=new TreeSet<>(old);missing.removeAll(current);report.put("added",new JSONArray(added)).put("missing_in_sample",new JSONArray(missing));}
 ResearchLog.add("RESEARCH",report.toString());paths.put(endpoint,current);if(paths.size()>128)paths.remove(paths.keySet().iterator().next());
 }
 JSONObject a=e.optJSONObject("actionCandidate");if(a!=null){long delta=e.optLong("startedAt")-a.optLong("at");if(delta>=0&&delta<=15000)ResearchLog.add("RESEARCH",new JSONObject().put("kind","action_network_candidate").put("generation",e.optInt("generation")).put("action",a).put("endpoint",endpoint).put("status",e.optInt("status")).put("delay_ms",delta).toString());}
 }catch(JSONException ignored){}
 }
 private static void walk(Object v,String path,Set<String> out,int depth)throws JSONException{
 if(depth>10||out.size()>=600)return;
 if(v instanceof JSONObject){JSONObject o=(JSONObject)v;Iterator<String> it=o.keys();while(it.hasNext()&&out.size()<600){String k=it.next();walk(o.opt(k),path+"."+k,out,depth+1);}}
 else if(v instanceof JSONArray){JSONArray a=(JSONArray)v;for(int i=0;i<Math.min(3,a.length());i++)walk(a.opt(i),path+"[]",out,depth+1);}
 else out.add(path+":"+String.valueOf(v));
 }
 static void snapshot(WebView web,int generation){
 if(!BuildConfig.DEBUG||android.os.SystemClock.elapsedRealtime()<next)return;
 next=android.os.SystemClock.elapsedRealtime()+5000;
 String url=web.getUrl();if(url==null||!new AvitoAdapter().allowsNavigation(android.net.Uri.parse(url)))return;
 web.evaluateJavascript(DomInspector.script(),raw->{if(!url.equals(web.getUrl())||raw==null||raw.length()>65536)return;
 try{JSONObject data=new JSONObject(raw);JSONObject patterns=data.optJSONObject("patterns");if(patterns==null)return;String now=patterns.toString();if(generation==previousGeneration&&now.equals(previous))return;
 JSONObject report=new JSONObject().put("kind","dom_structure_change").put("generation",generation).put("snapshot",data);
 if(previous!=null&&generation==previousGeneration){JSONObject old=new JSONObject(previous);JSONArray changed=new JSONArray();Iterator<String> keys=patterns.keys();while(keys.hasNext()){String k=keys.next();if(old.optInt(k)!=patterns.optInt(k))changed.put(new JSONObject().put("pattern",k).put("before",old.optInt(k)).put("after",patterns.optInt(k)));}keys=old.keys();while(keys.hasNext()){String k=keys.next();if(!patterns.has(k))changed.put(new JSONObject().put("pattern",k).put("before",old.optInt(k)).put("after",0));}report.put("changes",changed);}
 previous=now;previousGeneration=generation;ResearchLog.add("RESEARCH",report.toString());
 }catch(JSONException ignored){}
 });
 }
}
