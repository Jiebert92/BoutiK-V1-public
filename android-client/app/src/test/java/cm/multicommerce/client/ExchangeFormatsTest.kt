package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangeFormatsTest {
    private val units = CatalogPresets.units

    // ---------- CSV ----------
    @Test fun csvRoundTripWithQuotesAndSemicolons() {
        val rows = listOf(
            listOf("nom", "categorie", "unite", "prix"),
            listOf("Riz; parfumé", "Épicerie \"fine\"", "kg", "1500"),
            listOf("Huile", "", "litre", ""))
        val text = CsvCodec.write(rows)
        assertEquals(rows, CsvCodec.parse(text))
    }

    @Test fun csvParsesCommaDelimiterBomAndCrLf() {
        val text = "\uFEFFnom,unite,prix\r\nSucre,kg,900\r\n"
        val rows = CsvCodec.parse(text)
        assertEquals(listOf("nom", "unite", "prix"), rows[0])
        assertEquals(listOf("Sucre", "kg", "900"), rows[1])
    }

    @Test fun csvWriteQuotesOnlyWhenNeeded() {
        assertEquals("a;b\r\n", CsvCodec.write(listOf(listOf("a", "b"))))
        assertEquals("\"a;b\";c\r\n", CsvCodec.write(listOf(listOf("a;b", "c"))))
    }

    // ---------- Références (ORG-002) ----------
    @Test fun invoiceReferenceCarriesStoreCodeAndShortSuffix() {
        val saleId = "123e4567-e89b-12d3-a456-426614174000"
        assertEquals("FAC-DKR-123E4567", ReferenceNumbers.invoice("DKR", saleId))
        assertEquals("REG-DKR-123E4567", ReferenceNumbers.receipt("DKR", saleId))
    }

    @Test fun invoiceReferenceFallsBackToLegacyFormatWithoutCode() {
        val saleId = "123e4567-e89b-12d3-a456-426614174000"
        assertEquals("FAC-" + saleId.uppercase(), ReferenceNumbers.invoice(null, saleId))
    }

    // ---------- Références séquentielles (VF-8, Master §6) ----------
    @Test fun sequentialReferencesFollowMasterFormats() {
        // Les exemples mêmes du Master §6 : CODE3-TYPE-année-séquence à 6 chiffres.
        assertEquals("AKW-CMD-2026-000001", ReferenceNumbers.sequential("AKW", "CMD", 2026, 1))
        assertEquals("AKW-LOT-2026-000001", ReferenceNumbers.sequential("AKW", "LOT", 2026, 1))
        assertEquals("AKW-REC-2026-000001", ReferenceNumbers.sequential("AKW", "REC", 2026, 1))
        assertEquals("AKW-RTF-2026-000001", ReferenceNumbers.sequential("AKW", "RTF", 2026, 1))
        assertEquals("AKW-BST-TRF-2026-000042", ReferenceNumbers.transfer("AKW", "BST", 2026, 42))
    }

    @Test fun sequentialReferencesPadAndDegradeWithoutCodes() {
        assertEquals("DLA-CMD-2026-000007", ReferenceNumbers.sequential("DLA", "CMD", 2026, 7))
        assertEquals("CMD-2026-000007", ReferenceNumbers.sequential(null, "CMD", 2026, 7))
        assertEquals("AKW-TRF-2026-000042", ReferenceNumbers.transfer("AKW", null, 2026, 42))
        assertEquals("TRF-2026-000042", ReferenceNumbers.transfer(null, null, 2026, 42))
        // Au-delà de 6 chiffres, la séquence grandit sans troncature.
        assertEquals("AKW-CMD-2026-1234567", ReferenceNumbers.sequential("AKW", "CMD", 2026, 1234567))
    }

    // ---------- Prix ----------
    @Test fun priceParsingToleratesSpacesAndCurrency() {
        assertEquals(1500L, ReferenceImport.parsePrice("1 500"))
        assertEquals(2500L, ReferenceImport.parsePrice("2500 FCFA"))
        assertNull(ReferenceImport.parsePrice(""))
        assertNull(ReferenceImport.parsePrice("   "))
    }

    // ---------- Plan produits ----------
    private fun productPlan(csv: String, products: List<ExistingProduct> = emptyList(),
                            categories: List<ExistingCategory> = emptyList()): ImportPlan =
        ReferenceImport.plan(ImportKind.PRODUCTS, CsvCodec.parse(csv), products, emptyList(), categories, units)

    @Test fun productPlanCreatesWithPresetUnitAndZeroPrice() {
        val plan = productPlan("nom;categorie;unite;prix\nRiz parfumé;;Kilogramme (kg);\n")
        val line = plan.lines.single()
        assertEquals(ImportAction.CREATE, line.action)
        assertEquals("kg", line.unit)
        assertEquals(0L, line.price) // prix vide à la création = « à fixer »
        assertEquals(1, plan.creates)
    }

    @Test fun productPlanUpdatesByNameKeepingPriceAndUnit() {
        val existing = listOf(ExistingProduct("fam-1", "Riz parfumé", "kg", 1500, null, false))
        val plan = productPlan("nom;categorie;unite;prix\nRIZ PARFUME;;kg;\n", existing)
        val line = plan.lines.single()
        assertEquals(ImportAction.UPDATE, line.action)
        assertEquals("fam-1", line.existingId)
        assertEquals(1500L, line.price) // prix vide sur mise à jour = conservé
    }

    @Test fun productPlanRejectsUnknownUnitCategoryDuplicateAndUnitChange() {
        val cats = listOf(ExistingCategory("c1", "Boissons", null, false))
        val existing = listOf(ExistingProduct("fam-1", "Jus", "litre", 800, null, false))
        val plan = productPlan(
            "nom;categorie;unite;prix\n" +
                "Eau;Boissons;carton;500\n" +          // unité hors préréglages
                "Vin;Alcools;litre;2000\n" +          // catégorie inconnue
                "Jus;Boissons;kg;900\n" +             // changement d'unité interdit
                "Jus;Boissons;litre;900\n",           // doublon dans le fichier
            existing, cats)
        assertEquals(4, plan.errors)
        assertTrue(plan.lines.all { it.action == ImportAction.ERROR })
        assertTrue(plan.lines[0].message!!.contains("Unité"))
        assertTrue(plan.lines[1].message!!.contains("Catégorie"))
        assertTrue(plan.lines[2].message!!.contains("ne change pas"))
        assertTrue(plan.lines[3].message!!.contains("déjà"))
    }

    @Test fun productPlanRejectsBadHeadersAndBadPrice() {
        val badHeader = productPlan("titre;truc\nX;Y\n")
        assertEquals(1, badHeader.errors)
        val badPrice = productPlan("nom;categorie;unite;prix\nRiz;;kg;douze\n")
        assertEquals(1, badPrice.errors)
        assertTrue(badPrice.lines.single().message!!.contains("Prix"))
    }

    // ---------- Plan fournisseurs ----------
    @Test fun supplierPlanMergesBlankCellsOnUpdate() {
        val existing = listOf(ExistingSupplier("s1", "ETS Ndiaye", "690000000", "Douala", null, false))
        val plan = ReferenceImport.plan(ImportKind.SUPPLIERS,
            CsvCodec.parse("nom;telephone;adresse;note\nETS Ndiaye;;Akwa;Client fidèle\nNouveau;;;"),
            emptyList(), existing, emptyList(), units)
        val update = plan.lines[0]
        assertEquals(ImportAction.UPDATE, update.action)
        assertEquals("690000000", update.phone)   // conservé
        assertEquals("Akwa", update.address)      // remplacé
        assertEquals("Client fidèle", update.note)
        assertEquals(ImportAction.CREATE, plan.lines[1].action)
        assertNull(plan.lines[1].phone)
    }

    // ---------- Plan catégories ----------
    @Test fun categoryPlanUsesParentCreatedEarlierInFile() {
        val plan = ReferenceImport.plan(ImportKind.CATEGORIES,
            CsvCodec.parse("nom;parent\nBoissons;\nJus;Boissons\nFantome;Inexistante\n"),
            emptyList(), emptyList(), emptyList(), units)
        assertEquals(ImportAction.CREATE, plan.lines[0].action)
        assertEquals(ImportAction.CREATE, plan.lines[1].action)
        assertEquals("Boissons", plan.lines[1].parentName)
        assertEquals(ImportAction.ERROR, plan.lines[2].action)
        assertTrue(plan.lines[2].message!!.contains("parente"))
    }

    @Test fun categoryPlanRejectsSelfParent() {
        val plan = ReferenceImport.plan(ImportKind.CATEGORIES,
            CsvCodec.parse("nom;parent\nBoucle;Boucle\n"), emptyList(), emptyList(), emptyList(), units)
        assertEquals(1, plan.errors)
    }

    // ---------- Aller-retour catalogue ----------
    @Test fun catalogExportReimportsAsUpdates() {
        val csv = ReferenceImport.catalogCsv(listOf(
            ReferenceImport.CatalogRow("Riz parfumé", "Épicerie", "kg", 1500),
            ReferenceImport.CatalogRow("Jus d'ananas", "", "litre", 800)))
        val existing = listOf(
            ExistingProduct("f1", "Riz parfumé", "kg", 1400, "c1", false),
            ExistingProduct("f2", "Jus d'ananas", "litre", 800, null, false))
        val cats = listOf(ExistingCategory("c1", "Épicerie", null, false))
        val plan = productPlan(csv, existing, cats)
        assertEquals(0, plan.errors)
        assertEquals(2, plan.updates)
        assertEquals(1500L, plan.lines[0].price)
    }

    // ---------- Rapport (EXP-002) ----------
    @Test fun reportCsvHasSynthesisAndDetail() {
        val data = ReportData("Boutique Démo", "DKR", "2026-11-01", "2026-11-21", "2026-11-21T10:00:00Z",
            12, 45000, listOf("CASH" to 30000L, "MOBILE_MONEY" to 15000L), 5000)
        val csv = ReportDocument.csv(data)
        assertTrue(csv.contains("Boutique Démo"))
        assertTrue(csv.contains("Nombre de ventes;12"))
        assertTrue(csv.contains("Espèces;30000"))
        assertTrue(csv.contains("Mobile Money;15000"))
        val lines = ReportDocument.lines(data)
        assertTrue(lines.any { it.startsWith("Total des ventes") && it.contains("45") })
        assertEquals("Espèces", ReportDocument.methodLabel("CASH"))
    }
}
