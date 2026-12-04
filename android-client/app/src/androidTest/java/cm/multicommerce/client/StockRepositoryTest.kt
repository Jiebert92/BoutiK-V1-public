package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*

/** Actual encrypted repository tests. Supplied, not executed in the Linux validation. */
class StockRepositoryTest {
    private lateinit var context: Context
    private lateinit var name: String
    private lateinit var source: LocalCommerce
    private lateinit var target: LocalCommerce
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext();name="stock-${newId()}.db"
        source=LocalCommerce(context,LocalActor("user","OWNER","device","a",AccessPolicy.permissions),name,transferAuthorizer={store,permission->check(store=="b" && permission=="stock.transfer.receive")})
        target=LocalCommerce(context,LocalActor("user","OWNER","device","b",AccessPolicy.permissions),name)
        source.createFamily("fa-op","fa","sku-a","Produit A","pièce",100,null,null,null)
        target.createFamily("fb-op","fb","sku-b","Produit B","pièce",150,null,null,null)
    }
    @After fun cleanup(){source.close();target.close();TestDatabaseFiles.delete(context,name)}
    private fun initialize(expiry: String?=null)=source.initializeStock("init-op","init",listOf(StockInitialInput("s","lot","sku-a",10000,expiry,1000)),"Stock constaté à l’ouverture")
    private fun state(repo: LocalCommerce)=repo.stockOperationsView()
    private fun bucket(repo: LocalCommerce,sid: String,b: String)=state(repo).catalogRows("items").single {it.getString("id")==sid}.getJSONObject("buckets").getLong(b)
    private fun transfer(repo: LocalCommerce)=state(repo).catalogRows("transfers").single()
    private fun rejected(code: String,work: ()->Unit){try{work();fail(code)}catch(e: Exception){assertTrue(e.message.orEmpty(),e.message.orEmpty().contains(code))}}
    private fun request()=source.requestStockTransfer("request-op","t","b",40,listOf(StockTransferInput("s","sku-b",4000,1)),"Réassort ; frais affectés à cette ligne")
    private fun dispatch(){request();target.respondStockTransfer("accept-op","t",0,true,"Accepté");source.dispatchStockTransfer("dispatch-op","t",1,"Départ contrôlé")}
    @Test fun initialStockIsOfficialAndCannotBeRepeated(){initialize();assertEquals(10000L,bucket(source,"s","AVAILABLE"));rejected("STOCK_INITIALIZATION_NOT_EMPTY"){source.initializeStock("again","again",listOf(StockInitialInput("s2","l2","sku-a",1000,null,null)),"Autre")}}
    @Test fun expiredInitialStockIsIsolatedNotDestroyed(){initialize("2020-01-01");assertEquals(0L,bucket(source,"s","AVAILABLE"));assertEquals(10000L,bucket(source,"s","TO_DECIDE"));assertTrue(state(source).catalogRows("decisions").isEmpty())}
    @Test fun lossRequiresAnAuthorizedDecision(){initialize();source.isolateStock("isolate","risk","s",2000,"AVAILABLE","DAMAGE","Casse constatée");assertEquals(2000L,bucket(source,"s","TO_DECIDE"));assertTrue(state(source).catalogRows("decisions").isEmpty());source.decideStockRisk("decide","decision","risk",1000,"LOSS","Perte confirmée");assertEquals(1000L,bucket(source,"s","TO_DECIDE"));assertEquals(1,state(source).catalogRows("decisions").size)}
    @Test fun decisionCannotExceedRisk(){initialize();source.isolateStock("isolate","risk","s",1000,"AVAILABLE","QUALITY","Contrôle");rejected("STOCK_RISK_QUANTITY_EXCEEDED"){source.decideStockRisk("bad","bad","risk",1001,"LOSS","Erreur")};assertEquals(1000L,bucket(source,"s","TO_DECIDE"))}
    @Test fun oldPendingResolutionCannotBypassRiskDecision(){initialize();source.isolateStock("isolate","risk","s",1000,"AVAILABLE","QUALITY","Contrôle");rejected("STOCK_RISK_DECISION_REQUIRED"){source.resolvePending("bad","s",1000,0,"Contournement")};assertEquals(1000L,bucket(source,"s","TO_DECIDE"))}
    @Test fun transferRequestReservesAndReplayDoesNotReserveTwice(){initialize();val first=request();assertEquals(first.toString(),request().toString());assertEquals(6000L,bucket(source,"s","AVAILABLE"));assertEquals(4000L,bucket(source,"s","RESERVED"))}
    @Test fun cancellationRestoresReservation(){initialize();request();source.cancelStockTransfer("cancel","t",0,"Besoin annulé");assertEquals(10000L,bucket(source,"s","AVAILABLE"));assertEquals(0L,bucket(source,"s","RESERVED"))}
    @Test fun cannotDispatchBeforeAcceptance(){initialize();request();rejected("STOCK_TRANSFER_CHANGED"){source.dispatchStockTransfer("bad","t",0,"Trop tôt")};assertEquals(4000L,bucket(source,"s","RESERVED"))}
    @Test fun partialTransferAndLossConserveQuantitiesAndPrice(){
        initialize();dispatch();val line=transfer(target).catalogRows("lines").single();val lid=line.getString("id");val sid=line.getString("target_supply")
        assertEquals(4000L,bucket(source,"s","IN_TRANSIT"));target.receiveStockTransfer("r1","t",2,lid,2000,1000,0,"Contrôle partiel")
        assertEquals(1000L,bucket(source,"s","IN_TRANSIT"));target.receiveStockTransfer("r2","t",3,lid,1000,0,0,"Solde reçu")
        assertEquals(0L,bucket(source,"s","IN_TRANSIT"));assertEquals(3000L,bucket(target,sid,"AVAILABLE"));assertEquals(1000L,bucket(target,sid,"TO_DECIDE"))
        val risk=state(target).catalogRows("risks").single();target.decideStockRisk("loss","loss",risk.getString("id"),1000,"LOSS","Contrôle confirmé")
        assertEquals(9000L,bucket(source,"s","AVAILABLE")+bucket(target,sid,"AVAILABLE"));assertEquals("RECEIVED",transfer(target).getString("status"))
        assertEquals(150L,target.catalogView().catalogRows("items").single().getLong("effective_price"))
    }
    @Test fun oldReceiptCannotDuplicateTransferDestination(){initialize();dispatch();val sid=transfer(target).catalogRows("lines").single().getString("target_supply");rejected("STOCK_TRANSFER_RECEIPT_REQUIRED"){target.receive("bad",sid,1000,1000,0,0,"Contournement")};assertEquals(4000L,bucket(source,"s","IN_TRANSIT"))}
    @Test fun transitIncidentOpensRiskWithoutConfirmingLoss(){initialize();dispatch();val lid=transfer(source).catalogRows("lines").single().getString("id");source.reportTransitIncident("incident","t",2,lid,1000,"Colis manquant à vérifier");assertEquals(3000L,bucket(source,"s","IN_TRANSIT"));assertEquals(1000L,bucket(source,"s","TO_DECIDE"));assertTrue(state(source).catalogRows("decisions").isEmpty())}
    @Test fun stocktakeShortageOpensRisk(){initialize();source.startStocktake("start","count","Inventaire complet","FULL","",emptyList());var revision=0L;source.stocktakeView("count").catalogRows("lines").forEach {line->val expected=line.getLong("expected");source.saveStocktakeLine(newId(),"count",revision++,line.getString("supply"),line.getString("bucket"),if(line.getString("bucket")=="AVAILABLE")expected-1000 else expected,"Comptage physique")};source.finishStocktake("finish","count",revision,false,"Écarts contrôlés");assertEquals(9000L,bucket(source,"s","AVAILABLE"));assertEquals(1000L,bucket(source,"s","TO_DECIDE"));assertTrue(state(source).catalogRows("decisions").isEmpty())}
    @Test fun stocktakeRequiresRecountAfterMovement(){initialize();source.startStocktake("start","count","Inventaire","FULL","",emptyList());source.isolateStock("isolate","risk","s",1000,"AVAILABLE","QUALITY","Contrôle");source.stocktakeView("count").catalogRows("lines").forEachIndexed {i,line->source.saveStocktakeLine(newId(),"count",i.toLong(),line.getString("supply"),line.getString("bucket"),line.getLong("expected"),"Ancien relevé")};rejected("STOCKTAKE_RECOUNT_REQUIRED"){source.finishStocktake("bad","count",3,false,"Trop tôt")}}
}
