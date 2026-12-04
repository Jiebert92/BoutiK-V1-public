package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * VF-8 (Master §9-01/03) : l'éditeur de profils regroupe les droits par les
 * onze familles du cahier des charges. Ces tests verrouillent le contrat :
 * chaque droit existant appartient à exactement un groupe, les familles
 * portent les noms exacts du Master, les droits sensibles sont un
 * sous-ensemble des droits, et chaque droit a un libellé français (les
 * trois qui manquaient — alerts.manage, dashboard.global, mode.manage —
 * ne doivent plus jamais s'afficher en code brut).
 */
class PermissionGroupsTest {
    @Test fun elevenFamiliesCarryTheMasterNamesInOrder() {
        assertEquals(listOf("Vente & Caisse", "Produits & Catalogue", "Stock & Inventaire",
            "Achats & Approvisionnement", "Fournisseurs", "Clients", "Charges & Dépenses",
            "Transferts", "Incidents & Contrôle", "Finance & Analyses", "Administration"),
            PermissionGroups.groups.map { it.first })
    }

    @Test fun everyPermissionBelongsToExactlyOneGroup() {
        val grouped = PermissionGroups.groups.flatMap { it.second }
        assertEquals(AccessPolicy.permissions, grouped.toSet())
        assertEquals("Un droit ne doit apparaître que dans un seul groupe",
            grouped.size, grouped.toSet().size)
        AccessPolicy.permissions.forEach { p ->
            assertTrue("Groupe manquant pour $p", PermissionGroups.groupOf(p) != null)
        }
    }

    @Test fun sensitiveRightsAreRealPermissions() {
        assertTrue(PermissionGroups.sensitive.isNotEmpty())
        assertTrue(AccessPolicy.permissions.containsAll(PermissionGroups.sensitive))
        // §9 : marges, méthodes de calcul, dépassement de crédit, journal complet.
        assertTrue(PermissionGroups.sensitive.containsAll(
            setOf("cost.read", "cost.publish", "credit.allow", "credit.approve", "audit.read")))
    }

    @Test fun everyPermissionHasAFrenchLabel() {
        AccessPolicy.permissions.forEach { p ->
            assertTrue("Libellé manquant pour $p", permissionLabel(p) != p)
        }
        assertEquals("Traiter les alertes et le pilotage", permissionLabel("alerts.manage"))
        assertEquals("Voir le tableau de bord de tous les magasins", permissionLabel("dashboard.global"))
        assertEquals("Gérer les modes Standard / Expert", permissionLabel("mode.manage"))
    }
}
