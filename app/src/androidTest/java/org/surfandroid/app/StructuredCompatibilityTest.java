package org.surfandroid.app;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class StructuredCompatibilityTest {
 @Test public void numericIdsAndNextCursor()throws Exception{
 android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 StructuredRuntime runtime=new StructuredRuntime(AdapterRuntime.load(c,"structured"));
 JSONObject payload=new JSONObject("{\"messages\":[{\"id\":123,\"authorId\":456,\"text\":\"test\"}],\"cursor\":\"current\",\"pagination\":{\"next_cursor\":\"next\"}}");
 JSONObject result=runtime.parse(payload,"messages","u2i-test");
 JSONObject row=result.getJSONArray("rows").getJSONObject(0);
 assertEquals("123",row.getString("id"));assertEquals("456",row.getString("sender_id"));assertEquals("next",result.getString("cursor"));
 assertTrue(result.isNull("has_more"));
 payload.remove("pagination");assertTrue(runtime.parse(payload,"messages","u2i-test").isNull("cursor"));
 }
}
