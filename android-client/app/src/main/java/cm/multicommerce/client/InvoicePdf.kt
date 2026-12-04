package cm.multicommerce.client

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.toArgb
import java.io.File

/**
 * VF-6 — Rendu PDF des modèles de facture.
 *
 * Même patron que [ReportPdf] : dessin avec l'API plateforme
 * (PdfDocument/Canvas), aucune dépendance ajoutée, partage via le
 * FileProvider borné au dossier cache/exports ([ExportFiles]).
 * Le PDF dessine exactement le [InvoiceDoc] composé par
 * [InvoiceDocument] : aucun montant n'est recalculé ici.
 * Couleurs : celles de l'apparence en cours (bandeau « hero »,
 * accent, fonds doux), converties une fois par l'hôte.
 */
data class InvoicePdfColors(
    val hero: Int, val accent: Int, val soft: Int, val ink: Int,
    val muted: Int, val line: Int, val cardTints: List<Int>
)

fun invoicePdfColors(palette: OpalinePalette): InvoicePdfColors = InvoicePdfColors(
    hero = palette.hero.toArgb(),
    accent = palette.accent.toArgb(),
    soft = palette.soft.toArgb(),
    ink = palette.ink.toArgb(),
    muted = palette.muted.toArgb(),
    line = palette.line.toArgb(),
    cardTints = listOf(
        palette.soft,
        opalineMix(palette.soft, palette.active, 0.45f),
        opalineMix(palette.soft, palette.hero, 0.20f)
    ).map { it.toArgb() }
)

/** Compose le PDF du modèle choisi et ouvre le partage système. */
fun shareInvoicePdf(context: Context, doc: InvoiceDoc, template: InvoiceTemplate, colors: InvoicePdfColors) {
    val logo = doc.shop.logoPath.takeIf { it.isNotBlank() }?.let { PhotoFiles.load(context, it) }
    val name = "facture-" + doc.number.replace(Regex("[^A-Za-z0-9-]"), "_") + ".pdf"
    val file = ExportFiles.writeInvoicePdf(context, name, doc, template, colors, logo)
    ExportFiles.share(context, file, "application/pdf", "Facture ${doc.number}")
}

object InvoicePdf {
    private const val A4_W = 595
    private const val A4_H = 842
    private const val MARGIN = 42f
    private const val RIGHT = A4_W - MARGIN // 553

    fun write(file: File, doc: InvoiceDoc, template: InvoiceTemplate, colors: InvoicePdfColors, logo: Bitmap?) {
        val effectiveTemplate=doc.templateName.takeIf {it.isNotBlank()}?.let {InvoiceTemplate.fromName(it)} ?: template
        when (effectiveTemplate) {
            InvoiceTemplate.CLASSIQUE -> writeClassic(file, doc, colors, logo)
            InvoiceTemplate.COLOREE -> writeColoree(file, doc, colors, logo)
            InvoiceTemplate.TICKET -> writeTicket(file, doc, colors, logo)
            InvoiceTemplate.ELEGANTE -> writeElegante(file, doc, colors, logo)
            InvoiceTemplate.MODERNE -> writeModerne(file, doc, colors, logo)
            InvoiceTemplate.BOUTIQUE -> writeBoutique(file, doc, colors, logo)
        }
    }

    // ---------- Outils de dessin ----------

    private fun paint(bold: Boolean, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
            textSize = size
            this.color = color
            textAlign = align
        }

    /** Variante « lettres classiques » (serif) du modèle Élégante. */
    private fun serifPaint(bold: Boolean, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT, italic: Boolean = false): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, when {
                bold && italic -> Typeface.BOLD_ITALIC
                bold -> Typeface.BOLD
                italic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            })
            textSize = size
            this.color = color
            textAlign = align
        }

    private fun fillPaint(color: Int): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }

    private fun strokePaint(color: Int, width: Float = 1f): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = width }

    private fun ellipsize(paint: Paint, text: String, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var t = text
        while (t.isNotEmpty() && paint.measureText(t + "…") > maxWidth) t = t.dropLast(1)
        return t.trimEnd() + "…"
    }

    private fun fitSize(paint: Paint, text: String, maxWidth: Float, start: Float, min: Float) {
        var s = start
        paint.textSize = s
        while (s > min && paint.measureText(text) > maxWidth) { s -= 1f; paint.textSize = s }
    }

    private fun dashedLine(canvas: Canvas, x0: Float, x1: Float, y: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        canvas.drawLine(x0, y, x1, y, p)
    }

    /**
     * Emblème de l'en-tête : le logo de la boutique dans un cercle ;
     * à défaut, un cercle teinté portant les initiales de la boutique
     * (jamais un trou vide).
     */
    private fun drawEmblem(canvas: Canvas, cx: Float, cy: Float, r: Float, doc: InvoiceDoc,
        logo: Bitmap?, ringColor: Int, fillColor: Int, initialColor: Int) {
        if (logo != null) {
            canvas.save()
            canvas.clipPath(Path().apply { addCircle(cx, cy, r, Path.Direction.CW) })
            canvas.drawBitmap(logo, null, RectF(cx - r, cy - r, cx + r, cy + r), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            canvas.drawCircle(cx, cy, r, strokePaint(ringColor, 2.5f))
        } else {
            canvas.drawCircle(cx, cy, r, fillPaint(fillColor))
            canvas.drawCircle(cx, cy, r, strokePaint(ringColor, 2.5f))
            val initials = doc.shop.initials()
            if (initials.isNotBlank()) {
                val p = paint(true, r * 0.8f, initialColor, Paint.Align.CENTER)
                val fm = p.fontMetrics
                canvas.drawText(initials, cx, cy - (fm.ascent + fm.descent) / 2, p)
            }
        }
    }

    private class Pen(val document: PdfDocument, val pageWidth: Int, val pageHeight: Int) {
        var page: PdfDocument.Page? = null
        private var number = 0
        val canvas: Canvas get() = page!!.canvas
        fun startPage() {
            page?.let { document.finishPage(it) }
            number++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, number).create())
        }
        fun finish() { page?.let { document.finishPage(it) }; page = null }
    }

    private fun save(document: PdfDocument, file: File) {
        file.outputStream().use { document.writeTo(it) }
        document.close()
    }

    // ---------- Modèle Classique ----------

    private fun writeClassic(file: File, doc: InvoiceDoc, colors: InvoicePdfColors, logo: Bitmap?) {
        val document = PdfDocument()
        val pen = Pen(document, A4_W, A4_H)
        fun footer() {
            pen.canvas.drawText("${doc.legalMention} · Document d'origine conservé par la boutique.",
                A4_W / 2f, A4_H - 24f, paint(false, 8f, colors.muted, Paint.Align.CENTER))
        }
        fun tableHeader(top: Float) {
            pen.canvas.drawRect(MARGIN, top - 15f, RIGHT, top + 9f, fillPaint(colors.soft))
            val h = paint(true, 9f, colors.ink)
            pen.canvas.drawText("Article", 50f, top, h)
            pen.canvas.drawText("Quantité", 318f, top, paint(true, 9f, colors.ink, Paint.Align.CENTER))
            pen.canvas.drawText("Prix unitaire", 450f, top, paint(true, 9f, colors.ink, Paint.Align.RIGHT))
            pen.canvas.drawText("Montant", 545f, top, paint(true, 9f, colors.ink, Paint.Align.RIGHT))
        }
        pen.startPage()
        // Bandeau plein aux couleurs de l'apparence : logo, nom, contact.
        pen.canvas.drawRect(0f, 0f, A4_W.toFloat(), 96f, fillPaint(colors.hero))
        drawEmblem(pen.canvas, 78f, 48f, 26f, doc, logo, Color.WHITE, colors.accent, Color.WHITE)
        val namePaint = paint(true, 19f, Color.WHITE)
        fitSize(namePaint, doc.shop.name, RIGHT - 118f - 6f, 19f, 11f)
        pen.canvas.drawText(doc.shop.name, 118f, 46f, namePaint)
        doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
            pen.canvas.drawText(it, 118f, 68f, paint(false, 10.5f, Color.WHITE))
        }
        footer()
        var y = 140f
        pen.canvas.drawText("FACTURE", MARGIN, y, paint(true, 21f, colors.ink)); y += 27f
        pen.canvas.drawText(doc.number, MARGIN, y, paint(false, 11f, colors.muted))
        pen.canvas.drawText("Date : ${doc.dateLong}", RIGHT, y, paint(false, 11f, colors.muted, Paint.Align.RIGHT)); y += 8f
        doc.customerName?.let {
            y += 16f
            pen.canvas.drawText("CLIENT", MARGIN, y, paint(true, 9f, colors.muted)); y += 16f
            pen.canvas.drawText(it, MARGIN, y, paint(false, 11.5f, colors.ink))
        }
        doc.sellerName?.let {
            y += 16f
            pen.canvas.drawText("Vendeur : $it", MARGIN, y, paint(false, 10.5f, colors.muted))
        }
        y += 26f
        tableHeader(y); y += 25f
        val namePaint2 = paint(false, 10.5f, colors.ink)
        doc.lines.forEach { line ->
            if (y > A4_H - 200f) {
                pen.startPage(); footer()
                pen.canvas.drawText("${doc.shop.name} — Facture ${doc.number} (suite)", MARGIN, 56f, paint(true, 10f, colors.muted))
                y = 82f; tableHeader(y); y += 25f
            }
            pen.canvas.drawText(ellipsize(namePaint2, line.name, 232f), 50f, y, namePaint2)
            val qtyPaint = paint(false, 10.5f, colors.ink, Paint.Align.CENTER)
            fitSize(qtyPaint, "${line.qty} ${line.unit}", 60f, 10.5f, 8f)
            pen.canvas.drawText("${line.qty} ${line.unit}", 318f, y, qtyPaint)
            pen.canvas.drawText(line.unitPriceLabel {moneyNumber(it)}, 450f, y, paint(false, 10.5f, colors.ink, Paint.Align.RIGHT))
            pen.canvas.drawText(moneyNumber(line.amount), 545f, y, paint(false, 10.5f, colors.ink, Paint.Align.RIGHT))
            pen.canvas.drawLine(MARGIN, y + 6f, RIGHT, y + 6f, strokePaint(colors.line))
            y += 20f
        }
        if (doc.lines.any { it.negotiated }) {
            y += 2f
            pen.canvas.drawText("Certains prix ont été négociés à la vente.", MARGIN, y, paint(false, 9f, colors.muted)); y += 8f
        }
        // Bloc des totaux encadré, à droite.
        val rows = doc.paymentRows()
        val boxH = rows.size * 19f + 14f
        y += 10f
        if (y + boxH > A4_H - 64f) { pen.startPage(); footer(); y = 70f }
        val boxTop = y
        pen.canvas.drawRect(300f, boxTop, RIGHT, boxTop + boxH, strokePaint(colors.line))
        var ry = boxTop + 21f
        rows.forEach { row ->
            val bold = row.kind == InvoiceRowKind.TOTAL || row.kind == InvoiceRowKind.DUE
            val labelColor = if (row.kind == InvoiceRowKind.TOTAL) colors.hero else colors.ink
            pen.canvas.drawText(row.label, 312f, ry, paint(bold, 10.5f, labelColor))
            pen.canvas.drawText(doc.money(row.amount), 541f, ry, paint(bold, 10.5f, labelColor, Paint.Align.RIGHT))
            ry += 19f
        }
        y = boxTop + boxH + 30f
        if (doc.settled && doc.paid > 0L) {
            pen.canvas.drawText("Facture soldée à l'émission.", A4_W / 2f, y, paint(true, 10.5f, colors.hero, Paint.Align.CENTER)); y += 18f
        }
        pen.canvas.drawText(doc.thanks, A4_W / 2f, y, paint(false, 11f, colors.ink, Paint.Align.CENTER))
        pen.finish()
        save(document, file)
    }

    // ---------- Modèle Colorée ----------

    private fun writeColoree(file: File, doc: InvoiceDoc, colors: InvoicePdfColors, logo: Bitmap?) {
        val document = PdfDocument()
        val pen = Pen(document, A4_W, A4_H)
        fun footer() {
            pen.canvas.drawText("${doc.legalMention} · Document d'origine conservé par la boutique.",
                A4_W / 2f, A4_H - 24f, paint(false, 8f, colors.muted, Paint.Align.CENTER))
        }
        pen.startPage()
        // Bandeau en dégradé hero → accent.
        val bandPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, A4_W.toFloat(), 0f, colors.hero, colors.accent, Shader.TileMode.CLAMP)
        }
        pen.canvas.drawRect(0f, 0f, A4_W.toFloat(), 104f, bandPaint)
        drawEmblem(pen.canvas, 78f, 52f, 27f, doc, logo, Color.WHITE, colors.accent, Color.WHITE)
        val namePaint = paint(true, 19f, Color.WHITE)
        fitSize(namePaint, doc.shop.name, RIGHT - 120f - 6f, 19f, 11f)
        pen.canvas.drawText(doc.shop.name, 120f, 52f, namePaint)
        doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
            pen.canvas.drawText(it, 120f, 74f, paint(false, 10.5f, Color.WHITE))
        }
        footer()
        var y = 152f
        pen.canvas.drawText("Facture", MARGIN, y, paint(true, 27f, colors.accent))
        pen.canvas.drawText("FACTURE N° : ${doc.number}", RIGHT, 140f, paint(true, 11f, colors.ink, Paint.Align.RIGHT))
        pen.canvas.drawText("Date : ${doc.dateLong}", RIGHT, 158f, paint(false, 10.5f, colors.ink, Paint.Align.RIGHT))
        var ry = 176f
        doc.customerName?.let {
            pen.canvas.drawText("Client : $it", RIGHT, ry, paint(false, 10.5f, colors.ink, Paint.Align.RIGHT)); ry += 18f
        }
        doc.sellerName?.let {
            pen.canvas.drawText("Vendeur : $it", RIGHT, ry, paint(false, 10.5f, colors.muted, Paint.Align.RIGHT))
        }
        y = 208f
        val detailPaint = paint(true, 10.5f, colors.accent, Paint.Align.CENTER).apply { letterSpacing = 0.22f }
        pen.canvas.drawText("DÉTAIL DES ARTICLES", A4_W / 2f, y, detailPaint)
        dashedLine(pen.canvas, MARGIN, RIGHT, y + 9f, colors.line); y += 30f
        doc.lines.forEachIndexed { index, line ->
            if (y + 46f > A4_H - 190f) {
                pen.startPage(); footer()
                pen.canvas.drawText("${doc.shop.name} — Facture ${doc.number} (suite)", MARGIN, 56f, paint(true, 10f, colors.muted))
                y = 76f
            }
            val tint = colors.cardTints[index % colors.cardTints.size]
            pen.canvas.drawRoundRect(RectF(MARGIN, y, RIGHT, y + 46f), 14f, 14f, fillPaint(tint))
            val cardName = paint(true, 12f, colors.ink)
            pen.canvas.drawText(ellipsize(cardName, line.name, 330f), 62f, y + 21f, cardName)
            pen.canvas.drawText("x${line.qty} ${line.unit} · ${line.unitPriceLabel {doc.money(it)}}", 62f, y + 38f, paint(false, 9.5f, colors.muted))
            pen.canvas.drawText(doc.money(line.amount), 533f, y + 29f, paint(true, 12f, colors.ink, Paint.Align.RIGHT))
            y += 56f
        }
        y += 4f
        doc.paymentRows().filter { it.kind != InvoiceRowKind.TOTAL }.forEach { row ->
            val bold = row.kind == InvoiceRowKind.DUE
            pen.canvas.drawText("${row.label} : ${doc.money(row.amount)}", A4_W / 2f, y,
                paint(bold, 10f, if (bold) colors.hero else colors.muted, Paint.Align.CENTER))
            y += 16f
        }
        // Total en pastille pleine, centrée.
        val totalText = "TOTAL ${doc.money(doc.total)}"
        val totalPaint = paint(true, 15f, Color.WHITE, Paint.Align.CENTER)
        val pillW = totalPaint.measureText(totalText) + 64f
        val cx = A4_W / 2f
        pen.canvas.drawRoundRect(RectF(cx - pillW / 2, y, cx + pillW / 2, y + 42f), 21f, 21f, fillPaint(colors.accent))
        pen.canvas.drawText(totalText, cx, y + 27f, totalPaint)
        y += 62f
        if (doc.settled && doc.paid > 0L) {
            pen.canvas.drawText("Facture soldée à l'émission.", cx, y, paint(true, 10f, colors.hero, Paint.Align.CENTER)); y += 18f
        }
        pen.canvas.drawText(doc.thanks, cx, y, paint(false, 11f, colors.accent, Paint.Align.CENTER))
        pen.finish()
        save(document, file)
    }

    // ---------- Modèle Élégante (Chantier 17) ----------

    private fun writeElegante(file: File, doc: InvoiceDoc, colors: InvoicePdfColors, logo: Bitmap?) {
        val document = PdfDocument()
        val pen = Pen(document, A4_W, A4_H)
        fun footer() {
            pen.canvas.drawText("${doc.legalMention} · Document d'origine conservé par la boutique.",
                A4_W / 2f, A4_H - 24f, paint(false, 8f, colors.muted, Paint.Align.CENTER))
        }
        fun tableHeader(top: Float) {
            val h = paint(true, 8.5f, colors.muted)
            pen.canvas.drawText("Article", 50f, top, h)
            pen.canvas.drawText("Quantité", 318f, top, paint(true, 8.5f, colors.muted, Paint.Align.CENTER))
            pen.canvas.drawText("Prix unitaire", 450f, top, paint(true, 8.5f, colors.muted, Paint.Align.RIGHT))
            pen.canvas.drawText("Montant", 545f, top, paint(true, 8.5f, colors.muted, Paint.Align.RIGHT))
            pen.canvas.drawLine(MARGIN, top + 6f, RIGHT, top + 6f, strokePaint(colors.line))
        }
        pen.startPage()
        footer()
        val cx = A4_W / 2f
        // En-tête centré : emblème, nom en lettres classiques, contact.
        drawEmblem(pen.canvas, cx, 62f, 27f, doc, logo, colors.hero, colors.soft, colors.hero)
        val namePaint = serifPaint(true, 20f, colors.ink, Paint.Align.CENTER)
        fitSize(namePaint, doc.shop.name, RIGHT - MARGIN, 20f, 12f)
        pen.canvas.drawText(doc.shop.name, cx, 118f, namePaint)
        var y = 136f
        doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
            pen.canvas.drawText(it, cx, y, paint(false, 10.5f, colors.muted, Paint.Align.CENTER)); y += 18f
        }
        // Double filet : un fin sur toute la largeur, un court et plein au centre.
        pen.canvas.drawLine(MARGIN, y + 4f, RIGHT, y + 4f, strokePaint(colors.line))
        pen.canvas.drawRect(cx - 32f, y + 7f, cx + 32f, y + 9f, fillPaint(colors.hero))
        y += 34f
        val titlePaint = serifPaint(true, 15f, colors.ink, Paint.Align.CENTER).apply { letterSpacing = 0.35f }
        pen.canvas.drawText("FACTURE", cx, y, titlePaint); y += 18f
        pen.canvas.drawText("N° ${doc.number} · ${doc.dateLong}", cx, y, paint(false, 10.5f, colors.muted, Paint.Align.CENTER)); y += 8f
        doc.customerName?.let {
            y += 16f
            pen.canvas.drawText("CLIENT", MARGIN, y, paint(true, 9f, colors.muted)); y += 16f
            pen.canvas.drawText(it, MARGIN, y, paint(false, 12f, colors.ink))
        }
        doc.sellerName?.let {
            y += 16f
            pen.canvas.drawText("Vendeur : $it", MARGIN, y, paint(false, 10.5f, colors.muted))
        }
        y += 26f
        tableHeader(y); y += 25f
        val lineName = serifPaint(false, 11f, colors.ink)
        doc.lines.forEach { line ->
            if (y > A4_H - 200f) {
                pen.startPage(); footer()
                pen.canvas.drawText("${doc.shop.name} — Facture ${doc.number} (suite)", MARGIN, 56f, paint(true, 10f, colors.muted))
                y = 82f; tableHeader(y); y += 25f
            }
            pen.canvas.drawText(ellipsize(lineName, line.name, 232f), 50f, y, lineName)
            val qtyPaint = paint(false, 10.5f, colors.ink, Paint.Align.CENTER)
            fitSize(qtyPaint, "${line.qty} ${line.unit}", 60f, 10.5f, 8f)
            pen.canvas.drawText("${line.qty} ${line.unit}", 318f, y, qtyPaint)
            pen.canvas.drawText(line.unitPriceLabel {moneyNumber(it)}, 450f, y, paint(false, 10.5f, colors.ink, Paint.Align.RIGHT))
            pen.canvas.drawText(moneyNumber(line.amount), 545f, y, paint(true, 10.5f, colors.ink, Paint.Align.RIGHT))
            pen.canvas.drawLine(MARGIN, y + 7f, RIGHT, y + 7f, strokePaint(colors.line))
            y += 21f
        }
        if (doc.lines.any { it.negotiated }) {
            y += 2f
            pen.canvas.drawText("Certains prix ont été négociés à la vente.", MARGIN, y, paint(false, 9f, colors.muted)); y += 8f
        }
        // Totaux sans cadre, à droite, coiffés d'un filet plein.
        val rows = doc.paymentRows()
        val blockH = 13f + rows.size * 19f + 6f
        y += 10f
        if (y + blockH > A4_H - 64f) { pen.startPage(); footer(); y = 70f }
        pen.canvas.drawRect(300f, y, RIGHT, y + 1.5f, fillPaint(colors.hero))
        var ry = y + 13f + 15f
        rows.forEach { row ->
            val total = row.kind == InvoiceRowKind.TOTAL
            val bold = total || row.kind == InvoiceRowKind.DUE
            val labelColor = if (total) colors.hero else colors.ink
            if (total) {
                pen.canvas.drawText(row.label, 312f, ry, serifPaint(true, 12.5f, labelColor))
                pen.canvas.drawText(doc.money(row.amount), 541f, ry, serifPaint(true, 12.5f, labelColor, Paint.Align.RIGHT))
            } else {
                pen.canvas.drawText(row.label, 312f, ry, paint(bold, 11f, labelColor))
                pen.canvas.drawText(doc.money(row.amount), 541f, ry, paint(bold, 11f, labelColor, Paint.Align.RIGHT))
            }
            ry += 19f
        }
        y += blockH + 22f
        if (doc.settled && doc.paid > 0L) {
            pen.canvas.drawText("Facture soldée à l'émission.", cx, y, paint(true, 10.5f, colors.hero, Paint.Align.CENTER)); y += 18f
        }
        pen.canvas.drawText(doc.thanks, cx, y, serifPaint(false, 11.5f, colors.ink, Paint.Align.CENTER, italic = true))
        pen.finish()
        save(document, file)
    }

    // ---------- Modèle Moderne (Chantier 17) ----------

    private fun writeModerne(file: File, doc: InvoiceDoc, colors: InvoicePdfColors, logo: Bitmap?) {
        val document = PdfDocument()
        val pen = Pen(document, A4_W, A4_H)
        fun footer() {
            pen.canvas.drawText("${doc.legalMention} · Document d'origine conservé par la boutique.",
                A4_W / 2f, A4_H - 24f, paint(false, 8f, colors.muted, Paint.Align.CENTER))
        }
        fun tableHeader(top: Float) {
            pen.canvas.drawRect(MARGIN, top - 15f, RIGHT, top + 9f, fillPaint(colors.accent))
            val h = paint(true, 9f, Color.WHITE)
            pen.canvas.drawText("Article", 50f, top, h)
            pen.canvas.drawText("Quantité", 318f, top, paint(true, 9f, Color.WHITE, Paint.Align.CENTER))
            pen.canvas.drawText("Prix unitaire", 450f, top, paint(true, 9f, Color.WHITE, Paint.Align.RIGHT))
            pen.canvas.drawText("Montant", 545f, top, paint(true, 9f, Color.WHITE, Paint.Align.RIGHT))
        }
        pen.startPage()
        footer()
        // Bandeau plein : titre en grand, numéro dessous, date à droite.
        pen.canvas.drawRect(0f, 0f, A4_W.toFloat(), 96f, fillPaint(colors.hero))
        pen.canvas.drawText("FACTURE", MARGIN, 54f, paint(true, 25f, Color.WHITE))
        pen.canvas.drawText("N° ${doc.number}", MARGIN, 76f, paint(false, 11f, Color.argb(217, 255, 255, 255)))
        val datePaint = paint(false, 10.5f, Color.WHITE, Paint.Align.RIGHT)
        fitSize(datePaint, doc.dateLong, 210f, 10.5f, 8f)
        pen.canvas.drawText(doc.dateLong, RIGHT, 54f, datePaint)
        // Identité de la boutique sous le bandeau.
        drawEmblem(pen.canvas, 66f, 138f, 21f, doc, logo, colors.hero, colors.soft, colors.hero)
        val namePaint = paint(true, 15f, colors.ink)
        fitSize(namePaint, doc.shop.name, RIGHT - 100f - 6f, 15f, 10f)
        pen.canvas.drawText(doc.shop.name, 100f, 134f, namePaint)
        doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
            pen.canvas.drawText(it, 100f, 152f, paint(false, 10.5f, colors.muted))
        }
        var y = 182f
        doc.customerName?.let {
            pen.canvas.drawText("Client : $it", MARGIN, y, paint(false, 11f, colors.ink)); y += 17f
        }
        doc.sellerName?.let {
            pen.canvas.drawText("Vendeur : $it", MARGIN, y, paint(false, 10.5f, colors.muted)); y += 17f
        }
        y += 8f
        tableHeader(y); y += 25f
        val lineName = paint(false, 10.5f, colors.ink)
        doc.lines.forEachIndexed { index, line ->
            if (y > A4_H - 200f) {
                pen.startPage(); footer()
                pen.canvas.drawText("${doc.shop.name} — Facture ${doc.number} (suite)", MARGIN, 56f, paint(true, 10f, colors.muted))
                y = 82f; tableHeader(y); y += 25f
            }
            if (index % 2 == 1) {
                pen.canvas.drawRoundRect(RectF(MARGIN, y - 13f, RIGHT, y + 7f), 4f, 4f, fillPaint(colors.soft))
            }
            pen.canvas.drawText(ellipsize(lineName, line.name, 232f), 50f, y, lineName)
            val qtyPaint = paint(false, 10.5f, colors.ink, Paint.Align.CENTER)
            fitSize(qtyPaint, "${line.qty} ${line.unit}", 60f, 10.5f, 8f)
            pen.canvas.drawText("${line.qty} ${line.unit}", 318f, y, qtyPaint)
            pen.canvas.drawText(line.unitPriceLabel {moneyNumber(it)}, 450f, y, paint(false, 10.5f, colors.ink, Paint.Align.RIGHT))
            pen.canvas.drawText(moneyNumber(line.amount), 545f, y, paint(true, 10.5f, colors.ink, Paint.Align.RIGHT))
            y += 20f
        }
        if (doc.lines.any { it.negotiated }) {
            y += 2f
            pen.canvas.drawText("Certains prix ont été négociés à la vente.", MARGIN, y, paint(false, 9f, colors.muted)); y += 8f
        }
        y += 8f
        // Lignes de paiement hors total, puis le total en grand bloc plein.
        val otherRows = doc.paymentRows().filter { it.kind != InvoiceRowKind.TOTAL }
        val tailH = otherRows.size * 17f + 34f + 30f
        if (y + tailH > A4_H - 64f) { pen.startPage(); footer(); y = 70f }
        otherRows.forEach { row ->
            val bold = row.kind == InvoiceRowKind.DUE
            pen.canvas.drawText(row.label, MARGIN, y, paint(bold, 11f, colors.ink))
            pen.canvas.drawText(doc.money(row.amount), 545f, y, paint(bold, 11f, colors.ink, Paint.Align.RIGHT))
            y += 17f
        }
        pen.canvas.drawRoundRect(RectF(MARGIN, y, RIGHT, y + 34f), 8f, 8f, fillPaint(colors.hero))
        pen.canvas.drawText("TOTAL", 54f, y + 22f, paint(true, 13f, Color.WHITE))
        pen.canvas.drawText(doc.money(doc.total), 541f, y + 22f, paint(true, 15f, Color.WHITE, Paint.Align.RIGHT))
        y += 52f
        if (doc.settled && doc.paid > 0L) {
            pen.canvas.drawText("Facture soldée à l'émission.", A4_W / 2f, y, paint(true, 10.5f, colors.hero, Paint.Align.CENTER)); y += 18f
        }
        pen.canvas.drawText(doc.thanks, A4_W / 2f, y, paint(false, 11f, colors.ink, Paint.Align.CENTER))
        pen.finish()
        save(document, file)
    }

    // ---------- Modèle Boutique (Chantier 17) ----------

    private fun writeBoutique(file: File, doc: InvoiceDoc, colors: InvoicePdfColors, logo: Bitmap?) {
        val document = PdfDocument()
        val pen = Pen(document, A4_W, A4_H)
        fun pageBackground() {
            pen.canvas.drawRect(0f, 0f, A4_W.toFloat(), A4_H.toFloat(), fillPaint(colors.soft))
        }
        fun footer() {
            pen.canvas.drawText("${doc.legalMention} · Document d'origine conservé par la boutique.",
                A4_W / 2f, A4_H - 24f, paint(false, 8f, colors.muted, Paint.Align.CENTER))
        }
        pen.startPage()
        pageBackground()
        footer()
        // Identité de la boutique sur le fond teinté.
        drawEmblem(pen.canvas, 74f, 50f, 25f, doc, logo, colors.hero, Color.WHITE, colors.hero)
        val namePaint = paint(true, 18f, colors.hero)
        fitSize(namePaint, doc.shop.name, RIGHT - 112f - 6f, 18f, 11f)
        pen.canvas.drawText(doc.shop.name, 112f, 48f, namePaint)
        doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
            pen.canvas.drawText(it, 112f, 68f, paint(false, 10.5f, colors.muted))
        }
        // Bandeau plein : numéro à gauche, date à droite.
        pen.canvas.drawRoundRect(RectF(MARGIN, 88f, RIGHT, 118f), 10f, 10f, fillPaint(colors.hero))
        pen.canvas.drawText("Facture ${doc.number}", 56f, 107f, paint(true, 11.5f, Color.WHITE))
        val stripDate = paint(false, 10.5f, Color.WHITE, Paint.Align.RIGHT)
        fitSize(stripDate, doc.dateLong, 200f, 10.5f, 8f)
        pen.canvas.drawText(doc.dateLong, 539f, 107f, stripDate)
        var y = 132f
        // Carte client / vendeur, si l'un des deux est connu.
        if (doc.customerName != null || doc.sellerName != null) {
            val cardH = 24f + (if (doc.customerName != null) 16f else 0f) +
                (if (doc.sellerName != null) (if (doc.customerName != null) 3f else 0f) + 14f else 0f)
            pen.canvas.drawRoundRect(RectF(MARGIN, y, RIGHT, y + cardH), 12f, 12f, fillPaint(Color.WHITE))
            var cy = y + 21f
            doc.customerName?.let {
                pen.canvas.drawText("Client : $it", 56f, cy, paint(true, 11.5f, colors.ink)); cy += 16f
            }
            doc.sellerName?.let {
                if (doc.customerName != null) cy += 3f
                pen.canvas.drawText("Vendeur : $it", 56f, cy, paint(false, 10f, colors.muted))
            }
            y += cardH + 10f
        }
        // Carte des articles : segments par page, le fond blanc de chaque
        // segment est dessiné avant ses lignes (hauteurs calculées).
        val negotiated = doc.lines.any { it.negotiated }
        var index = 0
        while (index < doc.lines.size) {
            val limit = A4_H - 60f
            val avail = limit - y
            var count = 0
            while (index + count < doc.lines.size) {
                val n = count + 1
                val isLast = index + n == doc.lines.size
                val h = 24f + n * 30f + (n - 1) * 17f + if (isLast && negotiated) 20f else 0f
                if (h <= avail) count = n else break
            }
            if (count == 0) {
                pen.startPage(); pageBackground(); footer()
                pen.canvas.drawText("${doc.shop.name} — Facture ${doc.number} (suite)", MARGIN, 40f, paint(true, 10f, colors.muted))
                y = 52f
                continue
            }
            val isLastSegment = index + count == doc.lines.size
            val cardH = 24f + count * 30f + (count - 1) * 17f + if (isLastSegment && negotiated) 20f else 0f
            pen.canvas.drawRoundRect(RectF(MARGIN, y, RIGHT, y + cardH), 12f, 12f, fillPaint(Color.WHITE))
            var ly = y + 12f
            for (i in 0 until count) {
                val line = doc.lines[index + i]
                if (i > 0) {
                    pen.canvas.drawLine(56f, ly + 8f, 539f, ly + 8f, strokePaint(colors.line))
                    ly += 17f
                }
                val cardName = paint(true, 11.5f, colors.ink)
                pen.canvas.drawText(ellipsize(cardName, line.name, 330f), 56f, ly + 13f, cardName)
                pen.canvas.drawText("x${line.qty} ${line.unit} · ${line.unitPriceLabel {doc.money(it)}}", 56f, ly + 26f, paint(false, 9.5f, colors.muted))
                pen.canvas.drawText(doc.money(line.amount), 539f, ly + 20f, paint(true, 12f, colors.ink, Paint.Align.RIGHT))
                ly += 30f
            }
            if (isLastSegment && negotiated) {
                pen.canvas.drawText("Certains prix ont été négociés à la vente.", 56f, ly + 14f, paint(false, 9f, colors.muted))
            }
            y += cardH + 10f
            index += count
        }
        // Carte des paiements, entière sur une page.
        val rows = doc.paymentRows()
        val payH = 24f + rows.size * 16f + (rows.size - 1) * 5f
        if (y + payH > A4_H - 60f) {
            pen.startPage(); pageBackground(); footer(); y = 52f
        }
        pen.canvas.drawRoundRect(RectF(MARGIN, y, RIGHT, y + payH), 12f, 12f, fillPaint(Color.WHITE))
        var py = y + 24f
        rows.forEachIndexed { i, row ->
            if (i > 0) py += 5f
            val total = row.kind == InvoiceRowKind.TOTAL
            val bold = total || row.kind == InvoiceRowKind.DUE
            val rowColor = if (total) colors.hero else colors.ink
            val size = if (total) 12f else 11f
            pen.canvas.drawText(row.label, 56f, py, paint(bold, size, rowColor))
            pen.canvas.drawText(doc.money(row.amount), 539f, py, paint(bold, size, rowColor, Paint.Align.RIGHT))
            py += 16f
        }
        y += payH + 12f
        if (doc.settled && doc.paid > 0L) {
            pen.canvas.drawText("Facture soldée à l'émission.", A4_W / 2f, y + 8f, paint(true, 10.5f, colors.hero, Paint.Align.CENTER)); y += 20f
        }
        pen.canvas.drawText(doc.thanks, A4_W / 2f, y + 12f, paint(true, 12.5f, colors.hero, Paint.Align.CENTER))
        pen.finish()
        save(document, file)
    }

    // ---------- Modèle Ticket ----------

    private const val TICKET_W = 300
    private fun ticketLineSub(line: InvoiceDocLine): Boolean = line.qty != "1"

    private fun ticketHeight(doc: InvoiceDoc): Int {
        var h = 30f // marge haute
        h += 52f // emblème
        h += 20f // nom
        if (doc.shop.addressLine().isNotBlank()) h += 13f
        if (doc.shop.phone.isNotBlank()) h += 13f
        // Modification n° 8 — établissement : courriel et NIU sous
        // l'adresse du ticket, seulement quand ils sont renseignés.
        if (doc.shop.email.isNotBlank()) h += 13f
        if (doc.shop.niu.isNotBlank()) h += 13f
        h += 20f // séparateur + numéro
        h += 14f // date
        if (doc.customerName != null) h += 14f
        if (doc.sellerName != null) h += 14f
        h += 15f // séparateur
        doc.lines.forEach { h += 16f + if (ticketLineSub(it)) 11f else 0f }
        h += 15f // séparateur
        h += doc.paymentRows().size * 16f
        if (doc.settled && doc.paid > 0L) h += 14f
        h += 18f // merci
        h += 26f // mention légale (deux lignes)
        h += 16f // marge basse
        return h.toInt() + 4
    }

    private fun writeTicket(file: File, doc: InvoiceDoc, colors: InvoicePdfColors, logo: Bitmap?) {
        val document = PdfDocument()
        val pen = Pen(document, TICKET_W, ticketHeight(doc))
        pen.startPage()
        val canvas = pen.canvas
        val cx = TICKET_W / 2f
        val left = 24f
        val rightEdge = TICKET_W - 24f
        var y = 30f
        drawEmblem(canvas, cx, y + 20f, 20f, doc, logo, colors.hero, colors.soft, colors.hero)
        y += 52f
        val namePaint = paint(true, 14f, colors.ink, Paint.Align.CENTER)
        fitSize(namePaint, doc.shop.name, rightEdge - left, 14f, 9f)
        canvas.drawText(doc.shop.name, cx, y, namePaint); y += 6f
        doc.shop.addressLine().takeIf { it.isNotBlank() }?.let {
            val p = paint(false, 9f, colors.muted, Paint.Align.CENTER)
            canvas.drawText(ellipsize(p, it, rightEdge - left), cx, y + 13f, p); y += 13f
        }
        doc.shop.phone.trim().takeIf { it.isNotBlank() }?.let {
            canvas.drawText(it, cx, y + 13f, paint(false, 9f, colors.muted, Paint.Align.CENTER)); y += 13f
        }
        // Modification n° 8 — établissement : courriel et NIU sous
        // l'adresse du ticket, seulement quand ils sont renseignés.
        doc.shop.email.trim().takeIf { it.isNotBlank() }?.let {
            val p = paint(false, 9f, colors.muted, Paint.Align.CENTER)
            canvas.drawText(ellipsize(p, it, rightEdge - left), cx, y + 13f, p); y += 13f
        }
        doc.shop.niu.trim().takeIf { it.isNotBlank() }?.let {
            canvas.drawText("NIU : $it", cx, y + 13f, paint(false, 9f, colors.muted, Paint.Align.CENTER)); y += 13f
        }
        y += 4f
        dashedLine(canvas, left, rightEdge, y, colors.line); y += 16f
        canvas.drawText("FACTURE ${doc.number}", cx, y, paint(true, 11.5f, colors.ink, Paint.Align.CENTER)); y += 16f
        canvas.drawText(doc.dateLong, cx, y, paint(false, 9.5f, colors.muted, Paint.Align.CENTER)); y += 14f
        doc.customerName?.let {
            canvas.drawText("Client : $it", cx, y, paint(false, 9.5f, colors.ink, Paint.Align.CENTER)); y += 14f
        }
        doc.sellerName?.let {
            canvas.drawText("Vendeur : $it", cx, y, paint(false, 9.5f, colors.muted, Paint.Align.CENTER)); y += 14f
        }
        dashedLine(canvas, left, rightEdge, y, colors.line); y += 15f
        doc.lines.forEach { line ->
            val nameP = paint(false, 10f, colors.ink)
            canvas.drawText(ellipsize(nameP, line.name, 168f), left, y, nameP)
            canvas.drawText(doc.money(line.amount), rightEdge, y, paint(true, 10f, colors.ink, Paint.Align.RIGHT))
            if (ticketLineSub(line)) {
                y += 11f
                canvas.drawText("${line.qty} ${line.unit} × ${line.unitPriceLabel {moneyNumber(it)}}", left, y, paint(false, 8f, colors.muted))
            }
            y += 16f
        }
        dashedLine(canvas, left, rightEdge, y, colors.line); y += 15f
        doc.paymentRows().forEach { row ->
            val bold = row.kind == InvoiceRowKind.TOTAL || row.kind == InvoiceRowKind.DUE
            val size = if (row.kind == InvoiceRowKind.TOTAL) 12f else 10.5f
            canvas.drawText(row.label, left, y, paint(bold, size, colors.ink))
            canvas.drawText(doc.money(row.amount), rightEdge, y, paint(bold, size, colors.ink, Paint.Align.RIGHT))
            y += 16f
        }
        if (doc.settled && doc.paid > 0L) {
            canvas.drawText("Facture soldée à l'émission.", cx, y, paint(true, 9.5f, colors.hero, Paint.Align.CENTER)); y += 14f
        }
        canvas.drawText(doc.thanks, cx, y + 4f, paint(false, 10f, colors.ink, Paint.Align.CENTER)); y += 18f
        canvas.drawText(doc.legalMention, cx, y, paint(false, 7.5f, colors.muted, Paint.Align.CENTER)); y += 11f
        canvas.drawText("Document d'origine conservé par la boutique.", cx, y, paint(false, 7.5f, colors.muted, Paint.Align.CENTER))
        pen.finish()
        save(document, file)
    }
}
