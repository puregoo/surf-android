package org.surfandroid.app;
import android.content.Context;
import org.json.*;
import java.net.*;
import java.io.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
final class AdapterUpdates {
 private static final String BASE="https://puregoo.github.io/surf-android/adapters/";
 private static boolean running;
 private static volatile long epoch;
 static long epoch(){return epoch;}
 private static long last;
 private static boolean keyLoaded;
 private static PublicKey cachedKey;
 static synchronized PublicKey trustedKey(Context c){if(keyLoaded)return cachedKey;keyLoaded=true;
 try(InputStream in=c.getAssets().open("adapters/public-key.der")){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>8192)return null;}return cachedKey=KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(out.toByteArray()));}catch(Exception e){return null;}
 }
 static synchronized void check(Context c){
 if(running||(last!=0&&android.os.SystemClock.elapsedRealtime()-last<21600000L))return;
 Context app=c.getApplicationContext();PublicKey key=trustedKey(app);if(key==null)return;
 running=true;last=android.os.SystemClock.elapsedRealtime();
 new Thread(()->{try{
 JSONObject manifest=new JSONObject(download("manifest.json",32768));if(manifest.getInt("schema_version")!=1)throw new IOException("Manifest schema");
 AdapterStore store=new AdapterStore(app,key);
 for(String module:new String[]{"messaging","appointments","dialogs","account","structured"}){try{
 JSONObject entry=manifest.getJSONObject("modules").getJSONObject(module);
 if(entry.getInt("revision")<=store.load(module).getInt("revision"))continue;
 String name=entry.getString("file");if(!name.matches("avito-"+module+"-[0-9]+[.]json"))throw new IOException("Invalid filename");
 JSONObject envelope=new JSONObject(download(name,131072));
 JSONObject payload=AdapterRuntime.parse(envelope.getString("payload"),module);
 if(payload.getInt("revision")!=entry.getInt("revision"))throw new IOException("Revision mismatch");
 if(store.install(module,envelope)){epoch++;DiagnosticLog.add("CORE","Adapter updated: "+module); }
 }catch(Exception e){DiagnosticLog.add("WARN","Adapter update rejected: "+module);}}
 }catch(Exception e){DiagnosticLog.add("WARN","Adapter update unavailable");}finally{synchronized(AdapterUpdates.class){running=false;}}},"surf-adapter-update").start();
 }
 private static String download(String name,int limit)throws Exception{
 javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)new URL(BASE+name).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(10000);
 try{if(c.getResponseCode()!=200)throw new IOException("HTTP error");try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>limit)throw new IOException("Response too large");}return out.toString("UTF-8");}}finally{c.disconnect();}
 }
}
