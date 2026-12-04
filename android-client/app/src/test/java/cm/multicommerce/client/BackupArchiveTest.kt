package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * BKP-001 — couche pure de l'archive : KDF (vecteurs publiés
 * PBKDF2-HMAC-SHA256), manifeste (aller-retour, rejets), conteneur
 * (intégrité SHA-256). Aucune dépendance Android.
 */
class BackupArchiveTest {
    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    @Test fun kdfMatchesPublishedVectors() {
        // Vecteurs de référence PBKDF2-HMAC-SHA256, mot de passe « password », sel « salt ».
        val salt = "salt".toByteArray(Charsets.US_ASCII)
        assertEquals(
            "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b",
            hex(BackupCrypto.deriveKey("password".toCharArray(), salt, 1))
        )
        assertEquals(
            "ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43",
            hex(BackupCrypto.deriveKey("password".toCharArray(), salt, 2))
        )
        assertEquals(
            "c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a",
            hex(BackupCrypto.deriveKey("password".toCharArray(), salt, 4096))
        )
    }

    @Test fun passphraseIsBase64OfTheKey() {
        val key = ByteArray(32) { it.toByte() }
        val passphrase = BackupCrypto.passphrase(key)
        assertEquals(44, passphrase.length)
        assertTrue(key.contentEquals(Base64.getDecoder().decode(passphrase)))
    }

    private fun sampleManifest(): BackupManifest = BackupManifest(
        createdAt = "2026-11-22T05:00:00Z",
        appVersionName = "0.1.0-T9A",
        appVersionCode = 38,
        company = "Entreprise « Chez l'ami » \\ SARL",
        shop = "Boutique\nCentre-ville",
        kdfSaltBase64 = Base64.getEncoder().encodeToString(ByteArray(16) { (it + 1).toByte() }),
        kdfIterations = BackupCrypto.KDF_ITERATIONS,
        databases = listOf(
            BackupDatabaseEntry(BackupManifest.COMMERCE_ID, BackupManifest.COMMERCE_ENTRY, 10, 12345, "a".repeat(64)),
            BackupDatabaseEntry(BackupManifest.ACCESS_ID, BackupManifest.ACCESS_ENTRY, 4, 6789, "b".repeat(64))
        )
    )

    @Test fun manifestRoundTripPreservesEverything() {
        val manifest = sampleManifest()
        assertEquals(manifest, BackupManifestJson.parse(BackupManifestJson.write(manifest)))
    }

    @Test fun manifestParserRejectsMalformedDocuments() {
        val good = BackupManifestJson.write(sampleManifest())
        for (bad in listOf(
            "", "{}", "[]", good.dropLast(3),
            good.replace("multicommerce-backup", "autre-format"),
            good.replace("\"formatVersion\":1", "\"formatVersion\":2"),
            good.replace("\"iterations\":240000", "\"iterations\":\"beaucoup\"")
        )) {
            try {
                BackupManifestJson.parse(bad)
                fail("Le manifeste aurait dû être refusé : ${bad.take(40)}")
            } catch (expected: BackupException) {
                assertEquals("BACKUP_MANIFEST_INVALID", expected.code)
            }
        }
    }

    @Test fun manifestValidationBoundsKdfAndVersions() {
        sampleManifest().validate(10, 4) // ne doit pas lever
        try {
            sampleManifest().copy(kdfIterations = 10).validate(10, 4)
            fail("Itérations trop faibles acceptées")
        } catch (expected: BackupException) {
            assertEquals("BACKUP_MANIFEST_INVALID", expected.code)
        }
        try {
            sampleManifest().copy(
                databases = listOf(
                    BackupDatabaseEntry(BackupManifest.COMMERCE_ID, BackupManifest.COMMERCE_ENTRY, 11, 10, "a".repeat(64)),
                    BackupDatabaseEntry(BackupManifest.ACCESS_ID, BackupManifest.ACCESS_ENTRY, 4, 10, "b".repeat(64))
                )
            ).validate(10, 4)
            fail("Version de base trop récente acceptée")
        } catch (expected: BackupException) {
            assertEquals("BACKUP_VERSION_TOO_RECENT", expected.code)
        }
        try {
            sampleManifest().copy(kdfSaltBase64 = Base64.getEncoder().encodeToString(ByteArray(8))).validate(10, 4)
            fail("Sel trop court accepté")
        } catch (expected: BackupException) {
            assertEquals("BACKUP_MANIFEST_INVALID", expected.code)
        }
    }

    private fun payloads(dir: File, commerceContent: ByteArray, accessContent: ByteArray): Pair<File, File> {
        val commerce = File(dir, BackupManifest.COMMERCE_ENTRY).apply { writeBytes(commerceContent) }
        val access = File(dir, BackupManifest.ACCESS_ENTRY).apply { writeBytes(accessContent) }
        return commerce to access
    }

    private fun manifestFor(commerce: File, access: File): BackupManifest = BackupManifest(
        createdAt = "2026-11-22T05:00:00Z", appVersionName = "0.1.0-T9A", appVersionCode = 38,
        company = "Entreprise test", shop = "Magasin A",
        kdfSaltBase64 = Base64.getEncoder().encodeToString(ByteArray(16) { it.toByte() }),
        kdfIterations = BackupCrypto.KDF_ITERATIONS,
        databases = listOf(
            BackupDatabaseEntry(BackupManifest.COMMERCE_ID, BackupManifest.COMMERCE_ENTRY, 10, commerce.length(), BackupCrypto.sha256Hex(commerce)),
            BackupDatabaseEntry(BackupManifest.ACCESS_ID, BackupManifest.ACCESS_ENTRY, 4, access.length(), BackupCrypto.sha256Hex(access))
        )
    )

    @Test fun containerRoundTripAndIntegrity() {
        val dir = Files.createTempDirectory("backup-container").toFile()
        try {
            val (commerce, access) = payloads(dir, ByteArray(5000) { (it % 251).toByte() }, ByteArray(3000) { (it % 241).toByte() })
            val manifest = manifestFor(commerce, access)
            val archive = File(dir, "archive.zip")
            BackupContainer.write(archive, manifest, mapOf(BackupManifest.COMMERCE_ENTRY to commerce, BackupManifest.ACCESS_ENTRY to access))
            val extracted = BackupContainer.extract(archive, File(dir, "out"))
            assertEquals(manifest, extracted)
            assertTrue(commerce.readBytes().contentEquals(File(dir, "out/${BackupManifest.COMMERCE_ENTRY}").readBytes()))
            assertTrue(access.readBytes().contentEquals(File(dir, "out/${BackupManifest.ACCESS_ENTRY}").readBytes()))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun containerRejectsTamperedPayload() {
        val dir = Files.createTempDirectory("backup-tampered").toFile()
        try {
            val (commerce, access) = payloads(dir, ByteArray(2000) { 7 }, ByteArray(2000) { 9 })
            val manifest = manifestFor(commerce, access)
            // Reconstruit un ZIP dont la charge utile commerce diffère du manifeste (même taille).
            val archive = File(dir, "tampered.zip")
            ZipOutputStream(archive.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry(BackupManifest.MANIFEST_ENTRY))
                zip.write(BackupManifestJson.write(manifest).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(BackupManifest.COMMERCE_ENTRY))
                zip.write(ByteArray(2000) { 8 })
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(BackupManifest.ACCESS_ENTRY))
                zip.write(access.readBytes())
                zip.closeEntry()
            }
            try {
                BackupContainer.extract(archive, File(dir, "out"))
                fail("Une charge utile modifiée aurait dû être refusée")
            } catch (expected: BackupException) {
                assertEquals("BACKUP_INTEGRITY_FAILED", expected.code)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun containerRejectsMissingOrUnknownEntries() {
        val dir = Files.createTempDirectory("backup-missing").toFile()
        try {
            val archive = File(dir, "partial.zip")
            ZipOutputStream(archive.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry(BackupManifest.MANIFEST_ENTRY))
                zip.write("{}".toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            try {
                BackupContainer.extract(archive, File(dir, "out"))
                fail("Un conteneur incomplet aurait dû être refusé")
            } catch (expected: BackupException) {
                // Manifeste illisible ou entrée manquante : refus, quel que soit le code précis.
                assertTrue(expected.code.startsWith("BACKUP_"))
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
