package org.surfandroid.app;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public class AccountScopeTest {
 @Test public void accountBoundaries()throws Exception{
 JSONObject event=new JSONObject().put("type","message.observed").put("id","m");
 try{
 ObservedEvent.scope("fixture-A");assertTrue(ObservedEvent.changed(event));
 ObservedEvent.documentChanged();assertFalse(ObservedEvent.changed(event));
 ObservedEvent.scope("fixture-B");assertTrue(ObservedEvent.changed(event));
 ObservedEvent.scope(null);assertTrue(ObservedEvent.changed(event));
 ObservedEvent.documentChanged();assertFalse(ObservedEvent.changed(event));
 }finally{ObservedEvent.reset();DiagnosticLog.clear();}
 }
}
