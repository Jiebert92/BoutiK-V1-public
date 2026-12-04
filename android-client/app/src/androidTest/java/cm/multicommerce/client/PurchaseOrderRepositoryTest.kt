package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * VF-3 : commandes multi-produits au dépôt — en-tête + lignes rattachées,
 * cycle de vie §20.1 et ses gardes, acompte lié des deux côtés, fiche
 * fournisseur internationale, fait d'alerte « commande en retard ».
 * (Compilé ici ; exécuté sur appareil.)
 */
class PurchaseOrderRepositoryTest {
    private lateinit var context: Context
    private lateinit var repository: LocalCommerce
    private lateinit var name: String
    private val actor=LocalActor("order-user","TEST","device","store",localPermissions)
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext();name="order-test-${newId()}.db"
        repository=LocalCommerce(context,actor,name)
        repository.createFamily("family-op","family","sku","Produit test","pièce",100,null,null,null)
        repository.createFamily("family2-op","family2","sku2","Produit test 2","pièce",100,null,null,null)
        repository.saveSupplier("supplier-op","supplier","Fournisseur test",null,null,null,"Création de test")
    }
    @After fun cleanup() {repository.close();TestDatabaseFiles.delete(context,name)}
    private fun line(supply: String,sku: String,amount: Long)=PurchaseOrderLineInput(supply,"lot-$supply","Lot $supply",sku,listOf(PurchaseNativeInput("10","unit:$sku")),amount,null)
    private fun order(op: String="order-op",id: String="order",expected: String?=null,lines: List<PurchaseOrderLineInput>?=null): JSONObject {
        val actual=lines ?: listOf(line("supply-a","sku",5000),line("supply-b","sku2",3000))
        return repository.createPurchaseOrder(op,id,"supplier","FACT-ORD",expected,actual,"Commande de test")
    }
    private fun rejected(code: String,work: ()->Unit) {
        try {work();fail("Expected $code")}catch(error: Exception) {assertEquals(code,error.message)}
    }
    private fun orderRow(id: String="order")=repository.catalogView().catalogRows("orders").first {it.getString("id")==id}

    @Test fun multiLineOrderCreatesHeaderAndLines() {
        order()
        val view=repository.catalogView()
        assertEquals(1,view.catalogRows("orders").size)
        assertEquals(2,view.catalogRows("orderLines").size)
        assertEquals(2,view.catalogRows("supplies").size)
        val row=orderRow()
        assertEquals("ORDERED",row.getString("status"));assertEquals("Fournisseur test",row.getString("supplier_name"))
        assertEquals(2,row.getLong("line_count"));assertEquals(0,row.getLong("advance_total"))
        // Les lignes gardent leur suivi : rien n'est reçu à la commande.
        assertTrue(view.catalogRows("supplies").all {it.getLong("received")==0L && it.getLong("ordered")==10000L})
    }
    @Test fun orderReplayIsIdempotent() {
        val a=order();val b=order()
        assertEquals(a.toString(),b.toString())
        assertEquals(1,repository.catalogView().catalogRows("orders").size)
        assertEquals(2,repository.catalogView().catalogRows("supplies").size)
    }
    @Test fun lifecycleTransitionsAndGuards() {
        order()
        repository.setPurchaseOrderStatus("st-1","order","CONFIRMED","Le fournisseur confirme")
        repository.setPurchaseOrderStatus("st-2","order","SHIPPED","Colis parti")
        assertEquals("SHIPPED",orderRow().getString("status"))
        rejected("ORDER_TRANSITION_INVALID") {repository.setPurchaseOrderStatus("st-3","order","CONFIRMED","Retour arrière interdit")}
        // Clôture refusée tant que tout n'est pas reçu.
        rejected("ORDER_NOT_FULLY_RECEIVED") {repository.setPurchaseOrderStatus("st-4","order","CLOSED","Trop tôt")}
        repository.receive("rc-1","supply-a",10000,10000,0,0,"Tout est là")
        repository.receive("rc-2","supply-b",10000,10000,0,0,"Tout est là")
        repository.setPurchaseOrderStatus("st-5","order","CLOSED","Commande terminée")
        assertEquals("CLOSED",orderRow().getString("status"))
    }
    @Test fun cancellationRefusedAfterFirstReceipt() {
        order()
        repository.setPurchaseOrderStatus("st-1","order","CANCELLED","Commande annulée avant envoi")
        assertEquals("CANCELLED",orderRow().getString("status"))
        order(op="order2-op",id="order2",lines=listOf(line("supply-c","sku",5000),line("supply-d","sku2",3000)))
        repository.receive("rc-1","supply-c",1000,1000,0,0,"Première livraison partielle")
        rejected("ORDER_HAS_RECEIPTS") {repository.setPurchaseOrderStatus("st-2","order2","CANCELLED","Trop tard")}
    }
    @Test fun cancelRemainderClosesOnReceivedQuantities() {
        order()
        repository.receive("rc-1","supply-a",10000,10000,0,0,"Ligne A complète")
        repository.receive("rc-2","supply-b",4000,4000,0,0,"Ligne B partielle")
        repository.cancelPurchaseOrderRemainder("cx-1","order","Le fournisseur ne livrera pas le reste")
        val row=orderRow()
        assertEquals("CLOSED",row.getString("status"));assertEquals(1,row.getLong("rest_cancelled"))
    }
    @Test fun disputeFlagToggles() {
        order()
        repository.setPurchaseOrderDispute("dp-1","order",true,"Colis abîmé à l'arrivée")
        assertEquals(1,orderRow().getLong("disputed"))
        repository.setPurchaseOrderDispute("dp-2","order",false,"Litige réglé avec le fournisseur")
        assertEquals(0,orderRow().getLong("disputed"))
    }
    @Test fun advanceIsLinkedOnBothSides() {
        order()
        repository.recordFunding("funding-op","INITIAL","CASH",100000,"Capital test")
        repository.supplierAccountMove("adv-op","advance-1","supplier","PAYMENT",2000,"REC-ADV-1","CASH","Acompte sur la commande",orderId="order")
        assertEquals(2000,orderRow().getLong("advance_total"))
        val advances=repository.catalogView().catalogRows("orderAdvances")
        assertEquals(1,advances.size);assertEquals("order",advances.single().getString("order_id"))
        val entries=repository.commercialView().catalogRows("supplierEntries").filter {it.getString("id")=="advance-1"}
        assertEquals(1,entries.size);assertEquals("order",entries.single().getString("order_id"))
        // Un acompte ne se rattache qu'à une commande du même fournisseur.
        repository.saveSupplier("supplier2-op","supplier2","Autre fournisseur",null,null,null,"Création de test")
        rejected("ORDER_SUPPLIER_MISMATCH") {repository.supplierAccountMove("adv-op2","advance-2","supplier2","PAYMENT",100,"REC-ADV-2","CASH","Mauvais fournisseur",orderId="order")}
    }
    @Test fun supplierProfileRoundTrips() {
        repository.saveSupplier("profile-op","supplier","Fournisseur test","+237600000000","Douala","Notes","Fiche complétée",
            country="Cameroun",supplierKind="GROSSISTE",currency="XAF",contact="Mme Test",city="Douala",leadDays="14",terms="Paiement à 30 jours")
        val supplier=repository.catalogView().catalogRows("suppliers").single()
        assertEquals("Cameroun",supplier.getString("country"));assertEquals("GROSSISTE",supplier.getString("kind"))
        assertEquals("XAF",supplier.getString("currency"));assertEquals("Mme Test",supplier.getString("contact"))
        assertEquals("Douala",supplier.getString("city"));assertEquals(14,supplier.getLong("lead_days"))
        assertEquals("Paiement à 30 jours",supplier.getString("terms"))
        rejected("SUPPLIER_KIND_INVALID") {repository.saveSupplier("profile-op2","supplier","Fournisseur test",null,null,null,"Type inconnu",supplierKind="INCONNU")}
        rejected("SUPPLIER_LEAD_DAYS_INVALID") {repository.saveSupplier("profile-op3","supplier","Fournisseur test",null,null,null,"Délai absurde",leadDays="99999")}
        // Une sauvegarde légère (création rapide) ne détruit pas le profil.
        repository.saveSupplier("profile-op4","supplier","Fournisseur test","+237611111111",null,null,"Téléphone corrigé")
        val after=repository.catalogView().catalogRows("suppliers").single()
        assertEquals("GROSSISTE",after.getString("kind"));assertEquals(14,after.getLong("lead_days"))
    }
    @Test fun lateOrderRaisesAlertFact() {
        val yesterday=LocalDate.now().minusDays(1).toString()
        order(expected=yesterday)
        val alerts=repository.alertsView().getJSONArray("alerts")
        val kinds=(0 until alerts.length()).map {alerts.getJSONObject(it)}.filter {it.getString("key")=="late-order-order"}
        assertEquals(1,kinds.size);assertEquals("LATE_ORDER",kinds.single().getString("kind"))
        // Une fois tout reçu, le fait disparaît.
        repository.receive("rc-1","supply-a",10000,10000,0,0,"Tout est là")
        repository.receive("rc-2","supply-b",10000,10000,0,0,"Tout est là")
        val after=repository.alertsView().getJSONArray("alerts")
        assertTrue((0 until after.length()).map {after.getJSONObject(it)}.none {it.getString("key")=="late-order-order"})
    }
    @Test fun expectedDateCanBeUpdated() {
        order()
        val future=LocalDate.now().plusDays(10).toString()
        repository.updatePurchaseOrder("up-1","order",future,"FACT-ORD-2","Le fournisseur annonce un départ différé")
        assertEquals(future,orderRow().getString("expected_at"));assertEquals("FACT-ORD-2",orderRow().getString("invoice"))
    }
}
