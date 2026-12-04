package cm.multicommerce.client

import java.text.Normalizer
import java.util.Locale

/**
 * Échanges de référentiels (EXP-001 / EXP-002) et références internes
 * (ORG-002). Logique pure, sans Android ni base : analyse CSV, plans
 * d'import (aperçu avant confirmation) et format des rapports.
 *
 * Un import ne touche QUE des référentiels (produits, fournisseurs,
 * catégories) ; il passe ensuite par les commandes du dépôt, qui
 * journalisent chaque écriture. Aucun événement validé (vente,
 * réception, paiement) n'est jamais modifié par un import.
 */

/** Clé de correspondance : insensible à la casse, aux accents et aux espaces. */
fun exchangeKey(value: String): String {
    val folded = Normalizer.normalize(value, Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "")
    return folded.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
}

/** Petit codec CSV : guillemets, séparateur « ; » ou «, », fins de ligne CRLF/LF. */
object CsvCodec {
    const val MAX_CHARS = 1_000_000
    const val MAX_ROWS = 5_000

    fun parse(text: String): List<List<String>> {
        require(text.length <= MAX_CHARS) { "IMPORT_FILE_TOO_LARGE" }
        val clean = text.removePrefix("\uFEFF")
        val delimiter = detectDelimiter(clean)
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        fun endCell() { row.add(cell.toString()); cell.clear() }
        fun endRow() { endCell(); rows.add(row.toList()); row.clear() }
        while (i < clean.length) {
            val c = clean[i]
            when {
                quoted && c == '"' && i + 1 < clean.length && clean[i + 1] == '"' -> { cell.append('"'); i++ }
                c == '"' && (cell.isEmpty() || quoted) -> quoted = !quoted
                !quoted && c == delimiter -> endCell()
                !quoted && c == '\n' -> endRow()
                !quoted && c == '\r' -> { if (i + 1 < clean.length && clean[i + 1] == '\n') i++; endRow() }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        val kept = rows.filter { r -> r.any { it.isNotBlank() } }
        require(kept.size <= MAX_ROWS) { "IMPORT_FILE_TOO_LARGE" }
        return kept
    }

    private fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return ';'
        // Le séparateur est celui qui apparaît hors guillemets dans l'en-tête.
        var quoted = false; var semis = 0; var commas = 0
        for (c in firstLine) {
            if (c == '"') quoted = !quoted
            else if (!quoted && c == ';') semis++
            else if (!quoted && c == ',') commas++
        }
        return if (commas > semis) ',' else ';'
    }

    fun write(rows: List<List<String>>, delimiter: Char = ';'): String {
        fun cell(value: String): String =
            if (value.any { it == delimiter || it == '"' || it == '\n' || it == '\r' })
                "\"" + value.replace("\"", "\"\"") + "\""
            else value
        return rows.joinToString("\r\n") { r -> r.joinToString(delimiter.toString()) { cell(it) } } + "\r\n"
    }
}

enum class ImportKind(val title: String, val expectedColumns: String) {
    PRODUCTS("Produits", "nom ; catégorie ; unité ; prix"),
    SUPPLIERS("Fournisseurs", "nom ; téléphone ; adresse ; note"),
    CATEGORIES("Catégories", "nom ; parent")
}

enum class ImportAction { CREATE, UPDATE, ERROR }

/** Une ligne du plan d'aperçu : ce qui SERAIT fait, avant toute écriture. */
data class ImportLine(
    val number: Int,
    val action: ImportAction,
    val message: String? = null,
    val name: String = "",
    val existingId: String? = null,
    val categoryName: String? = null,
    val unit: String? = null,
    val price: Long? = null,
    val phone: String? = null,
    val address: String? = null,
    val note: String? = null,
    val parentName: String? = null
)

data class ImportPlan(val kind: ImportKind, val lines: List<ImportLine>) {
    val creates get() = lines.count { it.action == ImportAction.CREATE }
    val updates get() = lines.count { it.action == ImportAction.UPDATE }
    val errors get() = lines.count { it.action == ImportAction.ERROR }
    val applicable get() = lines.filter { it.action != ImportAction.ERROR }
}

data class ExistingProduct(val id: String, val name: String, val unit: String, val price: Long, val categoryId: String?, val archived: Boolean)
data class ExistingSupplier(val id: String, val name: String, val phone: String?, val address: String?, val note: String?, val archived: Boolean)
data class ExistingCategory(val id: String, val name: String, val parentId: String?, val archived: Boolean)

object ReferenceImport {
    private fun columns(header: List<String>, vararg aliases: Set<String>): List<Int?> {
        val folded = header.map { exchangeKey(it) }
        return aliases.map { set -> folded.indexOfFirst { it in set }.takeIf { it >= 0 } }
    }

    private fun cell(row: List<String>, index: Int?): String = index?.let { row.getOrNull(it) }?.trim().orEmpty()

    private fun headerError(kind: ImportKind): ImportPlan =
        ImportPlan(kind, listOf(ImportLine(1, ImportAction.ERROR,
            "Les colonnes attendues sont : ${kind.expectedColumns}. Vérifiez la première ligne du fichier.")))

    /** Prix en FCFA entiers ; vide autorisé (null), texte « FCFA » toléré. */
    fun parsePrice(raw: String): Long? {
        val digits = raw.replace(" ", "").replace("\u00A0", "").replace("\u202F", "")
            .removeSuffix("FCFA").removeSuffix("fcfa").removeSuffix(LocaleSettingsHolder.currencySymbol)
        if (digits.isEmpty()) return null
        val value = digits.toLongOrNull() ?: throw IllegalArgumentException("IMPORT_PRICE_INVALID")
        require(value in 0..LIMIT) { "IMPORT_PRICE_INVALID" }
        return value
    }

    fun plan(kind: ImportKind, rows: List<List<String>>, products: List<ExistingProduct>,
             suppliers: List<ExistingSupplier>, categories: List<ExistingCategory>,
             units: List<Pair<String, String>>): ImportPlan {
        if (rows.isEmpty()) return ImportPlan(kind, listOf(ImportLine(1, ImportAction.ERROR,
            "Le fichier est vide. Exportez d'abord le catalogue actuel pour avoir un modèle à remplir.")))
        val header = rows.first()
        val body = rows.drop(1)
        return when (kind) {
            ImportKind.PRODUCTS -> planProducts(header, body, products, categories, units)
            ImportKind.SUPPLIERS -> planSuppliers(header, body, suppliers)
            ImportKind.CATEGORIES -> planCategories(header, body, categories)
        }
    }

    private fun planProducts(header: List<String>, body: List<List<String>>, products: List<ExistingProduct>,
                             categories: List<ExistingCategory>, units: List<Pair<String, String>>): ImportPlan {
        val (nameI, catI, unitI, priceI) = columns(header,
            setOf("nom", "produit", "article"), setOf("categorie"), setOf("unite", "unite de base"), setOf("prix", "prix de vente"))
        if (nameI == null || unitI == null) return headerError(ImportKind.PRODUCTS)
        val unitByKey = buildMap {
            units.forEach { (code, label) -> put(exchangeKey(code), code); put(exchangeKey(label), code) }
        }
        val categoryByKey = categories.associateBy { exchangeKey(it.name) }
        val productByKey = products.associateBy { exchangeKey(it.name) }
        val seen = mutableMapOf<String, Int>()
        val lines = body.mapIndexed { index, row ->
            val n = index + 2
            val name = cell(row, nameI)
            fun error(message: String) = ImportLine(n, ImportAction.ERROR, message, name)
            if (name.isBlank()) return@mapIndexed error("Nom manquant : cette ligne ne peut pas être importée.")
            if (name.length > 500) return@mapIndexed error("Nom trop long (500 caractères au maximum).")
            val key = exchangeKey(name)
            seen[key]?.let { return@mapIndexed error("Ce nom apparaît déjà à la ligne $it du fichier.") }
            seen[key] = n
            val existing = productByKey[key]
            if (existing?.archived == true) return@mapIndexed error("« $name » existe déjà mais est archivé : réactivez-le dans le catalogue au lieu de l'importer.")
            // Unité : obligatoire à la création, jamais modifiée sur un produit existant.
            val unitRaw = cell(row, unitI)
            val unit = unitByKey[exchangeKey(unitRaw)]
            if (existing == null && unit == null)
                return@mapIndexed error("Unité « $unitRaw » inconnue. Choisissez une unité de la liste proposée par l'application (pièce, kg, litre…).")
            if (existing != null && unitRaw.isNotBlank() && unit == null)
                return@mapIndexed error("Unité « $unitRaw » inconnue. Choisissez une unité de la liste proposée par l'application (pièce, kg, litre…).")
            if (existing != null && unit != null && unit != existing.unit)
                return@mapIndexed error("L'unité d'un produit existant ne change pas (actuellement : ${existing.unit}).")
            // Catégorie : par nom, doit déjà exister ; vide = conservée (existant) ou aucune (création).
            val categoryName = cell(row, catI)
            val category = if (categoryName.isBlank()) null else categoryByKey[exchangeKey(categoryName)]
            if (categoryName.isNotBlank() && category == null)
                return@mapIndexed error("Catégorie « $categoryName » inconnue : importez-la d'abord (fichier Catégories) ou créez-la dans l'onglet Catégories.")
            if (category?.archived == true)
                return@mapIndexed error("La catégorie « $categoryName » est archivée : réactivez-la avant de l'utiliser.")
            val price = try { parsePrice(cell(row, priceI)) } catch (e: IllegalArgumentException) {
                return@mapIndexed error("Prix illisible : écrivez un nombre entier en FCFA, ou laissez vide.")
            }
            if (existing == null) ImportLine(n, ImportAction.CREATE, null, name, null,
                category?.name, unit, price ?: 0L)
            else ImportLine(n, ImportAction.UPDATE, null, name, existing.id,
                category?.name ?: categories.firstOrNull { it.id == existing.categoryId }?.name,
                existing.unit, price ?: existing.price)
        }
        return ImportPlan(ImportKind.PRODUCTS, lines)
    }

    private fun planSuppliers(header: List<String>, body: List<List<String>>, suppliers: List<ExistingSupplier>): ImportPlan {
        val (nameI, phoneI, addressI, noteI) = columns(header,
            setOf("nom", "fournisseur"), setOf("telephone", "tel", "whatsapp"), setOf("adresse"), setOf("note", "remarque"))
        if (nameI == null) return headerError(ImportKind.SUPPLIERS)
        val supplierByKey = suppliers.associateBy { exchangeKey(it.name) }
        val seen = mutableMapOf<String, Int>()
        val lines = body.mapIndexed { index, row ->
            val n = index + 2
            val name = cell(row, nameI)
            fun error(message: String) = ImportLine(n, ImportAction.ERROR, message, name)
            if (name.isBlank()) return@mapIndexed error("Nom manquant : cette ligne ne peut pas être importée.")
            if (name.length > 500) return@mapIndexed error("Nom trop long (500 caractères au maximum).")
            val key = exchangeKey(name)
            seen[key]?.let { return@mapIndexed error("Ce nom apparaît déjà à la ligne $it du fichier.") }
            seen[key] = n
            val existing = supplierByKey[key]
            if (existing?.archived == true) return@mapIndexed error("« $name » existe déjà mais est archivé : réactivez-le dans Fournisseurs au lieu de l'importer.")
            // Cellule vide sur une mise à jour = valeur actuelle conservée.
            fun merged(raw: String, current: String?) = raw.ifBlank { current.orEmpty() }.ifBlank { null }
            if (existing == null) ImportLine(n, ImportAction.CREATE, null, name, null,
                phone = cell(row, phoneI).ifBlank { null }, address = cell(row, addressI).ifBlank { null }, note = cell(row, noteI).ifBlank { null })
            else ImportLine(n, ImportAction.UPDATE, null, name, existing.id,
                phone = merged(cell(row, phoneI), existing.phone), address = merged(cell(row, addressI), existing.address),
                note = merged(cell(row, noteI), existing.note))
        }
        return ImportPlan(ImportKind.SUPPLIERS, lines)
    }

    private fun planCategories(header: List<String>, body: List<List<String>>, categories: List<ExistingCategory>): ImportPlan {
        val (nameI, parentI) = columns(header, setOf("nom", "categorie"), setOf("parent", "categorie parente", "parente"))
        if (nameI == null) return headerError(ImportKind.CATEGORIES)
        // Simulation dans l'ordre du fichier : un parent créé plus haut dans
        // le même fichier est utilisable par les lignes suivantes.
        val known = categories.associateBy { exchangeKey(it.name) }.toMutableMap()
        val seen = mutableMapOf<String, Int>()
        val lines = body.mapIndexed { index, row ->
            val n = index + 2
            val name = cell(row, nameI)
            fun error(message: String) = ImportLine(n, ImportAction.ERROR, message, name)
            if (name.isBlank()) return@mapIndexed error("Nom manquant : cette ligne ne peut pas être importée.")
            if (name.length > 500) return@mapIndexed error("Nom trop long (500 caractères au maximum).")
            val key = exchangeKey(name)
            val parentName = cell(row, parentI)
            val parent = if (parentName.isBlank()) null else known[exchangeKey(parentName)]
            if (parentName.isNotBlank() && parent == null)
                return@mapIndexed error("Catégorie parente « $parentName » inconnue : elle doit exister, ou apparaître plus haut dans ce fichier.")
            if (parentName.isNotBlank() && exchangeKey(parentName) == key)
                return@mapIndexed error("Une catégorie ne peut pas être son propre parent.")
            val existing = known[key]
            if (existing?.archived == true) return@mapIndexed error("« $name » existe déjà mais est archivée : réactivez-la dans l'onglet Catégories.")
            seen[key]?.let { return@mapIndexed error("Ce nom apparaît déjà à la ligne $it du fichier.") }
            seen[key] = n
            if (existing == null) {
                known[key] = ExistingCategory("", name, null, false)
                ImportLine(n, ImportAction.CREATE, null, name, null, parentName = parent?.name ?: parentName.ifBlank { null })
            } else ImportLine(n, ImportAction.UPDATE, null, name, existing.id,
                parentName = parent?.name ?: parentName.ifBlank { null })
        }
        return ImportPlan(ImportKind.CATEGORIES, lines)
    }

    /** Une ligne du modèle aller-retour : l'export du catalogue actuel. */
    data class CatalogRow(val name: String, val category: String, val unit: String, val price: Long)

    /** Modèle aller-retour : l'export du catalogue actuel, au format d'import. */
    fun catalogCsv(rows: List<CatalogRow>): String = CsvCodec.write(
        listOf(listOf("nom", "categorie", "unite", "prix")) +
            rows.map { listOf(it.name, it.category, it.unit, it.price.toString()) })
}

/**
 * Références internes lisibles (ORG-002) : « FAC-<CODE3>-<suffixe> ».
 * Le suffixe est dérivé de l'identifiant unique de l'opération (8
 * caractères hexadécimaux) : court, unique, sans compteur à maintenir.
 * Sans code d'établissement connu, l'ancien format « FAC-<UUID> » reste
 * produit — l'historique n'est jamais réécrit.
 */
object ReferenceNumbers {
    fun suffix(id: String): String =
        id.replace("-", "").take(8).uppercase(Locale.ROOT)

    fun invoice(storeCode: String?, saleId: String): String =
        if (storeCode == null) "FAC-" + saleId.uppercase(Locale.ROOT)
        else "FAC-$storeCode-${suffix(saleId)}"

    fun receipt(storeCode: String?, paymentId: String): String =
        if (storeCode == null) "REG-" + paymentId.uppercase(Locale.ROOT)
        else "REG-$storeCode-${suffix(paymentId)}"

    /**
     * VF-8 (Master §6) : référence séquentielle lisible
     * <CODE3>-<TYPE>-<année>-<séquence à 6 chiffres> — commande CMD,
     * lot LOT, réception REC, retour fournisseur RTF
     * (ex. AKW-CMD-2026-000001). La séquence est attribuée par le dépôt,
     * par boutique, type et année, dans la transaction de création :
     * aucun doublon possible (§6-07). Sans code boutique connu, le
     * segment CODE3 est simplement omis.
     */
    fun sequential(storeCode: String?, kind: String, year: Int, sequence: Long): String {
        val seq = sequence.toString().padStart(6, '0')
        return if (storeCode == null) "$kind-$year-$seq" else "$storeCode-$kind-$year-$seq"
    }

    /** VF-8 (Master §6) : transfert <CODE3 origine>-<CODE3 destination>-TRF-<année>-<séquence> (ex. AKW-BST-TRF-2026-000042). */
    fun transfer(originCode: String?, destinationCode: String?, year: Int, sequence: Long): String {
        val seq = sequence.toString().padStart(6, '0')
        return when {
            originCode != null && destinationCode != null -> "$originCode-$destinationCode-TRF-$year-$seq"
            originCode != null -> "$originCode-TRF-$year-$seq"
            else -> "TRF-$year-$seq"
        }
    }
}

/** Données d'un rapport d'activité, prêtes à formater (EXP-002). */
data class ReportData(
    val shopName: String, val shopCode: String, val start: String, val end: String,
    val generatedAt: String, val salesCount: Long, val salesTotal: Long,
    val payments: List<Pair<String, Long>>, val dueNow: Long,
    val operatingActual: Long? = null, val operatingPartialPeriods: Long = 0
)

object ReportDocument {
    const val OPERATING_LABEL = "Charges réelles (périodes entièrement incluses)"
    const val OPERATING_SCOPE = "Ces charges ne représentent pas le résultat net."
    fun operatingWarning(data: ReportData): String? = if(data.operatingPartialPeriods>0)
        "Certaines charges sont exclues : leur période n’est que partiellement couverte." else null

    fun methodLabel(code: String): String = when (code) {
        "CASH" -> "Espèces"
        "MOBILE_MONEY" -> "Mobile Money"
        "CARD" -> "Carte"
        else -> code
    }

    fun periodLabel(data: ReportData): String =
        "${data.start.ifBlank { "début" }} → ${data.end.ifBlank { "pas de fin" }}"

    /** Lignes du document : utilisées par le PDF et par le texte partagé. */
    fun lines(data: ReportData): List<String> = buildList {
        add("RAPPORT COMMERCIAL NON FISCAL")
        add("${data.shopName} (${data.shopCode})")
        add("Période : ${periodLabel(data)}")
        add("Calculé le ${instantLabel(data.generatedAt)}")
        add("")
        add("SYNTHÈSE")
        add("Nombre de ventes : ${data.salesCount}")
        add("Total des ventes : ${moneyText(data.salesTotal)}")
        data.operatingActual?.let { add("$OPERATING_LABEL : ${moneyText(it)}");add(OPERATING_SCOPE) }
        operatingWarning(data)?.let {add(it)}
        add("Créances actuelles (toutes périodes) : ${moneyText(data.dueNow)}")
        add("")
        add("DÉTAIL DES ENCAISSEMENTS")
        if (data.payments.isEmpty()) add("Aucun encaissement sur la période.")
        else data.payments.forEach { (method, amount) -> add("${methodLabel(method)} : ${moneyText(amount)}") }
        add("")
        add("Les encaissements suivent la date de paiement. Les créances sont le solde actuel, pas un solde historique de fin de période.")
    }

    /** CSV « tableur » : s'ouvre dans Excel/LibreOffice, séparateur « ; ». */
    fun csv(data: ReportData): String = CsvCodec.write(buildList {
        add(listOf("Rapport commercial non fiscal"))
        add(listOf("Boutique", data.shopName, data.shopCode))
        add(listOf("Période", data.start.ifBlank { "début" }, data.end.ifBlank { "pas de fin" }))
        add(listOf("Calculé le", instantLabel(data.generatedAt)))
        add(emptyList())
        add(listOf("Synthèse"))
        add(listOf("Nombre de ventes", data.salesCount.toString()))
        add(listOf("Total des ventes ("+LocaleSettingsHolder.currencySymbol+")", data.salesTotal.toString()))
        data.operatingActual?.let {
            add(listOf("$OPERATING_LABEL (${LocaleSettingsHolder.currencySymbol})",it.toString()))
            add(listOf("Note sur les charges",OPERATING_SCOPE))
        }
        operatingWarning(data)?.let {add(listOf("Période partiellement couverte",it))}
        add(listOf("Créances actuelles ("+LocaleSettingsHolder.currencySymbol+")", data.dueNow.toString()))
        add(emptyList())
        add(listOf("Détail des encaissements"))
        add(listOf("Mode de paiement", "Montant ("+LocaleSettingsHolder.currencySymbol+")"))
        data.payments.forEach { (method, amount) -> add(listOf(methodLabel(method), amount.toString())) }
    })
}
