package cm.multicommerce.admin

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local state of the Administrateur: ONE operator account, the sealed
 * signing key, the journal of issued licences, and the display
 * preferences. Stored as one JSON document in the application's private
 * files directory — no database: the whole state is a few kilobytes.
 *
 * Protection at rest, in the product's spirit (same patterns as the
 * Client):
 *  - the password verifier is a PBKDF2 digest sealed by an Android
 *    Keystore AES-GCM key (the Client's CredentialVault pattern);
 *  - the licence signing key is sealed under a key derived from the
 *    OPERATOR PASSWORD (PBKDF2, random salt — see AdminCrypto): it can
 *    only be opened by whoever knows the password, on any device, and it
 *    never exists in clear outside an unlocked signing session;
 *  - journal activation codes are sealed by the Keystore vault, so the
 *    journal file alone does not hand out usable codes.
 * The application is NOT tied to one device: the state file plus the
 * imported key file move with the operator; the password is the lock.
 */
class AdminStore(context: Context) {
    private val file = File(context.filesDir, "admin-state.json")
    private val vault = AdminVault()

    data class Operator(val login: String, val salt: ByteArray, val iterations: Int, val verifierSealed: String)
    data class SealedKey(val salt: ByteArray, val iterations: Int, val sealed: String, val importedAtMs: Long)
    data class JournalEntry(
        val id: String, val holder: String, val sectors: Set<Int>,
        val issuedAtMs: Long, val expiresAtMs: Long, val codeSealed: String, val createdAtMs: Long)

    data class State(
        var appearance: Int = 0,
        var themeMode: String = "SYSTEM",
        var operator: Operator? = null,
        var signingKey: SealedKey? = null,
        val journal: MutableList<JournalEntry> = mutableListOf())

    fun load(): State {
        if (!file.exists()) return State()
        val root = try { JSONObject(file.readText(Charsets.UTF_8)) } catch (e: Exception) { return State() }
        val state = State(
            appearance = root.optInt("appearance", 0).coerceIn(0, 5),
            themeMode = root.optString("themeMode", "SYSTEM"))
        root.optJSONObject("operator")?.let { op ->
            state.operator = Operator(
                login = op.getString("login"),
                salt = Base64.getDecoder().decode(op.getString("salt")),
                iterations = op.getInt("iterations"),
                verifierSealed = op.getString("verifierSealed"))
        }
        root.optJSONObject("signingKey")?.let { key ->
            state.signingKey = SealedKey(
                salt = Base64.getDecoder().decode(key.getString("salt")),
                iterations = key.getInt("iterations"),
                sealed = key.getString("sealed"),
                importedAtMs = key.getLong("importedAt"))
        }
        val entries = root.optJSONArray("journal") ?: JSONArray()
        for (i in 0 until entries.length()) {
            val e = entries.getJSONObject(i)
            val sectors = mutableSetOf<Int>()
            val raw = e.getJSONArray("sectors")
            for (j in 0 until raw.length()) sectors += raw.getInt(j)
            state.journal += JournalEntry(
                id = e.getString("id"), holder = e.getString("holder"), sectors = sectors,
                issuedAtMs = e.getLong("issuedAt"), expiresAtMs = e.getLong("expiresAt"),
                codeSealed = e.getString("codeSealed"), createdAtMs = e.getLong("createdAt"))
        }
        state.journal.sortByDescending { it.createdAtMs }
        return state
    }

    fun save(state: State) {
        val root = JSONObject()
        root.put("version", 1)
        root.put("appearance", state.appearance)
        root.put("themeMode", state.themeMode)
        state.operator?.let { op ->
            root.put("operator", JSONObject()
                .put("login", op.login)
                .put("salt", Base64.getEncoder().encodeToString(op.salt))
                .put("iterations", op.iterations)
                .put("verifierSealed", op.verifierSealed))
        }
        state.signingKey?.let { key ->
            root.put("signingKey", JSONObject()
                .put("salt", Base64.getEncoder().encodeToString(key.salt))
                .put("iterations", key.iterations)
                .put("sealed", key.sealed)
                .put("importedAt", key.importedAtMs))
        }
        val entries = JSONArray()
        state.journal.forEach { e ->
            entries.put(JSONObject()
                .put("id", e.id).put("holder", e.holder)
                .put("sectors", JSONArray(e.sectors.sorted()))
                .put("issuedAt", e.issuedAtMs).put("expiresAt", e.expiresAtMs)
                .put("codeSealed", e.codeSealed).put("createdAt", e.createdAtMs))
        }
        root.put("journal", entries)
        val tmp = File(file.parentFile, "admin-state.json.tmp")
        tmp.writeText(root.toString(), Charsets.UTF_8)
        check(tmp.renameTo(file) || run { file.writeText(root.toString(), Charsets.UTF_8); true }) { "STATE_WRITE_FAILED" }
    }

    // ------------------------------------------------------------------
    // Operator account
    // ------------------------------------------------------------------

    fun createOperator(state: State, login: String, password: CharArray) {
        require(password.size in 6..128 && password.any {!it.isWhitespace()}) {"PASSWORD_LENGTH"}
        val salt = AdminCrypto.newSalt()
        val verifier = AdminCrypto.derive(password, salt)
        try {
            state.operator = Operator(login, salt, AdminCrypto.ITERATIONS, vault.seal(verifier, "operator:$login"))
        } finally { verifier.fill(0) }
        save(state)
    }

    /** Constant-time password check against the sealed PBKDF2 verifier. */
    fun verifyPassword(state: State, password: CharArray): Boolean {
        val operator = state.operator ?: return false
        val expected = try { vault.open(operator.verifierSealed, "operator:${operator.login}") } catch (e: Exception) { return false }
        val actual = AdminCrypto.derive(password, operator.salt, operator.iterations)
        try { return AdminCrypto.matches(actual, expected) } finally { actual.fill(0); expected.fill(0) }
    }

    /**
     * Changes the operator password: re-seals the verifier AND re-seals
     * the signing key (opened with the old password, sealed with the new
     * one), so the key follows the password and nothing else changes.
     */
    fun changePassword(state: State, oldPassword: CharArray, newPassword: CharArray) {
        require(newPassword.size in 6..128 && newPassword.any {!it.isWhitespace()}) {"PASSWORD_LENGTH"}
        check(verifyPassword(state, oldPassword)) { "PASSWORD_INVALID" }
        val plainKey = state.signingKey?.let { openSigningKey(it, oldPassword) }
        val salt = AdminCrypto.newSalt()
        val verifier = AdminCrypto.derive(newPassword, salt)
        try {
            state.operator = state.operator!!.copy(
                salt = salt, iterations = AdminCrypto.ITERATIONS,
                verifierSealed = vault.seal(verifier, "operator:${state.operator!!.login}"))
        } finally { verifier.fill(0) }
        if (plainKey != null && state.signingKey != null) {
            val keySalt = AdminCrypto.newSalt()
            state.signingKey = state.signingKey!!.copy(
                salt = keySalt, iterations = AdminCrypto.ITERATIONS,
                sealed = AdminCrypto.sealWithPassword(plainKey, newPassword, keySalt))
            plainKey.fill(0)
        }
        save(state)
    }

    // ------------------------------------------------------------------
    // Signing key: import, seal, open
    // ------------------------------------------------------------------

    /**
     * Imports the project's signing key file: parses it, PROVES it matches
     * the public key the Client embeds, then seals its PKCS#8 bytes under
     * the operator password. The clear bytes are wiped on every path.
     */
    fun importSigningKey(state: State, fileBytes: ByteArray, password: CharArray, nowMs: Long) {
        val key = LicenseIssuer.parsePrivateKey(fileBytes)
        check(LicenseIssuer.matchesProjectKey(key)) { "KEY_MISMATCH" }
        val pkcs8 = key.encoded ?: error("KEY_FILE_INVALID")
        try {
            val salt = AdminCrypto.newSalt()
            state.signingKey = SealedKey(
                salt = salt, iterations = AdminCrypto.ITERATIONS,
                sealed = AdminCrypto.sealWithPassword(pkcs8, password, salt),
                importedAtMs = nowMs)
        } finally { pkcs8.fill(0) }
        save(state)
    }

    private fun openSigningKey(sealedKey: SealedKey, password: CharArray): ByteArray =
        AdminCrypto.openWithPassword(sealedKey.sealed, password, sealedKey.salt, sealedKey.iterations)

    /**
     * Opens the signing session: returns the private key, in memory only.
     * The caller (controller) owns it and must drop it on lock/close.
     */
    fun unlockSigningKey(state: State, password: CharArray): PrivateKey {
        val sealedKey = state.signingKey ?: error("KEY_NOT_IMPORTED")
        val pkcs8 = openSigningKey(sealedKey, password)
        try {
            return java.security.KeyFactory.getInstance("EC")
                .generatePrivate(java.security.spec.PKCS8EncodedKeySpec(pkcs8))
        } catch (e: Exception) { error("KEY_OPEN_FAILED") } finally { pkcs8.fill(0) }
    }

    // ------------------------------------------------------------------
    // Journal
    // ------------------------------------------------------------------

    fun addToJournal(state: State, issued: IssuedLicense, nowMs: Long) {
        state.journal.add(0, JournalEntry(
            id = issued.id, holder = issued.holder, sectors = issued.sectors,
            issuedAtMs = issued.issuedAtMs, expiresAtMs = issued.expiresAtMs,
            codeSealed = vault.seal(issued.code.toByteArray(Charsets.UTF_8), "journal:${issued.id}"),
            createdAtMs = nowMs))
        save(state)
    }

    fun journalCode(entry: JournalEntry): String =
        String(vault.open(entry.codeSealed, "journal:${entry.id}"), Charsets.UTF_8)
}

/**
 * Android Keystore AES-GCM envelope for the small secrets that are not
 * password-bound (password verifier, journal codes) — the Client's
 * CredentialVault pattern, with this application's own alias.
 */
private class AdminVault(private val alias: String = "multicommerce.admin.vault.v1") {
    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(alias, null)
        if (existing != null) return existing as SecretKey
        check(create) { "KEY_UNAVAILABLE" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).setRandomizedEncryptionRequired(true).build())
        }.generateKey()
    }

    @Synchronized fun seal(value: ByteArray, aad: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(true))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(value))
    }

    @Synchronized fun open(value: String, aad: String): ByteArray {
        val bytes = Base64.getDecoder().decode(value)
        require(bytes.size >= 28) { "VAULT_CORRUPT" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(bytes.copyOfRange(12, bytes.size))
    }
}
