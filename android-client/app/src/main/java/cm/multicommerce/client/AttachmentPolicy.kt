package cm.multicommerce.client

/**
 * VF-5 — politique pure du mécanisme unique d'attaches photo.
 *
 * Une photo est toujours un FICHIER de l'application (dossier photos/,
 * un sous-dossier par établissement) ; la base ne conserve que la
 * référence (table attachments). Aucune photo n'est obligatoire, aucune
 * n'est stockée en clair dans une base. Les règles ci-dessous sont
 * volontairement sans dépendance Android pour être testées en JVM.
 */
object AttachmentPolicy {
    /** Entités pouvant recevoir une photo : produit, ligne d'achat,
     * commande, fournisseur, charge (achat ou exploitation), dossier
     * « à statuer » / perte. */
    val ENTITIES=setOf("PRODUCT","SUPPLY","ORDER","SUPPLIER","CHARGE","RISK")
    /** Au-delà, l'écran propose de regarder les photos existantes plutôt
     * que d'empiler : la fiche reste lisible. */
    const val MAX_PER_TARGET=20
    const val MAX_CAPTION=120

    /** Droit exigé pour attacher une photo, selon l'entité hôte : on suit
     * les droits des écrans hôtes (produit = catalog.write, justificatif
     * de charge = cost.write, dossier à statuer = stock.hold, documents
     * d'achat et de fournisseur = buy.write). */
    fun permissionFor(entity: String): String=when(entity) {
        "PRODUCT" -> "catalog.write"
        "SUPPLY","ORDER","SUPPLIER" -> "buy.write"
        "CHARGE" -> "cost.write"
        "RISK" -> "stock.hold"
        else -> error("ATTACHMENT_ENTITY_UNKNOWN")
    }

    /** Le chemin relatif est imposé : photos/<établissement>/<id>.jpg —
     * aucun chemin libre ne peut entrer en base (ni sortie du dossier,
     * ni autre extension). */
    fun isValidRelativePath(path: String,store: String): Boolean =
        path.startsWith("photos/$store/") && path.endsWith(".jpg") &&
        !path.contains("..") && !path.contains('\\') && path.length<200 &&
        path.removePrefix("photos/$store/").count {it=='/'}==0

    fun cleanCaption(raw: String): String {
        val clean=raw.trim()
        require(clean.length<=MAX_CAPTION) {"ATTACHMENT_CAPTION_TOO_LONG"}
        return clean
    }

    fun isValidSha256(value: String): Boolean =
        value.length==64 && value.all {it in '0'..'9' || it in 'a'..'f'}
}
