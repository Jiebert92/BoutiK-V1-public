package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/**
 * USR-002 (reliquat) pure policy: availability mapping from the raw
 * BiometricManager codes, prompt-error triage, the canonical armed
 * record codec and the PIN-verifier fingerprint that binds a record
 * to the PIN it was armed against. The Android execution (prompt,
 * Keystore key, invalidation by enrollment) is NOT covered here — it
 * needs a real device and is exercised by the instrumented tests.
 */
class BiometricPolicyTest {
    private fun blobOf(size: Int): String =
        Base64.getEncoder().encodeToString(ByteArray(size) { (it * 7 % 251).toByte() })

    private fun record(userId: String = "user-1", login: String = "owner",
        verifier: String = "sealed-verifier-A", blob: String = blobOf(48)) =
        BiometricPolicy.Record(userId, login, BiometricPolicy.pinFingerprint(verifier), blob)

    // ---- availability ----

    @Test fun availabilityRequiresApi29() {
        assertEquals(BiometricPolicy.Availability.UNSUPPORTED,
            BiometricPolicy.availability(28, BiometricPolicy.CAN_SUCCESS))
        assertEquals(BiometricPolicy.Availability.AVAILABLE,
            BiometricPolicy.availability(29, BiometricPolicy.CAN_SUCCESS))
        assertEquals(BiometricPolicy.Availability.AVAILABLE,
            BiometricPolicy.availability(35, BiometricPolicy.CAN_SUCCESS))
    }

    @Test fun availabilityMapsPlatformCodes() {
        assertEquals(BiometricPolicy.Availability.NO_HARDWARE,
            BiometricPolicy.availability(30, BiometricPolicy.CAN_NO_HARDWARE))
        assertEquals(BiometricPolicy.Availability.NOT_ENROLLED,
            BiometricPolicy.availability(30, BiometricPolicy.CAN_NONE_ENROLLED))
        assertEquals(BiometricPolicy.Availability.UNSUPPORTED,
            BiometricPolicy.availability(30, BiometricPolicy.CAN_UNSUPPORTED))
        assertEquals(BiometricPolicy.Availability.TEMPORARILY_UNAVAILABLE,
            BiometricPolicy.availability(30, BiometricPolicy.CAN_HW_UNAVAILABLE))
        assertEquals(BiometricPolicy.Availability.TEMPORARILY_UNAVAILABLE,
            BiometricPolicy.availability(30, BiometricPolicy.CAN_SECURITY_UPDATE_REQUIRED))
        assertEquals(BiometricPolicy.Availability.TEMPORARILY_UNAVAILABLE,
            BiometricPolicy.availability(30, BiometricPolicy.CAN_STATUS_UNKNOWN))
    }

    // ---- prompt error triage ----

    @Test fun merchantCancellingIsSilent() {
        listOf(BiometricPolicy.ERROR_CANCELED, BiometricPolicy.ERROR_USER_CANCELED,
            BiometricPolicy.ERROR_NEGATIVE_BUTTON, BiometricPolicy.ERROR_TIMEOUT
        ).forEach {
            assertEquals("code $it", BiometricPolicy.PromptErrorAction.SILENT, BiometricPolicy.promptErrorAction(it))
        }
    }

    @Test fun vanishedEnrollmentOrHardwareInvalidates() {
        listOf(BiometricPolicy.ERROR_NO_BIOMETRICS, BiometricPolicy.ERROR_HW_NOT_PRESENT,
            BiometricPolicy.ERROR_SECURITY_UPDATE_REQUIRED
        ).forEach {
            assertEquals("code $it", BiometricPolicy.PromptErrorAction.INVALIDATE, BiometricPolicy.promptErrorAction(it))
        }
    }

    @Test fun otherPromptErrorsShowOneMessage() {
        listOf(BiometricPolicy.ERROR_LOCKOUT, BiometricPolicy.ERROR_LOCKOUT_PERMANENT,
            BiometricPolicy.ERROR_HW_UNAVAILABLE, BiometricPolicy.ERROR_UNABLE_TO_PROCESS,
            BiometricPolicy.ERROR_VENDOR, 999
        ).forEach {
            assertEquals("code $it", BiometricPolicy.PromptErrorAction.SHOW_MESSAGE, BiometricPolicy.promptErrorAction(it))
        }
    }

    // ---- PIN verifier fingerprint ----

    @Test fun fingerprintIsStableAndPinBound() {
        val a = BiometricPolicy.pinFingerprint("sealed-verifier-A")
        assertEquals(a, BiometricPolicy.pinFingerprint("sealed-verifier-A"))
        assertNotEquals(a, BiometricPolicy.pinFingerprint("sealed-verifier-B"))
        assertTrue(a.matches(Regex("[0-9a-f]{64}")))
    }

    @Test fun fingerprintMatchesOnlyTheArmingVerifier() {
        val armed = record(verifier = "sealed-verifier-A")
        assertTrue(BiometricPolicy.fingerprintMatches(armed, "sealed-verifier-A"))
        assertFalse(BiometricPolicy.fingerprintMatches(armed, "sealed-verifier-B"))
        assertFalse(BiometricPolicy.fingerprintMatches(armed, null))
        assertFalse(BiometricPolicy.fingerprintMatches(armed, ""))
        assertFalse(BiometricPolicy.fingerprintMatches(armed, "   "))
    }

    // ---- record codec ----

    @Test fun recordRoundTrips() {
        val original = record()
        val decoded = BiometricPolicy.decodeRecord(BiometricPolicy.encodeRecord(original))
        assertEquals(original, decoded)
    }

    @Test fun recordEscapesSpecialCharacters() {
        val original = record(userId = "us\\er", login = "ow\nner")
        val decoded = BiometricPolicy.decodeRecord(BiometricPolicy.encodeRecord(original))
        assertEquals(original, decoded)
    }

    @Test fun damagedRecordsMeanNotArmed() {
        val good = BiometricPolicy.encodeRecord(record())
        assertNull(BiometricPolicy.decodeRecord(""))
        assertNull(BiometricPolicy.decodeRecord("MC-BIOMETRIC-0\nuser=u\nlogin=l\nfingerprint=${"0".repeat(64)}\nblob=${blobOf(48)}"))
        assertNull(BiometricPolicy.decodeRecord(good.replace("fingerprint=", "fingerprinth=")))
        assertNull(BiometricPolicy.decodeRecord(good.replace(Regex("[0-9a-f]{64}"), "zzzz")))
        assertNull(BiometricPolicy.decodeRecord(good.substringBeforeLast("blob=") + "blob=%%%"))
        assertNull(BiometricPolicy.decodeRecord(good.substringBeforeLast("blob=") + "blob=" + blobOf(12)))
        assertNull(BiometricPolicy.decodeRecord(good + "\nextra=1"))
        assertNull(BiometricPolicy.decodeRecord(good.replace("user=user-1", "user=")))
    }
}
