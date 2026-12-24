package org.surfandroid.app;
import android.content.Context;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public class EventOutboxTest {
 @Test public void persistenceAndIsolation()throws Exception{
 Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 c.deleteDatabase("surf-outbox.db");
 try{
 long seq;
 try(EventOutbox box=new EventOutbox(c)){
 seq=box.enqueue("A","key",new JSONObject().put("text","fixture"));
 assertTrue(seq>0);assertEquals(-1L,box.enqueue("A","key",new JSONObject()));
 assertFalse(box.acknowledge("B",seq,"key"));assertEquals(0,box.pending("B",10).length());
 assertTrue(box.retry("A",seq,"key",System.currentTimeMillis()));assertEquals(0,box.pending("A",10).length());
 }
 try(EventOutbox box=new EventOutbox(c)){
 assertEquals(0,box.pending("A",10).length());assertTrue(box.acknowledge("A",seq,"key"));
 assertEquals(-1L,box.enqueue("A","key",new JSONObject()));assertTrue(box.enqueue("B","key",new JSONObject())>0);
 }
 }finally{c.deleteDatabase("surf-outbox.db");}
 }
}
