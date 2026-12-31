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
 @Test public void singleServiceSuppliesTotal()throws Exception{
 JSONObject item=new JSONObject().put("ordersOrderItemV3",new JSONObject().put("id","103").put("cardUrl","/service/booking/103").put("priceListValues",new JSONArray().put(new JSONObject().put("title","Service").put("price","700"))));
 JSONObject seller=new JSONObject().put("tab",new JSONObject().put("type","seller")).put("list",new JSONArray().put(item));
 JSONObject response=new JSONObject().put("success",new JSONObject().put("tabs",new JSONArray().put(seller)));
 assertEquals("700",BookingParser.parse(response).getJSONArray("rows").getJSONObject(0).getString("total_price"));
 }
 @Test public void continuationMustAddNewBookingIds()throws Exception{
 java.util.Set<String> seen=new java.util.HashSet<>(java.util.Arrays.asList("101","102"));
 assertFalse(BookingCollection.hasNewRows(new JSONArray().put(new JSONObject().put("id","101")),seen));
 assertTrue(BookingCollection.hasNewRows(new JSONArray().put(new JSONObject().put("id","102")).put(new JSONObject().put("id","103")),seen));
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
 @Test public void listPhoneUsesNativeActionAndBookingIdentity(){
 String js=BookingCollection.traversalScript("__surf_catalog_0123456789abcdef0123456789abcdef");
 assertTrue(js.contains("Показать номер"));assertTrue(js.contains("Показать телефон"));
 assertTrue(js.contains("missingPhones"));assertTrue(js.contains("phonePaused"));
 assertTrue(js.contains("/service/booking/"));assertFalse(js.contains("getPhoneNumber"));
 }
 @Test public void traversalUsesVisibleListWithoutSynthesizingRequests(){
 String signal="__surf_catalog_0123456789abcdef0123456789abcdef";
 String js=BookingCollection.traversalScript(signal);
 assertTrue(js.contains("card-cell"));
 assertTrue(js.contains("scrollIntoView"));
 assertTrue(js.contains("no_continuation_observed"));
 assertFalse(js.contains("fetch("));
 assertFalse(js.contains("XMLHttpRequest"));
 try{BookingCollection.traversalScript("bad");fail("Invalid signal accepted");}catch(IllegalArgumentException expected){}
 }
 @Test public void failedOldBookingDoesNotStarveOtherDueTask(){
 Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account=java.util.UUID.randomUUID().toString();
 CollectionScheduler q=new CollectionScheduler(c);
 try{
 q.enqueue(account,"bookings","2026-12-29/2026-12-31");
 CollectionScheduler.Task old=q.next(account,1000L);q.defer(old,61000L);
 q.enqueue(account,"dialogs","");
 CollectionScheduler.Task fresh=q.next(account,62000L);
 assertEquals("dialogs",fresh.kind);
 q.defer(fresh,122000L);
 assertEquals("bookings",q.next(account,62001L).kind);
 q.bookingProgress(old,"partial",1,20,"no_continuation_observed");
 q.defer(old,Long.MAX_VALUE);
 assertNull(q.next(account,62002L));
 q.enqueue(account,"bookings",old.target);
 assertTrue(q.next(account,62003L).revision>old.revision);
 }finally{q.close();}
 }
 @Test public void visibleCardLinkFallbackAndConflict()throws Exception{
 JSONObject contact=new JSONObject().put("type","contacts").put("title","Fixture");
 JSONObject link=new JSONObject().put("type","attributedText").put("text",new JSONObject().put("attributes",new JSONObject().put("name",new JSONObject().put("value",new JSONObject().put("url","https://avito.ru/profile/messenger/channel/u2i-fixture")))));
 JSONObject response=new JSONObject().put("status","ok").put("result",new JSONObject().put("params",new JSONArray().put(contact).put(link)));
 JSONObject row=BookingDetailsParser.parse(response,"101");
 assertEquals("u2i-fixture",DecemberExport.clientChannel(row));
 contact.put("url","/profile/messenger/channel/u2i-other");
 row=BookingDetailsParser.parse(response,"101");
 assertEquals("",DecemberExport.clientChannel(row));
 assertNull(BookingDetailsParser.channelFromUrl("https://example.org/profile/messenger/channel/u2i-fixture"));
 }
 @Test public void savedDateAndLegacyTotalRemainStable()throws Exception{
 JSONObject row=new JSONObject().put("date","31 декабря").put("status","completed").put("booking_date","2026-12-31").put("services",new JSONArray().put(new JSONObject().put("title","Service").put("price","700")).put(new JSONObject().put("title","Итого").put("price","700")));
 assertEquals(LocalDate.of(2026,12,31),DecemberExport.storedDay(row,YearMonth.of(2028,1)));
 DecemberExport.normalizeServices(row);DecemberExport.normalizeServices(row);
 assertEquals(1,row.getJSONArray("services").length());
 assertEquals("700",row.getString("total_price"));
 }
 @Test public void partialTraversalIsNotACompleteCatalog()throws Exception{
 Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
 String account=java.util.UUID.randomUUID().toString();
 CollectionScheduler q=new CollectionScheduler(c);
 try{
 q.enqueue(account,"bookings","");
 CollectionScheduler.Task t=q.next(account);
 q.bookingProgress(t,"partial",1,20,"no_continuation_observed");
 assertFalse(DecemberExport.snapshot(c,account,null,null,YearMonth.of(2026,12)).getBoolean("catalog_complete"));
 q.finishBookings(t,2,40);
 JSONObject complete=DecemberExport.snapshot(c,account,null,null,YearMonth.of(2026,12));
 assertTrue(complete.getBoolean("catalog_complete"));
 assertEquals(2,complete.getJSONArray("booking_progress").getJSONObject(0).getInt("pages"));
 q.enqueue(account,"bookings","");
 assertFalse(DecemberExport.snapshot(c,account,null,null,YearMonth.of(2026,12)).getBoolean("catalog_complete"));
 }finally{q.close();}
 }
 @Test public void nativeTraversalScriptExecutesOnIsolatedWebViewFixture()throws Exception{
 android.app.Instrumentation ins=InstrumentationRegistry.getInstrumentation();
 java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
 String[] result=new String[1];
 String key="__surf_catalog_0123456789abcdef0123456789abcdef";
 String setup="(()=>{const card=document.createElement('div');card.setAttribute('data-marker','card-cell');card.style.cssText='display:block;width:100px;height:40px';document.body.appendChild(card);window["+JSONObject.quote(key)+"]={state:'more',pages:1};card.scrollIntoView=()=>{window["+JSONObject.quote(key)+"]={state:'complete',pages:2}};return true})()";
 try{
 ins.runOnMainSync(()->{
 BrowserSession.localFixture=true;
 assertTrue(BrowserSession.executeScenario(ins.getTargetContext(),BookingCollection.URL,java.util.Arrays.asList(setup,BookingCollection.traversalScript(key)),v->{result[0]=v;done.countDown();}));
 });
 assertTrue(done.await(60,java.util.concurrent.TimeUnit.SECONDS));
 assertNotNull(result[0]);
 assertEquals("complete",new JSONObject(new JSONArray(result[0]).getString(1)).getString("reason"));
 }finally{ins.runOnMainSync(()->{BrowserSession.releaseIfDetached();BrowserSession.localFixture=false;});}
 }
}
