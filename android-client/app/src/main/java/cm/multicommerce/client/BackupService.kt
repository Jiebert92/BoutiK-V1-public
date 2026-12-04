package cm.multicommerce.client

import android.content.Context
import net.zetetic.database.sqlcipher.SQLiteDatabase
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64

/**
 * BKP-001 — sauvegarde et restauration (partie Android ; le format pur de
 * l'archive vit dans BackupArchive.kt).
 *
 * Les deux bases et leurs clés :
 * - chaque base est un fichier SQLCipher (« <nom>.enc ») dont la phrase de
 *   passe est un secret aléatoire scellé par le Keystore DE CET APPAREIL :
 *   elle ne peut donc jamais voyager telle quelle ;
 * - un POINT DE RESTAURATION est une copie des deux bases produite par les
 *   dépôts ouverts (sqlcipher_export via la connexion vive, voir
 *   LocalCommerce.exportCopy / SecurityRepository.exportCopy), chiffrée
 *   avec la phrase de passe de l'appareil : il ne sert que sur cet appareil ;
 * - une ARCHIVE PORTABLE contient les deux bases re-chiffrées sous la clé
 *   dérivée du mot de passe d'archive du propriétaire (BackupCrypto) : elle
 *   s'ouvre sur un autre téléphone avec ce seul mot de passe.
 *
 * Cycle d'une restauration (le point de non-retour est le marqueur) :
 * 1. vérification complète de la source (intégrité du conteneur, empreintes,
 *    déchiffrement d'essai des deux bases, versions compatibles, contenu
 *    reconnaissable) — AUCUN fichier de l'application n'est touché ;
 * 2. les bases restaurées sont re-chiffrées sous les phrases de passe de
 *    CET appareil et déposées dans le dossier « en attente », puis
 *    revérifiées ; le fichier marqueur est écrit EN DERNIER : sa présence
 *    vaut engagement ;
 * 3. un point de restauration automatique « avant restauration » des données
 *    actuelles est créé (par l'écran, avant le redémarrage) ;
 * 4. l'application redémarre ; au tout premier démarrage, AVANT l'ouverture
 *    du moindre dépôt, [applyPendingRestore] revérifie les fichiers en
 *    attente puis les substitue aux bases actuelles (copie + renommage).
 *    En cas d'échec à n'importe quelle étape, les données actuelles restent
 *    intactes et l'échec est consigné dans last-restore.json.
 *
 * Ce qui n'est PAS restauré : les préférences d'affichage de l'appareil
 * (apparence, thème, notifications, identifiant d'appareil, libellés de
 * configuration des préférences « native-risk-02 »), les clés du Keystore
 * et leurs enveloppes, les points de restauration eux-mêmes, les exports
 * partagés. Après une restauration, l'utilisateur se reconnecte avec les
 * identifiants contenus dans les données restaurées.
 */
object BackupService {
    // Noms et versions des deux bases de production (CommerceDb = v16
    // depuis le Chantier 2 ter — colonne « thumb » des catégories —,
    // AccessDb = v7). Une archive annonçant une version supérieure est
    // refusée : elle vient d'une application plus récente.
    // VF-5 : ACCESS_DB_VERSION valait 4 alors que la base des accès est en
    // v5 depuis T9c — une archive créée par l'application aurait été
    // refusée à la restauration (BACKUP_VERSION_TOO_RECENT). Corrigé ici.
    // Les PHOTOS et le LOGO ne font PAS partie de l'archive : ce sont des
    // fichiers de l'appareil (dossiers photos/ et store-logos/), l'archive
    // ne contient que les deux bases. Après une restauration — surtout sur
    // un autre appareil — les références peuvent pointer vers des fichiers
    // absents : chaque affichage tolère un fichier manquant (aucune image,
    // jamais de plantage).
    const val COMMERCE_DB_NAME = "commerce-risk-02.db"
    const val ACCESS_DB_NAME = "opaline-access-v1.db"
    const val COMMERCE_DB_VERSION = 16
    const val ACCESS_DB_VERSION = 7

    data class DbNames(val commerce: String = COMMERCE_DB_NAME, val access: String = ACCESS_DB_NAME)

    // ---------- Dossiers ----------
    private fun backupsRoot(context: Context): File = File(context.filesDir, "backups").apply { mkdirs() }
    fun pointsDir(context: Context): File = File(backupsRoot(context), "points").apply { mkdirs() }
    fun stagingDir(context: Context): File = File(backupsRoot(context), "pending-restore")
    private fun lastRestoreFile(context: Context): File = File(backupsRoot(context), "last-restore.json")

    /** Phrase de passe d'appareil d'une base, en texte (convention Base64, 44 caractères). */
    fun devicePassphrase(context: Context, name: String): ByteArray =
        EncryptedStorage.passphraseIfPresent(context, name) ?: throw BackupException("BACKUP_DEVICE_KEY_MISSING")

    // ---------- Points de restauration ----------
    data class RestorePoint(
        val id: String, val at: String, val label: String, val kind: String,
        val commerceBytes: Long, val accessBytes: Long,
        val commerceVersion: Int, val accessVersion: Int
    ) {
        val totalBytes: Long get() = commerceBytes + accessBytes
        companion object {
            const val KIND_MANUAL = "MANUAL"
            const val KIND_AUTO = "AUTO_BEFORE_RESTORE"
        }
    }

    fun pointDir(context: Context, id: String): File = File(pointsDir(context), id)
    fun pointCommerceFile(dir: File): File = File(dir, BackupManifest.COMMERCE_ENTRY)
    fun pointAccessFile(dir: File): File = File(dir, BackupManifest.ACCESS_ENTRY)

    fun newPointDir(context: Context): Pair<String, File> {
        val id = newId()
        val dir = pointDir(context, id)
        check(dir.mkdirs()) { "BACKUP_POINT_DIR_FAILED" }
        return id to dir
    }

    fun writePointMetadata(context: Context, point: RestorePoint) {
        val json = JSONObject()
            .put("id", point.id).put("at", point.at).put("label", point.label).put("kind", point.kind)
            .put("commerceBytes", point.commerceBytes).put("accessBytes", point.accessBytes)
            .put("commerceVersion", point.commerceVersion).put("accessVersion", point.accessVersion)
        File(pointDir(context, point.id), "point.json").writeText(json.toString(), Charsets.UTF_8)
    }

    fun listPoints(context: Context): List<RestorePoint> {
        val dirs = pointsDir(context).listFiles() ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val meta = File(dir, "point.json")
            if (!meta.exists() || !pointCommerceFile(dir).exists() || !pointAccessFile(dir).exists()) null
            else runCatching {
                val json = JSONObject(meta.readText(Charsets.UTF_8))
                RestorePoint(
                    json.getString("id"), json.getString("at"), json.getString("label"), json.getString("kind"),
                    json.getLong("commerceBytes"), json.getLong("accessBytes"),
                    json.getInt("commerceVersion"), json.getInt("accessVersion")
                )
            }.getOrNull()
        }.sortedByDescending { it.at }
    }

    fun deletePoint(context: Context, id: String) {
        pointDir(context, id).deleteRecursively()
    }

    // ---------- Archive portable : vérification ----------
    class VerifiedArchive(
        val manifest: BackupManifest,
        val dir: File,
        val commerceFile: File,
        val accessFile: File,
        val company: String,
        val shop: String,
        /** Phrase de passe d'archive (Base64 de la clé dérivée), à effacer après usage. */
        val archivePassphrase: ByteArray
    ) {
        fun discard() {
            archivePassphrase.fill(0)
            dir.deleteRecursively()
        }
    }

    /**
     * Vérification complète d'une archive AVANT tout remplacement : format
     * du conteneur, empreintes, manifeste borné, déchiffrement d'essai des
     * deux bases (intégrité SQLCipher), versions annoncées = versions
     * réelles et compatibles, contenu reconnaissable (tables métier, ligne
     * propriétaire). Ne touche jamais aux données de l'application.
     */
    fun verifyArchive(context: Context, archive: File, password: CharArray): VerifiedArchive {
        val dir = File(context.cacheDir, "backup-verify-${newId()}")
        try {
            val manifest = BackupContainer.extract(archive, dir)
            manifest.validate(COMMERCE_DB_VERSION, ACCESS_DB_VERSION)
            val salt = try {
                Base64.getDecoder().decode(manifest.kdfSaltBase64)
            } catch (error: Exception) {
                throw BackupException("BACKUP_MANIFEST_INVALID")
            }
            val key = BackupCrypto.deriveKey(password, salt, manifest.kdfIterations)
            val passphrase = BackupCrypto.passphrase(key).toByteArray(Charsets.US_ASCII)
            key.fill(0)
            try {
                for (entry in manifest.databases) {
                    val file = File(dir, entry.file)
                    val version = try {
                        EncryptedStorage.verifyFile(file, passphrase)
                    } catch (error: Exception) {
                        throw BackupException("BACKUP_PASSWORD_OR_ARCHIVE_INVALID")
                    }
                    if (version != entry.userVersion) throw BackupException("BACKUP_INTEGRITY_FAILED")
                }
                val commerceTables = databaseTables(File(dir, BackupManifest.COMMERCE_ENTRY), passphrase)
                if ("products" !in commerceTables || "audit" !in commerceTables)
                    throw BackupException("BACKUP_FORMAT_INVALID")
                val identity = readAccessIdentity(File(dir, BackupManifest.ACCESS_ENTRY), passphrase)
                return VerifiedArchive(
                    manifest, dir,
                    File(dir, BackupManifest.COMMERCE_ENTRY), File(dir, BackupManifest.ACCESS_ENTRY),
                    identity.first, identity.second, passphrase
                )
            } catch (error: Throwable) {
                passphrase.fill(0)
                throw error
            }
        } catch (error: Throwable) {
            dir.deleteRecursively()
            throw error
        }
    }

    private fun openReadOnly(file: File, passphrase: ByteArray): SQLiteDatabase {
        EncryptedStorage.load()
        return SQLiteDatabase.openDatabase(
            file.path, passphrase, null, SQLiteDatabase.OPEN_READONLY,
            EncryptedStorage.preserveOnCorruption, null
        )
    }

    private fun databaseTables(file: File, passphrase: ByteArray): Set<String> =
        openReadOnly(file, passphrase).use { db ->
            db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", emptyArray<String>()).use { cursor ->
                buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
            }
        }

    /** Entreprise et première boutique lues DANS la base d'accès de l'archive (jamais seulement le manifeste). */
    private fun readAccessIdentity(file: File, passphrase: ByteArray): Pair<String, String> =
        openReadOnly(file, passphrase).use { db ->
            val tables = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", emptyArray<String>()).use { cursor ->
                buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
            }
            if ("users" !in tables || "settings" !in tables || "companies" !in tables)
                throw BackupException("BACKUP_FORMAT_INVALID")
            val owner = db.rawQuery("SELECT value FROM settings WHERE key='owner'", emptyArray<String>()).use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: throw BackupException("BACKUP_FORMAT_INVALID")
            check(owner.isNotBlank()) { "BACKUP_FORMAT_INVALID" }
            val company = db.rawQuery("SELECT name FROM companies ORDER BY name LIMIT 1", emptyArray<String>()).use {
                if (it.moveToFirst()) it.getString(0) else ""
            }
            val shop = db.rawQuery("SELECT name FROM stores ORDER BY name LIMIT 1", emptyArray<String>()).use {
                if (it.moveToFirst()) it.getString(0) else ""
            }
            company to shop
        }

    // ---------- Re-chiffrement et mise en attente ----------
    /**
     * Recopie une base chiffrée sous une autre phrase de passe
     * (sqlcipher_export), sans jamais écrire de clair sur le disque.
     * Retourne la user_version de la source.
     */
    fun rekeyDatabase(source: File, sourcePassphrase: ByteArray, target: File, targetPassphrase: ByteArray): Int {
        EncryptedStorage.load()
        target.parentFile?.mkdirs()
        listOf("", "-wal", "-shm", "-journal").forEach { File(target.path + it).delete() }
        val db = SQLiteDatabase.openDatabase(
            source.path, sourcePassphrase, null, SQLiteDatabase.OPEN_READWRITE,
            EncryptedStorage.preserveOnCorruption, null
        )
        try {
            val version = db.rawQuery("PRAGMA user_version", emptyArray<String>()).use {
                check(it.moveToFirst()); it.getLong(0)
            }
            val autoVacuum = db.rawQuery("PRAGMA auto_vacuum", emptyArray<String>()).use {
                check(it.moveToFirst()); it.getLong(0)
            }
            db.execSQL(
                "ATTACH DATABASE ? AS restored KEY ?",
                arrayOf(target.absolutePath, targetPassphrase.toString(Charsets.US_ASCII))
            )
            try {
                db.execSQL("PRAGMA restored.auto_vacuum=$autoVacuum")
                db.beginTransaction()
                try {
                    db.rawQuery("SELECT sqlcipher_export('restored')", emptyArray<String>()).use {
                        check(it.moveToFirst()) { "BACKUP_REKEY_FAILED" }
                    }
                    db.execSQL("PRAGMA restored.user_version=$version")
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            } finally {
                db.execSQL("DETACH DATABASE restored")
            }
            return version.toInt()
        } finally {
            db.close()
        }
    }

    /**
     * Dépose les deux bases restaurées, re-chiffrées sous les clés de CET
     * appareil, dans le dossier « en attente » et les revérifie. Le marqueur
     * est écrit en dernier : sans lui, rien ne sera appliqué. Les phrases de
     * passe sources remises sont effacées par cette fonction.
     */
    fun stageRestore(
        context: Context,
        commerceSource: File, commerceSourcePassphrase: ByteArray,
        accessSource: File, accessSourcePassphrase: ByteArray,
        kind: String, label: String,
        names: DbNames = DbNames()
    ): File {
        val staging = stagingDir(context)
        if (staging.exists()) staging.deleteRecursively()
        check(staging.mkdirs()) { "BACKUP_STAGING_FAILED" }
        try {
            val commerceDevicePass = devicePassphrase(context, names.commerce)
            val accessDevicePass = devicePassphrase(context, names.access)
            try {
                val stagedCommerce = File(staging, "commerce.enc")
                val stagedAccess = File(staging, "access.enc")
                placeUnderDeviceKey(commerceSource, commerceSourcePassphrase, stagedCommerce, commerceDevicePass)
                placeUnderDeviceKey(accessSource, accessSourcePassphrase, stagedAccess, accessDevicePass)
                // Revérification des fichiers en attente avec les clés de l'appareil.
                EncryptedStorage.verifyFile(stagedCommerce, commerceDevicePass)
                EncryptedStorage.verifyFile(stagedAccess, accessDevicePass)
            } finally {
                commerceDevicePass.fill(0)
                accessDevicePass.fill(0)
            }
            val marker = JSONObject()
                .put("kind", kind).put("label", label).put("at", Instant.now().toString())
            File(staging, "marker.json").writeText(marker.toString(), Charsets.UTF_8)
            return staging
        } catch (error: Throwable) {
            staging.deleteRecursively()
            throw error
        } finally {
            commerceSourcePassphrase.fill(0)
            accessSourcePassphrase.fill(0)
        }
    }

    private fun placeUnderDeviceKey(source: File, sourcePassphrase: ByteArray, staged: File, devicePassphrase: ByteArray) {
        if (MessageDigest.isEqual(sourcePassphrase, devicePassphrase)) {
            // Déjà chiffrée avec la clé de cet appareil (point local) : copie simple.
            source.copyTo(staged, overwrite = true)
        } else {
            rekeyDatabase(source, sourcePassphrase, staged, devicePassphrase)
        }
    }

    // ---------- Application au démarrage ----------
    sealed class PendingRestoreResult {
        object None : PendingRestoreResult()
        data class Applied(val kind: String, val label: String) : PendingRestoreResult()
        data class Failed(val reason: String) : PendingRestoreResult()
    }

    /**
     * À appeler au tout début du démarrage, avant l'ouverture de tout dépôt.
     * Revérifie les fichiers en attente, prépare les deux remplaçants, puis
     * seulement les substitue (renommages). Tout échec laisse les bases
     * actuelles intactes et est consigné pour être annoncé après connexion.
     */
    fun applyPendingRestore(context: Context, names: DbNames = DbNames()): PendingRestoreResult {
        val staging = stagingDir(context)
        val marker = File(staging, "marker.json")
        if (!marker.exists()) return PendingRestoreResult.None
        val info = runCatching { JSONObject(marker.readText(Charsets.UTF_8)) }.getOrNull()
        val kind = info?.optString("kind") ?: ""
        val label = info?.optString("label") ?: ""
        return try {
            val stagedCommerce = File(staging, "commerce.enc")
            val stagedAccess = File(staging, "access.enc")
            check(stagedCommerce.exists() && stagedAccess.exists()) { "BACKUP_STAGED_MISSING" }
            val commercePass = devicePassphrase(context, names.commerce)
            val accessPass = devicePassphrase(context, names.access)
            try {
                EncryptedStorage.verifyFile(stagedCommerce, commercePass)
                EncryptedStorage.verifyFile(stagedAccess, accessPass)
            } finally {
                commercePass.fill(0)
                accessPass.fill(0)
            }
            // Les deux remplaçants sont préparés AVANT le premier renommage.
            val commerceTmp = prepareReplacement(context, names.commerce, stagedCommerce)
            val accessTmp = prepareReplacement(context, names.access, stagedAccess)
            check(commerceTmp.renameTo(EncryptedStorage.databaseFile(context, names.commerce))) { "BACKUP_SWAP_FAILED" }
            check(accessTmp.renameTo(EncryptedStorage.databaseFile(context, names.access))) { "BACKUP_SWAP_FAILED" }
            writeLastRestore(context, "APPLIED", kind, label, "")
            staging.deleteRecursively()
            PendingRestoreResult.Applied(kind, label)
        } catch (error: Throwable) {
            staging.deleteRecursively()
            writeLastRestore(context, "FAILED", kind, label, error.message ?: "BACKUP_APPLY_FAILED")
            PendingRestoreResult.Failed(error.message ?: "BACKUP_APPLY_FAILED")
        }
    }

    private fun prepareReplacement(context: Context, name: String, staged: File): File {
        val target = EncryptedStorage.databaseFile(context, name)
        target.parentFile?.mkdirs()
        listOf("-wal", "-shm", "-journal").forEach { File(target.path + it).delete() }
        val tmp = File(target.path + ".restore-tmp")
        staged.copyTo(tmp, overwrite = true)
        RandomAccessFile(tmp, "rw").use { it.fd.sync() }
        return tmp
    }

    // ---------- Trace de la dernière restauration (annonce + journalisation après reconnexion) ----------
    private fun writeLastRestore(context: Context, status: String, kind: String, label: String, reason: String) {
        val json = JSONObject()
            .put("status", status).put("kind", kind).put("label", label)
            .put("reason", reason).put("at", Instant.now().toString())
        lastRestoreFile(context).writeText(json.toString(), Charsets.UTF_8)
    }

    fun peekLastRestore(context: Context): JSONObject? {
        val file = lastRestoreFile(context)
        if (!file.exists()) return null
        return runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull()
    }

    fun clearLastRestore(context: Context) {
        lastRestoreFile(context).delete()
    }
}
