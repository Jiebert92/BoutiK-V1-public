package cm.multicommerce.client
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.Assert.*
class InventoryMigrationTest {
 // Cumulative CommerceDb schema files in the exact order onCreate/onUpgrade
 // apply them: entry 0 builds a version-1 database and each following entry
 // is the additive file of the next version (2..14). Building a legacy
 // database at version N applies the first N entries, mirroring what the
 // production code of that era would have created.
 private val schemaSteps=listOf(
   listOf("schema.sql","cash_schema.sql"),
   listOf("accounts_schema.sql"),
   listOf("inventory_schema.sql"),
   listOf("catalog_schema.sql","catalog_backfill.sql"),
   listOf("cost_schema.sql"),
   listOf("stock_schema.sql"),
   listOf("commercial_schema.sql"),
   listOf("sector_schema.sql"),
   listOf("alert_schema.sql"),
   listOf("floor_schema.sql"),
   listOf("mode_schema.sql"),
   listOf("order_schema.sql"),
   listOf("photo_schema.sql"),
   listOf("reference_schema.sql"))
 private fun execFile(ctx: Context,db: SQLiteDatabase,file: String) {
   ctx.assets.open(file).bufferedReader().useLines { lines ->
     lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("--") && !it.startsWith("PRAGMA") }.forEach { db.execSQL(it) }
   }
 }
 private fun buildLegacy(ctx: Context,name: String,version: Int) {
   ctx.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use { db ->
     for(step in 0 until version) schemaSteps[step].forEach { execFile(ctx,db,it) }
     // Representative business data, valid from version 1: a received supply
     // (10000 milli in stock) and a completed cash sale of 1000 milli on an
     // open cash session (9000 milli left, invoice issued and paid).
     listOf(
       "INSERT INTO operations VALUES('op-receive','store','legacy-actor','legacy-device','fp','{}','2026-01-01T00:00:00Z')",
       "INSERT INTO operations VALUES('op-cash','store','legacy-actor','legacy-device','fp','{}','2026-01-01T00:01:00Z')",
       "INSERT INTO operations VALUES('op-sale','store','legacy-actor','legacy-device','fp','{}','2026-01-01T00:02:00Z')",
       "INSERT INTO products VALUES('legacy','Conserve','u',100)",
       "INSERT INTO lots VALUES('lot-legacy','store')",
       "INSERT INTO supplies VALUES('supply-legacy','lot-legacy','legacy','Fournisseur test','FAC-LEGACY','10','pièce',10000,NULL)",
       "INSERT INTO receipts VALUES('receipt-legacy','op-receive','supply-legacy',10000,10000,0,0)",
       "INSERT INTO movements VALUES('move-receive','op-receive','store','supply-legacy','AVAILABLE',10000,'Réception test')",
       "INSERT INTO cash_sessions VALUES('cash-legacy','store','legacy-actor','legacy-device',5000,'op-cash','2026-01-01T00:01:00Z')",
       "INSERT INTO sales VALUES('sale-legacy','op-sale','store',NULL,1000)",
       "INSERT INTO sale_lines VALUES('line-legacy','sale-legacy','supply-legacy',1000,1000,1000)",
       "INSERT INTO invoices VALUES('FAC-LEGACY','sale-legacy','{\"invoice\":\"FAC-LEGACY\",\"total\":1000}')",
       "INSERT INTO payments VALUES('payment-legacy','op-sale','sale-legacy','CASH',1000)",
       "INSERT INTO cash_entries VALUES('entry-legacy','cash-legacy','payment-legacy','CASH',1000,'op-sale')",
       "INSERT INTO movements VALUES('move-sale','op-sale','store','supply-legacy','AVAILABLE',-1000,'Vente validée')"
     ).forEach { db.execSQL(it) }
     if(version>=2) db.execSQL("INSERT INTO payment_receipts VALUES('receipt-legacy','payment-legacy','{\"id\":\"REG-LEGACY\",\"amount\":1000}')")
     db.version=version
   }
 }
 private fun migrate(version: Int) {
   val ctx=ApplicationProvider.getApplicationContext<Context>();val name="migration-${newId()}.db"
   try {
     buildLegacy(ctx,name,version)
     val actor=LocalActor("test","TEST","device","store",localPermissions)
     LocalCommerce(ctx,actor,name).use { repo ->
       val snapshot=repo.snapshot()
       assertTrue(snapshot.products.any { it["id"]=="legacy" })
       assertEquals(9000L,snapshot.stock.single { it.id=="supply-legacy" }.available)
       assertEquals(1,snapshot.invoices.size)
       assertEquals("FAC-LEGACY",snapshot.invoices.single().getString("invoice"))
       assertTrue(repo.inventories().isEmpty())
     }
     TestDatabaseFiles.open(ctx,name).use { db ->
       assertEquals(14,db.version)
       // VF-8 : les tables de références existent après migration, vides —
       // les objets d'avant la tranche restent sans référence.
       db.rawQuery("SELECT COUNT(*) FROM reference_counters",null).use { c -> assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0)) }
       db.rawQuery("SELECT COUNT(*) FROM object_references",null).use { c -> assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0)) }
     }
   } finally { TestDatabaseFiles.delete(ctx,name) }
 }
 @Test fun migrateOneToFourteen(){migrate(1)}
 @Test fun migrateTwoToFourteen(){migrate(2)}
 @Test fun migrateThreeToFourteen(){migrate(3)}
 @Test fun migrateFourToFourteen(){migrate(4)}
 @Test fun migrateFiveToFourteen(){migrate(5)}
 @Test fun migrateSixToFourteen(){migrate(6)}
 @Test fun migrateSevenToFourteen(){migrate(7)}
 @Test fun migrateEightToFourteen(){migrate(8)}
 @Test fun migrateNineToFourteen(){migrate(9)}
 @Test fun migrateTenToFourteen(){migrate(10)}
 @Test fun migrateElevenToFourteen(){migrate(11)}
 @Test fun migrateTwelveToFourteen(){migrate(12)}
 @Test fun migrateThirteenToFourteen(){migrate(13)}
}
