package cm.multicommerce.client

import org.junit.Assert.*
import org.junit.Test

/**
 * MOD-001/MOD-002 pure logic: the Expert capability catalogue, the effective
 * visibility (rights ∩ mode/carved), and the carved-selection encoding.
 * The lock never changes visibility — it only freezes changes.
 */
class ModePolicyTest {
    private val owner = AccessPolicy.roles.getValue("OWNER")
    private val standard = ModePolicy.StoreModeConfig()
    private val expert = ModePolicy.StoreModeConfig(mode = ModePolicy.DisplayMode.EXPERT)

    @Test fun catalogueIsCompleteAndUnique() {
        assertEquals(10, ModePolicy.capabilities.size)
        assertEquals(ModePolicy.capabilities.size, ModePolicy.capabilityIds.size)
        ModePolicy.capabilities.forEach {
            assertTrue(it.label.isNotBlank())
            assertTrue(it.note.isNotBlank())
        }
    }

    @Test fun standardHidesEveryExpertCapability() {
        ModePolicy.capabilityIds.forEach {
            assertFalse(it, ModePolicy.isExpertVisible(it, standard))
        }
    }

    @Test fun expertShowsEveryExpertCapability() {
        ModePolicy.capabilityIds.forEach {
            assertTrue(it, ModePolicy.isExpertVisible(it, expert))
        }
    }

    @Test fun carvedCapabilitiesStayVisibleInStandard() {
        val carved = standard.copy(carved = setOf(ModePolicy.HISTORY_AUDIT, ModePolicy.BACKUP_RESTORE))
        assertTrue(ModePolicy.isExpertVisible(ModePolicy.HISTORY_AUDIT, carved))
        assertTrue(ModePolicy.isExpertVisible(ModePolicy.BACKUP_RESTORE, carved))
        assertFalse(ModePolicy.isExpertVisible(ModePolicy.COST_VALUATION, carved))
    }

    @Test fun lockDoesNotChangeVisibility() {
        val lockedStandard = standard.copy(locked = true)
        val lockedExpert = expert.copy(locked = true)
        ModePolicy.capabilityIds.forEach {
            assertEquals(ModePolicy.isExpertVisible(it, standard), ModePolicy.isExpertVisible(it, lockedStandard))
            assertEquals(ModePolicy.isExpertVisible(it, expert), ModePolicy.isExpertVisible(it, lockedExpert))
        }
    }

    @Test fun unloadedConfigFiltersNothing() {
        ModePolicy.capabilityIds.forEach { assertTrue(ModePolicy.isExpertVisible(it, null)) }
        assertTrue(ModePolicy.pageVisible(5, owner, null))
    }

    @Test fun historyPageIsTheExpertDestination() {
        assertEquals(ModePolicy.HISTORY_AUDIT, ModePolicy.expertPageCapability(5))
        assertNull(ModePolicy.expertPageCapability(0))
        assertNull(ModePolicy.expertPageCapability(7))
        assertFalse(ModePolicy.pageVisible(5, owner, standard))
        assertTrue(ModePolicy.pageVisible(5, owner, expert))
        assertTrue(ModePolicy.pageVisible(5, owner, standard.copy(carved = setOf(ModePolicy.HISTORY_AUDIT))))
    }

    @Test fun rightsStillGateBeforeMode() {
        // EMPLOYEE has no audit.read: even in Expert mode the page stays closed.
        val employee = AccessPolicy.roles.getValue("EMPLOYEE")
        assertFalse(ModePolicy.pageVisible(5, employee, expert))
        // Daily destinations are untouched by the mode.
        assertTrue(ModePolicy.pageVisible(0, employee, standard))
        assertTrue(ModePolicy.pageVisible(2, employee, standard))
        assertTrue(ModePolicy.pageVisible(1, owner, standard))
    }

    @Test fun carvedEncodingRoundTripsInCatalogueOrder() {
        val selection = setOf(ModePolicy.HISTORY_AUDIT, ModePolicy.COST_VALUATION, ModePolicy.EXCHANGE_IMPORT)
        val encoded = ModePolicy.encodeCarved(selection)
        assertEquals("cost.valuation,exchange.import,history.audit", encoded)
        assertEquals(selection, ModePolicy.decodeCarved(encoded))
        assertEquals(emptySet<String>(), ModePolicy.decodeCarved(""))
        assertEquals(emptySet<String>(), ModePolicy.decodeCarved(null))
        // Unknown ids are dropped on decode, never smuggled into the config.
        assertEquals(setOf(ModePolicy.COST_VALUATION), ModePolicy.decodeCarved("cost.valuation,unknown.thing"))
    }

    @Test fun carvedValidationRejectsUnknownCapabilities() {
        ModePolicy.validateCarved(setOf(ModePolicy.COST_VALUATION))
        try {
            ModePolicy.validateCarved(setOf("unknown.thing"))
            fail("unknown capability must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertEquals("MODE_CAPABILITY_UNKNOWN", expected.message)
        }
    }

    @Test fun modeParsingRejectsUnknownModes() {
        assertEquals(ModePolicy.DisplayMode.EXPERT, ModePolicy.parseMode("EXPERT"))
        try {
            ModePolicy.parseMode("TURBO")
            fail("unknown mode must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertEquals("MODE_INVALID", expected.message)
        }
    }
}
