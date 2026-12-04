package cm.multicommerce.client

import org.json.JSONObject
import java.time.LocalDate

/**
 * VF-6 — Système de modèles de facture.
 *
 * Jusqu'ici, la facture était un texte fixe (« FACTURE INTERNE NON
 * FISCALE ») sans nom, adresse, téléphone ni logo de la boutique. Ce
 * fichier porte la logique PURE de composition : à partir du document
 * d'origine figé par le moteur (le snapshot de la vente — aucun montant
 * n'est recalculé ni modifié ici) et du profil de l'établissement
 * (VF-5 : nom, adresse, ville, téléphone, logo), il construit un
 * [InvoiceDoc] prêt à présenter. Les rendus (écran Compose dans
 * InvoiceScreens.kt, PDF dans InvoicePdf.kt) ne font que dessiner ce
 * document.
 *
 * Règles de présentation communes aux modèles :
 * - dates au format français JJ-MM-AAAA (et forme longue « 22 novembre
 *   2026 »), montants groupés avec la devise des réglages ;
 * - champs absents simplement omis : pas d'adresse ni de téléphone dans
 *   le profil → aucune ligne vide dans l'en-tête ; client de passage
 *   (vente anonyme) → aucun bloc client ;
 * - la mention légale « Facture interne non fiscale » reste présente,
 *   sobrement, sur chaque modèle : le statut fiscal n'a pas changé.
 */
enum class InvoiceTemplate(val label: String, val detail: String) {
    CLASSIQUE("Classique", "Bandeau uni aux couleurs de l'apparence, tableau net des articles, totaux encadrés. Passe partout."),
    COLOREE("Colorée", "Bandeau en dégradé, articles en cartes arrondies, total en pastille. Plus vivante."),
    TICKET("Ticket", "Format étroit type ticket de caisse, lignes pointillées. Idéal au comptoir et pour un partage rapide."),
    ELEGANTE("Élégante", "Grands blancs, filets fins et titre en lettres classiques, sans bandeau coloré. L'image soignée."),
    MODERNE("Moderne", "Bandeau plein portant le titre en grand, en-têtes de tableau colorés et total en bloc. Nette et directe."),
    BOUTIQUE("Boutique", "Fond teinté doux, articles et paiements en cartes blanches, bandeau au nom de la boutique. Chaleureuse, pensée pour être partagée.");

    companion object {
        /** Nom stocké (préférence) → modèle ; tout nom inconnu ou absent retombe sur le défaut Classique. */
        fun fromName(name: String?): InvoiceTemplate =
            values().firstOrNull { it.name == name } ?: CLASSIQUE
    }
}

/**
 * Identité de l'établissement telle que les factures la présentent.
 * Alimentée par le profil complet de la boutique (VF-5, base des accès).
 * Les champs vides signifient « pas encore renseigné » et sont omis.
 */
data class InvoiceShop(
    val name: String,
    val code: String,
    val company: String,
    val sector: Int,
    val address: String = "",
    val city: String = "",
    val phone: String = "",
    val logoPath: String = "",
    /** Modification n° 8 — établissement : courriel et NIU, affichés
     * dans l'en-tête des factures quand ils sont renseignés ; le site
     * internet est conservé dans le profil mais ne figure pas sur la
     * facture. */
    val email: String = "",
    val niu: String = "",
    val website: String = ""
) {
    /** « Rue Joffre, Douala » — adresse et ville jointes, parties vides omises. */
    fun addressLine(): String =
        listOf(address.trim(), city.trim()).filter { it.isNotBlank() }.joinToString(", ")

    /** Ligne de contact du bandeau : « Rue Joffre, Douala • +237 … •
     * boutique@exemple.com • NIU : … » — vide si rien n'est renseigné,
     * chaque partie absente simplement omise. */
    fun contactLine(): String =
        listOf(addressLine(), phone.trim(), email.trim(),
            niu.trim().takeIf { it.isNotBlank() }?.let { "NIU : $it" })
            .filter { !it.isNullOrBlank() }.joinToString(" • ")

    /**
     * Initiales pour l'emblème de repli (logo absent ou illisible) :
     * deux mots → leurs deux premières lettres ; un seul mot → ses deux
     * premières lettres ; nom vide → chaîne vide (l'emblème bascule
     * alors sur l'icône du métier).
     */
    fun initials(): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.size >= 2 -> (words[0].take(1) + words[1].take(1)).uppercase()
            words.size == 1 -> words[0].take(2).uppercase()
            else -> ""
        }
    }
}

/** Conversion du profil d'accès (VF-5) vers l'identité présentée sur les factures. */
fun StoreAccess.toInvoiceShop(): InvoiceShop =
    InvoiceShop(name, code, company, sector, address, city, phone, logoPath, email, niu, website)

/** Une ligne d'article du document : quantité déjà formatée, prix et montant tels que figés par le moteur. */
data class InvoiceDocLine(
    val name: String,
    val qty: String,
    val unit: String,
    val unitPrice: Long,
    val amount: Long,
    /** Le prix ou le montant de la ligne s'écarte du prix catalogue (négociation / palier). */
    val negotiated: Boolean,
    val showUnitPrice: Boolean = true
)

internal fun InvoiceDocLine.unitPriceLabel(format: (Long)->String): String = if(showUnitPrice) format(unitPrice) else "–"

/** Nature d'une ligne du bloc des totaux, pour que chaque modèle la mette en forme à sa façon. */
enum class InvoiceRowKind { SUBTOTAL, ADJUSTMENT, TOTAL, PAID, ADVANCE, DUE }

data class InvoicePaymentRow(val label: String, val amount: Long, val kind: InvoiceRowKind)

/**
 * Le document de facture composé, indépendant de tout rendu.
 * Tous les montants viennent du snapshot moteur ; [catalogTotal] et
 * [adjustment] ne font que comparer les prix catalogue figés dans les
 * lignes au total réellement facturé (remise / négociation).
 */
data class InvoiceDoc(
    val number: String,
    val dateFr: String,
    val dateLong: String,
    val shop: InvoiceShop,
    val customerName: String?,
    val lines: List<InvoiceDocLine>,
    val catalogTotal: Long,
    val total: Long,
    val paid: Long,
    val advanceApplied: Long,
    val due: Long,
    val sellerName: String?,
    val legalMention: String = "Facture interne non fiscale",
    val thanks: String = "Merci de votre confiance !",
    val templateName: String = "",
    val currencyCode: String = "",
    val currencySymbol: String = "devise historique non renseignée"
) {
    fun money(amount: Long): String = moneyNumber(amount)+" "+currencySymbol

    /** Écart total vs prix catalogue (négatif = remise accordée) ; 0 = aucun écart. */
    val adjustment: Long get() = total - catalogTotal

    /** La facture était soldée dès l'émission. */
    val settled: Boolean get() = due <= 0L

    /**
     * Lignes du bloc des totaux, dans l'ordre de présentation :
     * sous-total catalogue et remise seulement s'il y a un écart,
     * puis total, réglé, avance imputée et reste à payer.
     */
    fun paymentRows(): List<InvoicePaymentRow> = buildList {
        if (adjustment != 0L) {
            add(InvoicePaymentRow("Sous-total", catalogTotal, InvoiceRowKind.SUBTOTAL))
            add(InvoicePaymentRow("Remise / négociation", adjustment, InvoiceRowKind.ADJUSTMENT))
        }
        add(InvoicePaymentRow("Total", total, InvoiceRowKind.TOTAL))
        if (paid > 0L) add(InvoicePaymentRow("Réglé à l'émission", paid, InvoiceRowKind.PAID))
        if (advanceApplied > 0L) add(InvoicePaymentRow("dont avance client", advanceApplied, InvoiceRowKind.ADVANCE))
        if (due > 0L) add(InvoicePaymentRow("Reste à payer", due, InvoiceRowKind.DUE))
    }
}

/** Montant groupé sans la devise (« 66 500 ») — le bloc des totaux la porte, via [moneyText]. */
fun moneyNumber(n: Long): String =
    java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(n)

object InvoiceDocument {

    /** Ligne brute avant composition : porte aussi le montant au prix catalogue, pour l'écart. */
    data class RawLine(
        val name: String, val qtyText: String, val unit: String,
        val unitPrice: Long, val amount: Long, val catalogAmount: Long, val negotiated: Boolean, val showUnitPrice: Boolean = true
    )

    /**
     * Composition pure (testable sans JSON) : dates déjà converties en
     * forme française par l'appelant ou [compose].
     */
    fun build(
        number: String, dateFr: String, dateLong: String, shop: InvoiceShop,
        customerName: String?, rawLines: List<RawLine>,
        total: Long, paid: Long, advanceApplied: Long, due: Long,
        sellerName: String? = null, currencyCode: String = LocaleSettingsHolder.currencyCode, currencySymbol: String = LocaleSettingsHolder.currencySymbol,templateName: String = ""
    ): InvoiceDoc = InvoiceDoc(
        number = number,
        dateFr = dateFr,
        dateLong = dateLong,
        shop = shop,
        customerName = customerName?.trim()?.takeIf { it.isNotBlank() },
        lines = rawLines.map { InvoiceDocLine(it.name, it.qtyText, it.unit, it.unitPrice, it.amount, it.negotiated,it.showUnitPrice) },
        catalogTotal = rawLines.fold(0L) { acc, line -> acc + line.catalogAmount },
        total = total, paid = paid, advanceApplied = advanceApplied, due = due,
        sellerName = sellerName?.trim()?.takeIf { it.isNotBlank() },currencyCode=currencyCode,currencySymbol=currencySymbol,templateName=templateName
    )

    /**
     * Adapte le document d'origine du moteur (snapshot JSON de la
     * vente) en [InvoiceDoc]. Le snapshot ne conserve pas le vendeur :
     * [sellerName] reste donc null sauf si un appelant le connaît par
     * ailleurs — le champ est supporté par les modèles mais n'est
     * jamais inventé.
     */
    fun compose(invoice: JSONObject, shop: InvoiceShop, sellerName: String? = null): InvoiceDoc {
        val rawLines = (if(invoice.has("commercialLines"))invoice.catalogRows("commercialLines") else invoice.catalogRows("lines")).map { line ->
            val qty = if (line.has("qty")) line.optLong("qty") else line.optLong("qtyMilli")
            val amount = line.optLong("amount")
            val packed=line.has("displayQty")
            val packQty=line.optString("displayQty").toBigDecimalOrNull()
            val exactPackPrice=if(packed && packQty!=null && packQty.signum()>0)runCatching {
                java.math.BigDecimal.valueOf(amount).divide(packQty,0,java.math.RoundingMode.UNNECESSARY).longValueExact()
            }.getOrNull() else null
            val price=if(packed)exactPackPrice ?: 0L else line.optLong("price")
            val catalog = if (line.has("catalogPrice") && !line.isNull("catalogPrice")) line.optLong("catalogPrice") else price
            RawLine(
                name = line.optString("name"),
                qtyText = if(packed)line.optString("displayQty") else qtyText(qty),
                unit = if(packed)line.optString("displayUnit") else line.optString("unit"),
                unitPrice = price,
                amount = amount,
                catalogAmount = if(line.has("catalogAmount"))line.getLong("catalogAmount") else lineAmount(qty,catalog),
                negotiated = if(line.has("catalogAmount"))amount!=line.getLong("catalogAmount") else amount != lineAmount(qty, price) || price != catalog,
                showUnitPrice = line.optBoolean("showUnitPrice",true) && (!packed || exactPackPrice!=null)
            )
        }
        val customer = when (val raw = invoice.opt("customer")) {
            is JSONObject -> raw.optString("name")
            is String -> raw
            else -> ""
        }
        val identified = !invoice.isNull("customer_id") &&
            customer.isNotBlank() && !customer.startsWith("Client anonyme")
        val date = DateEntry.parse(invoice.optString("at").take(10))
        return build(
            number = invoice.optString("invoice"),
            dateFr = date?.let { DateEntry.formatFr(it) } ?: invoice.optString("at").take(10),
            dateLong = date?.let { DateEntry.formatFrLong(it) } ?: invoice.optString("at").take(10),
            // Modification n° 8 — établissement : courriel, NIU et site
            // figés quand le profil de facture les porte ; sinon repli sur
            // le profil courant (les profils figés antérieurs et le panneau
            // de profil de facture ne les connaissent pas encore — les
            // effacer ici masquerait le courriel et le NIU de toutes les
            // factures émises avec un profil figé).
            shop = invoice.optJSONObject("invoiceProfile")?.let {p -> shop.copy(code=p.optString("code").ifBlank {shop.code},name=p.optString("name").ifBlank {shop.name},company=p.optString("company"),address=p.optString("address"),city=p.optString("city"),phone=p.optString("phone"),email=p.optString("email").ifBlank {shop.email},niu=p.optString("niu").ifBlank {shop.niu},website=p.optString("website").ifBlank {shop.website})} ?: shop,
            customerName = if (identified) customer else null,
            rawLines = rawLines,
            total = invoice.optLong("total"),
            paid = invoice.optLong("paid"),
            advanceApplied = invoice.optLong("advanceApplied"),
            due = invoice.optLong("due"),
            sellerName = sellerName,
            templateName = invoice.optString("invoiceTemplate"),
            currencyCode = invoice.optString("currencyCode"),
            currencySymbol = invoice.optString("currencySymbol").ifBlank {invoice.optString("currencyCode").ifBlank {"devise historique non renseignée"}}
        )
    }

    /**
     * Document d'aperçu pour les Réglages : le vrai en-tête de la
     * boutique (nom, adresse, téléphone, logo) et des lignes
     * d'exemple, pour choisir le modèle en connaissance de cause.
     */
    fun sample(shop: InvoiceShop): InvoiceDoc {
        val today = LocalDate.now()
        return build(
            number = "FAC-" + shop.code.ifBlank { "XXX" } + "-EXEMPLE",
            dateFr = DateEntry.formatFr(today),
            dateLong = DateEntry.formatFrLong(today),
            shop = shop,
            customerName = "Cliente d'exemple",
            rawLines = listOf(
                RawLine("Article d'exemple", "2", "pièce", 5_000L, 10_000L, 10_000L, false),
                RawLine("Deuxième article", "1", "pièce", 12_500L, 12_500L, 12_500L, false),
                RawLine("Troisième article", "3", "pièce", 2_000L, 6_000L, 6_000L, false)
            ),
            total = 28_500L, paid = 28_500L, advanceApplied = 0L, due = 0L
        )
    }

    /**
     * Rendu texte du même document (en-tête boutique complet) : utile
     * partout où un texte reste nécessaire ; l'affichage et le partage
     * principaux passent par les modèles dessinés (écran et PDF).
     */
    fun plainText(doc: InvoiceDoc): String = buildString {
        appendLine(doc.shop.name)
        doc.shop.contactLine().takeIf { it.isNotBlank() }?.let { appendLine(it) }
        appendLine("FACTURE ${doc.number}")
        appendLine("Date : ${doc.dateLong}")
        doc.customerName?.let { appendLine("Client : $it") }
        doc.sellerName?.let { appendLine("Vendeur : $it") }
        appendLine()
        doc.lines.forEach { line ->
            appendLine("${line.name} · ${line.qty} ${line.unit} × ${doc.money(line.unitPrice)} = ${doc.money(line.amount)}")
        }
        appendLine()
        doc.paymentRows().forEach { row ->
            appendLine("${row.label} : ${doc.money(row.amount)}")
        }
        if (doc.settled && doc.paid > 0L) appendLine("Facture soldée à l'émission.")
        appendLine(doc.legalMention + " · " + doc.thanks)
    }
}
