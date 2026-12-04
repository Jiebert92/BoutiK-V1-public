package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.KeyStore
import java.util.UUID

/**
 * BKP-001 — cycle sauvegarde/restauration sur bases de test (exécution sur
 * appareil, comme tous les tests instrumentés du projet) : copies chiffrées
 * produites par les dépôts ouverts, archive portable vérifiée puis
 * restaurée sous les clés de l'appareil, refus d'un mauvais mot de passe,
 * point local restauré. Les bases de production ne sont jamais touchées :
 * tout passe par les surcharges DbNames de BackupService.
 */
@RunWith(AndroidJUnit4::class)
class BackupRestoreTest {
    private lateinit var ctx: Context
    private lateinit var commerceName: String
    private lateinit var accessName: String
    private lateinit var vaultAlias: String
    private var commerce: LocalCommerce? = null
    private var accessRepo: SecurityRepository? = null
    private lateinit var session: AccessSession
    private val ownerPassword = "test-owner-phrase-2026"
    private val archivePassword = "mot-de-passe-archive-test"
    private val actor = LocalActor("test-owner", "OWNER", "test-device", "test-store", localPermissions)
    private val names get() = BackupService.DbNames(commerceName, accessName)

    @Before fun setup() {
        ctx = ApplicationProvider.getApplicationContext()
        commerceName = "backup-commerce-test-${UUID.randomUUID()}.db"
        accessName = "backup-access-test-${UUID.randomUUID()}.db"
        vaultAlias = "backup-access-test-${UUID.randomUUID()}"
        val repo = SecurityRepository(ctx, accessName, CredentialVault(vaultAlias))
        accessRepo = repo
        repo.setup("Entreprise test", "Magasin A", "AAA", "Propriétaire", "owner",
            ownerPassword.toCharArray(), null, null, false, 0)
        session = repo.login("owner", ownerPassword.toCharArray())
        val created = LocalCommerce(ctx, actor, commerceName)
        commerce = created
        created.addProduct("p", "p", "Article de test", "unité", 1000)
        created.addSupply("s", "s", "lot", "p", "Fournisseur test", "F-TEST", "10", "pièces", 10000, null)
        created.receive("r", "s", 10000, 10000, 0, 0, "Réception test")
    }

    @After fun cleanup() {
        commerce?.close()
        accessRepo?.close()
        TestDatabaseFiles.delete(ctx, commerceName)
        TestDatabaseFiles.delete(ctx, accessName)
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            if (containsAlias(vaultAlias)) deleteEntry(vaultAlias)
        }
        BackupService.stagingDir(ctx).deleteRecursively()
        BackupService.clearLastRestore(ctx)
    }

    /** Archive complète construite comme le fait l'écran : exports des dépôts sous la clé dérivée, manifeste, conteneur. */
    private fun buildArchive(workDir: File): File {
        val salt = BackupCrypto.randomSalt()
        val key = BackupCrypto.deriveKey(archivePassword.toCharArray(), salt, BackupCrypto.KDF_ITERATIONS)
        val passphrase = BackupCrypto.passphrase(key)
        key.fill(0)
        val passBytes = passphrase.toByteArray(Charsets.US_ASCII)
        val commerceFile = File(workDir, BackupManifest.COMMERCE_ENTRY)
        val accessFile = File(workDir, BackupManifest.ACCESS_ENTRY)
        commerce!!.exportCopy(commerceFile, passphrase)
        accessRepo!!.exportCopy(session.token, accessFile, passphrase)
        val manifest = BackupManifest(
            createdAt = "2026-11-22T05:00:00Z", appVersionName = "0.1.0-T9A", appVersionCode = 38,
            company = "Entreprise test", shop = "Magasin A",
            kdfSaltBase64 = java.util.Base64.getEncoder().encodeToString(salt),
            kdfIterations = BackupCrypto.KDF_ITERATIONS,
            databases = listOf(
                BackupDatabaseEntry(BackupManifest.COMMERCE_ID, BackupManifest.COMMERCE_ENTRY,
                    EncryptedStorage.verifyFile(commerceFile, passBytes), commerceFile.length(), BackupCrypto.sha256Hex(commerceFile)),
                BackupDatabaseEntry(BackupManifest.ACCESS_ID, BackupManifest.ACCESS_ENTRY,
                    EncryptedStorage.verifyFile(accessFile, passBytes), accessFile.length(), BackupCrypto.sha256Hex(accessFile))
            )
        )
        passBytes.fill(0)
        val archive = File(workDir, "archive.zip")
        BackupContainer.write(archive, manifest, mapOf(BackupManifest.COMMERCE_ENTRY to commerceFile, BackupManifest.ACCESS_ENTRY to accessFile))
        return archive
    }

    @Test fun exportCopiesAreOpenableWithTheirPassphraseOnly() {
        val dir = File(ctx.cacheDir, "backup-test-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val salt = BackupCrypto.randomSalt()
            val key = BackupCrypto.deriveKey(archivePassword.toCharArray(), salt, BackupCrypto.KDF_ITERATIONS)
            val passphrase = BackupCrypto.passphrase(key)
            key.fill(0)
            val commerceCopy = File(dir, "commerce.db")
            commerce!!.exportCopy(commerceCopy, passphrase)
            assertEquals(12, EncryptedStorage.verifyFile(commerceCopy, passphrase.toByteArray(Charsets.US_ASCII)))
            val accessCopy = File(dir, "access.db")
            accessRepo!!.exportCopy(session.token, accessCopy, passphrase)
            assertEquals(4, EncryptedStorage.verifyFile(accessCopy, passphrase.toByteArray(Charsets.US_ASCII)))
            // Une autre phrase de passe est refusée par le contrôle d'intégrité SQLCipher.
            val wrong = BackupCrypto.passphrase(ByteArray(32) { (it * 3 + 5).toByte() })
            assertTrue(runCatching {
                EncryptedStorage.verifyFile(commerceCopy, wrong.toByteArray(Charsets.US_ASCII))
            }.isFailure)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun archiveRoundTripRestoresArchivedState() {
        val dir = File(ctx.cacheDir, "backup-test-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val archive = buildArchive(dir)
            // Les données vives s'écartent de l'archive après sa création.
            commerce!!.addProduct("p2", "p2", "Article ajouté après l'archive", "unité", 2000)
            assertEquals(2, commerce!!.snapshot().products.size)

            val verified = BackupService.verifyArchive(ctx, archive, archivePassword.toCharArray())
            assertEquals("Entreprise test", verified.company)
            assertEquals("Magasin A", verified.shop)
            BackupService.stageRestore(
                ctx, verified.commerceFile, verified.archivePassphrase.copyOf(),
                verified.accessFile, verified.archivePassphrase.copyOf(),
                "ARCHIVE", "Archive de test", names
            )
            verified.discard()

            commerce!!.close(); commerce = null
            accessRepo!!.close(); accessRepo = null
            val result = BackupService.applyPendingRestore(ctx, names)
            assertTrue(result is BackupService.PendingRestoreResult.Applied)
            assertEquals("APPLIED", BackupService.peekLastRestore(ctx)?.optString("status"))

            val restoredCommerce = LocalCommerce(ctx, actor, commerceName)
            commerce = restoredCommerce
            assertEquals(1, restoredCommerce.snapshot().products.size)
            assertEquals("Article de test", restoredCommerce.snapshot().products.single()["name"])
            val restoredAccess = SecurityRepository(ctx, accessName, CredentialVault(vaultAlias))
            accessRepo = restoredAccess
            val restoredSession = restoredAccess.login("owner", ownerPassword.toCharArray())
            assertEquals("Magasin A", restoredSession.store.name)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun wrongArchivePasswordIsRefusedAndLiveDataUntouched() {
        val dir = File(ctx.cacheDir, "backup-test-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val archive = buildArchive(dir)
            val failure = runCatching {
                BackupService.verifyArchive(ctx, archive, "mauvais-mot-de-passe".toCharArray())
            }.exceptionOrNull()
            assertTrue(failure is BackupException)
            assertEquals("BACKUP_PASSWORD_OR_ARCHIVE_INVALID", (failure as BackupException).code)
            // Aucune mise en attente, aucune donnée touchée.
            assertFalse(File(BackupService.stagingDir(ctx), "marker.json").exists())
            assertEquals(1, commerce!!.snapshot().products.size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun localPointRoundTripRestoresDeviceKeyedCopies() {
        val dir = File(ctx.cacheDir, "backup-test-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val commercePass = BackupService.devicePassphrase(ctx, commerceName)
            val accessPass = BackupService.devicePassphrase(ctx, accessName)
            val commerceCopy = File(dir, BackupManifest.COMMERCE_ENTRY)
            val accessCopy = File(dir, BackupManifest.ACCESS_ENTRY)
            commerce!!.exportCopy(commerceCopy, commercePass.toString(Charsets.US_ASCII))
            accessRepo!!.exportCopy(session.token, accessCopy, accessPass.toString(Charsets.US_ASCII))
            commerce!!.addProduct("p2", "p2", "Article ajouté après le point", "unité", 2000)
            assertEquals(2, commerce!!.snapshot().products.size)

            BackupService.stageRestore(ctx, commerceCopy, commercePass, accessCopy, accessPass, "POINT", "Point de test", names)
            commerce!!.close(); commerce = null
            accessRepo!!.close(); accessRepo = null
            val result = BackupService.applyPendingRestore(ctx, names)
            assertTrue(result is BackupService.PendingRestoreResult.Applied)
            val restored = LocalCommerce(ctx, actor, commerceName)
            commerce = restored
            assertEquals(1, restored.snapshot().products.size)
        } finally {
            dir.deleteRecursively()
        }
    }
}
