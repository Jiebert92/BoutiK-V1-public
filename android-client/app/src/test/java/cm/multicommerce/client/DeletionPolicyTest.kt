package cm.multicommerce.client
import org.junit.Assert.*
import org.junit.Test
class DeletionPolicyTest {
 @Test fun draft_isDiscardedWithoutHeavyWarning(){ val d=DeletionPolicy.decide("la variante",LifecycleState.DRAFT);assertEquals(DeletionMode.DISCARD,d.mode);assertFalse(d.requiresReason) }
 @Test fun history_isArchivedAndReasoned(){ val d=DeletionPolicy.decide("le produit",LifecycleState.HISTORICAL,DependencySummary(movements=1));assertEquals(DeletionMode.ARCHIVE,d.mode);assertEquals(DeletionRisk.HIGH,d.risk);assertTrue(d.requiresReason);assertTrue(d.restorable) }
 @Test fun activeCritical_isBlocked(){ val d=DeletionPolicy.decide("la table",LifecycleState.ACTIVE_CRITICAL,DependencySummary(activeLinks=1));assertEquals(DeletionMode.BLOCKED,d.mode) }
}
