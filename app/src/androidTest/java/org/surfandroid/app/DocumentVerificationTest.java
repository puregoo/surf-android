package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class DocumentVerificationTest {
 @Test public void sessionSurvivesNavigation(){
 try{
 ObservedEvent.scope("A");
 long previous=ObservedEvent.generation();
 assertTrue(ObservedEvent.matchesSession("A",previous));
 ObservedEvent.documentChanged();
 long token=ObservedEvent.generation();
 assertFalse(ObservedEvent.matchesSession("A",previous));
 assertTrue(ObservedEvent.matchesSession("A",token));
 ObservedEvent.applyAccount("A");
 assertTrue(ObservedEvent.matchesSession("A",token));
 ObservedEvent.scope("B");
 assertFalse(ObservedEvent.matchesSession("A",token));
 ObservedEvent.reset();assertNull(ObservedEvent.verifiedAccount());
 }finally{ObservedEvent.reset();DiagnosticLog.clear();}
 }
}
