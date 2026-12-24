package org.surfandroid.app;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.json.*;
import static org.junit.Assert.*;
public class AdapterRuntimeTest {
 @Test public void bundledPackages()throws Exception{
 android.content.Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 JSONObject m=AdapterRuntime.load(c,"messaging"),a=AdapterRuntime.load(c,"appointments");
 assertTrue(m.getInt("revision")>=1);assertFalse(a.has("services"));assertEquals("booking-calendar-mfe-mobiletransactionsapp [data-marker=\"card-cell\"]",a.getJSONArray("selectors").getString(0));
 m.put("schema_version",2);reject(m,"messaging");
 m.put("schema_version",1);reject(m,"appointments");
 m.getJSONObject("fields").remove("id");reject(m,"messaging");
 }
 private void reject(JSONObject p,String module)throws Exception{
 try{AdapterRuntime.parse(p.toString(),module);fail("Invalid package accepted");}catch(JSONException expected){}
 }
}
