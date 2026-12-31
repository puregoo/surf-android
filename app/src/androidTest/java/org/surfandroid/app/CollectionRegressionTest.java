package org.surfandroid.app;
import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import java.time.*;
import static org.junit.Assert.*;
public class CollectionRegressionTest {
 @Test public void actualRussianDateSeparatorsAndYearBoundary(){
 YearMonth dec=YearMonth.of(2026,12),jan=dec.plusMonths(1);
 String historical="31\u00a0декабря\u00a0в\u00a010:45";
 assertEquals(LocalDate.of(2026,12,31),DecemberExport.bookingDay(historical,DecemberExport.bookingMonth(historical,"completed",dec)));
 assertEquals(dec,DecemberExport.bookingMonth(historical,"completed",jan));
 String future="4\u00a0января\u00a0в\u00a011:45";
 assertEquals(LocalDate.of(2027,1,4),DecemberExport.bookingDay(future,DecemberExport.bookingMonth(future,"confirmed",dec)));
 assertEquals(LocalDate.of(2026,12,29),DecemberExport.bookingDay("29\u202fдекабря в 12:00",dec));
 assertNull(DecemberExport.bookingDay("31 февраля",YearMonth.of(2027,2)));
 }
 @Test public void failedDialogDoesNotStarveBookingOrLoseNewRevision(){
 Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account=java.util.UUID.randomUUID().toString();
 CollectionScheduler q=new CollectionScheduler(c);
 try{
 q.enqueue(account,"dialogs","");
 CollectionScheduler.Task dialog=q.next(account,1000L);assertEquals("dialogs",dialog.kind);
 q.defer(dialog,61000L);
 q.enqueue(account,"bookings","");
 q.enqueue(account,"bookings","2026-12-29/2026-12-31");
 CollectionScheduler.Task explicit=q.next(account,1001L);
 assertEquals("2026-12-29/2026-12-31",explicit.target);
 q.defer(explicit,61001L);
 CollectionScheduler.Task general=q.next(account,1002L);assertEquals("bookings",general.kind);assertEquals("",general.target);
 q.complete(general);
 assertNull(q.next(account,1003L));assertNotNull(q.pendingDialogs(account));
 q.enqueue(account,"bookings",explicit.target);
 CollectionScheduler.Task revised=q.next(account,1004L);
 assertTrue(revised.revision>explicit.revision);
 q.complete(explicit);assertNotNull(q.next(account,1005L));
 q.complete(revised);q.complete(dialog);assertNull(q.next(account,62000L));
 }finally{q.close();}
 }
 @Test public void sellerCatalogIsDifferentFromUnknownResponse()throws Exception{
 JSONObject seller=new JSONObject().put("tab",new JSONObject().put("type","seller")).put("list",new JSONArray());
 JSONObject response=new JSONObject().put("success",new JSONObject().put("tabs",new JSONArray().put(seller)));
 JSONObject parsed=BookingParser.parse(response);
 assertEquals(0,parsed.getJSONArray("rows").length());assertEquals(0,parsed.getInt("rejected"));
 seller.put("tab",new JSONObject().put("type","buyer"));
 try{BookingParser.parse(response);fail("Unknown catalog must not complete a collection");}catch(JSONException expected){}
 }
 @Test public void repeatedBookingIsNotARejectedPage()throws Exception{
 JSONObject item=new JSONObject().put("ordersOrderItemV3",new JSONObject().put("id","101").put("cardUrl","/service/booking/101").put("date","31 декабря").put("status","completed"));
 JSONObject seller=new JSONObject().put("tab",new JSONObject().put("type","seller")).put("list",new JSONArray().put(item).put(item));
 JSONObject response=new JSONObject().put("success",new JSONObject().put("tabs",new JSONArray().put(seller)));
 JSONObject result=BookingParser.parse(response);
 assertEquals(1,result.getJSONArray("rows").length());assertEquals(0,result.getInt("rejected"));
 }
 @Test public void totalsAreNotServiceItems()throws Exception{
 JSONObject item=new JSONObject().put("ordersOrderItemV3",new JSONObject().put("id","102").put("cardUrl","/service/booking/102").put("priceListValues",new JSONArray().put(new JSONObject().put("title","Service A").put("price","700")).put(new JSONObject().put("title","Service B").put("price","150")).put(new JSONObject().put("title","Итого").put("price","850"))));
 JSONObject seller=new JSONObject().put("tab",new JSONObject().put("type","seller")).put("list",new JSONArray().put(item));
 JSONObject response=new JSONObject().put("success",new JSONObject().put("tabs",new JSONArray().put(seller)));
 JSONObject row=BookingParser.parse(response).getJSONArray("rows").getJSONObject(0);
 assertEquals(2,row.getJSONArray("services").length());
 assertEquals("850",row.getString("total_price"));
 assertEquals(3,row.getJSONArray("priceListValues").length());
 }
 @Test public void paginationPreservesCursorAndUsesPost(){
 String link="/api/2/serviceBooking/orders?page=inactive+1798429500";
 String js=BookingCollection.pageScript(link);
 assertTrue(js.contains(org.json.JSONObject.quote(link)));
 assertTrue(js.contains("method:'POST'"));
 assertTrue(js.contains("redirect:'error'"));
 try{BookingCollection.pageScript("https://example.org/api/2/serviceBooking/orders?page=1");fail("External URL accepted");}catch(IllegalArgumentException expected){}
 }
}
