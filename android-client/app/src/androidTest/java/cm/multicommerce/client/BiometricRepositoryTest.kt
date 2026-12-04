package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.security.KeyStore
import java.util.Base64
import java.util.UUID

/**
 * USR-002 (reliquat): repository side of the optional biometric unlock
 * — arming bound to the verified PIN, the ordinary PIN login behind
 * biometricLogin, the stale-record drop on PIN change, disarming.
 * The blob is opaque to the repository, so a plain Base64 payload
 * stands in for the biometric-sealed PIN.
 *
 * Supplied device tests: require Android Keystore and real SQLite.
 * Not executed by Python. The actual BiometricPrompt / Keystore-key
 * execution (prompt, per-use authentication, invalidation by a new
 * enrollment) is NOT testable here — it needs a real device with an
 * enrolled fingerprint/face and is verified manually on device.
 */
class BiometricRepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: SecurityRepository
    private lateinit var name: String
    private lateinit var alias: String
    private val ownerPassword = "test-owner-phrase-2026"
    private val pin = "483920"
    private val newPin = "715046"
    private val blob: String = Base64.getEncoder().encodeToString(ByteArray(48) { (it * 7 % 251).toByte() })

    @Before fun setup() {
        context = ApplicationProvider.getApplicationContext()
        name = "access-test-${UUID.randomUUID()}.db"; alias = "access-test-${UUID.randomUUID()}"
        repo = SecurityRepository(context, name, CredentialVault(alias))
        repo.setup("Entreprise test", "Magasin A", "AAA", "Propriétaire", "owner", ownerPassword.toCharArray(), null, null, false, 0)
        val byPassword = repo.login("owner", ownerPassword.toCharArray())
        repo.setPersonalPin(byPassword.token, ownerPassword.toCharArray(), pin.toCharArray())
    }
    @After fun cleanup() {
        repo.close(); TestDatabaseFiles.delete(context, name)
        KeyStore.getInstance("AndroidKeyStore").apply { load(null); if (containsAlias(alias)) deleteEntry(alias) }
    }
    private fun pinSession(): AccessSession = repo.login("owner", pin.toCharArray(), usePin = true)
    private fun failWith(message: String, work: () -> Unit) {
        try { work(); fail("Expected $message") } catch (error: Exception) { assertEquals(message, error.message) }
    }
    private fun arm(session: AccessSession) {
        val fingerprint = repo.prepareBiometricArm(session.token, pin.toCharArray())
        repo.completeBiometricArm(session.token, blob, fingerprint)
    }

    @Test fun notArmedByDefault() {
        assertNull(repo.biometricRecordForLogin("owner"))
        assertFalse(repo.biometricArmed(pinSession().token))
        failWith("BIOMETRIC_NOT_ARMED") { repo.biometricLogin("owner", pin.toCharArray()) }
    }

    @Test fun armRequiresTheRealPinAndTheMatchingFingerprint() {
        val session = pinSession()
        failWith("LOGIN_INVALID") { repo.prepareBiometricArm(session.token, "102938".toCharArray()) }
        val fingerprint = repo.prepareBiometricArm(session.token, pin.toCharArray())
        assertTrue(fingerprint.matches(Regex("[0-9a-f]{64}")))
        failWith("BIOMETRIC_PIN_CHANGED") { repo.completeBiometricArm(session.token, blob, "0".repeat(64)) }
        repo.completeBiometricArm(session.token, blob, fingerprint)
        assertTrue(repo.biometricArmed(session.token))
        val record = repo.biometricRecordForLogin("owner")
        assertNotNull(record)
        assertEquals("owner", record!!.login)
        assertEquals(session.user, record.userId)
        assertEquals(fingerprint, record.fingerprint)
        assertEquals(blob, record.blob)
    }

    @Test fun biometricLoginOpensTheOrdinarySession() {
        arm(pinSession())
        val session = repo.biometricLogin("owner", pin.toCharArray())
        val events = repo.overview(session.token).events.map { it.event }
        assertTrue("BIOMETRIC_ARMED journalisé", "BIOMETRIC_ARMED" in events)
        assertTrue("BIOMETRIC_UNLOCK journalisé", "BIOMETRIC_UNLOCK" in events)
        assertTrue("LOGIN ordinaire journalisé", "LOGIN" in events)
    }

    @Test fun pinChangeDropsTheRecordWithoutBurningAttempts() {
        arm(pinSession())
        val byPassword = repo.login("owner", ownerPassword.toCharArray())
        repo.setPersonalPin(byPassword.token, ownerPassword.toCharArray(), newPin.toCharArray())
        failWith("BIOMETRIC_PIN_CHANGED") { repo.biometricLogin("owner", pin.toCharArray()) }
        assertNull(repo.biometricRecordForLogin("owner"))
        failWith("BIOMETRIC_NOT_ARMED") { repo.biometricLogin("owner", newPin.toCharArray()) }
        // The account itself is untouched: the new PIN logs in normally.
        assertEquals(byPassword.user, repo.login("owner", newPin.toCharArray(), usePin = true).user)
    }

    @Test fun disarmErasesTheRecord() {
        val session = pinSession()
        arm(session)
        repo.disarmBiometric(session.token)
        assertFalse(repo.biometricArmed(session.token))
        assertNull(repo.biometricRecordForLogin("owner"))
        val events = repo.overview(session.token).events.map { it.event }
        assertTrue("BIOMETRIC_DISARMED journalisé", "BIOMETRIC_DISARMED" in events)
    }

    @Test fun invalidateBiometricDropsTheRecordPreLogin() {
        arm(pinSession())
        repo.invalidateBiometric("owner")
        assertNull(repo.biometricRecordForLogin("owner"))
        // Unknown or unarmed identifiers are a no-op, never an error.
        repo.invalidateBiometric("nobody")
        repo.invalidateBiometric("owner")
    }
}
