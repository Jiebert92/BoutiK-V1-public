package cm.multicommerce.client

import java.time.LocalDate

/**
 * VF-3 — Cycle de vie des commandes d'approvisionnement (Master §20.1),
 * logique pure : aucun Android, aucune base, tout est testable en JVM.
 *
 * Le cahier impose : Brouillon → Commandée → Confirmée → Paiement/Acompte →
 * Expédiée → En transit → Réception partielle/complète → Contrôle → Clôture,
 * avec les sorties annulation, annulation partielle et litige.
 *
 * Traduction retenue, sans casser la mécanique de réception existante :
 * - le statut stocké avance par gestes explicites et journalisés :
 *   Commandée → Confirmée → Expédiée → En transit → Clôturée / Annulée ;
 * - la « Réception partielle/complète » et le « Contrôle » sont DÉRIVÉS des
 *   lignes (reçu contre commandé, quantités encore « à décider »), jamais
 *   saisis : ils ne peuvent donc pas contredire les réceptions réelles ;
 * - le « Paiement/Acompte » est un événement rattaché (avance fournisseur
 *   liée à la commande), visible sur la fiche, pas un statut ;
 * - l'annulation partielle (« annuler le reste non reçu ») clôt la commande
 *   en marquant le reste comme annulé ; le litige est un signalement
 *   indépendant du statut, levé explicitement.
 */
object OrderPolicy {
    const val ORDERED = "ORDERED"
    const val CONFIRMED = "CONFIRMED"
    const val SHIPPED = "SHIPPED"
    const val IN_TRANSIT = "IN_TRANSIT"
    const val CLOSED = "CLOSED"
    const val CANCELLED = "CANCELLED"

    /** Statuts où la marchandise est encore attendue (retard possible). */
    val ACTIVE: Set<String> = setOf(ORDERED, CONFIRMED, SHIPPED, IN_TRANSIT)

    fun label(status: String): String = when (status) {
        ORDERED -> "Commandée"
        CONFIRMED -> "Confirmée"
        SHIPPED -> "Expédiée"
        IN_TRANSIT -> "En transit"
        CLOSED -> "Clôturée"
        CANCELLED -> "Annulée"
        else -> status
    }

    /**
     * Transitions manuelles autorisées. CLOSED est possible depuis tout
     * statut actif, mais le dépôt n'accepte la clôture que si la réception
     * est complète et qu'il ne reste rien « à décider » ; CANCELLED exige
     * en plus qu'aucune réception n'ait eu lieu (sinon : annuler le reste).
     */
    fun canTransition(from: String, to: String): Boolean = when (from) {
        ORDERED -> to in setOf(CONFIRMED, SHIPPED, IN_TRANSIT, CLOSED, CANCELLED)
        CONFIRMED -> to in setOf(SHIPPED, IN_TRANSIT, CLOSED, CANCELLED)
        SHIPPED -> to in setOf(IN_TRANSIT, CLOSED)
        IN_TRANSIT -> to == CLOSED
        else -> false
    }

    /** Transitions proposées à l'écran, dans l'ordre du cycle de vie. */
    fun nextTransitions(from: String): List<String> =
        listOf(CONFIRMED, SHIPPED, IN_TRANSIT, CLOSED, CANCELLED).filter { canTransition(from, it) }

    const val RECEPTION_NONE = "NONE"
    const val RECEPTION_PARTIAL = "PARTIAL"
    const val RECEPTION_FULL = "FULL"

    /**
     * État de réception dérivé des lignes (commandé milli → reçu milli).
     * FULL exige au moins une ligne et chaque ligne reçue au complet.
     */
    fun receptionState(lines: List<Pair<Long, Long>>): String {
        if (lines.isEmpty()) return RECEPTION_NONE
        if (lines.all { (ordered, received) -> received >= ordered }) return RECEPTION_FULL
        if (lines.any { (_, received) -> received > 0 }) return RECEPTION_PARTIAL
        return RECEPTION_NONE
    }

    fun receptionLabel(state: String): String = when (state) {
        RECEPTION_FULL -> "Réception complète"
        RECEPTION_PARTIAL -> "Réception partielle"
        else -> "Rien n'est encore reçu"
    }

    /** En retard : date attendue dépassée, commande active, réception incomplète. */
    fun isLate(expectedAt: LocalDate?, today: LocalDate, status: String, reception: String): Boolean =
        expectedAt != null && status in ACTIVE && reception != RECEPTION_FULL && expectedAt.isBefore(today)

    /**
     * Prix unitaire conseillé provisoire, en francs par unité de base :
     * (montant d'achat + frais directs rattachés à la ligne) ÷ quantité.
     * La quantité de référence est l'accepté s'il existe, sinon le commandé
     * (quantités en milli-unités). Null quand aucun montant n'est connu ou
     * qu'il n'y a aucune quantité — aucun prix n'est inventé.
     */
    fun suggestedUnitPrice(purchaseAmount: Long?, fees: Long, acceptedMilli: Long, orderedMilli: Long): Double? {
        if (purchaseAmount == null) return null
        val qtyMilli = if (acceptedMilli > 0) acceptedMilli else orderedMilli
        if (qtyMilli <= 0) return null
        val total = purchaseAmount + fees
        if (total <= 0) return null
        return total * 1000.0 / qtyMilli
    }
}
