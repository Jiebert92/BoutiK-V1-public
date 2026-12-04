package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * VF-8 (Master §6) : références lisibles séquentielles attribuées à la
 * création — commande CMD, lot LOT, réception REC, transfert TRF, retour
 * fournisseur RTF. Sans fournisseur de code boutique (cas de test), le
 * segment CODE3 est omis ; la séquence reste par boutique, type et année,
 * sans doublon, et un rejeu idempotent ne consomme pas de nouveau numéro.
 * (Compilé ici ; exécuté sur appareil.)
 */
class ReferencesRepositoryTest {
    private lateinit var context: Context
    private lateinit var repository: LocalCommerce
    private lateinit var name: String
    private val actor=LocalActor("ref-user","TEST","device","store",localPermissions)
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext();name="references-test-${newId()}.db"
        repository=LocalCommerce(context,actor,name)
        repository.createFamily("family-op","family","sku","Produit test","pièce",100,null,null,null)
        repository.saveSupplier("supplier-op","supplier","Fournisseur test",null,null,null,"Création de test")
    }
    @After fun cleanup() {repository.close();TestDatabaseFiles.delete(context,name)}

    private fun order(op: String,id: String): JSONObject =
        repository.createPurchaseOrder(op,id,"supplier","FACT-REF",null,
            listOf(PurchaseOrderLineInput("supply-$id","lot-$id","Lot $id","sku",listOf(PurchaseNativeInput("10","unit:sku")),5000,null)),
            "Commande de test")

    @Test fun orderLotAndReceiptCarrySequentialReferences() {
        val created=order("order-op","order1")
        assertTrue(created.getString("reference").matches(Regex("CMD-\\d{4}-000001")))
        // Le rejeu idempotent rend la même référence et n'en consomme pas.
        assertEquals(created.getString("reference"),order("order-op","order1").getString("reference"))
        val view=repository.catalogView()
        assertEquals(created.getString("reference"),view.catalogRows("orders").single().getString("reference"))
        val lotRef=view.catalogRows("lots").single().getString("reference")
        assertTrue(lotRef.matches(Regex("LOT-\\d{4}-000001")))
        assertEquals(lotRef,view.catalogRows("supplies").single().getString("lot_reference"))
        // Deuxième commande : la séquence avance, par type.
        val second=order("order2-op","order2")
        assertTrue(second.getString("reference").matches(Regex("CMD-\\d{4}-000002")))
        // Réception : référence REC dans le résultat et dans l'historique.
        val receipt=repository.receive("receipt-op","supply-order1",10000,10000,0,0,"Réception conforme")
        assertTrue(receipt.getString("reference").matches(Regex("REC-\\d{4}-000001")))
        val history=repository.catalogView().catalogRows("receipts")
        assertEquals(1,history.size)
        assertEquals(receipt.getString("reference"),history.single().getString("reference"))
        assertEquals("supply-order1",history.single().getString("supply"))
    }

    @Test fun transferAndSupplierReturnCarryReferences() {
        val stockName="references-stock-${newId()}.db"
        val source=LocalCommerce(context,LocalActor("user","OWNER","device","a",AccessPolicy.permissions),stockName,
            transferAuthorizer={store,permission->check(store=="b" && permission=="stock.transfer.receive")})
        val target=LocalCommerce(context,LocalActor("user","OWNER","device","b",AccessPolicy.permissions),stockName)
        try {
            source.createFamily("fa-op","fa","sku-a","Produit A","pièce",100,null,null,null)
            target.createFamily("fb-op","fb","sku-b","Produit B","pièce",150,null,null,null)
            source.initializeStock("init-op","init",listOf(StockInitialInput("s","lot","sku-a",10000,null,1000)),"Stock constaté à l’ouverture")
            val requested=source.requestStockTransfer("request-op","t","b",40,listOf(StockTransferInput("s","sku-b",4000,1)),"Réassort")
            assertTrue(requested.getString("reference").matches(Regex("TRF-\\d{4}-000001")))
            val transferRow=source.stockOperationsView().catalogRows("transfers").single()
            assertEquals(requested.getString("reference"),transferRow.getString("reference"))
            // Retour fournisseur : la décision reçoit sa référence RTF.
            source.isolateStock("isolate-op","risk","s",2000,"AVAILABLE","DAMAGE","Casse constatée")
            val decided=source.decideStockRisk("decide-op","decision","risk",1000,"SUPPLIER_RETURN","Retour constaté chez le fournisseur")
            assertTrue(decided.getString("reference").matches(Regex("RTF-\\d{4}-000001")))
            val decisionRow=source.stockOperationsView().catalogRows("decisions").single()
            assertEquals(decided.getString("reference"),decisionRow.getString("reference"))
            // Une décision qui n'est pas un retour n'a pas de référence RTF.
            source.decideStockRisk("decide2-op","decision2","risk",500,"LOSS","Perte confirmée")
            val lossRow=source.stockOperationsView().catalogRows("decisions").first {it.getString("id")=="decision2"}
            assertEquals("",lossRow.getString("reference"))
        } finally {source.close();target.close();TestDatabaseFiles.delete(context,stockName)}
    }
}
