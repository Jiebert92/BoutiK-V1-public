package cm.multicommerce.client

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File

/**
 * Production et partage des fichiers d'export (EXP-002). Le PDF est
 * dessiné avec l'API plateforme (aucune dépendance ajoutée) ; le partage
 * passe par un FileProvider limité au dossier cache/exports.
 */
object ExportFiles {
    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun writeText(context: Context, name: String, content: String): File {
        val file = File(exportsDir(context), name)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun writePdf(context: Context, name: String, data: ReportData): File {
        val file = File(exportsDir(context), name)
        ReportPdf.write(file, data)
        return file
    }

    /** VF-6 — PDF d'une facture selon le modèle choisi par la boutique. */
    fun writeInvoicePdf(
        context: Context, name: String, doc: InvoiceDoc,
        template: InvoiceTemplate, colors: InvoicePdfColors, logo: android.graphics.Bitmap?
    ): File {
        // A unique path prevents a later share from replacing an already granted URI.
        val file = File(exportsDir(context), "${java.util.UUID.randomUUID()}-${File(name).name}")
        try {
            InvoicePdf.write(file, doc, template, colors, logo)
            check(file.length()>0) {"INVOICE_EXPORT_EMPTY"}
            return file
        } catch(error: Exception) {
            file.delete();throw error
        }
    }

    fun share(context: Context, file: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}

/** Mise en page A4 simple : en-tête boutique, synthèse puis détail. */
object ReportPdf {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 42f
    private const val LINE_HEIGHT = 17f

    fun write(file: File, data: ReportData) {
        val document = PdfDocument()
        val title = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 15f }
        val head = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 11.5f }
        val body = Paint().apply { typeface = Typeface.DEFAULT; textSize = 11f }
        val small = Paint().apply { typeface = Typeface.DEFAULT; textSize = 9f }
        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { document.finishPage(it) }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = document.startPage(info)
            y = MARGIN + 14f
            page!!.canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN - 44f, PAGE_HEIGHT - 22f, small)
        }
        fun draw(text: String, paint: Paint, gapAfter: Float = 0f) {
            if (y > PAGE_HEIGHT - MARGIN) newPage()
            page!!.canvas.drawText(text, MARGIN, y, paint)
            y += LINE_HEIGHT + gapAfter
        }
        newPage()
        draw("Rapport commercial — non fiscal", title, 4f)
        draw("${data.shopName} · code ${data.shopCode}", head)
        draw("Période : ${ReportDocument.periodLabel(data)}", body)
        draw("Calculé le ${instantLabel(data.generatedAt)}", body, 8f)
        draw("Synthèse", head, 2f)
        draw("Nombre de ventes : ${data.salesCount}", body)
        draw("Total des ventes : ${moneyText(data.salesTotal)}", body)
        data.operatingActual?.let {
            draw("${ReportDocument.OPERATING_LABEL} : ${moneyText(it)}", body)
            draw(ReportDocument.OPERATING_SCOPE, small)
        }
        ReportDocument.operatingWarning(data)?.let {draw(it,small)}
        draw("Créances actuelles (toutes périodes) : ${moneyText(data.dueNow)}", body, 8f)
        draw("Détail des encaissements", head, 2f)
        if (data.payments.isEmpty()) draw("Aucun encaissement sur la période.", body)
        else data.payments.forEach { (method, amount) ->
            draw("${ReportDocument.methodLabel(method)} : ${moneyText(amount)}", body)
        }
        y += 6f
        draw("Les encaissements suivent la date de paiement.", small)
        draw("Les créances sont le solde actuel, pas un solde historique de fin de période.", small)
        page?.let { document.finishPage(it) }
        file.outputStream().use { document.writeTo(it) }
        document.close()
    }
}
