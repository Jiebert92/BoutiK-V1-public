package cm.multicommerce.client

/**
 * Alert engine policy (ALT-001, cahier des charges addendum A) — pure Kotlin:
 * no Android, no JSON, no database, so the whole lifecycle is unit-testable
 * on the JVM.
 *
 * Levels (visual, locked by the spec): Action immédiate, À traiter,
 * À surveiller, Opportunité. Statuses (business, locked): Active,
 * En traitement, Traitée. Reading an alert NEVER closes it: only an explicit
 * transition by a holder of the alerts.manage right changes the status, and
 * every transition is written to the permanent journal by the repository.
 *
 * Alerts are recomputed from live data, so persistence works by EPISODES:
 * the registry keeps one row per (store, alert key) for the CURRENT episode.
 * An episode is identified by a signature of the underlying situation (e.g.
 * the pending quantity of a lot). A "Traitée" alert stays treated while the
 * very same episode continues; if the situation disappears, the episode is
 * over (the registry row is dropped — history lives in the journal); if it
 * comes back with a different signature, it is a NEW episode and the alert
 * is Active again.
 */
enum class AlertLevel(val label: String, val rank: Int) {
    IMMEDIATE("Action immédiate", 0),
    HANDLE("À traiter", 1),
    WATCH("À surveiller", 2),
    OPPORTUNITY("Opportunité", 3)
}

enum class AlertStatus { ACTIVE, IN_PROGRESS, DONE }

/** One alert as computed from live data (before registry reconciliation). */
data class AlertFact(
    val key: String,
    val kind: String,
    val title: String,
    val body: String,
    /** Identifies the episode: same situation again = same signature. */
    val signature: String
)

/** One alert after reconciliation with the registry: what the UI renders. */
data class AlertView(
    val key: String,
    val kind: String,
    val title: String,
    val body: String,
    val status: AlertStatus,
    /** Effective level: base level possibly escalated by age (addendum A). */
    val level: AlertLevel,
    val baseLevel: AlertLevel,
    val firstSeen: String,
    val updatedAt: String,
    val updatedBy: String
)

object AlertPolicy {
    const val KIND_CASH_VARIANCE = "CASH_VARIANCE"
    const val KIND_CASH_CLOSED = "CASH_CLOSED"
    const val KIND_PENDING_RECEIPT = "PENDING_RECEIPT"
    const val KIND_EXPIRED = "EXPIRED"
    const val KIND_QUARANTINE = "QUARANTINE"
    const val KIND_RECEIVABLES = "RECEIVABLES"
    const val KIND_LICENSE = "LICENSE"
    const val KIND_LATE_ORDER = "LATE_ORDER"
    /** VF-8 (USR-002.7) : échecs de connexion répétés — quelqu'un essaie peut-être les codes. */
    const val KIND_AUTH_FAILURES = "AUTH_FAILURES"
    /** Seuil d'échecs de connexion en 24 h qui déclenche l'alerte du propriétaire. */
    const val AUTH_FAILURE_THRESHOLD = 5

    /** An untreated alert climbs one level after 48 h, a second after 7 days. */
    const val ESCALATION_FIRST_MS = 48L * 3_600_000L
    const val ESCALATION_SECOND_MS = 7L * 24L * 3_600_000L

    fun baseLevel(kind: String): AlertLevel = when (kind) {
        // No open cash session: nothing can be cashed in — work is blocked.
        KIND_CASH_CLOSED -> AlertLevel.IMMEDIATE
        // A reception waiting for a decision and expired stock both need a
        // decision soon; they block or endanger sellable stock. A licence
        // expiring (or expired) for the store's trade belongs to the same
        // family: operations pause until renewal, and age escalation brings
        // it to Action immédiate if nobody acts.
        KIND_PENDING_RECEIPT, KIND_EXPIRED, KIND_LICENSE, KIND_LATE_ORDER, KIND_AUTH_FAILURES, KIND_CASH_VARIANCE -> AlertLevel.HANDLE
        // Money owed by customers and isolated stock are watched, then
        // escalated by age if nobody acts.
        KIND_QUARANTINE, KIND_RECEIVABLES -> AlertLevel.WATCH
        else -> AlertLevel.WATCH
    }

    /**
     * Allowed status transitions. Reading is not a transition and never
     * appears here. DONE -> IN_PROGRESS is refused on purpose: a treated
     * alert is either reopened (DONE -> ACTIVE) or left alone.
     */
    fun canTransition(from: AlertStatus, to: AlertStatus): Boolean = when (from) {
        AlertStatus.ACTIVE -> to == AlertStatus.IN_PROGRESS || to == AlertStatus.DONE
        AlertStatus.IN_PROGRESS -> to == AlertStatus.DONE || to == AlertStatus.ACTIVE
        AlertStatus.DONE -> to == AlertStatus.ACTIVE
    }

    /**
     * Effective level of an alert: its base level, escalated by age while it
     * is not treated (addendum A: an untreated alert may rise in priority
     * with age). A treated alert never escalates.
     */
    fun effectiveLevel(kind: String, status: AlertStatus, firstSeenMs: Long, nowMs: Long): AlertLevel {
        val base = baseLevel(kind)
        if (status == AlertStatus.DONE) return base
        val age = nowMs - firstSeenMs
        val steps = when {
            age >= ESCALATION_SECOND_MS -> 2
            age >= ESCALATION_FIRST_MS -> 1
            else -> 0
        }
        val rank = (base.rank - steps).coerceAtLeast(AlertLevel.IMMEDIATE.rank)
        return AlertLevel.values().first { it.rank == rank }
    }

    /**
     * Episode reconciliation: given the stored status/signature of an alert
     * key (null when the key has no registry row) and the signature of the
     * situation as computed now, the status the alert carries for this
     * computation. A treated alert whose episode signature changed starts a
     * new episode and becomes ACTIVE again; every other status is preserved.
     */
    fun resolveEpisode(storedStatus: AlertStatus?, storedSignature: String?, signature: String): AlertStatus {
        if (storedStatus == null) return AlertStatus.ACTIVE
        if (storedStatus == AlertStatus.DONE && storedSignature != signature) return AlertStatus.ACTIVE
        return storedStatus
    }

    /** Stable registry key of a per-supply alert (e.g. a reception to decide). */
    fun pendingKey(supplyId: String): String = "pending-$supplyId"

    /** Stable registry key of a late purchase order alert (VF-3). */
    fun lateOrderKey(orderId: String): String = "late-order-$orderId"
}
