package cm.multicommerce.client
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.LocalDate

/** Supplied for Android/SQLCipher execution; not claimed executed in this environment. */
@RunWith(AndroidJUnit4::class)
class AuditB34RepositoryTest {
 private lateinit var context: Context
 private lateinit var repo: LocalCommerce
 private lateinit var name: String
 private val actor=LocalActor("b34-owner","OWNER","TEST-B34","BPR",AccessPolicy.permissions)
 private val today get()=LocalDate.now().toString()
 @Before fun setup(){context=ApplicationProvider.getApplicationContext();name="audit-b34-${newId()}.db";repo=LocalCommerce(context,actor,name);repo.openCash("open",5000)}
 @After fun cleanup(){repo.close();TestDatabaseFiles.delete(context,name)}
 private fun expense(op: String="expense",paid: Long=0)=repo.recordOperatingExpense(op,"expense",null,today,"Loyer",1000,today,today,"F-1",paid,"CASH",today,"Test")
 private fun expenseRow()=repo.operatingView().catalogRows("expenses").single()
 private fun denied(work: ()->Unit){var failed=false;try{work()}catch(e: Exception){failed=true};assertTrue(failed)}
 @Test fun plannedRuleDoesNotMoveCash(){repo.saveOperatingRule("rule","rule",-1,"Loyer","Loyer",1000,"MONTHLY",today,"STORE",true,"Test");assertEquals(5000L,repo.snapshot().expected!!.getLong("CASH"));assertTrue(repo.operatingView().catalogRows("expenses").isEmpty())}
 @Test fun unpaidExpenseCreatesNoCashMovement(){expense();assertEquals(5000L,repo.snapshot().expected!!.getLong("CASH"));assertEquals(0L,expenseRow().getLong("paid"))}
 @Test fun paidExpenseMovesCashOnce(){expense(paid=400);assertEquals(4600L,repo.snapshot().expected!!.getLong("CASH"));assertEquals(400L,expenseRow().getLong("paid"))}
 @Test fun paymentDoesNotDuplicateExpense(){expense(paid=400);repo.payOperatingExpense("pay","expense",600,"CASH",today,"Test");assertEquals(4000L,repo.snapshot().expected!!.getLong("CASH"));assertEquals(1,repo.operatingView().catalogRows("expenses").size);assertEquals(1000L,repo.activityReport().getLong("operatingActual"))}
 @Test fun replayIsIdempotent(){val first=expense(paid=400);val second=expense(paid=400);assertEquals(first.toString(),second.toString());assertEquals(4600L,repo.snapshot().expected!!.getLong("CASH"))}
 @Test fun overpaymentRollsBack(){expense(paid=900);denied{repo.payOperatingExpense("pay","expense",101,"CASH",today,"Test")};assertEquals(4100L,repo.snapshot().expected!!.getLong("CASH"));assertEquals(900L,expenseRow().getLong("paid"))}
 @Test fun voidRestoresPaidCashAndActualCost(){expense(paid=400);repo.voidOperatingExpense("void","expense","Remboursement constaté");assertEquals(5000L,repo.snapshot().expected!!.getLong("CASH"));assertEquals(0L,repo.activityReport().getLong("operatingActual"));assertEquals(1,expenseRow().getInt("voided"))}
 @Test fun genericVoidCannotBypassPayment(){expense(paid=400);denied{repo.voidCostSource("void","expense:expense","Test")};assertEquals(4600L,repo.snapshot().expected!!.getLong("CASH"))}
 @Test fun lockedProfileCannotBeChanged(){repo.saveInvoiceProfile("profile",-1,"MODERNE",json("name" to "Boutique Test").toString(),true,"Test");denied{repo.saveInvoiceProfile("change",0,"TICKET",json("name" to "Autre").toString(),true,"Test")};assertEquals("MODERNE",repo.invoiceProfile().getString("template"))}
 @Test fun ownerCanUnlockWithReason(){repo.saveInvoiceProfile("profile",-1,"MODERNE",json("name" to "Boutique Test").toString(),true,"Test");repo.unlockInvoiceProfile("unlock",0,"Changement validé");assertEquals(0,repo.invoiceProfile().getInt("locked"));assertEquals(1L,repo.invoiceProfile().getLong("revision"))}
 @Test fun documentRoundTripSurvivesReopen(){expense();val bytes="%PDF-1.7\n1 0 obj\nendobj\n%%EOF".toByteArray();repo.attachDocument("attach","doc","EXPENSE","expense",null,"preuve.pdf","application/pdf",bytes);repo.close();repo=LocalCommerce(context,actor,name);assertArrayEquals(bytes,repo.documentBytes("doc").second)}
 @Test fun documentRemovalRetainsHistoryButDeniesOpening(){expense();repo.attachDocument("attach","doc","EXPENSE","expense",null,"preuve.txt","text/plain","Justificatif".toByteArray());repo.detachDocument("detach","doc","Erreur de document");assertTrue(repo.documents("EXPENSE","expense",null).catalogRows("documents").isEmpty());denied{repo.documentBytes("doc")}}
 @Test fun referenceChoicePersists(){repo.saveReferenceChoice("ref","FORMAT","","Sac renforcé",-1,true,"Test");repo.close();repo=LocalCommerce(context,actor,name);assertEquals("Sac renforcé",repo.referenceChoices().catalogRows("choices").single().getString("value"))}
 @Test fun referenceRevisionConflictDenied(){repo.saveReferenceChoice("ref","FORMAT","","Sac",-1,true,"Test");denied{repo.saveReferenceChoice("stale","FORMAT","","Sac",-1,false,"Test")};assertEquals(1,repo.referenceChoices().catalogRows("choices").single().getInt("active"))}
}
