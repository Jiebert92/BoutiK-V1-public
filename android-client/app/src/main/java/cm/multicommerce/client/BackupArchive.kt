package cm.multicommerce.client

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * BKP-001 — format de l'archive portable chiffrée (couche pure, sans Android,
 * donc testable en JVM ; la partie SQLCipher vit dans BackupService).
 *
 * L'archive est un conteneur ZIP contenant exactement trois entrées :
 *   manifest.json  — métadonnées en clair (voir BackupManifest) ;
 *   commerce.db    — la base commerciale RE-CHIFFRÉE par SQLCipher sous la
 *                    clé d'archive (jamais la clé de l'appareil) ;
 *   access.db      — la base d'accès RE-CHIFFRÉE de la même façon.
 *
 * Clé d'archive : PBKDF2WithHmacSHA256(mot de passe choisi par le
 * propriétaire, sel aléatoire de 16 octets propre à chaque archive,
 * 240 000 itérations, 32 octets). La phrase de passe SQLCipher est le
 * Base64 de cette clé (44 caractères), exactement la convention des phrases
 * de passe d'appareil (EncryptedStorage) : une archive créée sur un
 * téléphone s'ouvre sur tout autre téléphone avec le seul mot de passe.
 * Aucun mot de passe ni aucune clé d'archive n'est stocké quelque part.
 *
 * Intégrité : le manifeste porte la taille et l'empreinte SHA-256 de chaque
 * charge utile chiffrée ; la vérification les contrôle AVANT tout essai de
 * déchiffrement, et le déchiffrement d'essai (intégrité SQLCipher) précède
 * toujours tout remplacement de données.
 */
class BackupException(val code: String) : IllegalStateException(code)

object BackupCrypto {
    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val KDF_ITERATIONS = 240_000
    const val KDF_SALT_BYTES = 16
    const val KDF_KEY_BYTES = 32
    const val MIN_ITERATIONS = 50_000
    const val MAX_ITERATIONS = 2_000_000

    fun randomSalt(): ByteArray = ByteArray(KDF_SALT_BYTES).also { SecureRandom().nextBytes(it) }

    /**
     * Dérivation brute. Les bornes de production (sel de 16 octets,
     * itérations dans [MIN_ITERATIONS, MAX_ITERATIONS]) sont imposées par
     * les constantes d'export et par BackupManifest.validate pour les
     * archives reçues — jamais par les paramètres bruts d'un fichier.
     */
    fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int, keyBytes: Int = KDF_KEY_BYTES): ByteArray {
        require(salt.isNotEmpty() && iterations >= 1) { "BACKUP_KDF_PARAMETERS_INVALID" }
        require(keyBytes == KDF_KEY_BYTES) { "BACKUP_KDF_KEY_INVALID" }
        val spec = PBEKeySpec(password, salt, iterations, keyBytes * 8)
        try {
            return SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).encoded
                ?: throw BackupException("BACKUP_KDF_UNAVAILABLE")
        } catch (error: BackupException) {
            throw error
        } catch (error: Exception) {
            throw BackupException("BACKUP_KDF_UNAVAILABLE")
        } finally {
            spec.clearPassword()
        }
    }

    /** Phrase de passe SQLCipher d'une clé dérivée : Base64, 44 caractères. */
    fun passphrase(key: ByteArray): String {
        require(key.size == KDF_KEY_BYTES) { "BACKUP_KDF_KEY_INVALID" }
        return Base64.getEncoder().encodeToString(key)
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        BufferedInputStream(FileInputStream(file)).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun secureEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
}

/** Une base dans le manifeste : nom d'entrée fixe, version du schéma, taille et empreinte de la charge utile chiffrée. */
data class BackupDatabaseEntry(
    val id: String,
    val file: String,
    val userVersion: Int,
    val bytes: Long,
    val sha256: String
)

/**
 * Manifeste de l'archive. Champs stables du format 1 ; toute évolution du
 * format devra incrémenter [FORMAT_VERSION] et rester lisible ici.
 */
data class BackupManifest(
    val createdAt: String,
    val appVersionName: String,
    val appVersionCode: Int,
    val company: String,
    val shop: String,
    val kdfSaltBase64: String,
    val kdfIterations: Int,
    val databases: List<BackupDatabaseEntry>
) {
    companion object {
        const val FORMAT = "multicommerce-backup"
        const val FORMAT_VERSION = 1
        const val MANIFEST_ENTRY = "manifest.json"
        const val COMMERCE_ID = "commerce"
        const val COMMERCE_ENTRY = "commerce.db"
        const val ACCESS_ID = "access"
        const val ACCESS_ENTRY = "access.db"
    }

    fun database(id: String): BackupDatabaseEntry = databases.first { it.id == id }

    /**
     * Validation stricte d'un manifeste lu depuis une archive extérieure :
     * on ne fait jamais confiance aux paramètres annoncés (les itérations
     * sont bornées pour éviter un déni de service par archive piégée, les
     * versions de base ne doivent pas dépasser celles que cette application
     * sait ouvrir — une archive plus récente est refusée, pas dégradée).
     */
    fun validate(maxCommerceVersion: Int, maxAccessVersion: Int) {
        fun fail(): Nothing = throw BackupException("BACKUP_MANIFEST_INVALID")
        if (kdfIterations !in BackupCrypto.MIN_ITERATIONS..BackupCrypto.MAX_ITERATIONS) fail()
        val salt = try {
            Base64.getDecoder().decode(kdfSaltBase64)
        } catch (error: Exception) {
            fail()
        }
        if (salt.size != BackupCrypto.KDF_SALT_BYTES) fail()
        if (databases.size != 2) fail()
        val commerce = databases.firstOrNull { it.id == COMMERCE_ID } ?: fail()
        val access = databases.firstOrNull { it.id == ACCESS_ID } ?: fail()
        if (commerce.file != COMMERCE_ENTRY || access.file != ACCESS_ENTRY) fail()
        for (entry in databases) {
            if (entry.bytes <= 0) fail()
            if (!entry.sha256.matches(Regex("[0-9a-f]{64}"))) fail()
        }
        if (commerce.userVersion !in 1..maxCommerceVersion) throw BackupException("BACKUP_VERSION_TOO_RECENT")
        if (access.userVersion !in 1..maxAccessVersion) throw BackupException("BACKUP_VERSION_TOO_RECENT")
    }
}

/**
 * Sérialisation du manifeste : JSON écrit et relu par ce seul code (structure
 * plate et connue), pour rester testable en JVM sans dépendance. L'écriture
 * échappe toutes les chaînes ; la lecture est un analyseur strict qui refuse
 * tout document malformé plutôt que d'interpréter à moitié.
 */
object BackupManifestJson {
    fun write(manifest: BackupManifest): String {
        val out = StringBuilder()
        out.append('{')
        field(out, "format", BackupManifest.FORMAT, first = true)
        number(out, "formatVersion", BackupManifest.FORMAT_VERSION)
        field(out, "createdAt", manifest.createdAt)
        field(out, "appVersionName", manifest.appVersionName)
        number(out, "appVersionCode", manifest.appVersionCode)
        field(out, "company", manifest.company)
        field(out, "shop", manifest.shop)
        out.append(",\"kdf\":{")
        field(out, "algorithm", BackupCrypto.KDF_ALGORITHM, first = true)
        number(out, "iterations", manifest.kdfIterations)
        field(out, "salt", manifest.kdfSaltBase64)
        number(out, "keyBytes", BackupCrypto.KDF_KEY_BYTES)
        out.append('}')
        out.append(",\"databases\":[")
        manifest.databases.forEachIndexed { index, entry ->
            if (index > 0) out.append(',')
            out.append('{')
            field(out, "id", entry.id, first = true)
            field(out, "file", entry.file)
            number(out, "userVersion", entry.userVersion)
            number(out, "bytes", entry.bytes)
            field(out, "sha256", entry.sha256)
            out.append('}')
        }
        out.append("]}")
        return out.toString()
    }

    private fun field(out: StringBuilder, name: String, value: String, first: Boolean = false) {
        if (!first) out.append(',')
        out.append('"').append(name).append("\":")
        out.append('"').append(escape(value)).append('"')
    }

    private fun number(out: StringBuilder, name: String, value: Long) {
        out.append(",\"").append(name).append("\":").append(value)
    }

    private fun number(out: StringBuilder, name: String, value: Int) = number(out, name, value.toLong())

    fun escape(value: String): String = buildString {
        for (ch in value) when {
            ch == '"' -> append("\\\"")
            ch == '\\' -> append("\\\\")
            ch == '\n' -> append("\\n")
            ch == '\r' -> append("\\r")
            ch == '\t' -> append("\\t")
            ch < ' ' -> append("\\u%04x".format(ch.code))
            else -> append(ch)
        }
    }

    fun parse(text: String): BackupManifest {
        val root = JsonReader(text).readDocument()
        val obj = root as? Map<*, *> ?: throw BackupException("BACKUP_MANIFEST_INVALID")
        fun invalid(): Nothing = throw BackupException("BACKUP_MANIFEST_INVALID")
        if (obj["format"] != BackupManifest.FORMAT) invalid()
        if ((obj["formatVersion"] as? Long) != BackupManifest.FORMAT_VERSION.toLong()) invalid()
        val kdf = obj["kdf"] as? Map<*, *> ?: invalid()
        if (kdf["algorithm"] != BackupCrypto.KDF_ALGORITHM) invalid()
        if ((kdf["keyBytes"] as? Long) != BackupCrypto.KDF_KEY_BYTES.toLong()) invalid()
        val databases = (obj["databases"] as? List<*>)?.map { item ->
            val entry = item as? Map<*, *> ?: invalid()
            BackupDatabaseEntry(
                id = entry["id"] as? String ?: invalid(),
                file = entry["file"] as? String ?: invalid(),
                userVersion = (entry["userVersion"] as? Long)?.toInt() ?: invalid(),
                bytes = entry["bytes"] as? Long ?: invalid(),
                sha256 = entry["sha256"] as? String ?: invalid()
            )
        } ?: invalid()
        return BackupManifest(
            createdAt = obj["createdAt"] as? String ?: invalid(),
            appVersionName = obj["appVersionName"] as? String ?: invalid(),
            appVersionCode = (obj["appVersionCode"] as? Long)?.toInt() ?: invalid(),
            company = obj["company"] as? String ?: invalid(),
            shop = obj["shop"] as? String ?: invalid(),
            kdfSaltBase64 = kdf["salt"] as? String ?: invalid(),
            kdfIterations = (kdf["iterations"] as? Long)?.toInt() ?: invalid(),
            databases = databases
        )
    }

    /** Analyseur JSON minimal et strict (objets, tableaux, chaînes, nombres, true/false/null). */
    private class JsonReader(private val text: String) {
        private var pos = 0
        fun readDocument(): Any? {
            val value = readValue()
            skipSpaces()
            if (pos != text.length) fail()
            return value
        }
        private fun fail(): Nothing = throw BackupException("BACKUP_MANIFEST_INVALID")
        private fun skipSpaces() { while (pos < text.length && text[pos] in " \t\r\n") pos++ }
        private fun readValue(): Any? {
            skipSpaces()
            if (pos >= text.length) fail()
            return when (text[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> readNumber()
            }
        }
        private fun expect(word: String) {
            if (!text.regionMatches(pos, word, 0, word.length)) fail()
            pos += word.length
        }
        private fun readObject(): Map<String, Any?> {
            pos++ // {
            val map = LinkedHashMap<String, Any?>()
            skipSpaces()
            if (pos < text.length && text[pos] == '}') { pos++; return map }
            while (true) {
                skipSpaces()
                if (pos >= text.length || text[pos] != '"') fail()
                val key = readString()
                skipSpaces()
                if (pos >= text.length || text[pos] != ':') fail()
                pos++
                map[key] = readValue()
                skipSpaces()
                if (pos >= text.length) fail()
                when (text[pos]) {
                    ',' -> pos++
                    '}' -> { pos++; return map }
                    else -> fail()
                }
            }
        }
        private fun readArray(): List<Any?> {
            pos++ // [
            val list = mutableListOf<Any?>()
            skipSpaces()
            if (pos < text.length && text[pos] == ']') { pos++; return list }
            while (true) {
                list.add(readValue())
                skipSpaces()
                if (pos >= text.length) fail()
                when (text[pos]) {
                    ',' -> pos++
                    ']' -> { pos++; return list }
                    else -> fail()
                }
            }
        }
        private fun readString(): String {
            pos++ // opening quote
            val out = StringBuilder()
            while (true) {
                if (pos >= text.length) fail()
                val ch = text[pos++]
                when (ch) {
                    '"' -> return out.toString()
                    '\\' -> {
                        if (pos >= text.length) fail()
                        when (text[pos++]) {
                            '"' -> out.append('"')
                            '\\' -> out.append('\\')
                            '/' -> out.append('/')
                            'b' -> out.append('\b')
                            'f' -> out.append('')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) fail()
                                val code = text.substring(pos, pos + 4).toIntOrNull(16) ?: fail()
                                out.append(code.toChar())
                                pos += 4
                            }
                            else -> fail()
                        }
                    }
                    else -> { if (ch < ' ') fail(); out.append(ch) }
                }
            }
        }
        private fun readNumber(): Long {
            val start = pos
            if (pos < text.length && text[pos] == '-') pos++
            while (pos < text.length && text[pos].isDigit()) pos++
            if (pos < text.length && (text[pos] == '.' || text[pos] == 'e' || text[pos] == 'E')) fail()
            if (pos == start) fail()
            return text.substring(start, pos).toLongOrNull() ?: fail()
        }
    }
}

/**
 * Conteneur ZIP de l'archive : écriture et extraction vérifiée. L'extraction
 * refuse tout écart (entrée inconnue ou manquante, taille ou empreinte
 * différente du manifeste) avant de rendre la main.
 */
object BackupContainer {
    fun write(target: File, manifest: BackupManifest, payloads: Map<String, File>) {
        target.parentFile?.mkdirs()
        val temporary = File(target.path + ".tmp")
        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(temporary))).use { zip ->
                zip.putNextEntry(ZipEntry(BackupManifest.MANIFEST_ENTRY))
                zip.write(BackupManifestJson.write(manifest).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                for (entry in manifest.databases) {
                    val payload = payloads[entry.file] ?: throw BackupException("BACKUP_PAYLOAD_MISSING")
                    zip.putNextEntry(ZipEntry(entry.file))
                    BufferedInputStream(FileInputStream(payload)).use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    /** Extrait dans [destDir] (créé, doit être vide ou absent) et vérifie tailles + empreintes. */
    fun extract(archive: File, destDir: File): BackupManifest {
        if (destDir.exists()) destDir.deleteRecursively()
        check(destDir.mkdirs()) { "BACKUP_EXTRACT_FAILED" }
        val seen = mutableSetOf<String>()
        ZipInputStream(BufferedInputStream(FileInputStream(archive))).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory || entry.name !in setOf(
                        BackupManifest.MANIFEST_ENTRY, BackupManifest.COMMERCE_ENTRY, BackupManifest.ACCESS_ENTRY)
                ) throw BackupException("BACKUP_FORMAT_INVALID")
                if (!seen.add(entry.name)) throw BackupException("BACKUP_FORMAT_INVALID")
                File(destDir, entry.name).outputStream().use { zip.copyTo(it) }
                zip.closeEntry()
            }
        }
        if (BackupManifest.MANIFEST_ENTRY !in seen) throw BackupException("BACKUP_FORMAT_INVALID")
        val manifest = BackupManifestJson.parse(
            File(destDir, BackupManifest.MANIFEST_ENTRY).readText(Charsets.UTF_8)
        )
        for (entry in manifest.databases) {
            val file = File(destDir, entry.file)
            if (!file.exists()) throw BackupException("BACKUP_FORMAT_INVALID")
            if (file.length() != entry.bytes) throw BackupException("BACKUP_INTEGRITY_FAILED")
            if (!BackupCrypto.secureEquals(BackupCrypto.sha256Hex(file), entry.sha256))
                throw BackupException("BACKUP_INTEGRITY_FAILED")
        }
        return manifest
    }
}
