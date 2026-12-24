package org.surfandroid.app;
import org.json.*;
import java.util.*;
final class StructuredPageSession {
 private final String account,kind,channel;
 private final long generation;
 private final StructuredRuntime runtime;
 private final Set<String> cursors=new HashSet<>();
 private int pages,rejected;
 private boolean ended;
 StructuredPageSession(android.content.Context c,String account,String kind,String channel)throws Exception{
 this.account=account;this.kind=kind;this.channel=channel;generation=ObservedEvent.generation();
 runtime=new StructuredRuntime(new AdapterStore(c,AdapterUpdates.trustedKey(c)).load("structured"));
 }
 String accept(String raw)throws JSONException{
 if(ended||pages>=32||raw==null||raw.length()>1048576)throw new JSONException("Page budget or state");
 if(!ObservedEvent.matchesSession(account,generation)){ended=true;throw new JSONException("Stale or unverified session");}
 JSONObject page=runtime.parse(new JSONObject(raw),kind,channel);
 String next=page.isNull("cursor")?null:page.optString("cursor",null);
 if(!Boolean.FALSE.equals(page.opt("has_more"))&&next!=null&&cursors.contains(next)){ended=true;DiagnosticLog.add("DOM","Structured scan incomplete: repeated cursor");return null;}
 if(!ObservedEvent.acceptStructured(account,generation,page,kind)){ended=true;throw new JSONException("Stale session");}
 pages++;rejected+=page.optInt("rejected");
 String cursor=page.isNull("cursor")?null:page.optString("cursor",null);
 boolean complete=Boolean.FALSE.equals(page.opt("has_more"));
 if(complete||cursor==null||cursor.isEmpty()||!cursors.add(cursor)||pages>=32){
 ended=true;DiagnosticLog.add("DOM","Structured scan: pages="+pages+" rejected="+rejected+" complete="+(complete&&rejected==0));return null;
 }
 return cursor;
 }
}
