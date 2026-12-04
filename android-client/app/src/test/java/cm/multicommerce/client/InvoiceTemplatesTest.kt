package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * VF-6 — logique pure de composition des factures : sélection du
 * modèle, omission des champs absents du profil de boutique, initiales
 * de l'emblème, construction des lignes de totaux et rendu texte.
 */
class InvoiceTemplatesTest {

    private val fullShop = InvoiceShop(
        name = "Canopée Mode", code = "CAN", company = "Canopée SARL", sector = 2,
        address = "Rue Joffre", city = "Douala", phone = "+237 690 00 00 00"
    )
    private val bareShop = InvoiceShop(name = "Kiosque Awa", code = "KAW", company = "", sector = 4)

    // ---------- Sélection du modèle ----------

    @Test fun fromNameKnownValues() {
        assertEquals(InvoiceTemplate.CLASSIQUE, InvoiceTemplate.fromName("CLASSIQUE"))
        assertEquals(InvoiceTemplate.COLOREE, InvoiceTemplate.fromName("COLOREE"))
        assertEquals(InvoiceTemplate.TICKET, InvoiceTemplate.fromName("TICKET"))
    }

    @Test fun fromNameFallsBackToClassique() {
        assertEquals(InvoiceTemplate.CLASSIQUE, InvoiceTemplate.fromName(null))
        assertEquals(InvoiceTemplate.CLASSIQUE, InvoiceTemplate.fromName(""))
        assertEquals(InvoiceTemplate.CLASSIQUE, InvoiceTemplate.fromName("INCONNU"))
    }

    // ---------- Profil de boutique : omission des champs absents ----------

    @Test fun addressLineJoinsAndOmits() {
        assertEquals("Rue Joffre, Douala", fullShop.addressLine())
        assertEquals("", bareShop.addressLine())
        assertEquals("Douala", fullShop.copy(address = "").addressLine())
        assertEquals("Rue Joffre", fullShop.copy(city = "").addressLine())
    }

    @Test fun contactLineOmitsMissingParts() {
        assertEquals("Rue Joffre, Douala • +237 690 00 00 00", fullShop.contactLine())
        assertEquals("", bareShop.contactLine())
        assertEquals("+237 690 00 00 00", fullShop.copy(address = "", city = "").contactLine())
        assertEquals("Rue Joffre, Douala", fullShop.copy(phone = "").contactLine())
    }

    @Test fun initialsForEmblemFallback() {
        assertEquals("CM", fullShop.initials())
        assertEquals("KA", bareShop.initials())
        assertEquals("KI", bareShop.copy(name = "Kiosque").initials())
        assertEquals("", bareShop.copy(name = "  ").initials())
    }

    // ---------- Composition : totaux et lignes de paiement ----------

    private fun line(name: String, price: Long, amount: Long, catalog: Long, negotiated: Boolean = false) =
        InvoiceDocument.RawLine(name, "1", "pièce", price, amount, catalog, negotiated)

    @Test fun buildWithoutAdjustmentShowsOnlyTotalPaidDue() {
        val doc = InvoiceDocument.build(
            "FAC-CAN-0001", "22-11-2026", "22 novembre 2026", fullShop, "Awa",
            listOf(line("Robe", 10_000, 10_000, 10_000)),
            total = 10_000, paid = 4_000, advanceApplied = 0, due = 6_000
        )
        assertEquals(10_000L, doc.catalogTotal)
        assertEquals(0L, doc.adjustment)
        assertFalse(doc.settled)
        assertEquals(
            listOf(InvoiceRowKind.TOTAL, InvoiceRowKind.PAID, InvoiceRowKind.DUE),
            doc.paymentRows().map { it.kind }
        )
    }

    @Test fun buildWithNegotiationShowsSubtotalAndAdjustmentFirst() {
        val doc = InvoiceDocument.build(
            "FAC-CAN-0002", "22-11-2026", "22 novembre 2026", fullShop, null,
            listOf(line("Robe", 9_000, 9_000, 10_000, negotiated = true)),
            total = 9_000, paid = 9_000, advanceApplied = 2_000, due = 0
        )
        assertEquals(-1_000L, doc.adjustment)
        assertTrue(doc.settled)
        assertTrue(doc.lines.single().negotiated)
        assertEquals(
            listOf(
                InvoiceRowKind.SUBTOTAL, InvoiceRowKind.ADJUSTMENT,
                InvoiceRowKind.TOTAL, InvoiceRowKind.PAID, InvoiceRowKind.ADVANCE
            ),
            doc.paymentRows().map { it.kind }
        )
        // Soldée : aucune ligne « Reste à payer ».
        assertTrue(doc.paymentRows().none { it.kind == InvoiceRowKind.DUE })
    }

    @Test fun buildNormalizesBlankCustomerAndSeller() {
        val doc = InvoiceDocument.build(
            "FAC-CAN-0003", "22-11-2026", "22 novembre 2026", bareShop, "   ",
            emptyList(), total = 0, paid = 0, advanceApplied = 0, due = 0, sellerName = " "
        )
        assertNull(doc.customerName)
        assertNull(doc.sellerName)
    }

    // ---------- Rendu texte ----------

    /** Le séparateur de milliers français varie selon le JDK : on normalise avant de comparer. */
    private fun normalizeSpaces(text: String): String =
        text.replace(' ', ' ').replace(' ', ' ')

    @Test fun plainTextCarriesShopIdentityAndLegalMention() {
        val text = normalizeSpaces(InvoiceDocument.plainText(InvoiceDocument.sample(fullShop)))
        assertTrue(text.contains("Canopée Mode"))
        assertTrue(text.contains("Rue Joffre, Douala • +237 690 00 00 00"))
        assertTrue(text.contains("FAC-CAN-EXEMPLE"))
        assertTrue(text.contains("Facture interne non fiscale"))
        assertTrue(text.contains("Total : 28 500 FCFA"))
    }

    @Test fun plainTextOmitsContactLineWhenProfileIsBare() {
        val text = InvoiceDocument.plainText(InvoiceDocument.sample(bareShop))
        assertTrue(text.contains("Kiosque Awa"))
        assertFalse(text.contains("•"))
        assertTrue(text.contains("FAC-KAW-EXEMPLE"))
    }

    @Test fun sampleTotalsAreCoherent() {
        val doc = InvoiceDocument.sample(fullShop)
        assertEquals(28_500L, doc.total)
        assertEquals(28_500L, doc.catalogTotal)
        assertEquals(0L, doc.due)
        assertTrue(doc.settled)
        assertEquals(3, doc.lines.size)
    }

    @Test fun moneyNumberGroupsWithoutCurrency() {
        val grouped = moneyNumber(66_500)
        assertEquals("66500", grouped.filter { it.isDigit() })
        assertEquals(6, grouped.length) // « 66 » + séparateur + « 500 »
        assertFalse(grouped.contains("FCFA"))
        assertEquals("0", moneyNumber(0))
    }
}
