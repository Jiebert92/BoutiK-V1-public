package cm.multicommerce.client

/**
 * Modification n° 2 du propriétaire — pays et monnaie de travail.
 *
 * Logique pure, sans Android : la liste pré-chargée des pays (nom français,
 * code ISO, indicatif téléphonique, monnaie associée), la liste des
 * monnaies (code, libellé, symbole d'affichage), la détection du pays par
 * défaut depuis la région de l'appareil, et les règles d'indicatif des
 * numéros de téléphone. Le choix de l'utilisateur est enregistré dans la
 * base des accès (réglages `country_iso` / `currency_code`) et relu à
 * chaque lancement ; [LocaleSettingsHolder] le porte pour toute
 * l'application, sur le patron de l'apparence : défaut Cameroun / FCFA,
 * qui est exactement le comportement historique de l'application.
 */

data class CountryInfo(val name: String, val iso: String, val dial: String, val currencyCode: String)

data class CurrencyInfo(val code: String, val label: String, val symbol: String)

object CountryPresets {
    private val preferredCurrencies: List<CurrencyInfo> = listOf(
        CurrencyInfo("XAF", "Franc CFA (FCFA)", "FCFA"),
        CurrencyInfo("XOF", "Franc CFA (FCFA)", "FCFA"),
        CurrencyInfo("EUR", "Euro", "€"),
        CurrencyInfo("USD", "Dollar américain", "$"),
        CurrencyInfo("CNY", "Yuan chinois", "¥"),
        CurrencyInfo("NGN", "Naira nigérian", "₦"),
        CurrencyInfo("GHS", "Cedi ghanéen", "₵"),
        CurrencyInfo("MAD", "Dirham marocain", "DH"),
        CurrencyInfo("DZD", "Dinar algérien", "DA"),
        CurrencyInfo("TND", "Dinar tunisien", "DT"),
        CurrencyInfo("CDF", "Franc congolais", "FC"),
        CurrencyInfo("AOA", "Kwanza angolais", "Kz"),
        CurrencyInfo("ZAR", "Rand sud-africain", "R"),
        CurrencyInfo("GBP", "Livre sterling", "£"),
        CurrencyInfo("CHF", "Franc suisse", "CHF"),
        CurrencyInfo("CAD", "Dollar canadien", "$"),
        CurrencyInfo("AED", "Dirham des Émirats", "AED"),
        CurrencyInfo("GNF", "Franc guinéen", "FG"),
        CurrencyInfo("TRY", "Livre turque", "₺")
    )

    /** Pays couverts : Afrique francophone d'abord par le commerce visé, puis les principaux pays commerçants. Ordre alphabétique français. */
    private val preferredCountries: List<CountryInfo> = listOf(
        CountryInfo("Afrique du Sud", "ZA", "+27", "ZAR"),
        CountryInfo("Algérie", "DZ", "+213", "DZD"),
        CountryInfo("Allemagne", "DE", "+49", "EUR"),
        CountryInfo("Angola", "AO", "+244", "AOA"),
        CountryInfo("Belgique", "BE", "+32", "EUR"),
        CountryInfo("Bénin", "BJ", "+229", "XOF"),
        CountryInfo("Burkina Faso", "BF", "+226", "XOF"),
        CountryInfo("Cameroun", "CM", "+237", "XAF"),
        CountryInfo("Canada", "CA", "+1", "CAD"),
        CountryInfo("Centrafrique", "CF", "+236", "XAF"),
        CountryInfo("Chine", "CN", "+86", "CNY"),
        CountryInfo("Congo", "CG", "+242", "XAF"),
        CountryInfo("Côte d'Ivoire", "CI", "+225", "XOF"),
        CountryInfo("Émirats arabes unis", "AE", "+971", "AED"),
        CountryInfo("Espagne", "ES", "+34", "EUR"),
        CountryInfo("États-Unis", "US", "+1", "USD"),
        CountryInfo("France", "FR", "+33", "EUR"),
        CountryInfo("Gabon", "GA", "+241", "XAF"),
        CountryInfo("Ghana", "GH", "+233", "GHS"),
        CountryInfo("Guinée", "GN", "+224", "GNF"),
        CountryInfo("Guinée équatoriale", "GQ", "+240", "XAF"),
        CountryInfo("Italie", "IT", "+39", "EUR"),
        CountryInfo("Mali", "ML", "+223", "XOF"),
        CountryInfo("Maroc", "MA", "+212", "MAD"),
        CountryInfo("Niger", "NE", "+227", "XOF"),
        CountryInfo("Nigeria", "NG", "+234", "NGN"),
        CountryInfo("RD Congo", "CD", "+243", "CDF"),
        CountryInfo("Royaume-Uni", "GB", "+44", "GBP"),
        CountryInfo("Sénégal", "SN", "+221", "XOF"),
        CountryInfo("Suisse", "CH", "+41", "CHF"),
        CountryInfo("Tchad", "TD", "+235", "XAF"),
        CountryInfo("Togo", "TG", "+228", "XOF"),
        CountryInfo("Tunisie", "TN", "+216", "TND"),
        CountryInfo("Turquie", "TR", "+90", "TRY")
    )

    /** Runtime ISO datasets supplied by Android/ICU; never infer a calling code. */
    val currencies: List<CurrencyInfo> by lazy {
        (preferredCurrencies+java.util.Currency.getAvailableCurrencies().sortedBy {it.currencyCode}.map {c ->
            CurrencyInfo(c.currencyCode,c.getDisplayName(java.util.Locale.FRENCH),c.getSymbol(java.util.Locale.FRENCH))
        }).distinctBy {it.code}
    }
    val countries: List<CountryInfo> by lazy {
        (preferredCountries+java.util.Locale.getISOCountries().sorted().map {iso ->
            val locale=java.util.Locale("",iso)
            val currency=runCatching {java.util.Currency.getInstance(locale)?.currencyCode}.getOrNull().orEmpty()
            CountryInfo(iso,locale.getDisplayCountry(java.util.Locale.FRENCH),"",currency)
        }).distinctBy {it.iso}
    }
    val defaultCountry: CountryInfo = countries.first { it.iso == "CM" }

    fun byIso(iso: String?): CountryInfo? =
        countries.firstOrNull { it.iso.equals(iso?.trim(), ignoreCase = true) }

    fun byCurrency(code: String?): CurrencyInfo? =
        currencies.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }

    fun currencyOf(country: CountryInfo): CurrencyInfo = byCurrency(country.currencyCode) ?: CurrencyInfo("", "À choisir", "")

    /**
     * Pays pré-rempli au premier démarrage, depuis la région de l'appareil
     * (le pays de la Locale, sans aucune permission). Région inconnue ou
     * hors liste : le Cameroun, qui est le comportement historique.
     */
    fun forLocale(localeCountry: String?): CountryInfo = byIso(localeCountry) ?: defaultCountry
}

/**
 * Le réglage pays/monnaie courant, porté pour toute l'application et
 * alimenté au lancement depuis la base des accès (et dès qu'il change
 * dans les Réglages). Les valeurs par défaut — Cameroun, FCFA, +237 —
 * reproduisent exactement le comportement d'avant ce réglage.
 */
object LocaleSettingsHolder {
    @Volatile var countryIso: String = "CM"
        private set
    @Volatile var currencyCode: String = "XAF"
        private set
    @Volatile var currencySymbol: String = "FCFA"
        private set
    @Volatile var dialCode: String = "+237"
        private set

    fun apply(countryIso: String?, currencyCode: String?) {
        val country = CountryPresets.byIso(countryIso) ?: CountryPresets.defaultCountry
        val currency = CountryPresets.byCurrency(currencyCode) ?: CountryPresets.currencyOf(country)
        this.countryIso = country.iso
        this.currencyCode = currency.code
        this.currencySymbol = currency.symbol
        this.dialCode = country.dial
    }
}

/**
 * Règles d'indicatif téléphonique (pures) : le préfixe du pays choisi
 * s'applique à la saisie d'un champ vide ou sans indicatif ; un numéro
 * déjà complet (commençant par « + ») n'est jamais doublé ni cassé —
 * il s'affiche et s'édite tel quel.
 */
object PhoneNumbers {
    /** La partie éditable d'un numéro stocké : sans l'indicatif courant s'il le porte, le numéro entier sinon. */
    fun localPart(stored: String, dial: String): String {
        val value = stored.trim()
        return when {
            value.startsWith(dial) -> value.removePrefix(dial).trim()
            // Indicatif saisi sans le « + » (ex. 237 690…) : même retrait.
            dial.startsWith("+") && value.startsWith(dial.removePrefix("+")) ->
                value.removePrefix(dial.removePrefix("+")).trim()
            else -> value
        }
    }

    /** Vrai si le numéro stocké porte un indicatif étranger au pays choisi : il reste alors affiché tel quel, sans préfixe fixe. */
    fun hasForeignPrefix(stored: String, dial: String): Boolean {
        val value = stored.trim()
        return value.startsWith("+") && !value.startsWith(dial)
    }

    /** La valeur à enregistrer à partir de ce qui est tapé dans le champ (la partie locale, ou un numéro complet collé). */
    fun compose(dial: String, entered: String): String {
        val value = entered.trim()
        if (value.isEmpty()) return ""
        if (value.startsWith("+")) return value.replace(" ", "")
        return dial + value.replace(" ", "")
    }
}
