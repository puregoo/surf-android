package org.surfandroid.app;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.json.*;
import java.security.*;
import static org.junit.Assert.*;
public class AdapterStoreTest {
 @Test public void signedUpdateAndRollback()throws Exception{
 android.content.Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 java.io.File file=new java.io.File(c.getFilesDir(),"adapter-messaging.json");
 new android.util.AtomicFile(file).delete();
 try{
 KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA");gen.initialize(2048);KeyPair pair=gen.generateKeyPair();
 AdapterStore store=new AdapterStore(c,pair.getPublic());
 JSONObject p=store.load("messaging");int baseline=p.getInt("revision");p.put("revision",baseline+1);
 String raw=p.toString();Signature sig=Signature.getInstance("SHA256withRSA");sig.initSign(pair.getPrivate());sig.update(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
 JSONObject envelope=new JSONObject().put("payload",raw).put("signature",android.util.Base64.encodeToString(sig.sign(),android.util.Base64.NO_WRAP));
 assertTrue(store.install("messaging",envelope));assertEquals(baseline+1,store.load("messaging").getInt("revision"));
 assertFalse(store.install("messaging",envelope));
 JSONObject bad=new JSONObject(envelope.toString()).put("payload",p.put("revision",baseline+2).toString());
 try{store.install("messaging",bad);fail("Tampered package accepted");}catch(GeneralSecurityException expected){}
 int dialogRevision=store.load("dialogs").getInt("revision");assertFalse(store.rollbackIfCurrent("dialogs",dialogRevision));assertFalse(store.rollbackIfCurrent("messaging",baseline));assertTrue(store.rollbackIfCurrent("messaging",baseline+1));assertEquals(baseline,store.load("messaging").getInt("revision"));assertFalse(store.install("messaging",envelope));assertEquals(dialogRevision,store.load("dialogs").getInt("revision"));
 }finally{new android.util.AtomicFile(file).delete();}
 }
}
