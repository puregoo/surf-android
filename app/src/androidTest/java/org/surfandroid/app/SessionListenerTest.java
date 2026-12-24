package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.ArrayList;
public class SessionListenerTest {
 @Test public void invalidation(){
 ArrayList<String> states=new ArrayList<>();
 ObservedEvent.reset();
 ObservedEvent.setSessionListener((account,generation)->states.add(account==null?"none":account));
 try{
 ObservedEvent.scope("A");long first=ObservedEvent.generation();
 assertEquals("A",states.get(states.size()-1));
 ObservedEvent.documentChanged();assertEquals("none",states.get(states.size()-1));
 ObservedEvent.scope("A");assertFalse(ObservedEvent.matchesSession("A",first));
 ObservedEvent.scope("B");assertEquals("B",states.get(states.size()-1));
 ObservedEvent.reset();assertEquals("none",states.get(states.size()-1));
 }finally{ObservedEvent.setSessionListener(null);ObservedEvent.reset();}
 }
}
