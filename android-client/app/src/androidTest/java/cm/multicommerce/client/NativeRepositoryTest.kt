package cm.multicommerce.client
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class NativeRepositoryTest {
 private lateinit var ctx: Context
 private lateinit var repo: LocalCommerce
 private lateinit var name: String
 private val actor=LocalActor("test-owner","TEST","test-device","test-store",localPermissions)
 @Before fun setup() {
  ctx=ApplicationProvider.getApplicationContext();name="test-${newId()}.db";repo=LocalCommerce(ctx,actor,name)
  repo.addProduct("p","p","Article de test","unité",1000)
  repo.addSupply("s","s","lot","p","Fournisseur test","F-TEST","10","pièces",10000,null)
  repo.receive("r","s",10000,10000,0,0,"Réception test")
 }
 @After fun cleanup() { repo.close();TestDatabaseFiles.delete(ctx,name) }
 private fun lines(q: Long=1000)=listOf(CartLine("s","Article de test","unité",q,1000))
 private fun openCashForTest()=repo.openCash("open",5000)
 private fun sell()=repo.sale("sale",lines(),listOf("CASH" to 1000L))
 private fun fails(code: String,work: ()->Unit) { val e=runCatching(work).exceptionOrNull();assertNotNull(e);assertTrue(e!!.message.orEmpty().contains(code)) }
 @Test fun requiresCash() { fails("CASH_SESSION_REQUIRED"){sell()};assertEquals(10000L,repo.snapshot().stock.single().available) }
 @Test fun saleIsAtomic() { openCashForTest();sell();val s=repo.snapshot();assertEquals(9000L,s.stock.single().available);assertEquals(1,s.invoices.size);assertEquals(6000L,s.expected!!.getLong("CASH")) }
 @Test fun replayIsIdempotent() { openCashForTest();val first=sell();assertEquals(first.toString(),sell().toString());assertEquals(1,repo.snapshot().invoices.size) }
 @Test fun rollbackAfterStock() {
   openCashForTest()
   // T7: the failure is injected from the test side — a trigger aborts the
   // invoice insert, which happens after the stock movements inside the sale
   // transaction. (sale() no longer carries a production failure hook.)
   repo.close()
   TestDatabaseFiles.installTrigger(ctx,name,"CREATE TRIGGER test_fail_after_stock BEFORE INSERT ON invoices BEGIN SELECT RAISE(ABORT,'TEST_FAILURE_AFTER_STOCK'); END")
   repo=LocalCommerce(ctx,actor,name)
   try { fails("TEST_FAILURE_AFTER_STOCK"){repo.sale("sale",lines(),listOf("CASH" to 1000L))} }
   finally { repo.close();TestDatabaseFiles.dropTrigger(ctx,name,"test_fail_after_stock");repo=LocalCommerce(ctx,actor,name) }
   val s=repo.snapshot();assertEquals(10000L,s.stock.single().available);assertEquals(0,s.invoices.size);assertEquals(5000L,s.expected!!.getLong("CASH"))
 }
 @Test fun repositorySurvivesCloseAndReuse() {
   openCashForTest();repo.close()
   // T7: the same instance must reopen its encrypted database after close()
   // (the helper is rebuilt and the sealed key re-read from the vault);
   // previously the wiped secret made every later access fail as a fake
   // database corruption.
   val s=repo.snapshot();assertEquals(10000L,s.stock.single().available);assertNotNull(s.cash)
 }
 @Test fun draftSurvivesReopen() { repo.saveDraft("draft",lines());repo.close();repo=LocalCommerce(ctx,actor,name);assertEquals("draft",repo.snapshot().draft!!.getString("id"));assertEquals(10000L,repo.snapshot().stock.single().available) }
 @Test fun consumesDraftOnCommit() { openCashForTest();repo.saveDraft("sale",lines());sell();assertNull(repo.snapshot().draft) }
 @Test fun closurePreservesDifference() { val id=openCashForTest().getString("session");val r=repo.closeCash("close",id,4900,0,0,"Écart test");assertEquals(-100L,r.getJSONObject("differences").getLong("CASH"));assertNull(repo.snapshot().cash) }
 @Test fun cannotCloseMismatchWithoutReason() { val id=openCashForTest().getString("session");fails("INVALID_TEXT"){repo.closeCash("close",id,4900,0,0,"")};assertNotNull(repo.snapshot().cash) }
 @Test fun replayAfterClosure() { val id=openCashForTest().getString("session");val sale=sell();repo.closeCash("close",id,6000,0,0,"");assertEquals(sale.toString(),sell().toString()) }
 @Test fun deniesMissingPermission() { LocalCommerce(ctx,actor.copy(permissions=emptySet()),name).use { other -> fails("PERMISSION_DENIED"){other.openCash("other",0)} } }

 @Test fun saleReplaySurvivesReopen() {
   openCashForTest();val first=sell().toString();repo.close();repo=LocalCommerce(ctx,actor,name)
   assertEquals(first,sell().toString());assertEquals(1,repo.snapshot().invoices.size)
   assertEquals(9000L,repo.snapshot().stock.single().available)
 }
 @Test fun failedSalePreservesDraft() {
   openCashForTest();repo.saveDraft("sale",lines())
   // T7: same test-side trigger injection as rollbackAfterStock.
   repo.close()
   TestDatabaseFiles.installTrigger(ctx,name,"CREATE TRIGGER test_fail_after_stock BEFORE INSERT ON invoices BEGIN SELECT RAISE(ABORT,'TEST_FAILURE_AFTER_STOCK'); END")
   repo=LocalCommerce(ctx,actor,name)
   try { fails("TEST_FAILURE_AFTER_STOCK") { repo.sale("sale",lines(),listOf("CASH" to 1000L)) } }
   finally { repo.close();TestDatabaseFiles.dropTrigger(ctx,name,"test_fail_after_stock");repo=LocalCommerce(ctx,actor,name) }
   assertEquals("sale",repo.snapshot().draft!!.getString("id"));assertEquals(10000L,repo.snapshot().stock.single().available)
 }
 @Test fun invalidDraftDoesNotReplaceValidDraft() {
   repo.saveDraft("valid",lines())
   fails("INVALID_INTEGER") { repo.saveDraft("invalid",listOf(CartLine("s","Produit","pièce",-1,500))) }
   assertEquals("valid",repo.snapshot().draft!!.getString("id"))
 }
 @Test fun clearingDraftDoesNotChangeStock() {
   repo.saveDraft("draft",lines());repo.saveDraft("draft",emptyList())
   assertNull(repo.snapshot().draft);assertEquals(10000L,repo.snapshot().stock.single().available)
 }
 @Test fun draftIsIsolatedByActor() {
   repo.saveDraft("draft",lines())
   LocalCommerce(ctx,actor.copy(id="other"),name).use { other -> assertNull(other.snapshot().draft) }
   assertNotNull(repo.snapshot().draft)
 }
 @Test fun draftIsIsolatedByStore() {
   repo.saveDraft("draft",lines())
   LocalCommerce(ctx,actor.copy(store="other-store"),name).use { other -> assertNull(other.snapshot().draft) }
   assertNotNull(repo.snapshot().draft)
 }
 @Test fun resolvesPendingWithoutNewReceipt() {
   repo.addSupply("sp","sp","lot","p","F","FAC-P","5","pieces",5000,null)
   repo.receive("rp","sp",5000,0,0,5000,"Controle")
   repo.resolvePending("dp","sp",3000,1000,"Decision")
   val item=repo.snapshot().stock.first { it.id=="sp" }
   assertEquals(3000L,item.available);assertEquals(1000L,item.pending)
 }
 @Test fun pendingDecisionReplayDoesNotDuplicateStock() {
   repo.addSupply("sp","sp","lot","p","F","FAC-P","5","pieces",5000,null)
   repo.receive("rp","sp",5000,0,0,5000,"Controle")
   val first=repo.resolvePending("dp","sp",3000,1000,"Decision")
   assertEquals(first.toString(),repo.resolvePending("dp","sp",3000,1000,"Decision").toString())
   assertEquals(3000L,repo.snapshot().stock.first { it.id=="sp" }.available)
 }
 @Test fun pendingDecisionCannotExceedBalance() {
   repo.addSupply("sp","sp","lot","p","F","FAC-P","5","pieces",5000,null)
   repo.receive("rp","sp",5000,0,0,5000,"Controle")
   fails("PENDING_QUANTITY_EXCEEDED"){repo.resolvePending("dp","sp",6000,0,"Decision")}
   assertEquals(5000L,repo.snapshot().stock.first { it.id=="sp" }.pending)
 }
 @Test fun countAdjustsOnlyAvailableStock() {
   val result=repo.countStock("count","s",10000,7000,"Comptage")
   assertEquals(-3000L,result.getLong("difference"))
   assertEquals(7000L,repo.snapshot().stock.single().available)
   assertEquals(result.toString(),repo.countStock("count","s",10000,7000,"Comptage").toString())
 }
 @Test fun staleCountIsRejected() {
   repo.countStock("first","s",10000,9000,"Premier comptage")
   fails("STOCK_CHANGED_RECOUNT_REQUIRED"){repo.countStock("stale","s",10000,7000,"Comptage ancien")}
   assertEquals(9000L,repo.snapshot().stock.single().available)
 }
 @Test fun stockHistoryReturnsCommittedMovement() {
   val history=repo.stockHistory("s")
   assertEquals(10000L,history.getLong("available"))
   assertEquals(1,history.getJSONArray("entries").length())
   assertEquals(10000L,history.getJSONArray("entries").getJSONObject(0).getLong("balance"))
 }
 @Test fun historyPaginationIsBounded() {
   repo.countStock("count","s",10000,9000,"Comptage")
   val first=repo.stockHistory("s",limit=1)
   assertTrue(first.getLong("next")>0)
   val second=repo.stockHistory("s",before=first.getLong("next"),limit=1)
   assertEquals(10000L,second.getJSONArray("entries").getJSONObject(0).getLong("qty"))
   assertEquals(0L,second.getLong("next"))
 }
 @Test fun activityIncludesPayments() {
   openCashForTest();sell()
   val report=repo.activityReport()
   assertEquals(1L,report.getLong("salesCount"));assertEquals(1000L,report.getLong("salesTotal"))
   assertEquals(1000L,report.getJSONArray("payments").getJSONObject(0).getLong("amount"))
 }
 @Test fun activityRejectsReversedDates() {
   fails("INVALID_DATE_RANGE"){repo.activityReport("2026-11-21","2026-11-20")}
 }
 @Test fun historyRequiresAuditPermission() {
   LocalCommerce(ctx,actor.copy(permissions=actor.permissions-"audit.read"),name).use { other ->
     fails("PERMISSION_DENIED"){other.stockHistory("s")}
   }
 }
 @Test fun quarantineExcludesStockAndReplaysSafely() {
   val first=repo.quarantineStock("hold","s",3000,false,"Controle")
   assertEquals(7000L,repo.snapshot().stock.single().available)
   assertEquals(3000L,repo.snapshot().stock.single().quarantine)
   assertEquals(first.toString(),repo.quarantineStock("hold","s",3000,false,"Controle").toString())
 }
 @Test fun quarantineCanBeReleasedPartially() {
   repo.quarantineStock("hold","s",3000,false,"Controle")
   repo.quarantineStock("release","s",1000,true,"Controle termine")
   assertEquals(8000L,repo.snapshot().stock.single().available)
   assertEquals(2000L,repo.snapshot().stock.single().quarantine)
 }
 @Test fun quarantineReleaseRequiresDedicatedPermission() {
   repo.quarantineStock("hold","s",3000,false,"Controle")
   LocalCommerce(ctx,actor.copy(permissions=actor.permissions-"stock.release"),name).use { other ->
     fails("PERMISSION_DENIED"){other.quarantineStock("release","s",1000,true,"Controle termine")}
   }
 }
 @Test fun quarantineSurvivesReopen() {
   repo.quarantineStock("hold","s",3000,false,"Controle")
   repo.close();repo=LocalCommerce(ctx,actor,name)
   assertEquals(3000L,repo.snapshot().stock.single().quarantine)
 }
 @Test fun inventoryDraftSurvivesReopen() {
   repo.startInventory("is","i","Inventaire",listOf("s"))
   repo.saveInventoryLine("il","i",0,"s",7000,"Compte")
   repo.close();repo=LocalCommerce(ctx,actor,name)
   assertEquals(7000L,repo.inventory("i").getJSONArray("lines").getJSONObject(0).getLong("counted"))
   assertEquals(10000L,repo.snapshot().stock.single().available)
 }
 @Test fun inventoryValidationIsIdempotent() {
   repo.startInventory("is","i","Inventaire",listOf("s"))
   repo.saveInventoryLine("il","i",0,"s",7000,"Compte")
   val first=repo.finishInventory("iv","i",1,false,"Cloture")
   assertEquals(first.toString(),repo.finishInventory("iv","i",1,false,"Cloture").toString())
   assertEquals(7000L,repo.snapshot().stock.single().available)
 }
 @Test fun inventoryDetectsRoundTripMovements() {
   repo.startInventory("is","i","Inventaire",listOf("s"))
   repo.saveInventoryLine("il","i",0,"s",7000,"Compte")
   repo.quarantineStock("hold","s",1000,false,"Controle")
   repo.quarantineStock("release","s",1000,true,"Controle termine")
   fails("INVENTORY_STOCK_CHANGED"){repo.finishInventory("iv","i",1,false,"Cloture")}
   assertEquals(10000L,repo.snapshot().stock.single().available)
 }
 @Test fun inventoryRefreshClearsCount() {
   repo.startInventory("is","i","Inventaire",listOf("s"))
   repo.saveInventoryLine("il","i",0,"s",7000,"Compte")
   repo.refreshInventoryLine("ir","i",1,"s")
   assertTrue(repo.inventory("i").getJSONArray("lines").getJSONObject(0).isNull("counted"))
   fails("INVENTORY_INCOMPLETE"){repo.finishInventory("iv","i",2,false,"Cloture")}
 }
 @Test fun inventoryCancelDoesNotAdjust() {
   repo.startInventory("is","i","Inventaire",listOf("s"))
   repo.finishInventory("ic","i",0,true,"Annule")
   assertEquals(10000L,repo.snapshot().stock.single().available)
   fails("INVENTORY_CLOSED"){repo.saveInventoryLine("il","i",1,"s",7000,"Compte")}
 }
 @Test fun inventoryOwnerScopeIsEnforced() {
   repo.startInventory("is","i","Inventaire",listOf("s"))
   LocalCommerce(ctx,actor.copy(id="other-owner"),name).use { other ->
     fails("INVENTORY_UNKNOWN_OR_FORBIDDEN"){other.inventory("i")}
   }
 }
 @Test fun inventoryReviewShowsMissingAndReady() {
   repo.startInventory("is","i","Inventaire",listOf("s"))
   assertEquals(1,repo.inventory("i").getJSONObject("review").getInt("missing"))
   repo.saveInventoryLine("il","i",0,"s",7000,"Compte")
   val review=repo.inventory("i").getJSONObject("review")
   assertTrue(review.getBoolean("ready"));assertEquals(1,review.getInt("changed"))
 }
 @Test fun inventoryReviewIdentifiesConflictingLine() {
   repo.startInventory("is","i","Inventaire",listOf("s"))
   repo.saveInventoryLine("il","i",0,"s",7000,"Compte")
   repo.quarantineStock("hold","s",1000,false,"Controle")
   val inv=repo.inventory("i")
   assertFalse(inv.getJSONObject("review").getBoolean("ready"))
   assertTrue(inv.getJSONArray("lines").getJSONObject(0).getBoolean("stockChanged"))
 }
 @Test fun invoiceBrowseReturnsOriginalAndLiveBalance() {
   openCashForTest();sell()
   val result=repo.browseInvoices(status="PAID")
   val entry=result.getJSONArray("entries").getJSONObject(0)
   assertEquals(1000L,entry.getLong("paid"));assertEquals(0L,entry.getLong("due"))
   assertEquals(1000L,entry.getJSONObject("invoice").getLong("total"))
 }
 @Test fun invoiceBrowseRejectsInvalidPageAndDates() {
   fails("INVALID_PAGE"){repo.browseInvoices(limit=0)}
   fails("INVALID_DATE_RANGE"){repo.browseInvoices(start="2026-11-21",end="2026-11-20")}
 }
 @Test fun auditBrowseRequiresPermission() {
   LocalCommerce(ctx,actor.copy(permissions=actor.permissions-"audit.read"),name).use { other ->
     fails("PERMISSION_DENIED"){other.browseAudit()}
   }
 }
 @Test fun invoiceBrowseSearchIsLiteral() {
   openCashForTest();sell()
   assertEquals(0,repo.browseInvoices(query="' OR 1=1 --").getJSONArray("entries").length())
   assertEquals(0,repo.browseInvoices(query="%").getJSONArray("entries").length())
 }
}
