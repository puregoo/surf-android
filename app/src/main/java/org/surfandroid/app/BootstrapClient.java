package org.surfandroid.app;
import android.content.*;
import android.util.Base64;
import java.net.*;
import java.io.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
final class BootstrapClient {
 private static final Object LOCK=new Object();
 private final SharedPreferences versions;
 private final URL endpoint;
 private final PublicKey key;
 private final javax.net.ssl.SSLSocketFactory tls;
 private final java.util.concurrent.atomic.AtomicReference<HttpsURLConnection> active=new java.util.concurrent.atomic.AtomicReference<>();
 void cancel(){HttpsURLConnection c=active.getAndSet(null);if(c!=null)new Thread(c::disconnect,"surf-tls-cancel").start();}
 String host(){return endpoint.getHost();}
 BootstrapClient(Context c,URL endpoint,PublicKey key){this(c,endpoint,key,null);}
 BootstrapClient(Context c,URL endpoint,PublicKey key,javax.net.ssl.SSLSocketFactory tls){
 if(key==null||!"https".equals(endpoint.getProtocol())||endpoint.getHost().isEmpty()||endpoint.getUserInfo()!=null||endpoint.getQuery()!=null||endpoint.getRef()!=null||(endpoint.getPort()!=-1&&endpoint.getPort()!=443&&!(tls!=null&&"localhost".equals(endpoint.getHost())))||!"/api/v1/device/assignment".equals(endpoint.getPath()))throw new IllegalArgumentException("Invalid bootstrap configuration");
 this.tls=tls;this.endpoint=endpoint;this.key=key;versions=c.getSharedPreferences("surf_assignment_versions",Context.MODE_PRIVATE);
 }
 ServerAssignment fetch(String account,String token)throws Exception{
 if(account==null||!account.matches("[A-Za-z0-9_-]{1,128}")||token==null||!token.matches("[A-Za-z0-9._~+/-]{1,4096}={0,2}"))throw new IllegalArgumentException("Invalid bootstrap scope");
 byte[] random=new byte[32];new SecureRandom().nextBytes(random);String nonce=Base64.encodeToString(random,Base64.NO_WRAP);
 byte[] body=new JSONObject().put("account_id",account).put("nonce",nonce).toString().getBytes(StandardCharsets.UTF_8);
 HttpsURLConnection c=(HttpsURLConnection)endpoint.openConnection();
 if(tls!=null)c.setSSLSocketFactory(tls);
 active.set(c);
 try{
 if(Thread.currentThread().isInterrupted())throw new IOException("Cancelled");
 c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(body.length);
 try(OutputStream out=c.getOutputStream()){out.write(body);}
 if(c.getResponseCode()!=200)throw new IOException("Bootstrap rejected");
 ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(bytes.size()+n>32768)throw new IOException("Bootstrap response too large");bytes.write(buf,0,n);}}
 if(Thread.currentThread().isInterrupted())throw new IOException("Cancelled");
 JSONObject envelope=new JSONObject(new String(bytes.toByteArray(),StandardCharsets.UTF_8));
 String payload=envelope.getString("payload");ServerAssignment assignment=ServerAssignment.verify(payload,Base64.decode(envelope.getString("signature"),Base64.DEFAULT),key,account,System.currentTimeMillis());
 JSONObject signed=new JSONObject(payload);if(!nonce.equals(signed.getString("nonce")))throw new GeneralSecurityException("Assignment nonce mismatch");
 Object rawVersion=signed.get("assignment_version");if(!(rawVersion instanceof Integer)&&!(rawVersion instanceof Long))throw new GeneralSecurityException("Invalid assignment version");long version=((Number)rawVersion).longValue();String scope=endpoint.getHost().toLowerCase(java.util.Locale.ROOT)+"@"+account;
 synchronized(LOCK){if(version<=0||version<versions.getLong(scope,0))throw new GeneralSecurityException("Assignment rollback");if(version==versions.getLong(scope,0)&&!assignment.endpoint.toExternalForm().equals(versions.getString(scope+".endpoint",assignment.endpoint.toExternalForm())))throw new GeneralSecurityException("Conflicting assignment");if(!versions.edit().putLong(scope,version).putString(scope+".endpoint",assignment.endpoint.toExternalForm()).commit())throw new IOException("Assignment persistence failed");}
 return assignment;
 }finally{active.compareAndSet(c,null);c.disconnect();}
 }
}
