package cm.multicommerce.client

import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * VF-2 — Règles pures de saisie, uniques et partagées par tous les écrans.
 *
 * Dates : le commerçant voit et écrit JJ-MM-AAAA ; le moteur continue de
 * recevoir l'ISO (AAAA-MM-JJ), inchangé. Argent : la valeur métier reste la
 * suite de chiffres (parseMoney inchangé) ; l'affichage groupe les milliers
 * pendant la frappe et la devise est portée par le champ lui-même.
 */
object DateEntry {
    private val longFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)

    /**
     * Lit une date écrite par le commerçant : JJ-MM-AAAA ou JJ/MM/AAAA
     * (le format ISO AAAA-MM-JJ reste toléré). Null si illisible ou impossible
     * (31 février, mois 13…) — jamais d'exception.
     */
    fun parse(text: String): LocalDate? {
        val parts = text.trim().split('-', '/', '.').filter { it.isNotEmpty() }
        if (parts.size != 3) return null
        val nums = parts.map { part -> part.toIntOrNull() ?: return null }
        val day: Int
        val month: Int
        val year: Int
        if (parts[0].length == 4) {
            year = nums[0]; month = nums[1]; day = nums[2]
        } else {
            day = nums[0]; month = nums[1]
            year = if (nums[2] < 100) 2000 + nums[2] else nums[2]
        }
        if (year !in 1900..9999) return null
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    /** JJ-MM-AAAA (ou JJ/MM/AAAA) → AAAA-MM-JJ pour le moteur. Null si illisible. */
    fun toIso(text: String): String? = parse(text)?.toString()

    /** 18-10-2026 */
    fun formatFr(date: LocalDate): String =
        "%02d-%02d-%04d".format(date.dayOfMonth, date.monthValue, date.year)

    /** 18 octobre 2026 */
    fun formatFrLong(date: LocalDate): String = date.format(longFormatter)

    /** Texte à afficher pour une valeur stockée (ISO ou déjà française) ; un texte libre est laissé tel quel. */
    fun displayText(stored: String): String {
        if (stored.isBlank()) return ""
        return parse(stored)?.let { formatFr(it) } ?: stored
    }

    /** Conseil affiché sous le champ quand le texte tapé n'est pas une date lisible. */
    fun hint(text: String): String? =
        if (text.isBlank() || parse(text) != null) null
        else "Écrivez jour-mois-année (ex. 18-10-2026) ou touchez le calendrier."
}

object MoneyEntry {
    const val MAX_DIGITS = 15

    /**
     * Valeur métier canonique : chiffres seuls, zéros de tête retirés
     * (un montant tout en zéros vaut « 0 »), signe « - » initial conservé
     * seulement si [allowNegative]. Champ vide → chaîne vide.
     */
    fun normalize(text: String, allowNegative: Boolean = false): String {
        val negative = allowNegative && text.contains('-')
        val raw = text.filter { it.isDigit() }.take(MAX_DIGITS)
        if (raw.isEmpty()) return ""
        val digits = raw.trimStart('0')
        val core = if (digits.isEmpty()) "0" else digits
        return if (negative) "-$core" else core
    }

    /** Affichage groupé par milliers, avec le même séparateur que moneyText (NumberFormat français). */
    fun format(raw: String): String {
        if (raw.isBlank()) return ""
        val negative = raw.startsWith("-")
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return if (negative) "-" else ""
        val grouped = digits.toLongOrNull()
            ?.let { NumberFormat.getIntegerInstance(Locale.FRANCE).format(it) }
            ?: groupManually(digits)
        return if (negative) "-$grouped" else grouped
    }

    private fun groupManually(digits: String): String {
        val sep = DecimalFormatSymbols(Locale.FRANCE).groupingSeparator.toString()
        val first = digits.length % 3
        val sb = StringBuilder()
        if (first > 0) sb.append(digits, 0, first)
        var i = first
        while (i < digits.length) {
            if (sb.isNotEmpty()) sb.append(sep)
            sb.append(digits, i, i + 3)
            i += 3
        }
        return sb.toString()
    }

    /** Lit un montant affiché ou tapé (séparateurs tolérés). Null si aucun chiffre lisible. */
    fun parse(text: String): Long? {
        val digits = text.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        val value = digits.toLongOrNull() ?: return null
        return if (text.trimStart().startsWith("-")) -value else value
    }

    /** Nombre de caractères métier (chiffres, signe) avant la position [transformedOffset] du texte groupé. */
    fun originalOffset(raw: String, transformedOffset: Int): Int {
        val formatted = format(raw)
        val end = transformedOffset.coerceIn(0, formatted.length)
        return formatted.take(end).count { it.isDigit() || it == '-' }
    }

    /** Position dans le texte groupé correspondant à [offset] dans la valeur brute. */
    fun transformedOffset(raw: String, offset: Int): Int {
        val formatted = format(raw)
        val target = raw.take(offset.coerceIn(0, raw.length)).count { it.isDigit() || it == '-' }
        if (target <= 0) return 0
        var seen = 0
        for (i in formatted.indices) {
            if (formatted[i].isDigit() || formatted[i] == '-') {
                seen++
                if (seen == target) return i + 1
            }
        }
        return formatted.length
    }
}
