package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
public class ServerAssignmentTest {
 @Test public void signedAssignment()throws Exception{
 KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);KeyPair k=g.generateKeyPair();
 String payload=new JSONObject().put("schema_version",1).put("account_id","A").put("expires_at_ms",2000L).put("endpoint","https://example.invalid/api/v1/events/batch").toString();
 Signature signer=Signature.getInstance("SHA256withRSA");signer.initSign(k.getPrivate());signer.update(payload.getBytes(StandardCharsets.UTF_8));byte[] sig=signer.sign();
 assertEquals("example.invalid",ServerAssignment.verify(payload,sig,k.getPublic(),"A",1000L).host);
 try{ServerAssignment.verify(payload,sig,k.getPublic(),"B",1000L);fail();}catch(GeneralSecurityException expected){}
 try{ServerAssignment.verify(payload,sig,k.getPublic(),"A",2000L);fail();}catch(GeneralSecurityException expected){}
 try{ServerAssignment.verify(payload.replace("example.invalid","other.invalid"),sig,k.getPublic(),"A",1000L);fail();}catch(GeneralSecurityException expected){}
 }
}
