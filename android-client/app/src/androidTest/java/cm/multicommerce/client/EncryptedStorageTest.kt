package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest

/** Native migration/Keystore tests supplied for the user's Android environment, not run here. */
class EncryptedStorageTest {
    private val context: Context=ApplicationProvider.getApplicationContext()
    private fun fresh()="encryption-test-${UUID.randomUUID()}.db"
    @Test fun plaintextMigrationPreservesRowsVersionAndTriggers() {
        val name=fresh()
        try {
            context.openOrCreateDatabase(name,0,null).use {old ->
                old.execSQL("CREATE TABLE sample(id INTEGER PRIMARY KEY AUTOINCREMENT,v TEXT)")
                old.execSQL("CREATE TABLE changes(v TEXT)")
                old.execSQL("CREATE TRIGGER tr AFTER INSERT ON sample BEGIN INSERT INTO changes VALUES(new.v); END")
                old.execSQL("INSERT INTO sample(v) VALUES('Données test')");old.version=7
            }
            TestDatabaseFiles.open(context,name).use {copy ->
                assertEquals(7,copy.version)
                copy.rawQuery("SELECT v FROM sample",emptyArray<String>()).use {c ->assertTrue(c.moveToFirst());assertEquals("Données test",c.getString(0))}
                copy.execSQL("INSERT INTO sample(v) VALUES('Après migration')")
                copy.rawQuery("SELECT count(*) FROM changes",emptyArray<String>()).use {c ->c.moveToFirst();assertEquals(2,c.getInt(0))}
            }
            assertFalse(context.getDatabasePath(name).exists())
            assertTrue(context.getDatabasePath("$name.enc").exists())
        } finally {TestDatabaseFiles.delete(context,name)}
    }
    @Test fun encryptedFileCannotBeReadByFrameworkSqlite() {
        val name=fresh()
        try {
            TestDatabaseFiles.open(context,name).use {it.execSQL("CREATE TABLE private_data(v TEXT)")}
            var denied=false
            try {android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath("$name.enc").path,null,
                android.database.sqlite.SQLiteDatabase.OPEN_READONLY).use {it.rawQuery("SELECT * FROM sqlite_master",null).use {c ->c.moveToFirst()}}}
            catch(expected: Exception) {denied=true}
            assertTrue(denied)
        } finally {TestDatabaseFiles.delete(context,name)}
    }
    @Test fun missingKeyDoesNotCreateReplacementOrDeleteDatabase() {
        val name=fresh()
        try {
            TestDatabaseFiles.open(context,name).use {it.execSQL("CREATE TABLE private_data(v TEXT)")}
            val file=context.getDatabasePath("$name.enc");val before=file.readBytes()
            val id=MessageDigest.getInstance("SHA-256").digest(name.toByteArray()).joinToString("") {"%02x".format(it)}
            KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry("opaline.database.$id.v1")}
            try {EncryptedStorage.prepare(context,name);fail("Expected KEY_UNAVAILABLE")}
            catch(expected: IllegalStateException) {assertEquals("KEY_UNAVAILABLE",expected.message)}
            assertArrayEquals(before,file.readBytes())
        } finally {TestDatabaseFiles.delete(context,name)}
    }
    @Test fun interruptedCandidateIsRebuiltFromPreservedPlaintext() {
        val name=fresh()
        try {
            context.openOrCreateDatabase(name,0,null).use {it.execSQL("CREATE TABLE sample(v TEXT)");it.execSQL("INSERT INTO sample VALUES('Conservé')")}
            // First migration creates envelope/marker. Simulate pre-commit interruption by removing marker
            // and restoring a legacy source. The candidate must never replace that source unverified.
            TestDatabaseFiles.open(context,name).close()
            val id=MessageDigest.getInstance("SHA-256").digest(name.toByteArray()).joinToString("") {"%02x".format(it)}
            File(context.noBackupFilesDir,"database-$id.ready").delete()
            context.openOrCreateDatabase(name,0,null).use {it.execSQL("CREATE TABLE sample(v TEXT)");it.execSQL("INSERT INTO sample VALUES('Source de reprise')")}
            TestDatabaseFiles.open(context,name).use {db ->db.rawQuery("SELECT v FROM sample",emptyArray<String>()).use {c ->c.moveToFirst();assertEquals("Source de reprise",c.getString(0))}}
        } finally {TestDatabaseFiles.delete(context,name)}
    }
    @Test fun committedDatabaseMissingNeverRecreatedEmpty() {
        val name=fresh()
        try {
            TestDatabaseFiles.open(context,name).close()
            assertTrue(context.getDatabasePath("$name.enc").delete())
            try {EncryptedStorage.prepare(context,name);fail("Expected DATABASE_FILE_MISSING")}
            catch(expected: IllegalStateException) {assertEquals("DATABASE_FILE_MISSING",expected.message)}
            assertFalse(context.getDatabasePath("$name.enc").exists())
        } finally {TestDatabaseFiles.delete(context,name)}
    }
}
