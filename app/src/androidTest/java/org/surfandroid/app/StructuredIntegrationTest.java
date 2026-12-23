package org.surfandroid.app;
import org.json.*;
import org.junit.Test;
import androidx.test.platform.app.InstrumentationRegistry;
import static org.junit.Assert.*;
public class StructuredIntegrationTest {
 private android.content.Context context(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
 private String page(String cursor)throws Exception{return new JSONObject().put("messages",new JSONArray().put(new JSONObject().put("id","m1"))).put("hasMore",true).put("nextCursor",cursor).toString();}
 @Test public void paginationAndAccountBoundary()throws Exception{
 try{ObservedEvent.scope("A");StructuredPageSession s=new StructuredPageSession(context(),"A","messages","u2i-test");
 assertEquals("c1",s.accept(page("c1")));assertNull(s.accept(page("c1")));
 StructuredPageSession stale=new StructuredPageSession(context(),"A","messages","u2i-test");ObservedEvent.documentChanged();
 try{stale.accept(page("c2"));fail();}catch(JSONException expected){}
 StructuredPageSession other=new StructuredPageSession(context(),"A","messages","u2i-test");ObservedEvent.scope("B");
 try{other.accept(page("c2"));fail();}catch(JSONException expected){}
 }finally{ObservedEvent.reset();DiagnosticLog.clear();}
 }
 @Test public void canonicalDedup()throws Exception{
 try{ObservedEvent.scope("A");assertTrue(ObservedEvent.changed(new JSONObject("{\"id\":\"m\",\"text\":\"x\"}")));assertFalse(ObservedEvent.changed(new JSONObject("{\"text\":\"x\",\"id\":\"m\"}")));ObservedEvent.scope("B");assertTrue(ObservedEvent.changed(new JSONObject("{\"id\":\"m\",\"text\":\"x\"}")));}finally{ObservedEvent.reset();}
 }
 @Test public void signedStructured()throws Exception{
 java.io.File file=new java.io.File(context().getFilesDir(),"adapter-structured.json");file.delete();
 java.security.KeyPairGenerator gen=java.security.KeyPairGenerator.getInstance("RSA");gen.initialize(2048);java.security.KeyPair pair=gen.generateKeyPair();
 AdapterStore store=new AdapterStore(context(),pair.getPublic());
 try{JSONObject p=store.load("structured");int rev=p.getInt("revision")+1;p.put("revision",rev);String raw=p.toString();
 java.security.Signature sig=java.security.Signature.getInstance("SHA256withRSA");sig.initSign(pair.getPrivate());sig.update(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
 JSONObject envelope=new JSONObject().put("payload",raw).put("signature",android.util.Base64.encodeToString(sig.sign(),android.util.Base64.NO_WRAP));
 assertTrue(store.install("structured",envelope));assertEquals(rev,store.load("structured").getInt("revision"));assertFalse(store.install("structured",envelope));
 assertTrue(store.rollbackIfCurrent("structured",rev));assertFalse(store.install("structured",envelope));
 }finally{file.delete();}
 }
}
