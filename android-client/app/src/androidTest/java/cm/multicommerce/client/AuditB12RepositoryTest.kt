package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.LocalDate

/** Supplied for Android/SQLCipher execution. Not claimed executed in the delivery. */
@RunWith(AndroidJUnit4::class)
class AuditB12RepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: LocalCommerce
    private lateinit var name: String
    private val actor=LocalActor("b12-owner","OWNER","TEST-B12","BPR",AccessPolicy.permissions)
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext();name="audit-b12-${newId()}.db"
        repo=LocalCommerce(context,actor,name)
        repo.addProduct("p","p","Article","piece",1000)
        repo.addSupply("s","s","lot","p","Fournisseur","F","20","piece",20000,null)
        repo.receive("r","s",20000,20000,0,0,"Réception")
        repo.openCash("open",5000)
        repo.recordFunding("initial-b34","INITIAL","CASH",5000,"Capital test")
        repo.saveSupplier("supplier","supplier","Fournisseur",null,null,null,"Création",country="Cameroun",currency="XAF")
    }
    @After fun cleanup(){repo.close();TestDatabaseFiles.delete(context,name)}
    private fun quote()=FxQuote("XAF","XAF","1",LocalDate.now().toString(),"manual")
    private fun purchase(op: String="purchase",paid: String="100",method: String="CASH")=repo.saveSupplyJourney(op,"order:$op",true,"supplier","F-B12",
        listOf(SupplyJourneyInput("line:$op","lot:$op","p",listOf(PurchaseNativeInput("1","unit:p")),"100",null,ReceiptInput(1000,1000,0,0),"Réception",emptyList())),
        quote(),LocalDate.now().toString(),null,paid,method,"Achat B12")
    private fun draft(direct: Boolean=true)=SupplyJourneyState(direct).apply {
        supplier="supplier";currency="XAF";paid="25";note="Brouillon de test";selectedLot="lot";returnPage=17
        lines[0].product="p";lines[0].amount="100";lines[0].parts[0].quantity="1";lines[0].parts[0].packaging="unit:p"
    }
    @Test fun paidPurchaseUpdatesFundingNotCash(){purchase();assertEquals(4900L,repo.fundingView().getJSONObject("balances").getLong("CASH"));assertEquals(5000L,repo.snapshot().expected!!.getLong("CASH"))}
    @Test fun purchaseReplayDoesNotPayTwice(){val a=purchase();val b=purchase();assertEquals(a.toString(),b.toString());assertEquals(4900L,repo.fundingView().getJSONObject("balances").getLong("CASH"))}
    @Test fun unpaidPurchaseDoesNotMoveCash(){purchase(paid="0");assertEquals(5000L,repo.snapshot().expected!!.getLong("CASH"))}
    @Test fun advanceAllowedWithoutDebt(){repo.supplierAccountMove("advance","advance","supplier","PAYMENT",100,"A","CASH","Avance");assertEquals(4900L,repo.fundingView().getJSONObject("balances").getLong("CASH"));assertEquals(-100L,repo.commercialView().catalogRows("suppliers").single {it.getString("id")=="supplier"}.getLong("balance"))}
    @Test fun draftRoundTripPreservesIdentityAndLines(){val d=draft();val restored=SupplyJourneyState.restore(d.payload());assertEquals(d.payload(),restored.payload());assertNull(restored.quote)}
    @Test fun draftSurvivesRepositoryReopen(){val d=draft();assertTrue(repo.saveSupplyDraft("DIRECT",d.operation,d.payload()));repo.close();repo=LocalCommerce(context,actor,name);assertEquals(d.operation,repo.catalogView().catalogRows("supplyDrafts").single().getString("operation"))}
    @Test fun discardedDraftCannotResurrect(){val d=draft();repo.saveSupplyDraft("DIRECT",d.operation,d.payload());repo.discardSupplyDraft("DIRECT",d.operation);assertFalse(repo.saveSupplyDraft("DIRECT",d.operation,d.payload()));assertTrue(repo.catalogView().catalogRows("supplyDrafts").isEmpty())}
    @Test fun draftSaveDoesNotChangeCash(){val d=draft();repo.saveSupplyDraft("DIRECT",d.operation,d.payload());assertEquals(5000L,repo.snapshot().expected!!.getLong("CASH"))}
    @Test fun draftActorIsolation(){val d=draft();repo.saveSupplyDraft("DIRECT",d.operation,d.payload());val other=LocalCommerce(context,actor.copy(id="other"),name);try {assertTrue(other.catalogView().catalogRows("supplyDrafts").isEmpty())}finally {other.close()}}
    @Test fun supplierWorkspaceLoadsBothViews(){val result=CommerceQuery.SupplierWorkspace.execute(repo);assertTrue(result.first.catalogRows("suppliers").isNotEmpty());assertNotNull(result.second)}
    @Test fun invoiceCurrencyIsFrozen(){val sale=repo.sale("sale",listOf(CartLine("s","Article","piece",1000,1000)),listOf("CASH" to 1000L));val invoice=repo.originalInvoice(sale.getString("sale"));assertTrue(invoice.getString("currencyCode").isNotBlank());val doc=InvoiceDocument.compose(invoice,InvoiceShop(name="Test",code="BPR",company="Test",sector=0));assertEquals(invoice.getString("currencyCode"),doc.currencyCode)}
    @Test fun contextReturnKeepsOrigin(){val w=CommerceWorkspaceState();w.navigateTo(17);w.openSupply(false,supplier="supplier");assertEquals(16,w.page.value);assertEquals("supplier",w.supplyContext!!.supplier);w.returnFromSupply(17);assertEquals(17,w.page.value)}
    @Test fun b34OverpaymentKeepsAdvanceAndNeverDebitsTill() {
        val result=purchase(paid="150")
        assertEquals(100L,result.getLong("applied"));assertEquals(0L,result.getLong("due"));assertEquals(50L,result.getLong("advance"))
        assertEquals(4850L,repo.fundingView().getJSONObject("balances").getLong("CASH"))
        assertEquals(5000L,repo.snapshot().expected!!.getLong("CASH"))
    }
    @Test fun b34MissingFundingRollsBackPurchase() {
        val before=repo.catalogView().catalogRows("supplies").size
        try {purchase(method="BANK");fail("Expected insufficient funding")}catch(error:Exception){assertEquals("CAPITAL_INSUFFICIENT",error.message)}
        assertEquals(before,repo.catalogView().catalogRows("supplies").size)
    }
}
