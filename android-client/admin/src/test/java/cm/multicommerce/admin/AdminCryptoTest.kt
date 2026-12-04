package cm.multicommerce.admin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec

/**
 * Operator-password cryptography: PBKDF2 verifier semantics and the
 * password-sealed signing key (seal → open → sign → re-seal under a new
 * password, the exact change-password flow of AdminStore).
 */
class AdminCryptoTest {
    private val password = "mot-de-passe-operateur".toCharArray()
    private val newPassword = "nouveau-mot-de-passe".toCharArray()

    @Test fun deriveIsDeterministicAndSaltBound() {
        val salt = AdminCrypto.newSalt()
        val a = AdminCrypto.derive(password, salt)
        val b = AdminCrypto.derive(password, salt)
        assertTrue(AdminCrypto.matches(a, b))
        val c = AdminCrypto.derive(password, AdminCrypto.newSalt())
        assertFalse(AdminCrypto.matches(a, c))
        val d = AdminCrypto.derive(newPassword, salt)
        assertFalse(AdminCrypto.matches(a, d))
        a.fill(0); b.fill(0); c.fill(0); d.fill(0)
    }

    @Test fun sealOpenRoundTrip() {
        val salt = AdminCrypto.newSalt()
        val plain = "secret-de-test".toByteArray(Charsets.UTF_8)
        val sealed = AdminCrypto.sealWithPassword(plain, password, salt)
        assertTrue(AdminCrypto.openWithPassword(sealed, password, salt).contentEquals(plain))
    }

    @Test fun wrongPasswordCannotOpen() {
        val salt = AdminCrypto.newSalt()
        val sealed = AdminCrypto.sealWithPassword("secret".toByteArray(Charsets.UTF_8), password, salt)
        try {
            AdminCrypto.openWithPassword(sealed, newPassword, salt)
            fail("A wrong password must not open the seal")
        } catch (e: Exception) {
            // AES-GCM authentication failure: expected.
        }
    }

    @Test fun resealingUnderNewPasswordKeepsTheKeyUsable() {
        // A test signing key, sealed under the old password, then re-sealed
        // under the new one — AdminStore.changePassword's crypto path.
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        val keys = generator.generateKeyPair()
        val pkcs8 = keys.private.encoded
        val salt1 = AdminCrypto.newSalt()
        val sealed1 = AdminCrypto.sealWithPassword(pkcs8, password, salt1)
        val opened = AdminCrypto.openWithPassword(sealed1, password, salt1)
        assertTrue(opened.contentEquals(pkcs8))
        val salt2 = AdminCrypto.newSalt()
        val sealed2 = AdminCrypto.sealWithPassword(opened, newPassword, salt2)
        opened.fill(0)
        val reopened = AdminCrypto.openWithPassword(sealed2, newPassword, salt2)
        try {
            val parsed = LicenseIssuer.parsePrivateKey(
                java.util.Base64.getEncoder().encodeToString(reopened).toByteArray(Charsets.UTF_8))
            val payload = LicenseIssuer.buildPayload("LIC-TEST-0009", "Titulaire", setOf(0), 1_700_000_000_000L, 1_700_000_000_000L + 86_400_000L)
            assertTrue(LicenseIssuer.verify(payload, LicenseIssuer.sign(payload, parsed), keys.public))
        } finally {
            reopened.fill(0)
        }
        assertEquals(AdminCrypto.ITERATIONS, 600_000)
    }
}
