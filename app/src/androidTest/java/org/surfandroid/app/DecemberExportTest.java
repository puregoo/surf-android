package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.time.YearMonth;
public class DecemberExportTest {
 @Test public void yearBoundary(){
 YearMonth dec=YearMonth.of(2026,12),jan=YearMonth.of(2027,1);
 assertEquals(dec,DecemberExport.bookingMonth("25 декабря в 20:00","completed",dec));
 assertEquals(dec,DecemberExport.bookingMonth("25 декабря в 20:00","completed",jan));
 assertEquals(jan,DecemberExport.bookingMonth("1 января в 10:00","completed",jan));
 assertEquals(YearMonth.of(2026,11),DecemberExport.bookingMonth("30 ноября","canceled",jan));
 assertEquals(YearMonth.of(2025,12),DecemberExport.bookingMonth("25 декабря 2025","completed",jan));
 assertNull(DecemberExport.bookingMonth("25 декабря","confirmed",jan));
 assertNull(DecemberExport.bookingMonth("неизвестно","completed",jan));
 }
}
