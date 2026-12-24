package org.surfandroid.app;
import org.json.*;
import org.junit.Test;
import androidx.test.platform.app.InstrumentationRegistry;
import static org.junit.Assert.*;
public class StructuredRuntimeTest {
 private StructuredRuntime runtime()throws Exception{
 try(java.io.InputStream in=InstrumentationRegistry.getInstrumentation().getTargetContext().getAssets().open("adapters/avito-structured.json");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
 byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return new StructuredRuntime(new JSONObject(out.toString("UTF-8")));}
 }
 @Test public void wrappedHistory()throws Exception{
 JSONObject p=new JSONObject("{\"success\":{\"messages\":[{\"id\":\"m1\",\"authorId\":\"a1\",\"body\":{\"text\":{\"text\":\"Test\"}}},{\"id\":\"m2\",\"body\":{\"composite\":{\"chunks\":[{\"text\":{\"text\":\"Appointment\"}}]}}}],\"nextCursor\":\"opaque\",\"hasMore\":true}}");
 JSONObject result=runtime().parse(p,"messages","u2i-test");assertEquals(2,result.getJSONArray("rows").length());assertEquals("Appointment",result.getJSONArray("rows").getJSONObject(1).getString("text"));assertEquals("opaque",result.getString("cursor"));assertTrue(result.getBoolean("has_more"));
 }
 @Test public void unknownAndZero()throws Exception{
 StructuredRuntime r=runtime();assertEquals(0,r.parse(new JSONObject("{\"success\":{\"counters\":[{\"counterType\":\"TOTAL\",\"count\":0}]}}"),"counters",null).getJSONArray("rows").getJSONObject(0).getInt("unread_count"));
 JSONObject d=r.parse(new JSONObject("{\"channels\":[{\"authorId\":\"a2u-test\"},{\"id\":\"u2i-test\"}]}"),"dialogs",null);assertEquals(1,d.getInt("rejected"));assertFalse(d.getJSONArray("rows").getJSONObject(0).has("unread_count"));assertTrue(d.isNull("has_more"));
 try{r.parse(new JSONObject("{\"unrelated\":[]}"),"messages","u2i-test");fail();}catch(JSONException expected){}
 }
}
