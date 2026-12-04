package cm.multicommerce.client

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Pure domain policy: no Android, UI, database or credentials in role definitions.
object AccessPolicy {
    val permissions=setOf("sale.negotiate","sale.return","sale.refund","customer.advance","customer.reserve","credit.approve","supplier.accounts","stock.transfer.send","stock.transfer.receive","stock.risk.decide","stock.initialize","cost.read","cost.write","cost.publish","cost.company.write","catalog.write","buy.write","receive.validate","sale.validate","sale.draft","stock.read","stock.count","stock.hold","stock.release","sale.read","audit.read","cash.open","cash.use","cash.read","cash.close","customers.write","accounts.read","credit.allow","payment.receive","alerts.manage","dashboard.global","mode.manage")
    val roles=linkedMapOf(
        "OWNER" to permissions,
        // DSH-001: the consolidated owner dashboard is the owner's own view —
        // "dashboard.global" stays owner-only. Alert handling (alerts.manage)
        // is part of day-to-day piloting, so managers keep it.
        // VF-4 (USR-001.4, Master §8.2): the manager runs the shop's operational
        // and economic data — supplies, suppliers, catalogue, lots, stocks,
        // stocktakes, TRANSFERS, CHARGES, INCIDENTS and till control. The seed
        // therefore keeps stock.transfer.*, cost.read/cost.write (charges),
        // supplier.accounts (supplier current accounts) and stock.risk.decide
        // (incidents / à statuer). Still owner-only: the full journal
        // (audit.read, §8.1/§9), credit overrides (credit.allow, credit.approve,
        // §9 sensitive), calculation-method changes (cost.publish,
        // cost.company.write, §9 sensitive), the initial stock loading
        // (stock.initialize), price negotiation and customer wallets
        // (sale.negotiate, customer.advance, customer.reserve), mode
        // administration and the global dashboard. Counter returns belong to
        // the seller (§8.3); the manager seed keeps no sale.return/sale.refund,
        // as before — §8.2 assigns the manager no sales mission.
        "MANAGER" to (permissions-setOf("audit.read","credit.allow","cost.publish","cost.company.write","stock.initialize","sale.negotiate","sale.return","sale.refund","customer.advance","customer.reserve","credit.approve","dashboard.global","mode.manage")),
        // VF-4 (USR-001.5, Master §8.3): the seller sells and takes payment —
        // Vendre, Ma caisse, Mes ventes, Produits and RETOURS. The seed
        // therefore includes sale.return and sale.refund: a return taken at
        // the counter ends in its credit note and, when the customer wants
        // money back, its refund, without calling the owner. Purchase prices,
        // costs and margins stay invisible (§8.3).
        "SELLER" to setOf("stock.read","sale.read","sale.validate","sale.draft","sale.return","sale.refund","cash.open","cash.use","cash.read","cash.close","customers.write","accounts.read","payment.receive"),
        "EMPLOYEE" to setOf("stock.read"))
    val labels=mapOf("OWNER" to "Propriétaire","MANAGER" to "Gérant","SELLER" to "Vendeur / caissier","EMPLOYEE" to "Employé")
    fun login(value: String): String = value.trim().lowercase(Locale.ROOT).also {
        require(it.matches(Regex("[a-z0-9._-]{3,48}"))) {"LOGIN_FORMAT"}
    }
    fun storeCode(value: String): String = value.trim().uppercase(Locale.ROOT).also {
        require(it.matches(Regex("[A-Z0-9]{3}"))) {"STORE_CODE_FORMAT"}
    }
    fun password(value: CharArray) {require(value.size in 6..128 && value.any { !it.isWhitespace() }) {"PASSWORD_LENGTH"}}
    /**
     * Modification n° 8 — établissement : adresse courriel facultative,
     * jamais bloquante. Vide = non renseignée ; sinon format souple
     * (un « @ » et un domaine) — un format invalide est refusé avec le
     * message clair EMAIL_FORMAT, jamais silencieusement corrigé.
     */
    fun optionalEmail(value: String): String {
        val v=value.trim()
        if(v.isEmpty())return ""
        require(v.length<=254 && v.matches(Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))) {"EMAIL_FORMAT"}
        return v
    }
    /**
     * Volet « Employés Bento & Salaires » : types préchargés de pièces
     * d'identité (« Autre pièce » porte un nom libre) ; fonctions
     * préchargées (saisie libre possible à côté) ; liens de parenté
     * proposés pour les contacts d'urgence (saisie libre possible).
     */
    val employeeIdDocTypes=listOf("Carte Nationale d'Identité (CNI)","Passeport","Permis de conduire","Carte de séjour","Récépissé CNI","Autre pièce")
    val employeeJobTitles=listOf("Gérant(e)","Caissier(ère)","Vendeur(se)","Magasinier","Livreur","Comptable")
    val employeeRelations=listOf("Conjoint(e)","Parent (Père / Mère)","Frère / Sœur","Oncle / Tante","Ami(e) proche")
    /**
     * Modification n° 8 — établissement : catégories proposées pour les
     * documents de la boutique. Liste ouverte : l'écran ajoute les
     * catégories déjà utilisées et une saisie libre (« Nouvelle
     * catégorie… »), comme partout ailleurs dans l'application.
     */
    val storeDocumentCategories=listOf("Création de l'entreprise","Douane","Impôts","Régularisation / paiement","Autre")
    fun pin(value: CharArray) {PersonalPinPolicy.validate(value)}
    fun grants(values: Set<String>) {require(values.all {it in permissions}) {"UNKNOWN_PERMISSION"}}
    fun pageAllowed(page: Int,rights: Set<String>): Boolean = when(page) {
        1 -> "sale.validate" in rights
        2,9 -> "stock.read" in rights
        3 -> "cash.read" in rights
        4 -> "sale.read" in rights
        5 -> "audit.read" in rights
        6 -> "accounts.read" in rights
        7 -> "cost.read" in rights || setOf("sale.read","cash.read","accounts.read").all {it in rights}
        8 -> "buy.write" in rights || "catalog.write" in rights || "receive.validate" in rights
        15 -> "cost.read" in rights
        16 -> "buy.write" in rights || "catalog.write" in rights || "receive.validate" in rights
        17 -> "accounts.read" in rights || "supplier.accounts" in rights || "buy.write" in rights
        else -> page in setOf(0,10,13,14)
    }
}
data class StoreAccess(val id: String,val name: String,val code: String,val company: String,val sector: Int=0,
    /** VF-5 (Master §5 et §15) : fiche complète de l'établissement — adresse,
     * ville et téléphone alimentent les documents (factures) ; le logo est un
     * fichier de l'application référencé par son chemin relatif, jamais une
     * image en clair dans la base. Champs vides = pas encore renseignés.
     * Modification n° 8 — établissement : adresse courriel, NIU et site
     * internet, tous facultatifs ; courriel et NIU figurent dans l'en-tête
     * des factures quand ils sont renseignés. */
    val address: String="",val city: String="",val phone: String="",val logoPath: String="",
    val email: String="",val niu: String="",val website: String="")
data class AccountSummary(val id: String,val login: String,val name: String,val enabled: Boolean)
data class RoleSummary(val id: String,val name: String,val rights: Set<String>)
/**
 * VF-8 (Master §10-02) : compléments de la fiche employé — photo, adresse,
 * ville, pièce d'identité et son expiration, contrat de travail, date
 * d'embauche, contact d'urgence, notes. Tout est facultatif : la création
 * d'un employé reste rapide avec les seuls champs obligatoires du §10-01
 * (nom, identifiant, rôle, magasin, statut), qui vivent sur le compte.
 * Les dates sont stockées au format ISO du moteur (AAAA-MM-JJ) et
 * présentées JJ-MM-AAAA par le champ date partagé (VF-2). La photo est un
 * fichier de l'application référencé par son chemin relatif, comme le
 * logo d'établissement (VF-5).
 */
data class EmployeeProfile(val user: String,val photoPath: String="",val address: String="",val city: String="",
    /** Volet « Employés Bento & Salaires » : téléphone de la personne
     * (bouton Appeler de la fiche). */
    val phone: String="",
    val idType: String="",val idNumber: String="",val idExpiry: String="",val contractType: String="",
    val hireDate: String="",val emergencyName: String="",val emergencyPhone: String="",val notes: String="",
    /** Modification n° 8 — établissement : courriel facultatif de la
     * personne (les fiches employé n'en avaient aucun). */
    val email: String="",
    /** Modification n° 4 — salaires : salaire brut mensuel et charges
     * patronales mensuelles, en FCFA ; 0 = non renseigné. Le coût mensuel
     * d'un employé est brut + charges ; la somme des coûts des employés
     * actifs alimente automatiquement la ligne « Salaires & charges de
     * personnel » des charges d'exploitation (voir LocalCommerce). */
    val grossMonthly: Long=0L,val chargesMonthly: Long=0L,
    /** Volet « Employés Bento & Salaires » : fonction dédiée de la
     * personne (liste préchargée + saisie libre), distincte du titre du
     * profil d'accès (rôle) ; et fin de la période d'essai (ISO, vide =
     * pas d'essai en cours). Les pièces d'identité et les contacts
     * d'urgence multiples vivent dans leurs propres tables ; les champs
     * historiques idType / idNumber / idExpiry / emergencyName /
     * emergencyPhone restent le miroir de la première pièce et du premier
     * contact (compatibilité des anciennes lectures). */
    val jobTitle: String="",val trialEnd: String="",
    val idDocuments: List<EmployeeIdDocument> = emptyList(),
    val emergencyContacts: List<EmployeeEmergencyContact> = emptyList()) {
    /** Coût mensuel total de la personne (brut + charges), en FCFA. */
    val monthlyCost: Long get()=grossMonthly+chargesMonthly
}
/**
 * Volet « Employés Bento & Salaires » : une pièce d'identité du dossier
 * employé. Le justificatif (image ou PDF) est chiffré dans le coffre
 * existant des documents employés (noBackupFilesDir/employee-docs) ;
 * [documentId] est l'identifiant du fichier chiffré (vide = aucun
 * justificatif joint) et [mime] son type (« image/jpeg » ou
 * « application/pdf »). Les dates sont au format ISO du moteur.
 */
data class EmployeeIdDocument(val id: String,val type: String,val typeLabel: String,val number: String,
    val issueDate: String="",val expiryDate: String="",val documentId: String="",val mime: String="",
    val addedAt: String="") {
    /** Jours restants avant expiration (négatif = expirée) ; null si la
     * pièce n'a pas de date d'expiration renseignée. */
    fun daysUntilExpiry(today: java.time.LocalDate = java.time.LocalDate.now()): Long? =
        expiryDate.takeIf {it.isNotBlank()}?.let {runCatching {java.time.LocalDate.parse(it)}.getOrNull()?.let {java.time.temporal.ChronoUnit.DAYS.between(today,it)}}
    /** Validité calculée : valide / expire bientôt (≤ 90 jours) / expirée. */
    fun validity(today: java.time.LocalDate = java.time.LocalDate.now()): EmployeeIdValidity {
        val days=daysUntilExpiry(today) ?: return EmployeeIdValidity.UNDATED
        return when {
            days<0 -> EmployeeIdValidity.EXPIRED
            days<=90 -> EmployeeIdValidity.SOON
            else -> EmployeeIdValidity.VALID
        }
    }
}
enum class EmployeeIdValidity { VALID, SOON, EXPIRED, UNDATED }
/**
 * Volet « Employés Bento & Salaires » : un contact d'urgence du dossier
 * employé — plusieurs possibles, dans l'ordre d'affichage [sortOrder].
 */
data class EmployeeEmergencyContact(val id: String,val name: String,val relation: String="",val phone: String="",
    val sortOrder: Int=0)
/**
 * Volet « Employés Bento & Salaires » : une ligne du détail des salaires
 * (boîte ⓘ de la ligne « Salaires & charges de personnel ») — nom,
 * fonction (fonction dédiée, sinon titre du profil d'accès), brut +
 * charges et total mensuel.
 */
data class EmployeeSalaryLine(val user: String,val name: String,val function: String,
    val grossMonthly: Long,val chargesMonthly: Long) {
    val total: Long get()=grossMonthly+chargesMonthly
}
/**
 * Modification n° 8 — établissement : un document de la boutique. Le
 * contenu chiffré vit dans noBackupFilesDir/store-docs/<id>.enc ; seules
 * ces métadonnées (catégorie, nom, type, taille, date d'ajout) sont en
 * base, dans settings sous la clé « store-docs:<établissement> ».
 */
data class StoreDocument(val id: String,val category: String,val name: String,val mime: String,val size: Long,val addedAt: String)
data class AccessSession internal constructor(val token: String,val user: String,val name: String,val store: StoreAccess,val role: String,val rights: Set<String>,val mustChange: Boolean,val pinConfigured: Boolean=false)
data class MembershipSummary(val user: String,val store: String,val role: String)
data class SecurityEvent(val id: String,val at: String,val actor: String,val store: String,val event: String,
    val target: String,val reason: String,val before: String,val after: String)
data class SecurityOverview(val stores: List<StoreAccess>,val users: List<AccountSummary>,val roles: List<RoleSummary>,val events: List<SecurityEvent>,val memberships: List<MembershipSummary> = emptyList(),val recoveryExpiresAt: Long?=null,
    /** VF-8 (Master §10-02) : fiches employé détaillées, par identifiant d'utilisateur. */
    val employeeProfiles: Map<String,EmployeeProfile> = emptyMap())

/**
 * VF-8 (Master §9) : les onze groupes de permissions du cahier des charges
 * et le marquage des permissions particulièrement sensibles. Chaque droit
 * de [AccessPolicy.permissions] appartient à exactement un groupe —
 * l'éditeur de profils les présente groupés, jamais en liste plate.
 * Sensibles (§9) : voir les marges (cost.read) ; modifier les méthodes de
 * calcul (cost.publish, cost.company.write) ; autoriser un dépassement de
 * crédit (credit.allow, credit.approve) ; accéder au journal complet
 * (audit.read) ; modifier la sécurité et la configuration des modes
 * (mode.manage). « Modifier les permissions » n'a pas de code propre :
 * l'édition des profils est réservée au propriétaire dans le dépôt.
 */
object PermissionGroups {
    val groups: List<Pair<String,List<String>>> = listOf(
        "Vente & Caisse" to listOf("sale.validate","sale.draft","sale.read","sale.negotiate","sale.return","sale.refund","payment.receive","cash.open","cash.use","cash.read","cash.close"),
        "Produits & Catalogue" to listOf("catalog.write"),
        "Stock & Inventaire" to listOf("stock.read","stock.count","stock.hold","stock.release","stock.initialize"),
        "Achats & Approvisionnement" to listOf("buy.write","receive.validate"),
        "Fournisseurs" to listOf("supplier.accounts"),
        "Clients" to listOf("customers.write","accounts.read","customer.advance","customer.reserve","credit.allow","credit.approve"),
        "Charges & Dépenses" to listOf("cost.write","cost.publish","cost.company.write"),
        "Transferts" to listOf("stock.transfer.send","stock.transfer.receive"),
        "Incidents & Contrôle" to listOf("stock.risk.decide","alerts.manage","audit.read"),
        "Finance & Analyses" to listOf("cost.read","dashboard.global"),
        "Administration" to listOf("mode.manage"))
    val sensitive: Set<String> = setOf("cost.read","cost.publish","cost.company.write","credit.allow","credit.approve","audit.read","mode.manage")
    fun groupOf(permission: String): String? = groups.firstOrNull { permission in it.second }?.first
}

/** Libellés français commerçants de chaque droit (éditeur de profils, journal). */
fun permissionLabel(p: String): String=mapOf(
    "sale.negotiate" to "Négocier les prix de vente","sale.return" to "Enregistrer les retours clients","sale.refund" to "Émettre les avoirs et remboursements","customer.advance" to "Gérer les avances clients","customer.reserve" to "Gérer les réservations clients","credit.approve" to "Autoriser les plafonds et exceptions de crédit","supplier.accounts" to "Gérer les comptes fournisseurs",
    "stock.transfer.send" to "Demander et expédier les transferts","stock.transfer.receive" to "Accepter et réceptionner les transferts","stock.risk.decide" to "Décider sur les risques et écarts de stock","stock.initialize" to "Initialiser officiellement le stock",
    "cost.read" to "Consulter les coûts et simulations","cost.write" to "Saisir et répartir les charges","cost.publish" to "Publier les coûts, références et décisions de prix","cost.company.write" to "Répartir les charges entre établissements",
    "catalog.write" to "Créer des produits","buy.write" to "Déclarer des achats","receive.validate" to "Valider les réceptions",
    "sale.validate" to "Valider les ventes","sale.draft" to "Enregistrer un panier","stock.read" to "Consulter le stock",
    "stock.count" to "Compter / inventorier","stock.hold" to "Isoler du stock","stock.release" to "Libérer du stock",
    "sale.read" to "Consulter les factures","audit.read" to "Consulter le journal","cash.open" to "Ouvrir la caisse",
    "cash.use" to "Encaisser en caisse","cash.read" to "Consulter la caisse","cash.close" to "Clôturer la caisse",
    "customers.write" to "Créer des clients","accounts.read" to "Consulter les comptes","credit.allow" to "Autoriser le crédit",
    "payment.receive" to "Recevoir un règlement",
    // VF-8 (Master §9-03) : les trois droits récents qui s'affichaient en code brut.
    "alerts.manage" to "Traiter les alertes et le pilotage","dashboard.global" to "Voir le tableau de bord de tous les magasins","mode.manage" to "Gérer les modes Standard / Expert")[p] ?: p
