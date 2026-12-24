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
public class BootstrapReplayTest {
 @Test public void persistedVersionAndNonce()throws Exception{
 android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account="fixture-"+java.util.UUID.randomUUID();
 HeldCertificate cert=new HeldCertificate.Builder().commonName("localhost").addSubjectAlternativeName("localhost").build();
 HandshakeCertificates serverTls=new HandshakeCertificates.Builder().heldCertificate(cert).build(),clientTls=new HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate()).build();
 KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);KeyPair pair=g.generateKeyPair();
 java.util.concurrent.atomic.AtomicInteger step=new java.util.concurrent.atomic.AtomicInteger();
 java.util.concurrent.atomic.AtomicReference<String> previous=new java.util.concurrent.atomic.AtomicReference<>();
 try(MockWebServer server=new MockWebServer()){
 server.useHttps(serverTls.sslSocketFactory(),false);server.start();
 server.setDispatcher(new Dispatcher(){
 @Override public MockResponse dispatch(RecordedRequest req){
 try{
 int i=step.getAndIncrement();
 if(i==1)return new MockResponse().setBody(previous.get());
 JSONObject request=new JSONObject(req.getBody().readUtf8());
 String payload=new JSONObject().put("schema_version",1).put("account_id",account).put("nonce",request.getString("nonce")).put("assignment_version",i==2?1:2).put("expires_at_ms",System.currentTimeMillis()+60000).put("endpoint",i==3?"https://other.invalid/api/v1/events/batch":"https://localhost/api/v1/events/batch").toString();
 Signature sig=Signature.getInstance("SHA256withRSA");sig.initSign(pair.getPrivate());sig.update(payload.getBytes(StandardCharsets.UTF_8));
 String envelope=new JSONObject().put("payload",payload).put("signature",Base64.encodeToString(sig.sign(),Base64.NO_WRAP)).toString();
 previous.set(envelope);return new MockResponse().setBody(envelope);
 }catch(Exception e){return new MockResponse().setResponseCode(500);}
 }});
 URL url=new URL("https://localhost:"+server.getPort()+"/api/v1/device/assignment");
 assertEquals("localhost",new BootstrapClient(c,url,pair.getPublic(),clientTls.sslSocketFactory()).fetch(account,"fixture-token").host);
 for(String reason:new String[]{"Assignment nonce mismatch","Assignment rollback","Conflicting assignment"}){
 try{new BootstrapClient(c,url,pair.getPublic(),clientTls.sslSocketFactory()).fetch(account,"fixture-token");fail(reason);}
 catch(GeneralSecurityException expected){assertEquals(reason,expected.getMessage());}
 }
 assertEquals("localhost",new BootstrapClient(c,url,pair.getPublic(),clientTls.sslSocketFactory()).fetch(account,"fixture-token").host);
 }finally{c.getSharedPreferences("surf_assignment_versions",0).edit().remove("localhost@"+account).remove("localhost@"+account+".endpoint").commit();}
 }
}
