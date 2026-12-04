package cm.multicommerce.client
import org.junit.Assert.*
import org.junit.Test

/**
 * VF-4 (USR-001.4/5) : les socles semés suivent le cahier — Gérant §8.2
 * (transferts, charges, fournisseurs, incidents), Vendeur §8.3 (retours).
 * Ces rôles sont des instantanés en base : le réalignement vaut pour les
 * installations neuves et les ré-enregistrements de rôles.
 */
class AccessRolesTest {
 private val manager=AccessPolicy.roles.getValue("MANAGER")
 private val seller=AccessPolicy.roles.getValue("SELLER")
 @Test fun managerRunsTransfersChargesSuppliersAndIncidents() {
   listOf("stock.transfer.send","stock.transfer.receive","cost.read","cost.write","supplier.accounts","stock.risk.decide").forEach {assertTrue(it,manager.contains(it))}
 }
 @Test fun managerKeepsOperations() {
   listOf("buy.write","receive.validate","catalog.write","stock.count","cash.close","alerts.manage").forEach {assertTrue(it,manager.contains(it))}
 }
 @Test fun managerStaysOutOfOwnerOnlyLevers() {
   listOf("audit.read","credit.allow","credit.approve","cost.publish","cost.company.write","dashboard.global","mode.manage").forEach {assertFalse(it,manager.contains(it))}
 }
 @Test fun sellerTakesReturnsAndRefundsAtTheCounter() {
   assertTrue(seller.contains("sale.return"));assertTrue(seller.contains("sale.refund"))
 }
 @Test fun sellerNeverSeesCostsOrMargins() {
   listOf("cost.read","cost.write","supplier.accounts","buy.write").forEach {assertFalse(it,seller.contains(it))}
 }
 @Test fun ownerKeepsEverything(){assertEquals(AccessPolicy.permissions,AccessPolicy.roles.getValue("OWNER"))}
}
