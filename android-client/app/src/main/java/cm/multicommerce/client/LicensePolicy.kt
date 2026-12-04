package cm.multicommerce.client

import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Licence policy (LIC-001/002/003, cahier des charges addendum F) — pure
 * Kotlin + java.security: no Android, no JSON library, no database, so the
 * whole format is unit-testable on the JVM.
 *
 * Two applications exist (Client + Administrateur). The capabilities are
 * present in the Client and unlocked by a SIGNED licence. The signing key
 * is NEVER in the Client: this file only carries the public verification
 * key below. The matching private key lives outside the source tree
 * (~/workspace/mc-dev/keys/, see its README) and belongs to the future
 * Administrateur application (T10).
 *
 * Activation code format (a single paste-able string):
 *   Base64( {"v":1,"payload":"<base64url>","signature":"<base64url>"} )
 * The payload is a canonical text document (the exact bytes that are
 * signed, SHA256withECDSA, curve P-256):
 *   MC-LICENSE-1
 *   id=<licence identifier>
 *   holder=<holder name, backslash-escaped>
 *   sectors=<sector ids, ascending, comma-separated>
 *   issued=<epoch milliseconds>
 *   expires=<epoch milliseconds>
 * A licence is valid on the half-open interval [issued, expires). Rights
 * are CUMULATIVE: the unlocked trades are the union of every unexpired
 * licence plus the running trial (LIC-002). Expiry never deletes data
 * (LIC-003): it only closes the repository gate defined at the bottom of
 * this file.
 */
object LicensePolicy {
    /** The five trades, by sector identifier (see sectorNames). */
    val SECTORS: IntRange = 0..4

    const val TRIAL_DURATION_MS: Long = 30L * 24 * 3_600_000L
    private const val DAY_MS: Long = 24L * 3_600_000L

    /**
     * Public verification key of the project licence chain (X.509
     * SubjectPublicKeyInfo, Base64). Generated with the private key kept
     * outside the source tree (tranche T9c); safe to ship in the Client.
     */
    const val EMBEDDED_PUBLIC_KEY_X509: String =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEMsFjbTPEBZIgpa/eBPheqydtB9Hhgo545F3F4Cfg3pyZzD8aWzZoN/aUUsNtyveESngQLaBbnYHsaYtVAYdafA=="

    fun embeddedPublicKey(): PublicKey =
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(EMBEDDED_PUBLIC_KEY_X509)))

    // ------------------------------------------------------------------
    // Payload
    // ------------------------------------------------------------------

    private fun escape(value: String): String = buildString {
        for (ch in value) when (ch) {
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(ch)
        }
    }

    private fun unescape(value: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch != '\\') { out.append(ch); i++; continue }
            if (i + 1 >= value.length) error("LICENSE_FORMAT_INVALID")
            when (value[i + 1]) {
                '\\' -> out.append('\\')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                else -> error("LICENSE_FORMAT_INVALID")
            }
            i += 2
        }
        return out.toString()
    }

    /** Canonical signed bytes of a licence payload. Strictly validated. */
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

    /** Strict inverse of [buildPayload]: exact shape, exact key order. */
    fun parsePayload(bytes: ByteArray): LicensePayload {
        val text = try { String(bytes, Charsets.UTF_8) } catch (e: Exception) { error("LICENSE_FORMAT_INVALID") }
        val lines = text.split("\n")
        require(lines.size == 6 && lines[0] == "MC-LICENSE-1") { "LICENSE_FORMAT_INVALID" }
        fun field(index: Int, key: String): String {
            val line = lines[index]
            require(line.startsWith("$key=")) { "LICENSE_FORMAT_INVALID" }
            return line.substring(key.length + 1)
        }
        val id = field(1, "id")
        require(id.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{3,63}"))) { "LICENSE_FORMAT_INVALID" }
        val holder = unescape(field(2, "holder")).trim()
        require(holder.length in 1..120) { "LICENSE_FORMAT_INVALID" }
        val sectorParts = field(3, "sectors").split(",")
        require(sectorParts.all { it.matches(Regex("[0-4]")) }) { "LICENSE_FORMAT_INVALID" }
        val sectors = sectorParts.map { it.toInt() }.toSet()
        require(sectors.size == sectorParts.size) { "LICENSE_FORMAT_INVALID" }
        val issued = field(4, "issued").toLongOrNull() ?: error("LICENSE_FORMAT_INVALID")
        val expires = field(5, "expires").toLongOrNull() ?: error("LICENSE_FORMAT_INVALID")
        require(issued >= 0 && expires > issued) { "LICENSE_FORMAT_INVALID" }
        // Canonical form: re-serialising must reproduce the signed bytes
        // exactly, so no smuggled variant of the same licence can exist.
        require(buildPayload(id, holder, sectors, issued, expires).contentEquals(bytes)) { "LICENSE_FORMAT_INVALID" }
        return LicensePayload(id, holder, sectors, issued, expires)
    }

    // ------------------------------------------------------------------
    // Envelope (the activation code) and signature
    // ------------------------------------------------------------------

    fun sign(payloadBytes: ByteArray, privateKey: PrivateKey): ByteArray {
        val signature = Signature.getInstance("SHA256withECDSA")
        signature.initSign(privateKey)
        signature.update(payloadBytes)
        return signature.sign()
    }

    /** A malformed signature is a failed verification, never an exception. */
    fun verify(payloadBytes: ByteArray, signatureBytes: ByteArray, publicKey: PublicKey): Boolean = try {
        val signature = Signature.getInstance("SHA256withECDSA")
        signature.initVerify(publicKey)
        signature.update(payloadBytes)
        signature.verify(signatureBytes)
    } catch (e: Exception) { false }

    private fun b64UrlEncode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun b64UrlDecode(text: String): ByteArray = try {
        Base64.getUrlDecoder().decode(text)
    } catch (e: Exception) { error("LICENSE_FORMAT_INVALID") }

    /** The single paste-able activation code for a signed payload. */
    fun encodeEnvelope(payloadBytes: ByteArray, signatureBytes: ByteArray): String {
        val json = "{\"v\":1,\"payload\":\"${b64UrlEncode(payloadBytes)}\",\"signature\":\"${b64UrlEncode(signatureBytes)}\"}"
        return Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))
    }

    private val envelopeShape = Regex("\\{\"v\":1,\"payload\":\"([A-Za-z0-9_-]+)\",\"signature\":\"([A-Za-z0-9_-]+)\"\\}")

    /** Splits an activation code back into (payload bytes, signature bytes). */
    fun decodeEnvelope(code: String): Pair<ByteArray, ByteArray> {
        val compact = code.filter { !it.isWhitespace() }
        require(compact.length in 16..16384) { "LICENSE_FORMAT_INVALID" }
        val jsonBytes = try {
            if (compact.contains('-') || compact.contains('_')) Base64.getUrlDecoder().decode(compact)
            else Base64.getDecoder().decode(compact)
        } catch (e: Exception) { error("LICENSE_FORMAT_INVALID") }
        val json = try { String(jsonBytes, Charsets.UTF_8) } catch (e: Exception) { error("LICENSE_FORMAT_INVALID") }
        val match = envelopeShape.matchEntire(json) ?: error("LICENSE_FORMAT_INVALID")
        return b64UrlDecode(match.groupValues[1]) to b64UrlDecode(match.groupValues[2])
    }

    /**
     * Full activation check: envelope shape, strict payload, then the
     * ECDSA signature against [publicKey] (the embedded key by default).
     * Any alteration of the payload invalidates the signature.
     */
    fun decodeAndVerify(code: String, publicKey: PublicKey = embeddedPublicKey()): LicensePayload {
        val (payloadBytes, signatureBytes) = decodeEnvelope(code)
        val payload = parsePayload(payloadBytes)
        if (!verify(payloadBytes, signatureBytes, publicKey)) error("LICENSE_SIGNATURE_INVALID")
        return payload
    }

    // ------------------------------------------------------------------
    // Trial and cumulative coverage (LIC-002)
    // ------------------------------------------------------------------

    fun trialExpiresAt(trialStartedAtMs: Long): Long = trialStartedAtMs + TRIAL_DURATION_MS

    fun trialActive(nowMs: Long, trialStartedAtMs: Long?): Boolean =
        trialStartedAtMs != null && nowMs >= trialStartedAtMs && nowMs < trialExpiresAt(trialStartedAtMs)

    /** Whole days left, rounded up; 0 once the trial is over, -1 if none. */
    fun trialDaysRemaining(nowMs: Long, trialStartedAtMs: Long?): Int {
        if (trialStartedAtMs == null) return -1
        val remaining = trialExpiresAt(trialStartedAtMs) - nowMs
        if (remaining <= 0) return 0
        return ((remaining + DAY_MS - 1) / DAY_MS).toInt()
    }

    private fun intervals(sector: Int, trialStartedAtMs: Long?, licences: List<LicensePayload>): List<Pair<Long, Long>> {
        val list = mutableListOf<Pair<Long, Long>>()
        if (trialStartedAtMs != null) list += trialStartedAtMs to trialExpiresAt(trialStartedAtMs)
        licences.filter { sector in it.sectors }.forEach { list += it.issuedAtMs to it.expiresAtMs }
        return list.sortedBy { it.first }
    }

    fun sectorCovered(nowMs: Long, sector: Int, trialStartedAtMs: Long?, licences: List<LicensePayload>): Boolean =
        intervals(sector, trialStartedAtMs, licences).any { nowMs >= it.first && nowMs < it.second }

    /** Union of every licence in force plus a running trial (LIC-002). */
    fun coveredSectors(nowMs: Long, trialStartedAtMs: Long?, licences: List<LicensePayload>): Set<Int> =
        SECTORS.filter { sectorCovered(nowMs, it, trialStartedAtMs, licences) }.toSet()

    /**
     * If [sector] is covered at [nowMs], the end of the continuous coverage
     * interval containing now (overlapping or touching intervals merged);
     * null when the sector is not covered now.
     */
    fun coverageUntil(nowMs: Long, sector: Int, trialStartedAtMs: Long?, licences: List<LicensePayload>): Long? {
        var end: Long? = null
        for ((start, stop) in intervals(sector, trialStartedAtMs, licences)) {
            if (end == null) {
                if (nowMs >= start && nowMs < stop) end = stop
                else if (start > nowMs) break
            } else {
                if (start > end) break
                if (stop > end) end = stop
            }
        }
        return end
    }

    /** Most recent coverage end at or before [nowMs] for [sector], if any. */
    fun lastCoverageEnd(nowMs: Long, sector: Int, trialStartedAtMs: Long?, licences: List<LicensePayload>): Long? =
        intervals(sector, trialStartedAtMs, licences)
            .filter { it.second <= nowMs }
            .maxOfOrNull { it.second }

    // ------------------------------------------------------------------
    // Expiry gate (LIC-003)
    // ------------------------------------------------------------------

    /**
     * Permissions whose commands CREATE business events: selling, buying,
     * receiving, stock movements and counts, settlements, credit and
     * reservation commitments, catalogue building and opening the till.
     * When the current store's trade is not covered, the repository refuses
     * these with LICENSE_EXPIRED. Everything else stays open on purpose:
     * reads and consultation, exports and import journaling (the imported
     * saves themselves are gated), backup and restore, alert handling,
     * display-mode configuration, cash closing (a control act that must
     * never trap an open session) and sale drafts (a draft has no business
     * impact; the sale itself is gated).
     */
    val GATED_PERMISSIONS: Set<String> = setOf(
        "sale.validate", "sale.return", "sale.refund", "payment.receive",
        "credit.approve", "customer.advance", "customer.reserve",
        "buy.write", "receive.validate", "catalog.write",
        "stock.hold", "stock.release", "stock.risk.decide", "stock.initialize",
        "stock.count", "stock.transfer.send", "stock.transfer.receive",
        "cash.open"
    )

    /** Journal-only kinds: the journal entry is not itself a business event. */
    private val JOURNAL_KINDS: Set<String> = setOf("REPORT_EXPORT", "REFERENCE_IMPORT", "SUPPLY_DRAFT_DISCARD")

    fun requiresLicense(permission: String, kind: String?): Boolean {
        if (kind != null && kind in JOURNAL_KINDS) return false
        return permission in GATED_PERMISSIONS
    }
}

/** A verified licence payload, as signed by the Administrateur. */
data class LicensePayload(
    val id: String,
    val holder: String,
    val sectors: Set<Int>,
    val issuedAtMs: Long,
    val expiresAtMs: Long
) {
    val durationDays: Long get() = (expiresAtMs - issuedAtMs) / (24L * 3_600_000L)
}

/** A licence as stored after activation (access database). */
data class LicenseRecord(
    val id: String,
    val holder: String,
    val sectors: Set<Int>,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
    val activatedAtMs: Long
) {
    fun toPayload(): LicensePayload = LicensePayload(id, holder, sectors, issuedAtMs, expiresAtMs)
    fun activeAt(nowMs: Long): Boolean = nowMs >= issuedAtMs && nowMs < expiresAtMs
}

/** The whole licence situation of an installation, for display and gating. */
data class LicenseState(
    val trialStartedAtMs: Long?,
    val trialExpiresAtMs: Long?,
    val trialActive: Boolean,
    val trialDaysRemaining: Int,
    val licenses: List<LicenseRecord>,
    val coveredSectors: Set<Int>,
    val currentSector: Int,
    val currentSectorCovered: Boolean
)
