package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** VF-2 : logique pure des champs de date (JJ-MM-AAAA + calendrier) et d'argent (milliers groupés). */
class EntryRulesTest {

    // ---------- Dates : lecture JJ-MM-AAAA ----------
    @Test fun parsesDayMonthYear() {
        assertEquals(LocalDate.of(2026, 10, 18), DateEntry.parse("18-10-2026"))
    }
    @Test fun parsesSlashSeparator() {
        assertEquals(LocalDate.of(2026, 10, 18), DateEntry.parse("18/10/2026"))
    }
    @Test fun parsesSingleDigitsAndSpaces() {
        assertEquals(LocalDate.of(2027, 1, 5), DateEntry.parse(" 5-1-2027 "))
    }
    @Test fun toleratesIsoInput() {
        assertEquals(LocalDate.of(2026, 10, 18), DateEntry.parse("2026-10-18"))
    }
    @Test fun rejectsImpossibleDates() {
        assertNull(DateEntry.parse("31-02-2026"))
        assertNull(DateEntry.parse("18-13-2026"))
        assertNull(DateEntry.parse("00-10-2026"))
        assertNull(DateEntry.parse("32-01-2026"))
    }
    @Test fun rejectsUnreadableText() {
        assertNull(DateEntry.parse(""))
        assertNull(DateEntry.parse("demain"))
        assertNull(DateEntry.parse("18-10"))
        assertNull(DateEntry.parse("18/10/2026/extra"))
        assertNull(DateEntry.parse("18.10.26.5"))
    }
    @Test fun leapDayIsReal() {
        assertEquals(LocalDate.of(2028, 2, 29), DateEntry.parse("29-02-2028"))
        assertNull(DateEntry.parse("29-02-2026"))
    }

    // ---------- Dates : écriture et allers-retours ----------
    @Test fun toIsoConverts() {
        assertEquals("2026-10-18", DateEntry.toIso("18-10-2026"))
        assertEquals("2026-10-18", DateEntry.toIso("18/10/2026"))
        assertNull(DateEntry.toIso("pas une date"))
    }
    @Test fun formatFrPads() {
        assertEquals("05-01-2027", DateEntry.formatFr(LocalDate.of(2027, 1, 5)))
        assertEquals("18-10-2026", DateEntry.formatFr(LocalDate.of(2026, 10, 18)))
    }
    @Test fun formatFrLongNamesMonth() {
        assertEquals("18 octobre 2026", DateEntry.formatFrLong(LocalDate.of(2026, 10, 18)))
    }
    @Test fun roundTripIsoFrIso() {
        val iso = "2026-10-18"
        assertEquals(iso, DateEntry.toIso(DateEntry.displayText(iso)))
        assertEquals("18-10-2026", DateEntry.displayText(iso))
    }
    @Test fun displayTextKeepsFreeText() {
        assertEquals("", DateEntry.displayText(""))
        assertEquals("bientôt", DateEntry.displayText("bientôt"))
    }
    @Test fun hintOnlyForUnreadableText() {
        assertNull(DateEntry.hint(""))
        assertNull(DateEntry.hint("18-10-2026"))
        assertTrue(DateEntry.hint("demain")!!.contains("18-10-2026"))
    }

    // ---------- Argent : normalisation ----------
    @Test fun normalizeKeepsDigitsOnly() {
        assertEquals("150000", MoneyEntry.normalize("150 000"))
        assertEquals("150000", MoneyEntry.normalize("150000"))
        assertEquals("", MoneyEntry.normalize(""))
        assertEquals("", MoneyEntry.normalize("FCFA"))
    }
    @Test fun normalizeDropsLeadingZeros() {
        assertEquals("7", MoneyEntry.normalize("007"))
        assertEquals("0", MoneyEntry.normalize("000"))
        assertEquals("0", MoneyEntry.normalize("0"))
    }
    @Test fun normalizeNegativeOnlyWhenAllowed() {
        assertEquals("5000", MoneyEntry.normalize("-5000"))
        assertEquals("-5000", MoneyEntry.normalize("-5000", allowNegative = true))
        assertEquals("-5000", MoneyEntry.normalize("- 5 000", allowNegative = true))
    }

    // ---------- Argent : formatage groupé ----------
    @Test fun formatGroupsThousands() {
        assertEquals("0", MoneyEntry.format("0"))
        assertEquals("999", MoneyEntry.format("999"))
        val grouped = MoneyEntry.format("150000")
        assertEquals("150000", grouped.filter { it.isDigit() })
        assertEquals(7, grouped.length) // 6 chiffres + 1 séparateur
        assertTrue(grouped.indexOfFirst { !it.isDigit() } == 3)
    }
    @Test fun formatKeepsSign() {
        val grouped = MoneyEntry.format("-150000")
        assertTrue(grouped.startsWith("-"))
        assertEquals("150000", grouped.filter { it.isDigit() })
    }
    @Test fun formatParseRoundTrip() {
        listOf(0L, 1L, 42L, 999L, 1000L, 150000L, 1234567L, 1000000000000L).forEach { value ->
            assertEquals(value, MoneyEntry.parse(MoneyEntry.format(value.toString())))
        }
    }
    @Test fun parseToleratesSeparators() {
        assertEquals(150000L, MoneyEntry.parse("150 000"))
        assertEquals(150000L, MoneyEntry.parse(MoneyEntry.format("150000")))
        assertNull(MoneyEntry.parse(""))
        assertNull(MoneyEntry.parse("aucun chiffre"))
    }

    // ---------- Argent : frappe partielle et suppression ----------
    @Test fun partialTypingStaysCoherent() {
        // L'utilisateur tape chiffre par chiffre : chaque état intermédiaire se reformate sans perte.
        var raw = ""
        listOf("1", "15", "150", "1500", "15000", "150000").forEach { expected ->
            raw = MoneyEntry.normalize(raw + expected.last())
            assertEquals(expected, raw)
            assertEquals(expected, MoneyEntry.format(raw).filter { it.isDigit() })
        }
        // Suppression du dernier chiffre.
        raw = MoneyEntry.normalize(raw.dropLast(1))
        assertEquals("15000", raw)
        // Coller un montant déjà formaté.
        assertEquals("250000", MoneyEntry.normalize(MoneyEntry.format("250000")))
    }

    // ---------- Argent : correspondance des positions du curseur ----------
    @Test fun offsetMappingRoundTrips() {
        listOf("0", "999", "150000", "1234567", "-5000").forEach { raw ->
            for (offset in 0..raw.length) {
                val transformed = MoneyEntry.transformedOffset(raw, offset)
                assertEquals("raw=$raw offset=$offset", offset, MoneyEntry.originalOffset(raw, transformed))
            }
            val formatted = MoneyEntry.format(raw)
            for (tOffset in 0..formatted.length) {
                val original = MoneyEntry.originalOffset(raw, tOffset)
                assertTrue(original in 0..raw.length)
            }
        }
    }
    @Test fun offsetMappingSkipsSeparator() {
        val raw = "150000"
        assertEquals(3, MoneyEntry.transformedOffset(raw, 3))
        assertEquals(5, MoneyEntry.transformedOffset(raw, 4)) // après le séparateur
        assertEquals(4, MoneyEntry.originalOffset(raw, 5))
        assertEquals(3, MoneyEntry.originalOffset(raw, 3))
    }
}
