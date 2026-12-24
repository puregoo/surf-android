package org.surfandroid.app;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
final class SyncEngine {
 private final EventOutbox box;
 private final javax.net.ssl.SSLSocketFactory tls;
 private final java.util.concurrent.atomic.AtomicReference<HttpsURLConnection> active=new java.util.concurrent.atomic.AtomicReference<>();
 private volatile long cancellation;
 void cancel(){cancellation++;HttpsURLConnection c=active.getAndSet(null);if(c!=null)new Thread(c::disconnect,"surf-tls-cancel").start();}
 SyncEngine(EventOutbox box){this(box,null);}
 SyncEngine(EventOutbox box,javax.net.ssl.SSLSocketFactory tls){this.box=box;this.tls=tls;}
 // Call from a single background worker, with a verified assignment and scoped credential.
 synchronized int send(URL endpoint,String assignedHost,String account,String token,long generation)throws IOException,JSONException{
 if(!"https".equals(endpoint.getProtocol())||!endpoint.getHost().equalsIgnoreCase(assignedHost)||endpoint.getUserInfo()!=null||(endpoint.getPort()!=-1&&endpoint.getPort()!=443&&!(tls!=null&&"localhost".equals(endpoint.getHost())))||!"/api/v1/events/batch".equals(endpoint.getPath())||endpoint.getQuery()!=null||endpoint.getRef()!=null)throw new IllegalArgumentException("Invalid assigned endpoint");
 if(token==null||!token.matches("[A-Za-z0-9._~+/-]{1,4096}={0,2}"))throw new IllegalArgumentException("Credential required");
 long epoch=cancellation;
 JSONArray pending=box.pending(account,100),sent=new JSONArray(),events=new JSONArray();
 JSONObject request=new JSONObject().put("schema_version",1).put("account_id",account).put("events",events);
 for(int i=0;i<pending.length();i++){
 JSONObject row=pending.getJSONObject(i);
 events.put(new JSONObject().put("event_key",row.getString("event_key")).put("payload",row.getJSONObject("payload")));
 if(request.toString().getBytes(StandardCharsets.UTF_8).length>1048576){events.remove(events.length()-1);break;}sent.put(row);
 }
 if(sent.length()==0)return 0;
 HttpsURLConnection c=(HttpsURLConnection)endpoint.openConnection();
 if(tls!=null)c.setSSLSocketFactory(tls);
 active.set(c);
 try{
 if(Thread.currentThread().isInterrupted()||epoch!=cancellation||!ObservedEvent.matchesSession(account,generation))throw new IOException("Session changed");
 c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestMethod("POST");c.setDoOutput(true);
 c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type","application/json");
 byte[] data=request.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(data.length);
 if(Thread.currentThread().isInterrupted()||epoch!=cancellation||!ObservedEvent.matchesSession(account,generation))throw new IOException("Session changed");
 try(OutputStream out=c.getOutputStream()){out.write(data);}
 int status=c.getResponseCode();
 if(status==401||status==403)return -status;
 if(status==408||status==429||status>=500){defer(account,sent,retryBase(c.getHeaderField("Retry-After"),System.currentTimeMillis()));return -status;}
 if(status!=200){defer(account,sent,System.currentTimeMillis());return -status;}
 ByteArrayOutputStream bytes=new ByteArrayOutputStream();
 try(InputStream in=c.getInputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(bytes.size()+n>262144)throw new IOException("Response too large");bytes.write(buf,0,n);}}
 if(Thread.currentThread().isInterrupted()||epoch!=cancellation||!ObservedEvent.matchesSession(account,generation))throw new IOException("Session changed");
 JSONObject response=new JSONObject(new String(bytes.toByteArray(),StandardCharsets.UTF_8));
 Set<String> ack=acknowledged(response);int count=0;
 for(int i=0;i<sent.length();i++){JSONObject row=sent.getJSONObject(i);String key=row.getString("event_key");long seq=row.getLong("seq");if(ack.contains(key)){if(box.acknowledge(account,seq,key))count++;}else box.retry(account,seq,key,System.currentTimeMillis());}
 return count;
 }catch(IOException|JSONException e){defer(account,sent,System.currentTimeMillis());throw e;}finally{active.compareAndSet(c,null);c.disconnect();}
 }
 private void defer(String account,JSONArray sent,long now)throws JSONException{for(int i=0;i<sent.length();i++){JSONObject row=sent.getJSONObject(i);box.retry(account,row.getLong("seq"),row.getString("event_key"),now);}}
 static Set<String> acknowledged(JSONObject response)throws JSONException{
 Set<String> keys=new HashSet<>();
 for(String field:new String[]{"accepted","duplicates"}){JSONArray a=response.getJSONArray(field);for(int i=0;i<a.length();i++){Object key=a.get(i);if(!(key instanceof String)||!keys.add((String)key))throw new JSONException("Invalid acknowledgement");}}
 JSONArray rejected=response.getJSONArray("rejected");for(int i=0;i<rejected.length();i++)if(keys.contains(rejected.getJSONObject(i).getString("event_key")))throw new JSONException("Conflicting acknowledgement");
 return keys;
 }
 static long retryBase(String header,long now){
 if(header==null)return now;
 try{return now+Math.min(86400L,Math.max(0L,Long.parseLong(header.trim())))*1000L;}catch(NumberFormatException ignored){}
 try{return Math.max(now,Math.min(now+86400000L,java.time.ZonedDateTime.parse(header,java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()));}catch(java.time.DateTimeException ignored){return now;}
 }
}
