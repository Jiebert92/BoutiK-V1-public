package cm.multicommerce.client

import java.math.BigDecimal
import java.text.Normalizer

/**
 * Modification n° 6 — interprétation d'une facture fournisseur à partir
 * du texte brut lu par [OcrEngine].
 *
 * Pur Kotlin, sans dépendance Android ni ML Kit : testable sans appareil.
 * L'analyseur ne devine jamais un montant : chaque champ porte une
 * confiance ([OcrFieldConfidence]) ; ce qui n'est pas sûr est marqué
 * [OcrFieldConfidence.TO_VERIFY] et reste modifiable avant validation.
 * L'OCR propose, il ne valide jamais seul.
 *
 * Conventions des factures visées (français, montants « 1 234,56 ») :
 * - une ligne d'article ressemble à « Désignation 2 15,00 30,00 »
 *   (quantité, prix unitaire, total) ou « Désignation 15,00 30,00 »
 *   (sans quantité) ou « Désignation 30,00 » (total seul) ;
 * - le total du document est cherché sur les lignes « TOTAL », « TOTAL
 *   TTC », « NET À PAYER », « MONTANT TOTAL » ;
 * - le fournisseur est la première ligne « nom » plausible en haut du
 *   document (jamais auto-validée : elle est toujours « à vérifier »).
 */

/** Confiance d'un champ extrait : reconnu, ou à vérifier par l'humain. */
enum class OcrFieldConfidence { RECOGNIZED, TO_VERIFY }

/** Une ligne d'article lue sur la facture. Les montants sont en texte
 * brut au format français (« 15,00 ») pour être recopiés tels quels dans
 * les champs du parcours, qui savent déjà les convertir. */
data class OcrInvoiceLine(
    val designation: String,
    val quantity: String,
    val unitPrice: String,
    val lineTotal: String,
    val confidence: OcrFieldConfidence,
    /** Id catalogue quand la désignation a été rapprochée d'un article. */
    val matchedProductId: String?,
    /** Ligne OCR d'origine, pour contrôle humain. */
    val rawText: String
)

/** Une facture lue : fournisseur, total, lignes. Aucune écriture en base
 * ne découle de cet objet — il ne sert qu'à pré-remplir un brouillon. */
data class OcrInvoice(
    val supplierName: String?,
    val totalAmount: String?,
    val lines: List<OcrInvoiceLine>,
    val rawText: String
)

/** Normalisation pour rapprochement par nom : minuscules, sans accents,
 * ponctuation remplacée par des espaces. Utilisée aussi par le parcours
 * pour rapprocher le fournisseur lu des fournisseurs du catalogue. */
fun normalizeOcrName(value: String): String {
    val noAccents=Normalizer.normalize(value,Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"),"")
    return noAccents.lowercase()
        .replace(Regex("[^a-z0-9]+")," ")
        .replace(Regex("\\s+")," ").trim()
}

object OcrInvoiceParser {

    /** Nombre au format français : « 1 234,56 », « 15,00 », « 30.00 », « 2 ».
     * Les regards excluent les nombres collés à une lettre ou à un chiffre
     * (« 25kg », « 500g » font partie de la désignation, pas des montants ;
     * « 2026 » d'une date ou d'une référence n'est pas un montant). */
    private val amountToken=Regex("(?<!\\d)\\d{1,3}(?:[ \\u00A0\\u202F]\\d{3})*(?:[,.]\\d{1,2})?(?![A-Za-zÀ-ÿ\\d])|(?<!\\d)\\d+[,.]\\d{1,2}(?![A-Za-zÀ-ÿ\\d])")
    private val currencyToken=Regex("[€\$]|(?i)\\b(eur|fcfa)\\b")
    private val totalKeywords=Regex("(?i)(total\\s*ttc|net\\s*[aà]\\s*payer|montant\\s*total|total\\s*[aà]\\s*payer|\\btotal\\b)")
    private val skipKeywords=Regex("(?i)(facture\\s*n|n°\\s*de\\s*facture|^facture\\b|date\\s*:|tva\\s|\\btva\\b|siret|siren|t[ée]l\\b|email|@|\\.com|page\\s*\\d|merci|sous-total|remise|escompte|\\bclient\\b|doit\\s*:|adresse|ville|code\\s*postal|\\br\\.c\\b|iban|\\bbanque\\b)")

    /** « 1 234,56 » -> 1234.56 ; null si illisible. */
    fun parseAmountFr(token: String): BigDecimal? {
        val cleaned=token.replace(Regex("[ \\u00A0\\u202F]"),"").replace(',','.')
        return cleaned.toBigDecimalOrNull()?.takeIf {it>=BigDecimal.ZERO}
    }

    /** Rapproche une désignation du catalogue (id -> nom affiché). */
    fun matchCatalog(designation: String,catalog: List<Pair<String,String>>): String? {
        val wanted=normalizeOcrName(designation)
        if(wanted.length<3) return null
        for((id,name) in catalog) {
            val candidate=normalizeOcrName(name)
            if(candidate.isBlank()) continue
            if(candidate==wanted) return id
            if(wanted.length>=4 && candidate.contains(wanted)) return id
            if(candidate.length>=4 && wanted.contains(candidate)) return id
        }
        return null
    }

    fun parse(result: OcrResult,catalog: List<Pair<String,String>> = emptyList()): OcrInvoice {
        val lines=result.lines.map {it.text.trim()}.filter {it.isNotBlank()}
        var totalAmount: String? = null
        for(line in lines) {
            if(!totalKeywords.containsMatchIn(line)) continue
            val amounts=amountToken.findAll(line).map {it.value}.toList()
            if(amounts.isNotEmpty()) totalAmount=amounts.last()
        }
        val supplierName=findSupplier(lines)
        val parsedLines=lines.mapNotNull {parseItemLine(it,catalog)}.take(50)
        return OcrInvoice(supplierName,totalAmount,parsedLines,result.rawText)
    }

    /** Première ligne « nom » plausible dans les 6 premières lignes. */
    private fun findSupplier(lines: List<String>): String? {
        for(line in lines.take(6)) {
            val cleaned=line.trim()
            if(cleaned.length<3) continue
            if(skipKeywords.containsMatchIn(cleaned)) continue
            if(amountToken.containsMatchIn(cleaned)) continue
            if(cleaned.count {it.isLetter()}<3) continue
            return cleaned
        }
        return null
    }

    /** Une ligne devient un article si elle porte une désignation en
     * lettres et au moins un montant ; sinon elle est ignorée. */
    private fun parseItemLine(line: String,catalog: List<Pair<String,String>>): OcrInvoiceLine? {
        if(skipKeywords.containsMatchIn(line)) return null
        if(totalKeywords.containsMatchIn(line)) return null
        val amounts=amountToken.findAll(line).map {it.value}.toList()
        if(amounts.isEmpty()) return null
        val designation=designationOf(line)
        if(designation.length<2 || designation.count {it.isLetter()}<2) return null
        var quantity="";var unitPrice="";var lineTotal=""
        var coherent=true
        when(amounts.size) {
            1 -> {lineTotal=amounts[0]}
            2 -> {unitPrice=amounts[0];lineTotal=amounts[1]}
            else -> {
                val qty=parseAmountFr(amounts[0])
                val unit=parseAmountFr(amounts[amounts.size-2])
                val total=parseAmountFr(amounts.last())
                if(qty!=null && unit!=null && total!=null && qty>BigDecimal.ZERO && qty<=BigDecimal(9999)) {
                    quantity=formatQuantity(qty);unitPrice=amounts[amounts.size-2];lineTotal=amounts.last()
                    val expected=qty.multiply(unit)
                    val tolerance=total.multiply(BigDecimal("0.01")).max(BigDecimal("0.05"))
                    if((expected.subtract(total)).abs()>tolerance) coherent=false
                } else {
                    unitPrice=amounts[amounts.size-2];lineTotal=amounts.last()
                }
            }
        }
        val unit=parseAmountFr(unitPrice);val total=parseAmountFr(lineTotal)
        if(unit!=null && total!=null && unit>total && quantity.isBlank()) coherent=false
        if(total==null || total<=BigDecimal.ZERO) return null
        val matched=matchCatalog(designation,catalog)
        val confidence=if(coherent && quantity.isNotBlank() && unitPrice.isNotBlank() && designation.length>=3)
            OcrFieldConfidence.RECOGNIZED else OcrFieldConfidence.TO_VERIFY
        return OcrInvoiceLine(designation,quantity,unitPrice,lineTotal,confidence,matched,line)
    }

    /** Désignation = la ligne sans ses nombres, devises, « x » et « = ». */
    private fun designationOf(line: String): String {
        var cleaned=amountToken.replace(line," ")
        cleaned=currencyToken.replace(cleaned," ")
        cleaned=cleaned.replace(Regex("(?i)\\b[x×]\\b")," ").replace("="," ")
        return cleaned.replace(Regex("\\s+")," ").trim().trim(',', '.', '-', ':', ';')
    }

    /** « 2,00 » -> « 2 » ; « 2,50 » reste « 2,50 ». */
    private fun formatQuantity(qty: BigDecimal): String {
        val stripped=qty.stripTrailingZeros()
        return stripped.toPlainString().replace('.',',')
    }
}
