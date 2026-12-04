package cm.multicommerce.client

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Envelopes credential verifiers and per-database random passphrases; database pages use SQLCipher.
// A lost/inaccessible key is an error, never a reason to reset credentials or data.
class CredentialVault(private val alias: String="opaline.credentials.v1") {
    private fun key(create: Boolean): SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
        val existing=store.getKey(alias,null)
        if(existing!=null)return existing as SecretKey
        check(create) {"KEY_UNAVAILABLE"}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).setRandomizedEncryptionRequired(true).build())
        }.generateKey()
    }
    @Synchronized fun requireExistingKey() {key(false)}
    @Synchronized fun seal(value: ByteArray,aad: String): String {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cipher.iv+cipher.doFinal(value))
    }
    @Synchronized fun open(value: String,aad: String): ByteArray {
        val bytes=Base64.getDecoder().decode(value);require(bytes.size>=28) {"CREDENTIAL_CORRUPT"}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(false),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8));return cipher.doFinal(bytes.copyOfRange(12,bytes.size))
    }
}
