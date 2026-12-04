package cm.multicommerce.client

/**
 * MOD-001 / MOD-002 — Modes d'affichage Standard et Expert.
 *
 * Le mode Standard est riche mais épuré : le commerce quotidien. Le mode
 * Expert révèle en plus les capacités de construction et de réglage fin
 * classées ci-dessous. Même moteur, mêmes données dans les deux modes :
 * seule la visibilité d'interface change.
 *
 * Le mode n'est PAS un droit de sécurité. Les commandes du dépôt restent
 * protégées par les droits de [AccessPolicy] dans tous les modes ; un écran
 * Expert masqué en Standard n'ouvre ni ne ferme aucun accès aux données.
 *
 * La configuration ciselée (MOD-002) : le propriétaire peut garder certaines
 * capacités Expert visibles en permanence, même en Standard, puis verrouiller
 * l'ensemble. Le verrouillage est réversible par le propriétaire.
 */
object ModePolicy {
    const val COST_VALUATION = "cost.valuation"
    const val COST_COEFFICIENT = "cost.coefficient"
    const val COST_COMPANY = "cost.company"
    const val CATALOG_PACKAGING = "catalog.packaging"
    const val EXCHANGE_IMPORT = "exchange.import"
    const val ORG_PROFILES = "org.profiles"
    const val SECTOR_CONFIG = "sector.config"
    const val STOCK_INITIALIZE = "stock.initialize"
    const val BACKUP_RESTORE = "backup.restore"
    const val HISTORY_AUDIT = "history.audit"

    /** Une capacité Expert : libellé commerçant + justification en une ligne. */
    data class Capability(val id: String, val label: String, val note: String)

    val capabilities: List<Capability> = listOf(
        Capability(COST_VALUATION, "Valeur du stock et clôtures",
            "Valorisations CMP/FIFO et clôtures de période : rares, aux effets comptables durables."),
        Capability(COST_COEFFICIENT, "Coefficient K de la boutique",
            "Simuler et publier le coefficient des prix conseillés : une erreur fausse tous les prix."),
        Capability(COST_COMPANY, "Charges partagées entre boutiques",
            "Répartir une charge commune entre établissements : construction multi-boutiques."),
        Capability(CATALOG_PACKAGING, "Emballages et équivalences fines",
            "Équivalences d'emballages au plus juste : une erreur fausse le stock vendable."),
        Capability(EXCHANGE_IMPORT, "Imports de référentiels",
            "Importer produits, fournisseurs et catégories par fichier : puissant, à préparer avec soin."),
        Capability(ORG_PROFILES, "Profils et droits fins",
            "Créer des profils et régler les droits un à un : une erreur ouvre ou ferme des accès."),
        Capability(SECTOR_CONFIG, "Fonctionnement du métier",
            "Choisir puis verrouiller le détail de suivi du métier : se décide une fois, pas chaque jour."),
        Capability(STOCK_INITIALIZE, "Chargement initial du stock",
            "Le stock de départ se charge une seule fois, avant le premier mouvement."),
        Capability(BACKUP_RESTORE, "Restaurations",
            "Restaurer remplace les données actuelles : geste rare, réservé au réglage."),
        Capability(HISTORY_AUDIT, "Historique détaillé (journal)",
            "Le journal complet sert au contrôle et au diagnostic, pas à la vente du jour.")
    )
    val capabilityIds: Set<String> = capabilities.map { it.id }.toSet()
    fun capability(id: String): Capability? = capabilities.firstOrNull { it.id == id }

    enum class DisplayMode { STANDARD, EXPERT }

    /**
     * Configuration d'affichage d'UN établissement : mode courant, capacités
     * ciselées (visibles même en Standard) et verrouillage de l'ensemble.
     */
    data class StoreModeConfig(
        val mode: DisplayMode = DisplayMode.STANDARD,
        val carved: Set<String> = emptySet(),
        val locked: Boolean = false
    )

    /**
     * Une capacité Expert est visible si le mode Expert est actif ou si elle
     * fait partie de la configuration ciselée. Un config null signifie
     * « pas encore chargée » : comportement historique non filtré, pour ne
     * jamais masquer un écran par accident.
     */
    fun isExpertVisible(capabilityId: String, config: StoreModeConfig?): Boolean {
        if (config == null) return true
        return config.mode == DisplayMode.EXPERT || capabilityId in config.carved
    }

    /** Destination entièrement Expert (masquée des menus en Standard), ou null. */
    fun expertPageCapability(page: Int): String? = when (page) {
        5 -> HISTORY_AUDIT
        else -> null
    }

    /** Visibilité effective d'une destination : droits d'abord, mode ensuite. */
    fun pageVisible(page: Int, rights: Set<String>, config: StoreModeConfig?): Boolean {
        if (!AccessPolicy.pageAllowed(page, rights)) return false
        val capability = expertPageCapability(page) ?: return true
        return isExpertVisible(capability, config)
    }

    fun validateCarved(carved: Set<String>) {
        require(carved.all { it in capabilityIds }) { "MODE_CAPABILITY_UNKNOWN" }
    }

    fun parseMode(value: String): DisplayMode =
        runCatching { DisplayMode.valueOf(value) }.getOrElse { throw IllegalArgumentException("MODE_INVALID") }

    /** Sérialisation stable de la sélection ciselée (ordre du catalogue). */
    fun encodeCarved(carved: Set<String>): String =
        capabilities.filter { it.id in carved }.joinToString(",") { it.id }

    fun decodeCarved(raw: String?): Set<String> =
        raw?.split(",")?.map { it.trim() }?.filter { it in capabilityIds }?.toSet() ?: emptySet()
}
