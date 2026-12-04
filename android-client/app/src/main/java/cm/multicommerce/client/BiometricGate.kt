package cm.multicommerce.client

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.annotation.RequiresApi
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android side of the optional biometric unlock (USR-002 remainder):
 * availability through BiometricManager (BIOMETRIC_STRONG only), the
 * system prompt through the framework BiometricPrompt (no new
 * dependency), and the cryptographic binding that makes the unlock
 * real — the user's PIN is sealed under an Android Keystore AES key
 * that requires a fresh biometric authentication for EVERY use and is
 * permanently invalidated when a new fingerprint/face is enrolled
 * (setInvalidatedByBiometricEnrollment). A successful prompt therefore
 * proves the enrolled biometric was presented, and a changed
 * enrollment destroys the key: the sealed PIN becomes undecryptable,
 * the record is dropped and the merchant falls back to the PIN pad.
 *
 * Everything here is guarded to API 29+ (BiometricPolicy.MIN_SDK);
 * below that the feature simply reports itself unavailable.
 */
object BiometricGate {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12

    fun availability(context: Context): BiometricPolicy.Availability {
        if (Build.VERSION.SDK_INT < BiometricPolicy.MIN_SDK) return BiometricPolicy.Availability.UNSUPPORTED
        val manager = context.getSystemService(BiometricManager::class.java)
            ?: return BiometricPolicy.Availability.NO_HARDWARE
        // canAuthenticate(authenticators) is API 30+; on API 29 the
        // no-arg form reports the platform's enrolled-biometric status.
        val code = if (Build.VERSION.SDK_INT >= 30)
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        else manager.canAuthenticate()
        return BiometricPolicy.availability(Build.VERSION.SDK_INT, code)
    }

    private fun alias(userId: String): String = "opaline.biometric.$userId"

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun keyExists(userId: String): Boolean = keyStore().containsAlias(alias(userId))

    fun deleteKey(userId: String) {
        val store = keyStore()
        if (store.containsAlias(alias(userId))) store.deleteEntry(alias(userId))
    }

    private fun createKey(userId: String) {
        val builder = KeyGenParameterSpec.Builder(alias(userId),
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= 30) {
            // Authentication required for every single use of the key.
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(builder.build())
        }.generateKey()
    }

    /**
     * Guarantees a usable key for [userId]: creates it when absent, and
     * replaces it when a new biometric enrollment permanently
     * invalidated the previous one (the cipher probe throws
     * [KeyPermanentlyInvalidatedException] at init time).
     */
    fun ensureKey(userId: String) {
        if (!keyExists(userId)) { createKey(userId); return }
        try {
            encryptCipher(userId)
        } catch (invalidated: KeyPermanentlyInvalidatedException) {
            deleteKey(userId); createKey(userId)
        }
    }

    private fun key(userId: String): SecretKey =
        keyStore().getKey(alias(userId), null) as? SecretKey ?: error("BIOMETRIC_KEY_MISSING")

    /** Cipher ready to seal, to hand to the prompt's CryptoObject. Init
     * throws [KeyPermanentlyInvalidatedException] when the enrollment
     * changed since the key was created. */
    fun encryptCipher(userId: String): Cipher =
        Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key(userId)) }

    /** Cipher ready to open the stored blob (IV read from the blob). */
    fun decryptCipher(userId: String, blob: String): Cipher {
        val raw = Base64.getDecoder().decode(blob)
        require(raw.size > IV_BYTES) { "BIOMETRIC_FORMAT" }
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key(userId), GCMParameterSpec(128, raw.copyOfRange(0, IV_BYTES)))
        }
    }

    /** Seals with the already-authenticated cipher: Base64(IV || ciphertext). */
    fun seal(authenticated: Cipher, secret: ByteArray): String =
        Base64.getEncoder().encodeToString(authenticated.iv + authenticated.doFinal(secret))

    /** Opens a blob with the already-authenticated cipher. */
    fun open(authenticated: Cipher, blob: String): ByteArray {
        val raw = Base64.getDecoder().decode(blob)
        require(raw.size > IV_BYTES) { "BIOMETRIC_FORMAT" }
        return authenticated.doFinal(raw.copyOfRange(IV_BYTES, raw.size))
    }

    /**
     * Shows the system biometric prompt for [cipher]. Success hands
     * back the authenticated cipher (single use). Errors are reported
     * as raw platform codes; BiometricPolicy.promptErrorAction decides
     * what the screen does with them. A single failed attempt is NOT
     * an error: the system keeps the prompt open.
     *
     * API 29+ only ([BiometricPolicy.MIN_SDK]): the framework
     * BiometricPrompt surface used here starts at API 28 and the
     * feature itself is offered from API 29. Every caller reaches this
     * function only after [availability] has reported AVAILABLE —
     * which already implies API 29+ — and repeats the SDK check at the
     * call site, so no API 26/27 execution path can enter here.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun prompt(activity: Activity, cipher: Cipher,
        onSuccess: (Cipher) -> Unit, onError: (Int) -> Unit,
        // MODIFICATION 7 : le prompt sert aussi à l'activation (première
        // connexion) — le titre et le sous-titre suivent l'usage, avec
        // le libellé de déverrouillage par défaut (Mon compte, écran de
        // verrouillage). Libellés génériques : le prompt système gère
        // lui-même l'empreinte ou le visage selon l'appareil.
        title: String = "Déverrouillage",
        subtitle: String = "Confirmez votre empreinte ou votre visage") {
        val executor = activity.mainExecutor
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle(subtitle)
            // The framework prompt delivers the negative button to this
            // listener (not to onAuthenticationError): it is the
            // merchant choosing the PIN pad — a silent fallback.
            .setNegativeButton("Utiliser le PIN", executor) { _, _ ->
                onError(BiometricPolicy.ERROR_NEGATIVE_BUTTON)
            }
            .apply {
                if (Build.VERSION.SDK_INT >= 30)
                    setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            }
            .build()
        prompt.authenticate(BiometricPrompt.CryptoObject(cipher), android.os.CancellationSignal(), executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authenticated = result.cryptoObject?.cipher
                    if (authenticated != null) onSuccess(authenticated)
                    else onError(BiometricPolicy.ERROR_UNABLE_TO_PROCESS)
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errorCode)
                }
            })
    }
}
