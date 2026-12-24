package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
import okhttp3.mockwebserver.*;
import okhttp3.tls.*;
import org.json.*;
import java.net.URL;
import java.security.*;
import java.nio.charset.StandardCharsets;
import android.util.Base64;
public class HttpsTransportTest {
 @Test public void wrongHostnameRetainsOutbox()throws Exception{
 android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account="fixture-"+java.util.UUID.randomUUID(),db=account+".db";
 HeldCertificate cert=new HeldCertificate.Builder().commonName("other.invalid").addSubjectAlternativeName("other.invalid").build();
 HandshakeCertificates serverTls=new HandshakeCertificates.Builder().heldCertificate(cert).build(),clientTls=new HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate()).build();
 try(MockWebServer server=new MockWebServer();EventOutbox box=new EventOutbox(c,db)){
 server.useHttps(serverTls.sslSocketFactory(),false);server.start();
 ObservedEvent.scope(account);box.enqueue(account,"fixture-key",new JSONObject().put("type","fixture"));
 try{new SyncEngine(box,clientTls.sslSocketFactory()).send(new URL("https://localhost:"+server.getPort()+"/api/v1/events/batch"),"localhost",account,"fixture-token",ObservedEvent.generation());fail("Wrong hostname accepted");}
 catch(javax.net.ssl.SSLException expected){}
 assertEquals(0,server.getRequestCount());
 try(android.database.Cursor cursor=box.getReadableDatabase().rawQuery("SELECT count(*) FROM outbox WHERE account=?",new String[]{account})){assertTrue(cursor.moveToFirst());assertEquals(1,cursor.getInt(0));}
 }finally{ObservedEvent.reset();c.deleteDatabase(db);}
 }
 @Test public void cancelledResponseRetainsOutbox()throws Exception{
 android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account="fixture-"+java.util.UUID.randomUUID(),db=account+".db";
 HeldCertificate cert=new HeldCertificate.Builder().commonName("localhost").addSubjectAlternativeName("localhost").build();
 HandshakeCertificates serverTls=new HandshakeCertificates.Builder().heldCertificate(cert).build(),clientTls=new HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate()).build();
 java.util.concurrent.ExecutorService executor=java.util.concurrent.Executors.newSingleThreadExecutor();
 try(MockWebServer server=new MockWebServer();EventOutbox box=new EventOutbox(c,db)){
 server.useHttps(serverTls.sslSocketFactory(),false);server.start();
 server.enqueue(new MockResponse().setBodyDelay(2,java.util.concurrent.TimeUnit.SECONDS).setBody("{\"accepted\":[\"fixture-key\"],\"duplicates\":[],\"rejected\":[]}"));
 ObservedEvent.scope(account);long generation=ObservedEvent.generation();box.enqueue(account,"fixture-key",new JSONObject().put("type","fixture"));
 SyncEngine engine=new SyncEngine(box,clientTls.sslSocketFactory());
 java.util.concurrent.Future<Integer> task=executor.submit(()->engine.send(new URL("https://localhost:"+server.getPort()+"/api/v1/events/batch"),"localhost",account,"fixture-token",generation));
 try{
 assertNotNull(server.takeRequest(10,java.util.concurrent.TimeUnit.SECONDS));
 ObservedEvent.documentChanged();engine.cancel();
 try{task.get(20,java.util.concurrent.TimeUnit.SECONDS);fail("Cancelled response accepted");}catch(java.util.concurrent.ExecutionException expected){assertTrue(expected.getCause() instanceof java.io.IOException);}
 }finally{engine.cancel();executor.shutdownNow();assertTrue(executor.awaitTermination(25,java.util.concurrent.TimeUnit.SECONDS));}
 try(android.database.Cursor cursor=box.getReadableDatabase().rawQuery("SELECT count(*) FROM outbox WHERE account=?",new String[]{account})){assertTrue(cursor.moveToFirst());assertEquals(1,cursor.getInt(0));}
 }finally{executor.shutdownNow();ObservedEvent.reset();c.deleteDatabase(db);}
 }

 @Test public void untrustedCertificateRetainsOutbox()throws Exception{
 android.content.Context context=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account="fixture-"+java.util.UUID.randomUUID(),db=account+".db";
 HeldCertificate serverCert=new HeldCertificate.Builder().commonName("localhost").addSubjectAlternativeName("localhost").build();
 HeldCertificate other=new HeldCertificate.Builder().commonName("other").build();
 HandshakeCertificates serverTls=new HandshakeCertificates.Builder().heldCertificate(serverCert).build();
 HandshakeCertificates clientTls=new HandshakeCertificates.Builder().addTrustedCertificate(other.certificate()).build();
 try(MockWebServer server=new MockWebServer();EventOutbox box=new EventOutbox(context,db)){
 server.useHttps(serverTls.sslSocketFactory(),false);server.start();
 ObservedEvent.scope(account);box.enqueue(account,"fixture-key",new JSONObject().put("type","fixture"));
 URL endpoint=new URL("https://localhost:"+server.getPort()+"/api/v1/events/batch");
 try{new SyncEngine(box,clientTls.sslSocketFactory()).send(endpoint,"localhost",account,"data-fixture",ObservedEvent.generation());fail("Untrusted certificate accepted");}
 catch(javax.net.ssl.SSLException expected){}
 assertEquals(0,server.getRequestCount());
 try(android.database.Cursor cursor=box.getReadableDatabase().rawQuery("SELECT count(*) FROM outbox WHERE account=?",new String[]{account})){assertTrue(cursor.moveToFirst());assertEquals(1,cursor.getInt(0));}
 }finally{ObservedEvent.reset();context.deleteDatabase(db);}
 }

 @Test public void signedBootstrapAndBatch()throws Exception{
 android.content.Context context=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account="fixture-"+java.util.UUID.randomUUID(),db=account+".db";
 HeldCertificate cert=new HeldCertificate.Builder().commonName("localhost").addSubjectAlternativeName("localhost").build();
 HandshakeCertificates serverTls=new HandshakeCertificates.Builder().heldCertificate(cert).build();
 HandshakeCertificates clientTls=new HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate()).build();
 KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);KeyPair pair=generator.generateKeyPair();
 try(MockWebServer server=new MockWebServer();EventOutbox box=new EventOutbox(context,db)){
 server.useHttps(serverTls.sslSocketFactory(),false);server.start();
 server.setDispatcher(new Dispatcher(){
 @Override public MockResponse dispatch(RecordedRequest req){
 try{
 if("/api/v1/device/assignment".equals(req.getPath())){
 if(!"Bearer bootstrap-fixture".equals(req.getHeader("Authorization")))return new MockResponse().setResponseCode(401);
 JSONObject request=new JSONObject(req.getBody().readUtf8());
 String payload=new JSONObject().put("schema_version",1).put("account_id",request.getString("account_id")).put("nonce",request.getString("nonce")).put("assignment_version",1).put("expires_at_ms",System.currentTimeMillis()+60000).put("endpoint","https://localhost/api/v1/events/batch").toString();
 Signature signer=Signature.getInstance("SHA256withRSA");signer.initSign(pair.getPrivate());signer.update(payload.getBytes(StandardCharsets.UTF_8));
 return new MockResponse().setBody(new JSONObject().put("payload",payload).put("signature",Base64.encodeToString(signer.sign(),Base64.NO_WRAP)).toString());
 }
 if(!"Bearer data-fixture".equals(req.getHeader("Authorization")))return new MockResponse().setResponseCode(401);
 JSONObject request=new JSONObject(req.getBody().readUtf8());
 if(!account.equals(request.getString("account_id")))return new MockResponse().setResponseCode(403);
 return new MockResponse().setBody("{\"accepted\":[\"fixture-key\"],\"duplicates\":[],\"rejected\":[]}");
 }catch(Exception e){return new MockResponse().setResponseCode(500);}
 }});
 URL bootstrap=new URL("https://localhost:"+server.getPort()+"/api/v1/device/assignment");
 ServerAssignment assignment=new BootstrapClient(context,bootstrap,pair.getPublic(),clientTls.sslSocketFactory()).fetch(account,"bootstrap-fixture");
 assertEquals(account,assignment.account);
 ObservedEvent.scope(account);
 box.enqueue(account,"fixture-key",new JSONObject().put("type","fixture"));
 URL receiver=new URL("https://localhost:"+server.getPort()+"/api/v1/events/batch");
 assertEquals(1,new SyncEngine(box,clientTls.sslSocketFactory()).send(receiver,assignment.host,account,"data-fixture",ObservedEvent.generation()));
 assertEquals(0,box.pending(account,100).length());assertEquals(2,server.getRequestCount());
 }finally{ObservedEvent.reset();context.deleteDatabase(db);context.getSharedPreferences("surf_assignment_versions",0).edit().remove("localhost@"+account).remove("localhost@"+account+".endpoint").commit();}
 }
}
