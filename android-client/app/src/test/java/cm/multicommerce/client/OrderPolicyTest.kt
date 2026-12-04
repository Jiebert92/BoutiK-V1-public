package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** VF-3 : logique pure du cycle de vie des commandes suivies (§20.1). */
class OrderPolicyTest {
    @Test fun forwardPathIsAllowed() {
        assertTrue(OrderPolicy.canTransition(OrderPolicy.ORDERED,OrderPolicy.CONFIRMED))
        assertTrue(OrderPolicy.canTransition(OrderPolicy.CONFIRMED,OrderPolicy.SHIPPED))
        assertTrue(OrderPolicy.canTransition(OrderPolicy.SHIPPED,OrderPolicy.IN_TRANSIT))
        assertTrue(OrderPolicy.canTransition(OrderPolicy.IN_TRANSIT,OrderPolicy.CLOSED))
    }
    @Test fun skipsAndCancellationAreAllowedWhereExpected() {
        assertTrue(OrderPolicy.canTransition(OrderPolicy.ORDERED,OrderPolicy.IN_TRANSIT))
        assertTrue(OrderPolicy.canTransition(OrderPolicy.ORDERED,OrderPolicy.CANCELLED))
        assertTrue(OrderPolicy.canTransition(OrderPolicy.CONFIRMED,OrderPolicy.CANCELLED))
    }
    @Test fun backwardsAndTerminalTransitionsAreRefused() {
        assertFalse(OrderPolicy.canTransition(OrderPolicy.SHIPPED,OrderPolicy.CONFIRMED))
        assertFalse(OrderPolicy.canTransition(OrderPolicy.SHIPPED,OrderPolicy.CANCELLED))
        assertFalse(OrderPolicy.canTransition(OrderPolicy.CLOSED,OrderPolicy.CONFIRMED))
        assertFalse(OrderPolicy.canTransition(OrderPolicy.CANCELLED,OrderPolicy.ORDERED))
        assertFalse(OrderPolicy.canTransition(OrderPolicy.ORDERED,OrderPolicy.ORDERED))
        assertFalse(OrderPolicy.canTransition("???",OrderPolicy.CONFIRMED))
    }
    @Test fun receptionStateIsDerivedFromLines() {
        assertEquals(OrderPolicy.RECEPTION_NONE,OrderPolicy.receptionState(listOf(1000L to 0L,2000L to 0L)))
        assertEquals(OrderPolicy.RECEPTION_PARTIAL,OrderPolicy.receptionState(listOf(1000L to 1000L,2000L to 0L)))
        assertEquals(OrderPolicy.RECEPTION_PARTIAL,OrderPolicy.receptionState(listOf(1000L to 500L)))
        assertEquals(OrderPolicy.RECEPTION_FULL,OrderPolicy.receptionState(listOf(1000L to 1000L,2000L to 2000L)))
        // Sur-réception tolérée par la mécanique existante : toujours « totale ».
        assertEquals(OrderPolicy.RECEPTION_FULL,OrderPolicy.receptionState(listOf(1000L to 1500L)))
        assertEquals(OrderPolicy.RECEPTION_NONE,OrderPolicy.receptionState(emptyList()))
    }
    @Test fun lateOnlyWhenActivePastExpectedAndNotFullyReceived() {
        val today=LocalDate.of(2026,11,22)
        val yesterday=today.minusDays(1)
        assertTrue(OrderPolicy.isLate(yesterday,today,OrderPolicy.ORDERED,OrderPolicy.RECEPTION_NONE))
        assertTrue(OrderPolicy.isLate(yesterday,today,OrderPolicy.IN_TRANSIT,OrderPolicy.RECEPTION_PARTIAL))
        assertFalse(OrderPolicy.isLate(yesterday,today,OrderPolicy.ORDERED,OrderPolicy.RECEPTION_FULL))
        assertFalse(OrderPolicy.isLate(yesterday,today,OrderPolicy.CLOSED,OrderPolicy.RECEPTION_PARTIAL))
        assertFalse(OrderPolicy.isLate(yesterday,today,OrderPolicy.CANCELLED,OrderPolicy.RECEPTION_NONE))
        assertFalse(OrderPolicy.isLate(today,today,OrderPolicy.ORDERED,OrderPolicy.RECEPTION_NONE))
        assertFalse(OrderPolicy.isLate(null,today,OrderPolicy.ORDERED,OrderPolicy.RECEPTION_NONE))
    }
    @Test fun suggestedPriceIncludesFees() {
        // (10 000 achat + 500 frais) ÷ 10 acceptées = 1 050 l'unité.
        assertEquals(1050.0,OrderPolicy.suggestedUnitPrice(10000,500,10000,10000) ?: -1.0,0.0001)
        // Sans frais : comportement historique.
        assertEquals(1000.0,OrderPolicy.suggestedUnitPrice(10000,0,10000,10000) ?: -1.0,0.0001)
        // Rien d'accepté : repli sur la quantité commandée.
        assertEquals(525.0,OrderPolicy.suggestedUnitPrice(10000,500,0,20000) ?: -1.0,0.0001)
        // Division exacte, sans arrondi caché : 1 000 ÷ 3 unités.
        assertEquals(1000.0/3.0,OrderPolicy.suggestedUnitPrice(1000,0,3000,3000) ?: -1.0,0.0001)
    }
    @Test fun suggestedPriceIsNullWithoutBasis() {
        assertNull(OrderPolicy.suggestedUnitPrice(null,0,1000,1000))
        assertNull(OrderPolicy.suggestedUnitPrice(0,0,1000,1000))
        assertNull(OrderPolicy.suggestedUnitPrice(1000,0,0,0))
    }
    @Test fun labelsAreMerchantFrench() {
        assertEquals("Commandée",OrderPolicy.label(OrderPolicy.ORDERED))
        assertEquals("En transit",OrderPolicy.label(OrderPolicy.IN_TRANSIT))
        assertEquals("Réception complète",OrderPolicy.receptionLabel(OrderPolicy.RECEPTION_FULL))
        assertEquals("late-order-abc",AlertPolicy.lateOrderKey("abc"))
        assertEquals("LATE_ORDER",AlertPolicy.KIND_LATE_ORDER)
    }
}
