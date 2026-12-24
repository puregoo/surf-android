package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class DocumentVerificationTest {
 @Test public void freshVerificationRequired(){
 try{
 ObservedEvent.scope("A");
 assertTrue(ObservedEvent.matchesSession("A",ObservedEvent.generation()));
 ObservedEvent.documentChanged();
 long token=ObservedEvent.generation();
 assertFalse(ObservedEvent.matchesSession("A",token));
 ObservedEvent.applyAccount("A");
 assertTrue(ObservedEvent.matchesSession("A",token));
 ObservedEvent.scope("B");
 assertFalse(ObservedEvent.matchesSession("A",token));
 }finally{ObservedEvent.reset();DiagnosticLog.clear();}
 }
}
