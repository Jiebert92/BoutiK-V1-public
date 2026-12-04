package cm.multicommerce.client
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.LocalDate
@RunWith(AndroidJUnit4::class)
class CommercialRepositoryTest {
 private lateinit var context: Context;private lateinit var repo: LocalCommerce;private lateinit var name: String
 private val actor=LocalActor("commercial-owner","OWNER","TEST-A","BPR",AccessPolicy.permissions)
 @Before fun setup(){context=ApplicationProvider.getApplicationContext();name="commercial-${newId()}.db";repo=LocalCommerce(context,actor,name);repo.addProduct("p","p","Article","piece",1000);repo.addSupply("s","s","lot","p","Fournisseur","F","20","piece",20000,null);repo.receive("r","s",20000,20000,0,0,"Reception");repo.openCash("open",5000);repo.addCustomer("c","c","Client",3000)}
 @After fun cleanup(){repo.close();TestDatabaseFiles.delete(context,name)}
 private fun lines(qty: Long=1000)=listOf(CartLine("s","Article","piece",qty,1000))
 private fun sale(id: String="sale",paid: Long=1000,qty: Long=1000)=repo.sale(id,lines(qty),if(paid>0)listOf("CASH" to paid) else emptyList(),customerId="c")
 private fun viewSale(id: String)=repo.commercialView().catalogRows("sales").single {it.getString("id")==id}
 private fun denied(code: String,work: ()->Unit){try{work();fail("Expected $code")}catch(e: IllegalStateException){assertTrue(e.message.orEmpty().contains(code))}}
 @Test fun depositThenApplyDoesNotDoubleCountCash(){repo.customerAdvance("dep","dep","c",1000,"CASH",false,"Avance");val s=repo.sale("sale",lines(),emptyList(),customerId="c",advance=1000);assertEquals(0,s.getLong("due"));assertEquals(6000,repo.snapshot().expected!!.getLong("CASH"));assertEquals(0,repo.commercialView().catalogRows("customers").single().getLong("wallet"))}
 @Test fun advanceCanSettleExistingInvoice(){val id=sale(paid=0).getString("sale");repo.customerAdvance("dep","dep","c",1000,"CASH",false,"Avance");repo.applyCustomerAdvance("apply","apply",id,1000,"Imputation");assertEquals(0,viewSale(id).getLong("due"))}
 @Test fun paidReturnCreatesCreditThenSeparateRefund(){val id=sale().getString("sale");val line=viewSale(id).catalogRows("lines").single().getString("id");repo.returnSaleLine("ret","note",line,500,"TO_DECIDE","Retour");assertEquals(500,viewSale(id).getLong("refundable"));repo.refundSale("refund","refund",id,500,"CASH","Remboursement");assertEquals(0,viewSale(id).getLong("refundable"));assertEquals(5500,repo.snapshot().expected!!.getLong("CASH"))}
 @Test fun unpaidCreditDoesNotAuthorizeCashRefund(){val id=sale(paid=0).getString("sale");repo.creditSale("credit","note",id,500,"Geste");denied("COMMERCIAL_REFUND_EXCEEDED"){repo.refundSale("refund","refund",id,1,"CASH","Non")};assertEquals(500,viewSale(id).getLong("due"))}
 @Test fun originalInvoiceNeverRewritten(){val id=sale().getString("sale");val before=repo.originalInvoice(id).toString();repo.creditSale("credit","note",id,200,"Geste");assertEquals(before,repo.originalInvoice(id).toString())}
 @Test fun returnCreditCanRemainInWallet(){val id=sale().getString("sale");repo.creditSale("credit","note",id,200,"Geste");repo.refundSale("refund","refund",id,200,"WALLET","Conserver");assertEquals(200,repo.commercialView().catalogRows("customers").single().getLong("wallet"));assertEquals(6000,repo.snapshot().expected!!.getLong("CASH"))}
 @Test fun negotiationKeepsCataloguePrice(){val s=repo.sale("sale",lines(),listOf("CASH" to 800L),customerId="c",lineTotals=mapOf("s" to 800L),reason="Accord client");assertEquals(800,s.getLong("total"));assertEquals(1000,repo.snapshot().stock.single().price)}
 @Test fun creditExceptionIsExplicitAndSingleUse(){repo.creditRequest("req","req","c",2000,LocalDate.now().plusDays(1).toString(),"Exception");repo.decideCreditRequest("approve","req",0,true,"Autorise");repo.sale("sale",lines(4000),emptyList(),customerId="c",approval="req");denied("COMMERCIAL_APPROVAL_EXPIRED_OR_USED"){repo.sale("sale2",lines(),emptyList(),customerId="c",approval="req")}}
 @Test fun reservationHoldsDepositAndStock(){repo.reserveCustomerStock("reserve","reserve","c",LocalDate.now().plusDays(1).toString(),lines(),300,"CASH","Commande");assertEquals(19000,repo.snapshot().stock.single().available);denied("COMMERCIAL_WALLET_INSUFFICIENT"){repo.customerAdvance("refund","refund","c",1,"CASH",true,"Non")}}
 @Test fun reservationPickupConsumesDepositOnce(){repo.reserveCustomerStock("reserve","reserve","c",LocalDate.now().plusDays(1).toString(),lines(),300,"CASH","Commande");repo.sale("sale",lines(),listOf("CASH" to 700L),customerId="c",advance=300,reservationId="reserve");assertEquals(6000,repo.snapshot().expected!!.getLong("CASH"));assertEquals("COLLECTED",repo.commercialView().catalogRows("reservations").single().getString("status"))}
 @Test fun cancellationReleasesStockButKeepsAdvance(){repo.reserveCustomerStock("reserve","reserve","c",LocalDate.now().plusDays(1).toString(),lines(),300,"CASH","Commande");repo.changeReservation("cancel","reserve",0,"CANCELLED","Annule");assertEquals(20000,repo.snapshot().stock.single().available);assertEquals(300,repo.commercialView().catalogRows("customers").single().getLong("walletAvailable"))}
 @Test fun replayDepositDoesNotDuplicateCash(){val a=repo.customerAdvance("dep","dep","c",1000,"CASH",false,"Avance");val b=repo.customerAdvance("dep","dep","c",1000,"CASH",false,"Avance");assertEquals(a.toString(),b.toString());assertEquals(6000,repo.snapshot().expected!!.getLong("CASH"))}
 @Test fun creditAfterPaymentKeepsInvoiceDueNonNegative(){val id=sale().getString("sale");repo.creditSale("credit","note",id,200,"Geste");assertEquals(0L,repo.invoiceStatus(id).getLong("due"));assertEquals(200L,viewSale(id).getLong("refundable"))}
 @Test fun sharedInvoiceKeepsNameAndQuantity(){val id=sale().getString("sale");val text=commercialInvoiceText(repo.originalInvoice(id));assertTrue(text.contains("Client : Client"));assertTrue(text.contains("Article"));assertFalse(text.contains("0 piece"))}
}
