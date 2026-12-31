package org.surfandroid.app;
import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class ClientStoreTest {
 private JSONObject booking(String id,String channel,String phone)throws Exception{
 JSONObject contact=new JSONObject().put("name","Test").put("conversation_id",channel);
 if(phone!=null)contact.put("phone",phone);
 return new JSONObject().put("id",id).put("clients",new JSONArray().put(contact));
 }
 @Test public void standaloneDialogLinksToLaterBooking()throws Exception{
 Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account=java.util.UUID.randomUUID().toString();
 String id=ClientStore.observeDialog(c,account,new JSONObject().put("id","u2i-standalone").put("participant_name","Fixture"));
 assertNotNull(id);assertEquals(id,ClientStore.observe(c,account,booking("987","u2i-standalone",null)));
 }
 @Test public void sharedContactAndAccountIsolation()throws Exception{
 Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account=java.util.UUID.randomUUID().toString(),other=java.util.UUID.randomUUID().toString();
 String first=ClientStore.observe(c,account,booking("101","u2i-test",null));
 assertNotNull(first);
 assertEquals(first,ClientStore.observe(c,account,booking("102","u2i-test",null)));
 assertNull(ClientStore.phone(c,account,"102"));
 ClientStore.savePhone(c,account,"101","+79000000001");
 assertEquals("+79000000001",ClientStore.phone(c,account,"102"));
 ClientStore.observe(c,other,booking("102","u2i-test",null));
 assertNull(ClientStore.phone(c,other,"102"));
 try(android.database.sqlite.SQLiteDatabase db=ClientStore.open(c);android.database.Cursor cur=db.rawQuery("SELECT COUNT(*) FROM contact_tasks WHERE account=?",new String[]{account})){
 assertTrue(cur.moveToFirst());assertEquals(0,cur.getInt(0));
 }
 }
}
