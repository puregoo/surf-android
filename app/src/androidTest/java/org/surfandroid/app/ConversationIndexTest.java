package org.surfandroid.app;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class ConversationIndexTest {
 @Test public void linksAndUnread()throws Exception{
 ConversationIndex index=new ConversationIndex();
 JSONObject d=new JSONObject().put("type","dialog.observed").put("conversation_id","c").put("listing_id","l").put("unread_count",3);
 assertNull(index.observe(d));assertNull(index.observe(d));
 JSONObject msg=new JSONObject().put("type","message.observed").put("conversation_id","c");
 assertNull(index.observe(msg));assertEquals("l",msg.getString("listing_id"));
 JSONObject change=index.observe(d.put("unread_count",5));assertEquals(2,change.getInt("delta"));
 d.remove("unread_count");assertNull(index.observe(d));
 assertEquals(-5,index.observe(d.put("unread_count",0)).getInt("delta"));
 index.observe(d.put("listing_id","other"));
 JSONObject unknown=new JSONObject().put("conversation_id","c");index.observe(unknown);assertFalse(unknown.has("listing_id"));
 index.clear();assertNull(index.observe(d));
 }
}
