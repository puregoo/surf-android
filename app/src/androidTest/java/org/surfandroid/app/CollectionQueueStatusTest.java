package org.surfandroid.app;
import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
public class CollectionQueueStatusTest {
 @Test public void distinguishesQueuedPartialAndComplete(){
 Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account=java.util.UUID.randomUUID().toString();
 CollectionScheduler q=new CollectionScheduler(c);
 try{
 assertTrue(CollectionQueueStatus.read(c,account).startsWith("Сбор ещё не подтверждён"));
 q.enqueue(account,"bookings","");
 CollectionScheduler.Task task=q.next(account);
 assertNotNull(task);
 assertTrue(CollectionQueueStatus.read(c,account).startsWith("Сбор продолжается"));
 q.bookingProgress(task,"partial",0,0,"initial_not_observed");
 assertTrue(CollectionQueueStatus.read(c,account).startsWith("Сбор неполный"));
 q.finishBookings(task,1,0);
 assertTrue(CollectionQueueStatus.read(c,account).startsWith("Сбор завершён. Экспорт готов"));
 }finally{q.close();}
 }
}
