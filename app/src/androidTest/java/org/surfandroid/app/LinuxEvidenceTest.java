package org.surfandroid.app;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public class LinuxEvidenceTest {
 @Test public void documentedMarkersAreBundled() throws Exception {
 JSONObject p=AdapterRuntime.load(InstrumentationRegistry.getInstrumentation().getTargetContext(),"messaging");
 assertEquals("[data-marker='message']",p.getJSONArray("selectors").getString(0));
 assertEquals("[data-marker='messageText']",p.getJSONObject("fields").getJSONArray("text").getJSONObject(0).getString("selector"));
 assertEquals("[data-marker='messageChunk']",p.getJSONObject("fields").getJSONArray("text").getJSONObject(1).getString("selector"));
 }
}
