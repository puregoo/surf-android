package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;
public class EventRevisionTest {
 @Test public void revisionsSurviveRestart()throws Exception{
 android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 String name="fixture-"+java.util.UUID.randomUUID()+".db";
 JSONObject a=new JSONObject().put("status","A"),b=new JSONObject().put("status","B");
 try{
 try(EventOutbox box=new EventOutbox(c,name)){assertTrue(box.observe("accountA","entity","A",a)>0);assertEquals(-1,box.observe("accountA","entity","A",a));assertTrue(box.observe("accountA","entity","B",b)>0);}
 try(EventOutbox box=new EventOutbox(c,name)){assertTrue(box.observe("accountA","entity","A",a)>0);assertTrue(box.observe("accountB","entity","A",a)>0);JSONArray rows=box.pending("accountA",100);assertEquals(3,rows.length());for(int i=0;i<3;i++)assertEquals(i+1,rows.getJSONObject(i).getJSONObject("payload").getLong("observation_revision"));assertEquals(1,box.pending("accountB",100).length());}
 }finally{c.deleteDatabase(name);}
 }
}
