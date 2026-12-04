package cm.multicommerce.client

import android.content.Context
import android.database.Cursor
import android.util.AtomicFile
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SQLiteOpenHelper
import java.io.File
import java.io.RandomAccessFile
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** One wrapped random passphrase per database. No plaintext or destructive fallback. */
object EncryptedStorage {
    data class Prepared(val name: String,val password: ByteArray)
    // SQLCipher error-handler signatures differ across releases. A proxy deliberately refuses
    // every corruption callback instead of invoking a default handler that can delete files.
    val preserveOnCorruption: DatabaseErrorHandler=Proxy.newProxyInstance(
        DatabaseErrorHandler::class.java.classLoader,arrayOf(DatabaseErrorHandler::class.java)) {_,method,args ->
        when(method.name) {
            "toString" -> "PreserveDatabaseOnCorruption"
            "hashCode" -> 197904
            "equals" -> false
            else -> throw IllegalStateException("DATABASE_CORRUPT_PRESERVED",args?.filterIsInstance<Throwable>()?.firstOrNull())
        }
    } as DatabaseErrorHandler
    private var loaded=false
    @Synchronized fun load() {if(!loaded) {System.loadLibrary("sqlcipher");loaded=true}}
    private fun id(name: String)=MessageDigest.getInstance("SHA-256").digest(name.toByteArray()).joinToString("") {"%02x".format(it)}
    private fun metadata(context: Context,name: String,suffix: String)=File(context.noBackupFilesDir,"database-${id(name)}.$suffix")
    private fun atomicWrite(file: File,value: ByteArray) {
        val atomic=AtomicFile(file);val stream=atomic.startWrite()
        try {stream.write(value);atomic.finishWrite(stream)} catch(error: Throwable) {atomic.failWrite(stream);throw error}
    }
    private fun password(context: Context,name: String,targetExists: Boolean): ByteArray {
        val envelope=AtomicFile(metadata(context,name,"key"))
        val vault=CredentialVault("opaline.database.${id(name)}.v1")
        if(envelope.baseFile.exists() || File(envelope.baseFile.path+".bak").exists()) {
            val sealed=envelope.openRead().use {it.readBytes().toString(Charsets.UTF_8)}
            return vault.open(sealed,"database:$name:v1").also {check(it.size==44) {"DATABASE_KEY_INVALID"}}
        }
        check(!targetExists) {"DATABASE_KEY_MISSING"}
        val random=ByteArray(32).also {SecureRandom().nextBytes(it)}
        val secret=try {Base64.getEncoder().encode(random)} finally {random.fill(0)}
        try {atomicWrite(envelope.baseFile,vault.seal(secret,"database:$name:v1").toByteArray())}
        catch(error: Throwable) {secret.fill(0);throw error}
        return secret
    }
    private fun openCipher(file: File,key: ByteArray,create: Boolean=false)=SQLiteDatabase.openDatabase(
        file.path,key,null,if(create)SQLiteDatabase.CREATE_IF_NECESSARY else SQLiteDatabase.OPEN_READWRITE,preserveOnCorruption,null)
    private fun scalar(db: SQLiteDatabase,sql: String): Long=db.rawQuery(sql,emptyArray<String>()).use {check(it.moveToFirst());it.getLong(0)}
    private fun verify(db: SQLiteDatabase) {
        db.rawQuery("PRAGMA integrity_check",emptyArray<String>()).use {c ->
            check(c.moveToFirst() && c.getString(0)=="ok" && !c.moveToNext()) {"DATABASE_INTEGRITY_FAILED"}
        }
        db.rawQuery("PRAGMA cipher_integrity_check",emptyArray<String>()).use {c ->
            while(c.moveToNext())check(c.getString(0)=="ok") {"DATABASE_CIPHER_INTEGRITY_FAILED"}
        }
        db.rawQuery("PRAGMA foreign_key_check",emptyArray<String>()).use {check(!it.moveToFirst()) {"DATABASE_FOREIGN_KEY_FAILED"}}
    }
    private fun quote(value: String)="\""+value.replace("\"","\"\"")+"\""
    private fun fingerprint(db: SQLiteDatabase): ByteArray {
        val hash=MessageDigest.getInstance("SHA-256")
        fun part(bytes: ByteArray) {hash.update(ByteBuffer.allocate(4).putInt(bytes.size).array());hash.update(bytes)}
        part(scalar(db,"PRAGMA user_version").toString().toByteArray())
        val tables=mutableListOf<String>()
        db.rawQuery("SELECT type,name,tbl_name,sql FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' ORDER BY type,name",emptyArray<String>()).use {c ->
            while(c.moveToNext()) {
                for(i in 0..3)part((if(c.isNull(i))"<NULL>" else c.getString(i)).toByteArray())
                if(c.getString(0)=="table")tables.add(c.getString(1))
            }
        }
        // Include AUTOINCREMENT sequence values; statistics are deliberately not business data.
        if(scalar(db,"SELECT count(*) FROM sqlite_master WHERE name='sqlite_sequence'")>0)tables.add("sqlite_sequence")
        tables.sorted().forEach {table ->
            part(table.toByteArray())
            val columns=db.rawQuery("PRAGMA table_info(${quote(table)})",emptyArray<String>()).use {it.count}
            check(columns>0) {"DATABASE_SCHEMA_INVALID"}
            val order=(1..columns).joinToString(",")
            db.rawQuery("SELECT * FROM ${quote(table)} ORDER BY $order",emptyArray<String>()).use {c ->
                while(c.moveToNext()) {
                    hash.update(0x7f.toByte())
                    for(i in 0 until c.columnCount) {
                        val type=c.getType(i);hash.update(type.toByte())
                        part(when(type) {
                            Cursor.FIELD_TYPE_NULL -> byteArrayOf()
                            Cursor.FIELD_TYPE_BLOB -> c.getBlob(i)
                            else -> c.getString(i).toByteArray()
                        })
                    }
                }
            }
        }
        return hash.digest()
    }
    private fun removeCandidate(file: File) {
        // Only a never-committed encrypted candidate is removable. The legacy file is untouched.
        listOf("","-wal","-shm","-journal").forEach {suffix ->
            val candidate=File(file.path+suffix)
            check(!candidate.exists() || candidate.delete()) {"DATABASE_CANDIDATE_CLEANUP_FAILED"}
        }
    }
    private fun removeLegacy(file: File) {
        // Logical removal only. Secure erasure on flash storage cannot be guaranteed.
        listOf("-wal","-shm","-journal","").forEach {suffix ->
            val old=File(file.path+suffix)
            check(!old.exists() || old.delete()) {"DATABASE_LEGACY_CLEANUP_FAILED"}
        }
    }
    @Synchronized fun prepare(context: Context,name: String): Prepared {
        require(name.matches(Regex("[A-Za-z0-9._-]{1,120}"))) {"DATABASE_NAME_INVALID"}
        load();val legacy=context.getDatabasePath(name);val target=context.getDatabasePath("$name.enc")
        target.parentFile?.mkdirs()
        val marker=AtomicFile(metadata(context,name,"ready"))
        // Serialize first migration across threads and processes, not just repository instances.
        RandomAccessFile(metadata(context,name,"lock"),"rw").use {lockFile -> lockFile.channel.lock().use {
            val committed=marker.baseFile.exists() || File(marker.baseFile.path+".bak").exists()
            check(!committed || target.exists()) {"DATABASE_FILE_MISSING"}
            val key=password(context,name,target.exists())
            try {
                if(committed) {
                    val validMarker=marker.openRead().use {stream -> stream.readBytes().contentEquals(byteArrayOf(1))}
                    check(validMarker) {"DATABASE_MARKER_INVALID"}
                    openCipher(target,key).use {verify(it)}
                    if(legacy.exists())removeLegacy(legacy)
                } else if(legacy.exists()) {
                    if(target.exists())removeCandidate(target)
                    var expected: ByteArray?=null
                    openCipher(legacy,byteArrayOf()).use {source ->
                        source.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)",emptyArray<String>()).use {c ->
                            check(c.moveToFirst() && c.getInt(0)==0) {"DATABASE_BUSY"}
                        }
                        source.rawQuery("PRAGMA journal_mode=DELETE",emptyArray<String>()).use {c ->
                            check(c.moveToFirst() && c.getString(0).equals("delete",true)) {"DATABASE_BUSY"}
                        }
                        val version=scalar(source,"PRAGMA user_version")
                        val autoVacuum=scalar(source,"PRAGMA auto_vacuum")
                        source.execSQL("ATTACH DATABASE ? AS encrypted KEY ?",arrayOf(target.path,key.toString(Charsets.US_ASCII)))
                        try {
                            source.execSQL("PRAGMA encrypted.auto_vacuum=$autoVacuum")
                            source.beginTransaction()
                            try {
                                verify(source);expected=fingerprint(source)
                                source.rawQuery("SELECT sqlcipher_export('encrypted')",emptyArray<String>()).use {cursor -> cursor.moveToFirst()}
                                source.execSQL("PRAGMA encrypted.user_version=$version")
                                source.setTransactionSuccessful()
                            } finally {source.endTransaction()}
                        } finally {source.execSQL("DETACH DATABASE encrypted")}
                    }
                    openCipher(target,key).use {copy ->
                        verify(copy)
                        check(MessageDigest.isEqual(expected,fingerprint(copy))) {"DATABASE_COPY_MISMATCH"}
                    }
                    RandomAccessFile(target,"rw").use {it.fd.sync()}
                    atomicWrite(marker.baseFile,byteArrayOf(1))
                    removeLegacy(legacy)
                } else {
                    // A previous interrupted new-database creation may leave an encrypted version-0 file.
                    openCipher(target,key,create=true).use {verify(it)}
                    RandomAccessFile(target,"rw").use {it.fd.sync()}
                    atomicWrite(marker.baseFile,byteArrayOf(1))
                }
                return Prepared(target.name,key)
            } catch(error: Throwable) {key.fill(0);throw error}
        }}
    }
    /** BKP-001: the on-disk encrypted file of a database (never the legacy plaintext path). */
    fun databaseFile(context: Context,name: String): File=context.getDatabasePath("$name.enc")
    /**
     * BKP-001: reads the EXISTING sealed passphrase of a database without
     * creating anything and without touching the database file itself (the
     * backup service uses it while the repositories hold the file open).
     * Returns null when this device has no key envelope for that database.
     */
    @Synchronized fun passphraseIfPresent(context: Context,name: String): ByteArray? {
        val envelope=AtomicFile(metadata(context,name,"key"))
        if(!(envelope.baseFile.exists() || File(envelope.baseFile.path+".bak").exists()))return null
        val vault=CredentialVault("opaline.database.${id(name)}.v1")
        val sealed=envelope.openRead().use {it.readBytes().toString(Charsets.UTF_8)}
        return vault.open(sealed,"database:$name:v1").also {check(it.size==44) {"DATABASE_KEY_INVALID"}}
    }
    /**
     * BKP-001: full trial verification of an encrypted database file with a
     * candidate passphrase (integrity, cipher integrity, foreign keys) —
     * returns its user_version. Throws on a wrong passphrase or any
     * corruption; the file is opened read-only and never modified.
     */
    fun verifyFile(file: File,password: ByteArray): Int {
        load()
        val db=SQLiteDatabase.openDatabase(file.path,password,null,SQLiteDatabase.OPEN_READONLY,preserveOnCorruption,null)
        try {verify(db);return scalar(db,"PRAGMA user_version").toInt()} finally {db.close()}
    }
}

/** Common encrypted adapter. Schema migrations remain the responsibility of each database. */
abstract class EncryptedOpenHelper private constructor(context: Context,private val prepared: EncryptedStorage.Prepared,version: Int):
    SQLiteOpenHelper(context,prepared.name,prepared.password,null,version,0,EncryptedStorage.preserveOnCorruption,null,false) {
    constructor(context: Context,name: String,version: Int):this(context,EncryptedStorage.prepare(context,name),version)
    override fun onConfigure(db: SQLiteDatabase) {
        db.execSQL("PRAGMA cipher_memory_security=ON")
        db.setForeignKeyConstraintsEnabled(true)
    }
    // T7: zetetic's SQLiteOpenHelper stores the password array by reference
    // (verified in the sqlcipher-android 4.12.0 bytecode: mPassword is
    // assigned, never copied), so wiping it in close() leaves THIS instance
    // permanently unable to reopen — a later getWritableDatabase() would
    // present the all-zero key and surface as a fake database corruption.
    // Contract: a closed EncryptedOpenHelper must be DISCARDED, never
    // reused. The owners (LocalCommerce, SecurityRepository) honour this by
    // dropping their helper on close() and building a fresh one — whose
    // EncryptedStorage.prepare() re-reads the sealed key — on next access.
    @Synchronized override fun close() {try {super.close()} finally {prepared.password.fill(0)}}
}
