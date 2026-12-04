package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Actual repository tests supplied for Android. Not claimed executed by Linux tooling. */
class CatalogRepositoryTest {
    private lateinit var context: Context
    private lateinit var repository: LocalCommerce
    private lateinit var name: String
    private val actor=LocalActor("catalog-user","TEST","device","store",localPermissions)
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext();name="catalog-test-${newId()}.db"
        repository=LocalCommerce(context,actor,name)
        repository.createFamily("family-op","family","sku","Produit test","pièce",100,null,null,null)
        repository.saveSupplier("supplier-op","supplier","Fournisseur test",null,null,null,"Création de test")
    }
    @After fun cleanup() {repository.close();TestDatabaseFiles.delete(context,name)}
    private fun purchase(op: String="purchase-op",id: String="supply",mode: String="TRACKED",direct: ReceiptInput?=null,expiry: String?=null)=repository.createPurchase(op,id,"lot","Lot test",mode,"sku","supplier","FACT-TEST",listOf(PurchaseNativeInput("2","unit:sku")),200,expiry,direct,"Achat de test")
    private fun rejected(code: String,work: ()->Unit) {
        try {work();fail("Expected $code")}catch(error: Exception) {assertEquals(code,error.message)}
    }
    private fun item(id: String)=repository.catalogView().catalogRows("items").first {it.getString("product")==id}
    @Test fun simpleProductHasExactBaseUnitPackaging() {
        val pack=repository.catalogView().catalogRows("packaging").single()
        assertEquals(1,pack.getLong("numerator"));assertEquals(1,pack.getLong("denominator"))
        assertEquals("pièce",pack.getString("base_unit"))
    }
    @Test fun optionalBrandModelRemainEmpty() {val f=repository.catalogView().catalogRows("families").single();assertTrue(f.isNull("brand"));assertTrue(f.isNull("model"))}
    @Test fun trackedPurchaseDoesNotCreateStockBeforeReceipt() {purchase();assertEquals(0,repository.snapshot().stock.single().available);assertEquals(2000,repository.snapshot().stock.single().ordered)}
    @Test fun directPurchaseAndReceiptAreAtomic() {purchase(mode="DIRECT",direct=ReceiptInput(2000,1000,500,500));val stock=repository.snapshot().stock.single();assertEquals(1000,stock.available);assertEquals(500,stock.pending);assertEquals(500,stock.refused)}
    @Test fun badDirectReceiptRollsBackPurchaseAndLot() {
        rejected("RECEIPT_PARTITION_INVALID") {purchase(mode="DIRECT",direct=ReceiptInput(2000,1000,0,0))}
        assertTrue(repository.catalogView().catalogRows("supplies").isEmpty());assertTrue(repository.catalogView().catalogRows("lots").isEmpty())
    }
    @Test fun purchaseReplayCreatesOneLine() {val a=purchase();val b=purchase();assertEquals(a.toString(),b.toString());assertEquals(1,repository.catalogView().catalogRows("supplies").size)}
    @Test fun sameOperationDifferentPayloadIsRejected() {purchase();try {purchase(id="other");fail("Expected idempotency rejection")}catch(expected: Exception) {assertTrue(repository.catalogView().catalogRows("supplies").size==1)}}
    @Test fun nativePartsSurvivePackagingEdit() {
        repository.savePackaging("pack-op","carton","sku","carton",null,12,1,"DETERMINISTIC","Test")
        repository.createPurchase("purchase","supply","lot","Lot","TRACKED","sku","supplier","FACT",listOf(PurchaseNativeInput(" 02,500 ","carton")),null,null,null,"Test")
        repository.savePackaging("pack-edit","carton","sku","nouveau carton",null,24,1,"DETERMINISTIC","Correction future")
        val native=repository.catalogView().catalogRows("nativeParts").single()
        assertEquals(" 02,500 ",native.getString("entered_quantity"));assertEquals("carton",native.getString("entered_packaging"));assertEquals(12,native.getLong("numerator"))
        assertEquals(30000,repository.snapshot().stock.single().ordered)
    }
    @Test fun mixedNativePackagingIsExact() {
        repository.savePackaging("pack-op","carton","sku","carton",null,12,1,"DETERMINISTIC","Test")
        repository.createPurchase("purchase","supply","lot","Lot","TRACKED","sku","supplier","FACT",listOf(PurchaseNativeInput("2","carton"),PurchaseNativeInput("3","unit:sku")),null,null,null,"Test")
        assertEquals(27000,repository.snapshot().stock.single().ordered);assertEquals(2,repository.catalogView().catalogRows("nativeParts").size)
    }
    @Test fun estimatedConversionCannotSilentlyBecomeStock() {
        repository.savePackaging("pack-op","roll","sku","rouleau",null,100,1,"ESTIMATED","Estimation")
        rejected("CONVERSION_VERIFICATION_REQUIRED") {repository.createPurchase("purchase","supply","lot","Lot","TRACKED","sku","supplier","FACT",listOf(PurchaseNativeInput("1","roll")),null,null,null,"Test")}
        assertTrue(repository.catalogView().catalogRows("supplies").isEmpty())
    }
    @Test fun observedYieldCanBeUsed() {
        repository.savePackaging("pack-op","roll","sku","rouleau",null,983,10,"OBSERVED","Mesure réelle")
        repository.createPurchase("purchase","supply","lot","Lot","TRACKED","sku","supplier","FACT",listOf(PurchaseNativeInput("1","roll")),null,null,null,"Test")
        assertEquals(98300,repository.snapshot().stock.single().ordered)
    }
    @Test fun newVariantIsCreatedWithItsFirstSupply() {
        val draft=VariantDraft("blue","family","Produit test","pièce",mapOf("Couleur" to "Bleu"),125)
        repository.createVariantPurchase("variant-op","supply","lot","Lot","TRACKED",draft,"supplier","FACT",listOf(PurchaseNativeInput("2","unit:blue")),200,null,null,"Premier achat")
        assertEquals(125,item("blue").getLong("effective_price"));assertEquals("blue",repository.catalogView().catalogRows("supplies").single().getString("product"))
    }
    @Test fun failedFirstPurchaseLeavesNoPhantomVariant() {
        val draft=VariantDraft("blue","family","Produit test","pièce",mapOf("Couleur" to "Bleu"),null)
        rejected("SUPPLIER_UNKNOWN_OR_ARCHIVED") {repository.createVariantPurchase("variant-op","supply","lot","Lot","TRACKED",draft,"missing","FACT",listOf(PurchaseNativeInput("2","unit:blue")),null,null,null,"Test")}
        assertFalse(repository.catalogView().catalogRows("items").any {it.getString("product")=="blue"})
    }
    @Test fun variantPriceInheritsAndCanReturnToDefault() {
        val draft=VariantDraft("blue","family","Produit test","pièce",mapOf("Couleur" to "Bleu"),125)
        repository.createVariantPurchase("variant-op","supply","lot","Lot","TRACKED",draft,"supplier","FACT",listOf(PurchaseNativeInput("2","unit:blue")),null,null,null,"Test")
        repository.setVariantPrice("price-op","blue",null,"Retour au prix produit")
        assertEquals(100,item("blue").getLong("effective_price"))
    }
    @Test fun familyPriceChangeUpdatesInheritedStockPrice() {
        purchase();repository.editFamily("edit-op","family","Produit renommé",150,null,null,null,"Test")
        assertEquals(150,repository.snapshot().stock.single().price);assertEquals("Produit renommé",repository.snapshot().stock.single().name)
    }
    @Test fun localAliasIsStoredNormalized() {repository.saveAlias("alias-op","sku","Écrou local");val a=repository.catalogView().catalogRows("aliases").single();assertEquals("ecrou local",a.getString("search_key"));assertEquals("Écrou local",a.getString("label"))}
    @Test fun archivedItemPreservesHistoryAndRefusesNewPurchase() {
        purchase();repository.archiveCatalog("archive-op","ITEM","sku",true,"Test")
        rejected("CATALOG_ARCHIVED") {purchase("purchase-two","supply-two")}
        assertEquals(1,repository.catalogView().catalogRows("supplies").size);assertEquals(1,repository.catalogView().catalogRows("items").size)
    }
    @Test fun supplierRenameDoesNotRewritePurchaseSnapshot() {purchase();repository.saveSupplier("rename-op","supplier","Nouveau nom",null,null,null,"Test");assertEquals("Fournisseur test",repository.catalogView().catalogRows("supplies").single().getString("supplier"))}
    @Test fun twoSuppliersCanShareOneLot() {purchase();repository.saveSupplier("supplier-two","supplier2","Autre",null,null,null,"Test");repository.createPurchase("purchase-two","supply-two","lot","Lot test","TRACKED","sku","supplier2","FACT2",listOf(PurchaseNativeInput("1","unit:sku")),null,null,null,"Test");assertEquals(2,repository.catalogView().catalogRows("supplies").size);assertEquals(1,repository.catalogView().catalogRows("lots").size)}
    @Test fun categoryCycleIsRejected() {repository.saveCategory("cat-a","a","A",null,"Test");repository.saveCategory("cat-b","b","B","a","Test");rejected("CATEGORY_CYCLE") {repository.saveCategory("cat-cycle","a","A","b","Test")}}
    @Test fun expiredReceiptCannotBecomeAvailable() {purchase(expiry=LocalDate.now().minusDays(1).toString());rejected("EXPIRED_NOT_SELLABLE") {repository.receive("receipt-op","supply",2000,2000,0,0,"Test")};assertEquals(0,repository.snapshot().stock.single().available)}
    @Test fun receiptQuantitiesRemainDistinct() {purchase();repository.receive("receipt-op","supply",1500,1000,200,300,"Test");val s=repository.snapshot().stock.single();assertEquals(2000,s.ordered);assertEquals(1500,s.received);assertEquals(1000,s.accepted);assertEquals(200,s.refused);assertEquals(300,s.pending)}
    @Test fun purchaseAuditContainsNativeSnapshot() {purchase();val event=repository.snapshot().audit.first {it["event"]=="SUPPLY_CREATED"};val after=org.json.JSONObject(event.getValue("after_state")!!);assertEquals("2",after.getJSONArray("nativeParts").getJSONObject(0).getString("quantity"))}
    @Test fun unauthorizedWriterCannotChangeCatalogue() {
        val restricted=LocalCommerce(context,actor.copy(permissions=setOf("stock.read")),name)
        try {rejected("PERMISSION_DENIED") {restricted.saveCategory("denied-op","denied","Interdit",null,"Test")}}
        finally {restricted.close()}
    }
    @Test fun archivedSupplierRefusesNewPurchase() {
        repository.archiveCatalog("supplier-archive","SUPPLIER","supplier",true,"Test")
        rejected("SUPPLIER_UNKNOWN_OR_ARCHIVED") {purchase()}
        assertTrue(repository.catalogView().catalogRows("supplies").isEmpty())
    }
    @Test fun receivingOnlyProfileCanReadPurchaseButNotSupplierContacts() {
        purchase()
        val receiving=LocalCommerce(context,actor.copy(permissions=setOf("receive.validate")),name)
        try {val view=receiving.catalogView();assertEquals(1,view.catalogRows("supplies").size);assertTrue(view.catalogRows("suppliers").isEmpty())}
        finally {receiving.close()}
    }
    @Test fun legacySupplierLinkIsExplicitAndKeepsOriginalName() {
        repository.addSupply("legacy-op","legacy","legacy-lot","sku","Nom libre","FACT-OLD","2","pièce",2000,null)
        repository.linkLegacySupply("link-op","legacy","supplier",null,"Rattachement vérifié")
        val line=repository.catalogView().catalogRows("supplies").single()
        assertEquals("Nom libre",line.getString("supplier"));assertEquals("supplier",line.getString("supplier_id"));assertTrue(line.isNull("purchase_amount"))
    }

    @Test fun b12ProductWithVariantsHasNoPhantomSkuAndAllowsReplay() {
        val variants=listOf("black" to mapOf("Taille" to "S","Couleur" to "Noir"),"red" to mapOf("Taille" to "L","Couleur" to "Rouge"))
        fun create()=repository.createFamily("b12-family","b12","unused","BoutiK test variantes","pièce",0,null,null,null,variants=variants)
        assertEquals(create().toString(),create().toString())
        val view=repository.catalogView()
        assertEquals(setOf("black","red"),view.catalogRows("items").filter {it.getString("family")=="b12"}.map {it.getString("product")}.toSet())
        assertTrue(view.catalogRows("packaging").any {it.getString("id")=="unit:black"})
    }
    @Test fun b12VariantBatchRollsBackOnExistingCombination() {
        repository.createCatalogVariant("first-variant","existing","family",mapOf("Taille" to "L"))
        rejected("CATALOG_VARIANT_EXISTS") {
            repository.createCatalogVariants("b12-add","family",listOf("rolled-back" to mapOf("Taille" to "S"),"duplicate" to mapOf("Taille" to "L")))
        }
        assertFalse(repository.catalogView().catalogRows("items").any {it.getString("product")=="rolled-back"})
    }
    @Test fun b12PaletteAndCasierUseOneStockBasis() {
        repository.savePackaging("pack-palette","palette","sku","Palette",null,240,1,"DETERMINISTIC","Recette B12")
        repository.savePackaging("pack-casier","casier","sku","Casier",null,24,1,"DETERMINISTIC","Recette B12",true)
        repository.setSalePackageTariff("pack-price","casier","sku",2500L)
        repository.createPurchase("palette-purchase","palette-supply","lot","Lot","DIRECT","sku","supplier","FACT",
            listOf(PurchaseNativeInput("10","palette")),120000L,null,ReceiptInput(2400000L,2400000L,0L,0L),"Recette B12")
        assertEquals(2400000L,repository.snapshot().stock.single().available)
        val packs=repository.catalogView().catalogRows("packaging")
        assertEquals(24L,packs.single {it.getString("id")=="casier"}.getLong("numerator"))
    }
}
