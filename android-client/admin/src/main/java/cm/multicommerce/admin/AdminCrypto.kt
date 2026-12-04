package cm.multicommerce.admin

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Operator-password cryptography — pure JVM, same parameters as the
 * Client's PasswordHasher (PBKDF2WithHmacSHA256, 600 000 iterations,
 * 16-byte salt, 256-bit output).
 *
 * Two uses:
 *  - the operator password verifier (a PBKDF2 digest, itself sealed by the
 *    Android Keystore vault in AdminStore, like the Client does);
 *  - sealing the licence signing key: the PKCS#8 bytes are encrypted with
 *    AES-256-GCM under a key derived from the operator password, so the
 *    signing key only exists in clear in memory, during an unlocked
 *    signing session — never in clear on disk, never in the APK.
 */
object AdminCrypto {
    const val ITERATIONS: Int = 600_000
    private const val SALT_BYTES = 16
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12

    fun newSalt(random: SecureRandom = SecureRandom()): ByteArray {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        return salt
    }

    /** PBKDF2WithHmacSHA256, 256-bit. Wipes the spec's password copy. */
    fun derive(password: CharArray, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        require(password.isNotEmpty() && password.size <= 128) { "HASH_PARAMETERS" }
        require(salt.size == SALT_BYTES) { "HASH_SALT" }
        require(iterations in 100_000..1_200_000) { "HASH_PARAMETERS" }
        val spec = PBEKeySpec(password, salt, iterations, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } catch (e: Exception) {
            throw IllegalStateException("HASH_UNAVAILABLE", e)
        } finally {
            spec.clearPassword()
        }
    }

    fun matches(actual: ByteArray?, expected: ByteArray?): Boolean =
        actual != null && expected != null && MessageDigest.isEqual(actual, expected)

    /** AES-256-GCM seal under a password-derived key. Output: iv || ciphertext, Base64. */
    fun sealWithPassword(plain: ByteArray, password: CharArray, salt: ByteArray, iterations: Int = ITERATIONS): String {
        val keyBytes = derive(password, salt, iterations)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"))
            return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(plain))
        } finally {
            keyBytes.fill(0)
        }
    }

    /** Inverse of [sealWithPassword]; a wrong password is an exception, never a partial result. */
    fun openWithPassword(sealed: String, password: CharArray, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val bytes = try { Base64.getDecoder().decode(sealed) } catch (e: Exception) { error("SEAL_CORRUPT") }
        require(bytes.size >= GCM_IV_BYTES + 16) { "SEAL_CORRUPT" }
        val keyBytes = derive(password, salt, iterations)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, bytes.copyOfRange(0, GCM_IV_BYTES)))
            return cipher.doFinal(bytes.copyOfRange(GCM_IV_BYTES, bytes.size))
        } finally {
            keyBytes.fill(0)
        }
    }
}
