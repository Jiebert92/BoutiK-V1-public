package cm.multicommerce.client

import android.content.Context
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import net.zetetic.database.sqlcipher.SQLiteDatabase

/** Test-only inspection and cleanup; never packaged in the main application. */
object TestDatabaseFiles {
    fun open(context: Context,name: String): SQLiteDatabase {
        val prepared=EncryptedStorage.prepare(context,name)
        return try {
            SQLiteDatabase.openDatabase(context.getDatabasePath(prepared.name).path,prepared.password,null,
            SQLiteDatabase.OPEN_READWRITE,EncryptedStorage.preserveOnCorruption,null)
        } finally {
            prepared.password.fill(0)
        }
    }
    /** T7: test-side failure injection. Installs a trigger directly on the
     * encrypted database while no repository holds it open, so rollback tests
     * can abort a production transaction mid-flight without any failure hook
     * in the production API. Drop the trigger before asserting final state. */
    fun installTrigger(context: Context,name: String,sql: String) {
        this.open(context,name).use { it.execSQL(sql) }
    }
    fun dropTrigger(context: Context,name: String,trigger: String) {
        this.open(context,name).use { it.execSQL("DROP TRIGGER IF EXISTS $trigger") }
    }
    fun delete(context: Context,name: String) {
        context.deleteDatabase(name)
        context.deleteDatabase("$name.enc")
        val id=MessageDigest.getInstance("SHA-256").digest(name.toByteArray()).joinToString("") {"%02x".format(it)}
        listOf("key","ready","lock").forEach {suffix ->
            listOf("",".bak",".new").forEach {extra ->File(context.noBackupFilesDir,"database-$id.$suffix$extra").delete()}
        }
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            deleteEntry("opaline.database.$id.v1")
        }
    }
}
