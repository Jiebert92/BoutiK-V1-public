package cm.multicommerce.admin

import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.security.SecureRandom
import java.util.Base64

/**
 * Licence issuer (LIC-001) — the emitting half of the format the Client
 * verifies in its `LicensePolicy` (module :app). Pure Kotlin +
 * java.security: no Android, so the whole format is unit-testable on the
 * JVM, and the Administrateur's tests verify the codes produced here with
 * the Client's own verification code.
 *
 * Canonical payload (the exact bytes that are signed, SHA256withECDSA,
 * curve P-256) — identical, character for character, to the Client's:
 *   MC-LICENSE-1
 *   id=<licence identifier>
 *   holder=<holder name, backslash-escaped>
 *   sectors=<sector ids, ascending, comma-separated>
 *   issued=<epoch milliseconds>
 *   expires=<epoch milliseconds>
 * Activation code: Base64( {"v":1,"payload":"<base64url>","signature":"<base64url>"} )
 *
 * The signing private key is NEVER in this application package in clear
 * form: it is imported by the operator at setup, checked against
 * [EXPECTED_PUBLIC_KEY_X509] (the very constant the Client embeds), then
 * kept sealed under the operator password (see AdminCrypto / AdminStore).
 */
object LicenseIssuer {
    /** The five trades, by sector identifier — same names as the Client. */
    val SECTOR_NAMES: List<String> = listOf(
        "Bar & Restaurant", "Quincaillerie", "Mode & Shopping",
        "Téléphonie & High-Tech", "Alimentation & Supérette")

    val SECTORS: IntRange = 0..4

    /**
     * Public verification key of the project licence chain (X.509
     * SubjectPublicKeyInfo, Base64). This is the same constant the Client
     * ships as `LicensePolicy.EMBEDDED_PUBLIC_KEY_X509`; it is used here
     * ONLY to check that an imported private key really is the project's
     * signing key (probe signature) before it is sealed.
     */
    const val EXPECTED_PUBLIC_KEY_X509: String =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEMsFjbTPEBZIgpa/eBPheqydtB9Hhgo545F3F4Cfg3pyZzD8aWzZoN/aUUsNtyveESngQLaBbnYHsaYtVAYdafA=="

    fun expectedPublicKey(): PublicKey =
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(EXPECTED_PUBLIC_KEY_X509)))

    // ------------------------------------------------------------------
    // Canonical payload — mirror of the Client's buildPayload rules.
    // ------------------------------------------------------------------

    private fun escape(value: String): String = buildString {
        for (ch in value) when (ch) {
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(ch)
        }
    }

    /** Canonical signed bytes of a licence payload. Strictly validated, exactly like the Client. */
    fun buildPayload(id: String, holder: String, sectors: Set<Int>, issuedAtMs: Long, expiresAtMs: Long): ByteArray {
        require(id.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{3,63}"))) { "LICENSE_FORMAT_INVALID" }
        val cleanHolder = holder.trim()
        require(cleanHolder.length in 1..120) { "LICENSE_FORMAT_INVALID" }
        require(sectors.isNotEmpty() && sectors.all { it in SECTORS }) { "LICENSE_FORMAT_INVALID" }
        require(issuedAtMs >= 0 && expiresAtMs > issuedAtMs) { "LICENSE_FORMAT_INVALID" }
        val text = listOf(
            "MC-LICENSE-1",
            "id=$id",
            "holder=${escape(cleanHolder)}",
            "sectors=${sectors.sorted().joinToString(",")}",
            "issued=$issuedAtMs",
            "expires=$expiresAtMs"
        ).joinToString("\n")
        return text.toByteArray(Charsets.UTF_8)
    }

    fun sign(payloadBytes: ByteArray, privateKey: PrivateKey): ByteArray {
        val signature = Signature.getInstance("SHA256withECDSA")
        signature.initSign(privateKey)
        signature.update(payloadBytes)
        return signature.sign()
    }

    fun verify(payloadBytes: ByteArray, signatureBytes: ByteArray, publicKey: PublicKey): Boolean = try {
        val signature = Signature.getInstance("SHA256withECDSA")
        signature.initVerify(publicKey)
        signature.update(payloadBytes)
        signature.verify(signatureBytes)
    } catch (e: Exception) { false }

    private fun b64UrlEncode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    /** The single paste-able activation code for a signed payload. */
    fun encodeEnvelope(payloadBytes: ByteArray, signatureBytes: ByteArray): String {
        val json = "{\"v\":1,\"payload\":\"${b64UrlEncode(payloadBytes)}\",\"signature\":\"${b64UrlEncode(signatureBytes)}\"}"
        return Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))
    }

    /** Builds, signs and encodes a complete activation code. */
    fun issue(id: String, holder: String, sectors: Set<Int>, issuedAtMs: Long, expiresAtMs: Long, privateKey: PrivateKey): IssuedLicense {
        val payload = buildPayload(id, holder, sectors, issuedAtMs, expiresAtMs)
        val code = encodeEnvelope(payload, sign(payload, privateKey))
        return IssuedLicense(id, holder.trim(), sectors.toSortedSet(), issuedAtMs, expiresAtMs, code)
    }

    // ------------------------------------------------------------------
    // Imported signing key
    // ------------------------------------------------------------------

    /**
     * Parses an imported signing-key file: Base64 text of a PKCS#8 EC
     * private key (the project's key file format). Whitespace tolerant.
     */
    fun parsePrivateKey(fileBytes: ByteArray): PrivateKey {
        val text = try { String(fileBytes, Charsets.UTF_8) } catch (e: Exception) { error("KEY_FILE_INVALID") }
        val compact = text.filter { !it.isWhitespace() }
        require(compact.length in 16..8192) { "KEY_FILE_INVALID" }
        val der = try { Base64.getDecoder().decode(compact) } catch (e: Exception) { error("KEY_FILE_INVALID") }
        val key = try {
            KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(der))
        } catch (e: Exception) { error("KEY_FILE_INVALID") }
        if (key.algorithm != "EC") error("KEY_FILE_INVALID")
        return key
    }

    /**
     * Proves an imported key is the project's signing key: a probe payload
     * signed with it must verify against the public key the Client embeds.
     */
    fun matchesProjectKey(privateKey: PrivateKey): Boolean {
        val probe = "MC-ADMIN-KEY-PROBE".toByteArray(Charsets.UTF_8)
        return verify(probe, sign(probe, privateKey), expectedPublicKey())
    }

    private val ID_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    /** Unique licence identifier, e.g. LIC-20261122-K7QX42 (matches the Client's id shape). */
    fun newLicenseId(nowMs: Long, random: SecureRandom = SecureRandom()): String {
        val date = java.time.Instant.ofEpochMilli(nowMs).atZone(java.time.ZoneOffset.UTC).toLocalDate()
        val suffix = buildString { repeat(6) { append(ID_ALPHABET[random.nextInt(ID_ALPHABET.length)]) } }
        return "LIC-%04d%02d%02d-%s".format(date.year, date.monthValue, date.dayOfMonth, suffix)
    }
}

/** A licence as produced by [LicenseIssuer.issue], ready to journal and share. */
data class IssuedLicense(
    val id: String,
    val holder: String,
    val sectors: Set<Int>,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
    val code: String
)
