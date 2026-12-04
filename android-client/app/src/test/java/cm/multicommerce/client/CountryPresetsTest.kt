package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Modification n° 2 : pays pré-chargés, détection du défaut, monnaie de travail et règles d'indicatif téléphonique (logique pure). */
class CountryPresetsTest {

    // ---------- La liste pré-chargée ----------
    @Test fun cameroonIsPresentWithFcfaAnd237() {
        val cm = CountryPresets.byIso("CM")!!
        assertEquals("Cameroun", cm.name)
        assertEquals("+237", cm.dial)
        assertEquals("XAF", cm.currencyCode)
        assertEquals("FCFA", CountryPresets.currencyOf(cm).symbol)
    }

    @Test fun everyCountryCurrencyExists() {
        CountryPresets.countries.forEach { country ->
            assertTrue("monnaie inconnue pour ${country.iso}", CountryPresets.byCurrency(country.currencyCode) != null)
        }
    }

    @Test fun francophoneAfricaIsCovered() {
        listOf("CM", "CI", "SN", "ML", "BF", "NE", "TG", "BJ", "GA", "CG", "CF", "TD", "GQ", "GN", "CD")
            .forEach { assertTrue("pays manquant : $it", CountryPresets.byIso(it) != null) }
    }

    @Test fun isoLookupIsCaseInsensitiveAndTolerant() {
        assertEquals("CM", CountryPresets.byIso("cm")!!.iso)
        assertEquals("FR", CountryPresets.byIso(" fr ")!!.iso)
        assertNull(CountryPresets.byIso("XX"))
        assertNull(CountryPresets.byIso(null))
    }

    // ---------- Détection du défaut (région de l'appareil) ----------
    @Test fun unknownOrMissingRegionFallsBackToCameroon() {
        assertEquals("CM", CountryPresets.forLocale(null).iso)
        assertEquals("CM", CountryPresets.forLocale("").iso)
        assertEquals("CM", CountryPresets.forLocale("XX").iso)
    }

    @Test fun knownRegionSelectsItsCountryAndCurrency() {
        val fr = CountryPresets.forLocale("FR")
        assertEquals("France", fr.name)
        assertEquals("EUR", fr.currencyCode)
        assertEquals("€", CountryPresets.currencyOf(fr).symbol)
    }

    // ---------- Le porteur global (défaut = comportement historique) ----------
    @Test fun holderDefaultsToFcfaAnd237() {
        LocaleSettingsHolder.apply("CM", "XAF")
        assertEquals("FCFA", LocaleSettingsHolder.currencySymbol)
        assertEquals("+237", LocaleSettingsHolder.dialCode)
        assertTrue(moneyText(1500).endsWith("FCFA"))
    }

    @Test fun holderFollowsTheSavedChoice() {
        LocaleSettingsHolder.apply("FR", "EUR")
        assertEquals("€", LocaleSettingsHolder.currencySymbol)
        assertEquals("+33", LocaleSettingsHolder.dialCode)
        assertTrue(moneyText(1500).endsWith("€"))
        LocaleSettingsHolder.apply("CM", "XAF") // restore the default for other tests
    }

    @Test fun holderToleratesUnknownValues() {
        LocaleSettingsHolder.apply("XX", "ZZZ")
        assertEquals("CM", LocaleSettingsHolder.countryIso)
        assertEquals("XAF", LocaleSettingsHolder.currencyCode)
        LocaleSettingsHolder.apply("CM", "XAF")
    }

    // ---------- Règles d'indicatif ----------
    @Test fun composeAddsTheDialCodeToALocalNumber() {
        assertEquals("+237690112233", PhoneNumbers.compose("+237", "690 11 22 33"))
        assertEquals("+237690112233", PhoneNumbers.compose("+237", "690112233"))
    }

    @Test fun composeKeepsACompleteNumberAsIs() {
        assertEquals("+33612345678", PhoneNumbers.compose("+237", "+33 6 12 34 56 78"))
        assertEquals("", PhoneNumbers.compose("+237", "  "))
    }

    @Test fun localPartStripsOnlyTheCurrentDialCode() {
        assertEquals("690112233", PhoneNumbers.localPart("+237690112233", "+237"))
        assertEquals("690112233", PhoneNumbers.localPart("237690112233", "+237"))
        assertEquals("690112233", PhoneNumbers.localPart("690112233", "+237"))
        assertEquals("+33612345678", PhoneNumbers.localPart("+33612345678", "+237"))
    }

    @Test fun foreignPrefixIsDetectedAndNeverDoubled() {
        assertTrue(PhoneNumbers.hasForeignPrefix("+33612345678", "+237"))
        assertFalse(PhoneNumbers.hasForeignPrefix("+237690112233", "+237"))
        assertFalse(PhoneNumbers.hasForeignPrefix("690112233", "+237"))
        // Round-trip: editing a stored local number never doubles the code.
        val stored = PhoneNumbers.compose("+237", PhoneNumbers.localPart("+237690112233", "+237"))
        assertEquals("+237690112233", stored)
    }
}
