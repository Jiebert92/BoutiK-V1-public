package cm.multicommerce.client
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class NativeAccountsTest {
    private lateinit var context: Context
    private lateinit var repo: LocalCommerce
    private lateinit var name: String
    private val actor=LocalActor("test-owner","OWNER","TEST-A","BPR",setOf("credit.approve","catalog.write","buy.write","receive.validate","sale.validate","sale.draft","stock.read","sale.read","audit.read","cash.open","cash.use","cash.read","cash.close","customers.write","accounts.read","credit.allow","payment.receive"))
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext();name="accounts-${newId()}.db";repo=LocalCommerce(context,actor,name)
        repo.addProduct("p","p","Article de test","unité",1000)
        repo.addSupply("s","s","lot","p","Fournisseur test","F","20","unité",20000,null)
        repo.receive("r","s",20000,20000,0,0,"Réception test")
        repo.openCash("open",5000);repo.addCustomer("c","c","Client test",3000)
    }
    @After fun cleanup() { repo.close();TestDatabaseFiles.delete(context,name) }
    private fun lines()=listOf(CartLine("s","Article de test","unité",1000,1000))
    private fun sale(op: String="sale",paid: Long=400,customer: String?="c")=repo.sale(op,lines(),if(paid>0)listOf("CASH" to paid) else emptyList(),customerId=customer)
    private fun rejected(code: String,work: ()->Unit) {
        val result=runCatching { work() };assertTrue("Expected rejection $code",result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains(code))
    }
    @Test fun partialCreditHasStatement() { sale();assertEquals(600L,repo.statement("c").getLong("closing"));assertEquals(2,repo.statement("c").getJSONArray("entries").length()) }
    @Test fun anonymousPartialIsRejected() { rejected("CREDIT_REQUIRES_IDENTIFIED_CUSTOMER"){sale(customer=null)};assertEquals(20000L,repo.snapshot().stock.single().available) }
    @Test fun anonymousPaidStillWorks() { sale(paid=1000,customer=null);assertEquals(0L,repo.statement("c").getLong("closing")) }
    @Test fun creditLimitIsEnforced() { repeat(3){sale("s$it",0)};rejected("CREDIT_LIMIT_EXCEEDED"){sale("s4",0)};assertEquals(17000L,repo.snapshot().stock.single().available) }
    @Test fun settlementNeverMovesStock() { val sale=sale();val stock=repo.snapshot().stock.single().available;repo.settle("pay",sale.getString("sale"),"CASH",200,"Règlement");assertEquals(stock,repo.snapshot().stock.single().available);assertEquals(400L,repo.statement("c").getLong("closing")) }
    @Test fun replayHasOneReceipt() { val sale=sale();val a=repo.settle("pay",sale.getString("sale"),"CASH",200,"Règlement");val b=repo.settle("pay",sale.getString("sale"),"CASH",200,"Règlement");assertEquals(a.toString(),b.toString());assertEquals(1,repo.snapshot().paymentReceipts.size) }
    @Test fun settlementRollbackIsAtomic() {
        val saleId=sale().getString("sale")
        // T7: the failure is injected from the test side — a trigger aborts
        // the payment-receipt insert, which happens after the payment and
        // cash rows inside the settle transaction. (settle() no longer
        // carries a production failure hook.)
        repo.close()
        TestDatabaseFiles.installTrigger(context,name,"CREATE TRIGGER test_fail_after_payment BEFORE INSERT ON payment_receipts BEGIN SELECT RAISE(ABORT,'TEST_FAILURE_AFTER_PAYMENT'); END")
        repo=LocalCommerce(context,actor,name)
        try { rejected("TEST_FAILURE_AFTER_PAYMENT"){repo.settle("pay",saleId,"CASH",200,"Test")} }
        finally { repo.close();TestDatabaseFiles.dropTrigger(context,name,"test_fail_after_payment");repo=LocalCommerce(context,actor,name) }
        assertEquals(600L,repo.statement("c").getLong("closing"));assertEquals(0,repo.snapshot().paymentReceipts.size);assertEquals(5400L,repo.snapshot().expected!!.getLong("CASH"))
    }
    @Test fun overpaymentIsRejected() { val sale=sale();rejected("OVERPAYMENT"){repo.settle("pay",sale.getString("sale"),"CASH",601,"Test")};assertEquals(600L,repo.statement("c").getLong("closing")) }
    @Test fun invoiceRemainsFrozen() { val sale=sale();val before=repo.snapshot().invoices.single().toString();repo.settle("pay",sale.getString("sale"),"MOBILE_MONEY",600,"Test");assertEquals(before,repo.snapshot().invoices.single().toString());assertEquals(0L,repo.invoiceStatus(sale.getString("sale")).getLong("due")) }
    @Test fun draftRestoresCustomerAfterReopen() { repo.saveDraft("draft",lines(),"c");repo.close();repo=LocalCommerce(context,actor,name);assertEquals("c",repo.snapshot().draft!!.getString("customer")) }
    @Test fun saleConsumesDraftAndContext() { repo.saveDraft("sale",lines(),"c");sale();assertNull(repo.snapshot().draft) }
    @Test fun foreignStoreCannotReadAccount() { LocalCommerce(context,actor.copy(store="OTHER"),name).use { other -> rejected("CUSTOMER_UNKNOWN_OR_FORBIDDEN"){other.statement("c")} } }
    @Test fun paymentPermissionIsRequired() { val sale=sale();LocalCommerce(context,actor.copy(permissions=actor.permissions-"payment.receive"),name).use { other -> rejected("PERMISSION"){other.settle("pay",sale.getString("sale"),"CASH",200,"Test")} } }
    @Test fun migrationV1PreservesProduct() {
        val oldName="v1-${newId()}.db"
        try {
            val old=object: SQLiteOpenHelper(context,oldName,null,1) {
                override fun onCreate(db: SQLiteDatabase) {
                    listOf("schema.sql","cash_schema.sql").forEach { file -> context.assets.open(file).bufferedReader().useLines { lines -> lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("--") && !it.startsWith("PRAGMA") }.forEach { db.execSQL(it) } } }
                    db.execSQL("INSERT INTO products VALUES('legacy','Produit conservé','unité',1000)")
                }
                override fun onUpgrade(db: SQLiteDatabase,oldVersion: Int,newVersion: Int) { error("UNEXPECTED") }
            }
            old.writableDatabase;old.close()
            LocalCommerce(context,actor,oldName).use { upgraded -> assertEquals("legacy",upgraded.snapshot().products.single()["id"]) }
            CommerceDb(context,oldName).use { db -> assertEquals(12,db.readableDatabase.version) }
        } finally { TestDatabaseFiles.delete(context,oldName) }
    }
}
