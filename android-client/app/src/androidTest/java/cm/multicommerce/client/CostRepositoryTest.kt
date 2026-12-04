package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Actual repository/Keystore tests supplied for Android. Not executed by the Linux source suite. */
class CostRepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: LocalCommerce
    private lateinit var name: String
    private val actor=LocalActor("cost-owner","OWNER","device","store",AccessPolicy.permissions)
    private val from="2025-01-01";private val to="2025-12-31";private val effective="2026-01-01"
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext();name="cost-test-${newId()}.db"
        repo=LocalCommerce(context,actor,name,scopeAuthorizer={store,_ ->checkRule(store in setOf("store","other"),"PERMISSION_DENIED")})
        repo.createFamily("product-op","family","sku","Produit test","pièce",25000,null,null,null)
        repo.saveSupplier("supplier-op","supplier","Fournisseur test",null,null,null,"Test")
        repo.createPurchase("purchase-op","supply","lot","Lot","DIRECT","sku","supplier","FACT",listOf(PurchaseNativeInput("1","unit:sku")),10000,null,ReceiptInput(1000,1000,0,0),"Test")
    }
    @After fun cleanup() {repo.close();TestDatabaseFiles.delete(context,name)}
    private fun source(id: String="fee",kind: String="DIRECT",amount: Long=5000,nature: String="ACTUAL")=repo.addCostSource("source-$id",id,id,kind,id,amount,from,to,null,"Test",nature)
    private fun landed(id: String="cd1") {source();repo.allocateDirectCost("allocation-op","allocation","fee","DIRECT","line",mapOf("supply" to "1"),"Test");repo.publishLandedCost("landed-$id",id,"supply",null,"ACCEPTED",null,"Test")}
    private fun reference(id: String="k1") {source("rent","OPERATING",2000);repo.publishCostReference("reference-$id",id,"ROLLING_ACTUAL",from,to,effective,10000,"Test")}
    private fun denied(code: String,work: ()->Unit) {try {work();fail("Expected $code")}catch(error: Exception) {assertEquals(code,error.message)}}
    @Test fun directCostReconcilesAndAddsToPurchase() {landed();val c=repo.costView().catalogRows("landed").single();assertEquals(10000,c.getLong("purchase_amount"));assertEquals(5000,c.getLong("fees"));assertEquals("15000",c.getString("unit_numerator"))}
    @Test fun costPublicationDoesNotCreatePaymentsOrMovements() {val before=repo.snapshot().stock.single().available;landed();assertEquals(before,repo.snapshot().stock.single().available);assertTrue(repo.snapshot().paymentReceipts.isEmpty())}
    @Test fun referenceUsesCalculatedKNotEnteredK() {reference();val r=repo.costView().catalogRows("references").single();assertEquals("1",r.getString("k_numerator"));assertEquals("5",r.getString("k_denominator"))}
    @Test fun normativeQuoteExplainsEstimatedCostAndMarkup() {landed();reference();val q=repo.costQuote("cd1","k1",effective,"MARKUP_PERCENT","30",1,"HALF_UP",25000);assertEquals("18000.0000",q.getJSONObject("cc2Estimated").getString("display"));assertEquals(23400,q.getLong("suggestedRounded"));assertEquals(25000,q.getLong("ownerPrice"))}
    @Test fun quoteDoesNotChangeCatalogue() {landed();reference();repo.costQuote("cd1","k1",effective,"MARKUP_PERCENT","30",50,"CEILING",26000);assertEquals(25000,repo.catalogView().catalogRows("items").single().getLong("effective_price"))}
    @Test fun explicitPriceDecisionChangesOnlyCurrentArticle() {landed();reference();repo.decideCostPrice("price-op","price","cd1","k1",LocalDate.now().toString(),"MARKUP_PERCENT","30",50,"CEILING",26000,"Décision propriétaire");assertEquals(26000,repo.catalogView().catalogRows("items").single().getLong("effective_price"));assertEquals(1,repo.costView().catalogRows("prices").size)}
    @Test fun missingPurchaseIsNotZero() {repo.addSupply("legacy-op","unknown","legacy-lot","sku","F","F","1","pièce",1000,null);denied("COST_PURCHASE_UNKNOWN") {repo.publishLandedCost("unknown-cost","unknown-cost","unknown",null,"ORDERED",null,"Test")}}
    @Test fun zeroQuantityCannotPublishCost() {denied("COST_QUANTITY_INVALID") {repo.publishLandedCost("bad-cost","bad-cost","supply",null,"MANUAL",0,"Test")}}
    @Test fun directSourceCannotAlsoBeOperatingSource() {source();try {repo.addCostSource("duplicate","other","fee","OPERATING","Double",5000,from,to,null,"Test");fail("Expected unique source")}catch(expected: Exception) {assertEquals(1,repo.costView().catalogRows("sources").size)}}
    @Test fun sameCommandReplayCreatesOneSource() {source();source();assertEquals(1,repo.costView().catalogRows("sources").size)}
    @Test fun allocationCannotUseAnotherStoreSupply() {source();denied("SUPPLY_UNKNOWN_OR_FORBIDDEN") {repo.allocateDirectCost("bad-allocation","bad","fee","DIRECT","line",mapOf("missing" to "1"),"Test")};assertTrue(repo.costView().catalogRows("allocations").isEmpty())}
    @Test fun voidedFeeLeavesOldLandedVersionReproducible() {landed();repo.voidCostSource("void-op","fee","Correction");repo.publishLandedCost("landed-new","new","supply",null,"ACCEPTED",null,"Test");val versions=repo.costView().catalogRows("landed");assertEquals(0,versions.first().getLong("fees"));assertEquals(5000,versions.last().getLong("fees"))}
    @Test fun referencePreviewIsReadOnly() {source("rent","OPERATING",2000);val p=repo.previewCostReference("ROLLING_ACTUAL",from,to,effective,10000);assertTrue(p.getBoolean("simulation"));assertTrue(repo.costView().catalogRows("references").isEmpty())}
    @Test fun changedPreviewCannotPublishSilently() {source("rent","OPERATING",2000);val p=canonicalJson(repo.previewCostReference("ROLLING_ACTUAL",from,to,effective,10000));source("energy","OPERATING",1000);denied("COST_PREVIEW_CHANGED") {repo.publishCostReference("ref-op","k1","ROLLING_ACTUAL",from,to,effective,10000,"Test",p)}}
    @Test fun budgetAndActualAreNotAddedTogether() {source("budget","OPERATING",1000,"BUDGET");source("actual","OPERATING",2000);assertEquals(1000,repo.previewCostReference("BUDGET_ANNUAL",from,to,from,10000).getLong("charges"));assertEquals(2000,repo.previewCostReference("ROLLING_ACTUAL",from,to,effective,10000).getLong("charges"))}
    @Test fun partialHorizonSourceCannotDisappearSilently() {source("rent","OPERATING",2000);denied("COST_PERIOD_PARTIAL_SOURCE") {repo.previewCostReference("ROLLING_ACTUAL","2025-02-01",to,effective,10000)}}
    @Test fun observedKDoesNotReplacePublishedK() {reference();repo.addCostSource("current-source","current","current","OPERATING","Courant",300,"2026-01-01","2026-01-31",null,"Test");val observed=repo.costObserved("k1","2026-01-01","2026-01-31",1000,"5");assertTrue(observed.getBoolean("alert"));assertEquals("5",repo.costView().catalogRows("references").single().getString("k_denominator"))}
    @Test fun companyChargeAllocatesWithoutDoubleCountingOrigin() {repo.allocateCompanyCost("company-op","company","company","Charge commune",101,from,to,mapOf("store" to 1L,"other" to 1L),null,"Test");val p=repo.previewCostReference("ROLLING_ACTUAL",from,to,effective,1000);assertEquals(50,p.getLong("charges"));val other=LocalCommerce(context,actor.copy(store="other"),name);try {assertEquals(51,other.previewCostReference("ROLLING_ACTUAL",from,to,effective,1000).getLong("charges"))}finally {other.close()}}
    @Test fun unauthorizedCompanyTargetRollsBackEverything() {denied("PERMISSION_DENIED") {repo.allocateCompanyCost("company-op","company","company","Charge",100,from,to,mapOf("forbidden" to 1L),null,"Test")};assertTrue(repo.costView().catalogRows("sources").isEmpty())}
    @Test fun specificValuationUsesSelectedLayer() {landed();val v=repo.costValuation("sku",1000,"SPECIFIC","supply");assertEquals("15000.0000",v.getJSONObject("total").getString("display"));assertEquals(1000,repo.snapshot().stock.single().available)}
    @Test fun savedValuationIsFrozenWithoutConsumingStock() {landed();repo.saveCostValuation("valuation-op","valuation","sku",1000,"FIFO",null,"Test");assertEquals(1,repo.costView().catalogRows("valuations").size);assertEquals(1000,repo.snapshot().stock.single().available)}
    @Test fun sellerCannotReadCosts() {val seller=LocalCommerce(context,actor.copy(role="SELLER",permissions=AccessPolicy.roles.getValue("SELLER")),name);try {denied("PERMISSION_DENIED") {seller.costView()}}finally {seller.close()}}
    @Test fun readOnlyCostProfileCannotPublish() {val reader=LocalCommerce(context,actor.copy(permissions=setOf("cost.read")),name);try {assertTrue(reader.costView().catalogRows("sources").isEmpty());denied("PERMISSION_DENIED") {reader.addCostSource("denied","denied","denied","DIRECT","Test",1,from,to,null,"Test")}}finally {reader.close()}}
    @Test fun periodClosureRetainsSnapshotAndHash() {reference();repo.closeCostPeriod("close-op","close","2026-01-01","2026-01-31","k1","WEIGHTED_AVERAGE","Clôture test");val c=repo.costView().catalogRows("closures").single();assertEquals(64,c.getString("snapshot_sha256").length);assertTrue(c.getString("snapshot_json").contains("stateAtClosure"))}
    @Test fun closedPeriodRefusesNewCharge() {reference();repo.closeCostPeriod("close-op","close","2026-01-01","2026-01-31","k1","FIFO","Test");try {repo.addCostSource("late-op","late","late","OPERATING","Tardif",100,"2026-01-01","2026-01-31",null,"Test");fail("Expected closed period")}catch(expected: Exception) {assertTrue(repo.costView().catalogRows("sources").none {it.getString("id")=="late"})}}
}
