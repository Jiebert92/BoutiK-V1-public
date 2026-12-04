package cm.multicommerce.client

import java.security.MessageDigest
import java.util.Base64

/**
 * Optional biometric unlock (USR-002 remainder) — pure Kotlin policy:
 * no Android, no database, so every decidable rule is unit-testable on
 * the JVM. The Android glue (BiometricManager, BiometricPrompt, the
 * biometric-bound Keystore key) lives in BiometricGate and only reports
 * the raw platform codes mirrored below.
 *
 * Scope, deliberately narrow: biometrics unlock the lock screen ONLY,
 * by decrypting the user's own PIN, which then goes through the exact
 * same repository login as a typed PIN (same PBKDF2 verification, same
 * shared failure counters and lockouts, same LOGIN journal entry, plus
 * a distinct BIOMETRIC_UNLOCK entry). Biometrics never replace the
 * setup password, never grant a sensitive-action reauthentication, and
 * the PIN pad always remains available as fallback.
 *
 * The sealed PIN is bound to the PIN verifier that existed at arming
 * time through its SHA-256 fingerprint: any PIN change (or a password
 * replacement, which clears the PIN) makes the record stale, and the
 * next biometric attempt drops it instead of burning a PIN attempt.
 */
object BiometricPolicy {
    /** The framework biometric surface used here (BiometricManager
     * with its enrollment status, the BiometricPrompt Builder) is
     * relied on from API 29. Below that the feature reports itself
     * unavailable — the PIN stays the only way. */
    const val MIN_SDK: Int = 29

    // Mirrored android.hardware.biometrics.BiometricManager results of
    // canAuthenticate(BIOMETRIC_STRONG) — values, so the JVM tests and
    // this policy never reference the Android class.
    const val CAN_SUCCESS: Int = 0
    const val CAN_HW_UNAVAILABLE: Int = 1
    const val CAN_NONE_ENROLLED: Int = 11
    const val CAN_NO_HARDWARE: Int = 12
    const val CAN_SECURITY_UPDATE_REQUIRED: Int = 15
    const val CAN_UNSUPPORTED: Int = -2
    const val CAN_STATUS_UNKNOWN: Int = -1

    // Mirrored android.hardware.biometrics.BiometricPrompt error codes.
    const val ERROR_HW_UNAVAILABLE: Int = 1
    const val ERROR_UNABLE_TO_PROCESS: Int = 2
    const val ERROR_TIMEOUT: Int = 3
    const val ERROR_NO_SPACE: Int = 4
    const val ERROR_CANCELED: Int = 5
    const val ERROR_LOCKOUT: Int = 7
    const val ERROR_VENDOR: Int = 8
    const val ERROR_LOCKOUT_PERMANENT: Int = 9
    const val ERROR_USER_CANCELED: Int = 10
    const val ERROR_NO_BIOMETRICS: Int = 11
    const val ERROR_HW_NOT_PRESENT: Int = 12
    const val ERROR_NEGATIVE_BUTTON: Int = 13
    const val ERROR_NO_DEVICE_CREDENTIAL: Int = 14
    const val ERROR_SECURITY_UPDATE_REQUIRED: Int = 15

    enum class Availability { AVAILABLE, NO_HARDWARE, NOT_ENROLLED, TEMPORARILY_UNAVAILABLE, UNSUPPORTED }

    /** What the lock screen should do with a prompt error: stay silent
     * (the merchant simply cancelled), show one merchant sentence, or
     * drop the arming altogether (the enrolled biometric or the
     * hardware it relied on is gone, the record can never work again). */
    enum class PromptErrorAction { SILENT, SHOW_MESSAGE, INVALIDATE }

    fun availability(sdkInt: Int, canAuthenticate: Int): Availability {
        if (sdkInt < MIN_SDK) return Availability.UNSUPPORTED
        return when (canAuthenticate) {
            CAN_SUCCESS -> Availability.AVAILABLE
            CAN_NO_HARDWARE -> Availability.NO_HARDWARE
            CAN_NONE_ENROLLED -> Availability.NOT_ENROLLED
            CAN_UNSUPPORTED -> Availability.UNSUPPORTED
            else -> Availability.TEMPORARILY_UNAVAILABLE
        }
    }

    fun promptErrorAction(errorCode: Int): PromptErrorAction = when (errorCode) {
        ERROR_CANCELED, ERROR_USER_CANCELED, ERROR_NEGATIVE_BUTTON, ERROR_TIMEOUT -> PromptErrorAction.SILENT
        ERROR_NO_BIOMETRICS, ERROR_HW_NOT_PRESENT, ERROR_SECURITY_UPDATE_REQUIRED -> PromptErrorAction.INVALIDATE
        else -> PromptErrorAction.SHOW_MESSAGE
    }

    /** One armed unlock: whose PIN is sealed, under which login, the
     * fingerprint of the PIN verifier at arming time, and the sealed
     * PIN itself (Base64 of IV || ciphertext, sealed by the
     * biometric-bound Keystore key — see BiometricGate). */
    data class Record(val userId: String, val login: String, val fingerprint: String, val blob: String)

    /** Binds a record to the PIN verifier it was armed against. The
     * verifier is itself a Keystore-sealed PBKDF2 digest; hashing it
     * once more for comparison exposes nothing usable. */
    fun pinFingerprint(pinVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(pinVerifier.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun fingerprintMatches(record: Record, currentPinVerifier: String?): Boolean =
        !currentPinVerifier.isNullOrBlank() && pinFingerprint(currentPinVerifier) == record.fingerprint

    private fun escape(value: String): String = buildString {
        for (ch in value) when (ch) {
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(ch)
        }
    }

    private fun unescape(value: String): String? {
        val out = StringBuilder()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch != '\\') { out.append(ch); i++; continue }
            if (i + 1 >= value.length) return null
            when (value[i + 1]) {
                '\\' -> out.append('\\')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                else -> return null
            }
            i += 2
        }
        return out.toString()
    }

    /** Canonical stored form (settings value of the access database):
     * a strict line document, like the licence payload — one armed
     * record has exactly one possible encoding. */
    fun encodeRecord(record: Record): String = buildString {
        appendLine("MC-BIOMETRIC-1")
        appendLine("user=${escape(record.userId)}")
        appendLine("login=${escape(record.login)}")
        appendLine("fingerprint=${record.fingerprint}")
        append("blob=${record.blob}")
    }

    /** Strict decoding: any defect means "not armed" (null), never an
     * exception — a damaged record must not lock anybody out of the
     * PIN path. */
    fun decodeRecord(value: String): Record? {
        val lines = value.split("\n")
        if (lines.size != 5 || lines[0] != "MC-BIOMETRIC-1") return null
        fun field(index: Int, key: String): String? =
            lines[index].takeIf { it.startsWith("$key=") }?.substring(key.length + 1)
        val userId = field(1, "user")?.let { unescape(it) }?.takeIf { it.isNotBlank() } ?: return null
        val login = field(2, "login")?.let { unescape(it) }?.takeIf { it.isNotBlank() } ?: return null
        val fingerprint = field(3, "fingerprint")?.takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: return null
        val blob = field(4, "blob")?.filter { !it.isWhitespace() }?.takeIf { it.isNotBlank() } ?: return null
        val raw = runCatching { Base64.getDecoder().decode(blob) }.getOrNull() ?: return null
        // IV (12) + GCM tag (16) + at least one sealed byte.
        if (raw.size < 29) return null
        return Record(userId, login, fingerprint, blob)
    }
}
