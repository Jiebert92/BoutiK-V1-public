package cm.multicommerce.client

import org.junit.Assert.*
import org.junit.Test

/**
 * ALT-001 lifecycle policy: levels, transitions and episode reconciliation
 * are pure decisions (AlertPolicy) — they are pinned here on the JVM.
 */
class AlertPolicyTest {
    private val hour = 3_600_000L

    @Test fun everyKnownKindHasItsBaseLevel() {
        assertEquals(AlertLevel.IMMEDIATE, AlertPolicy.baseLevel(AlertPolicy.KIND_CASH_CLOSED))
        assertEquals(AlertLevel.HANDLE, AlertPolicy.baseLevel(AlertPolicy.KIND_PENDING_RECEIPT))
        assertEquals(AlertLevel.HANDLE, AlertPolicy.baseLevel(AlertPolicy.KIND_EXPIRED))
        assertEquals(AlertLevel.WATCH, AlertPolicy.baseLevel(AlertPolicy.KIND_QUARANTINE))
        assertEquals(AlertLevel.WATCH, AlertPolicy.baseLevel(AlertPolicy.KIND_RECEIVABLES))
    }

    @Test fun readingIsNotATransition() {
        // The full allowed matrix: exactly five transitions, nothing else.
        val allowed = setOf(
            AlertStatus.ACTIVE to AlertStatus.IN_PROGRESS,
            AlertStatus.ACTIVE to AlertStatus.DONE,
            AlertStatus.IN_PROGRESS to AlertStatus.DONE,
            AlertStatus.IN_PROGRESS to AlertStatus.ACTIVE,
            AlertStatus.DONE to AlertStatus.ACTIVE)
        for (from in AlertStatus.values()) for (to in AlertStatus.values()) {
            assertEquals("transition $from -> $to", (from to to) in allowed, AlertPolicy.canTransition(from, to))
        }
    }

    @Test fun freshAlertsKeepTheirBaseLevel() {
        val now = 100 * hour
        assertEquals(AlertLevel.HANDLE, AlertPolicy.effectiveLevel(AlertPolicy.KIND_PENDING_RECEIPT, AlertStatus.ACTIVE, now, now))
        assertEquals(AlertLevel.WATCH, AlertPolicy.effectiveLevel(AlertPolicy.KIND_RECEIVABLES, AlertStatus.IN_PROGRESS, now, now + 47 * hour))
    }

    @Test fun untreatedAlertsEscalateWithAge() {
        val t0 = 0L
        // 48 h untreated: one step up.
        assertEquals(AlertLevel.IMMEDIATE, AlertPolicy.effectiveLevel(AlertPolicy.KIND_PENDING_RECEIPT, AlertStatus.ACTIVE, t0, t0 + 48 * hour))
        assertEquals(AlertLevel.HANDLE, AlertPolicy.effectiveLevel(AlertPolicy.KIND_QUARANTINE, AlertStatus.IN_PROGRESS, t0, t0 + 48 * hour))
        // 7 days untreated: two steps up, capped at Action immédiate.
        assertEquals(AlertLevel.IMMEDIATE, AlertPolicy.effectiveLevel(AlertPolicy.KIND_QUARANTINE, AlertStatus.ACTIVE, t0, t0 + 7 * 24 * hour))
        assertEquals(AlertLevel.IMMEDIATE, AlertPolicy.effectiveLevel(AlertPolicy.KIND_CASH_CLOSED, AlertStatus.ACTIVE, t0, t0 + 30 * 24 * hour))
    }

    @Test fun treatedAlertsNeverEscalate() {
        assertEquals(AlertLevel.WATCH, AlertPolicy.effectiveLevel(AlertPolicy.KIND_RECEIVABLES, AlertStatus.DONE, 0L, 365 * 24 * hour))
        assertEquals(AlertLevel.HANDLE, AlertPolicy.effectiveLevel(AlertPolicy.KIND_EXPIRED, AlertStatus.DONE, 0L, 365 * 24 * hour))
    }

    @Test fun newEpisodeStartsActive() {
        assertEquals(AlertStatus.ACTIVE, AlertPolicy.resolveEpisode(null, null, "5000"))
    }

    @Test fun treatedStaysTreatedWhileTheSameEpisodeContinues() {
        assertEquals(AlertStatus.DONE, AlertPolicy.resolveEpisode(AlertStatus.DONE, "5000", "5000"))
    }

    @Test fun treatedReopensWhenTheEpisodeChanges() {
        // Same alert key, new situation (another pending quantity): new episode.
        assertEquals(AlertStatus.ACTIVE, AlertPolicy.resolveEpisode(AlertStatus.DONE, "5000", "3000"))
    }

    @Test fun openStatusesSurviveSignatureChanges() {
        assertEquals(AlertStatus.ACTIVE, AlertPolicy.resolveEpisode(AlertStatus.ACTIVE, "5000", "3000"))
        assertEquals(AlertStatus.IN_PROGRESS, AlertPolicy.resolveEpisode(AlertStatus.IN_PROGRESS, "5000", "8000"))
    }

    @Test fun pendingKeysAreStablePerSupply() {
        assertEquals("pending-supply-1", AlertPolicy.pendingKey("supply-1"))
    }
}
