package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.security.KeyStore
import java.util.UUID

/**
 * LIC-001/002/003 on a real device database: the trial starts at setup and
 * covers every trade, a code signed by an unknown key is refused and
 * journaled, activation is owner-only, and the repository gate follows the
 * coverage. The project's private key is never used here — activations in
 * this test are signed by a throwaway TEST key and must therefore fail
 * signature verification against the embedded public key.
 * Supplied device tests: require Android Keystore and real SQLite.
 */
class LicenseRepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: SecurityRepository
    private lateinit var name: String
    private lateinit var alias: String
    private val ownerPassword = "test-owner-phrase-2026"

    @Before fun setup() {
        context = ApplicationProvider.getApplicationContext()
        name = "access-license-${UUID.randomUUID()}.db"; alias = "access-license-${UUID.randomUUID()}"
        repo = SecurityRepository(context, name, CredentialVault(alias))
        repo.setup("Entreprise test", "Magasin A", "AAA", "Propriétaire", "owner",
            ownerPassword.toCharArray(), null, null, false, 0)
    }

    @After fun cleanup() {
        repo.close(); TestDatabaseFiles.delete(context, name)
        KeyStore.getInstance("AndroidKeyStore").apply { load(null); if (containsAlias(alias)) deleteEntry(alias) }
    }

    private fun owner(): AccessSession =
        repo.login("owner", ownerPassword.toCharArray()).also { repo.reauthenticateOwner(it.token, ownerPassword.toCharArray()) }

    private fun failWith(message: String, work: () -> Unit) {
        try { work(); fail("Expected $message") } catch (error: Exception) { assertEquals(message, error.message) }
    }

    private fun testSignedCode(): String {
        val generator = java.security.KeyPairGenerator.getInstance("EC")
        generator.initialize(java.security.spec.ECGenParameterSpec("secp256r1"))
        val keys = generator.generateKeyPair()
        val now = System.currentTimeMillis()
        val payload = LicensePolicy.buildPayload("LIC-TEST-DEVICE", "Titulaire test", setOf(0), now, now + 365L * 24 * 3_600_000L)
        return LicensePolicy.encodeEnvelope(payload, LicensePolicy.sign(payload, keys.private))
    }

    @Test fun trialStartsAtSetupAndCoversEveryTrade() {
        val session = owner()
        val state = repo.licenseState(session.token)
        assertNotNull(state.trialStartedAtMs)
        assertTrue(state.trialActive)
        assertTrue(state.trialDaysRemaining in 29..30)
        assertEquals((0..4).toSet(), state.coveredSectors)
        assertTrue(state.currentSectorCovered)
        assertTrue(state.licenses.isEmpty())
        // The gate is open during the trial, for this store and any trade.
        repo.requireStoreSectorLicensed(session.store.id)
        // Creating a store in another trade is allowed during the trial.
        repo.addStore(session.token, "Magasin Mode", "MOD", 2)
    }

    @Test fun foreignSignedCodeIsRefusedAndJournaled() {
        val session = owner()
        failWith("LICENSE_SIGNATURE_INVALID") { repo.activateLicense(session.token, testSignedCode()) }
        failWith("LICENSE_FORMAT_INVALID") { repo.activateLicense(session.token, "nimporte-quoi") }
        val events = repo.overview(session.token).events
        assertEquals(2, events.count { it.event == "LICENSE_ACTIVATION_REJECTED" })
        assertTrue(repo.licenseState(session.token).licenses.isEmpty())
    }

    @Test fun activationRequiresTheOwner() {
        val ownerSession = owner()
        repo.addUser(ownerSession.token, "Employé test", "employee", "test-temporary-phrase".toCharArray(),
            ownerSession.store.id, "EMPLOYEE")
        val first = repo.login("employee", "test-temporary-phrase".toCharArray())
        repo.changePassword(first.token, "test-temporary-phrase".toCharArray(), "test-personal-phrase".toCharArray())
        val employee = repo.login("employee", "test-personal-phrase".toCharArray())
        failWith("OWNER_REQUIRED") { repo.activateLicense(employee.token, testSignedCode()) }
        // But any signed-in account may READ the licence state.
        assertTrue(repo.licenseState(employee.token).trialActive)
    }

    @Test fun licenceAlertFactFollowsCoverage() {
        val session = owner()
        // During the trial with 30 days left, nothing is worth an alert.
        assertNull(repo.licenseAlertFact(session.store.id))
    }
}
