package cm.multicommerce.client
import org.junit.Assert.*
import org.junit.Test

/**
 * The phone drawer must never open empty (owner's defect report): sections
 * are built from the R1 arborescence, filtered by rights, with a full
 * unfiltered fallback when the filtering would leave nothing at all.
 */
class DrawerSectionsTest {
    private fun pages(rights: Set<String>): List<Int> =
        visibleDrawerSections(rights).flatMap { it.second }.map { it.page }

    @Test fun ownerSeesEveryDestinationInOrder() {
        assertEquals(listOf(0,1,16,2,3,8,17,6,4,15,9,7,5,13,14,10),
            pages(AccessPolicy.roles.getValue("OWNER")))
    }

    @Test fun drawerNeverOpensEmptyEvenWithoutRights() {
        // Even with no rights at all, the always-allowed destinations remain;
        // and if filtering ever yielded zero sections, visibleDrawerSections
        // falls back to the full unfiltered arborescence (never a blank drawer).
        val sections=visibleDrawerSections(emptySet())
        assertTrue(sections.isNotEmpty())
        assertEquals(listOf(0,13,14,10),pages(emptySet()))
    }

    @Test fun employeeSeesOnlyWhatThePolicyAllows() {
        // EMPLOYEE holds stock.read only: Accueil (always), Stock, À traiter,
        // plus the always-allowed Mon commerce destinations.
        assertEquals(listOf(0,2,9,13,14,10),pages(AccessPolicy.roles.getValue("EMPLOYEE")))
    }
}
