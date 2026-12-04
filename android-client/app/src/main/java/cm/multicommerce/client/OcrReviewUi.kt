package cm.multicommerce.client

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Modification n° 6 — interface d'import d'une facture par OCR.
 *
 * Flux : capture (appareil photo ou import, via [PendingDocumentCapture]
 * de PhotoComponents.kt — même normalisation 1200 px, même cache) ->
 * lecture par [OcrEngine] -> analyse par [OcrInvoiceParser] -> RELECTURE
 * ici (chaque valeur est modifiable, chaque ligne supprimable) ->
 * application au brouillon du parcours via [onApply].
 *
 * RÈGLE ABSOLUE : cette interface ne valide et n'enregistre rien. Elle
 * remet un [OcrDraftResult] à l'hôte (SupplyJourney), qui pré-remplit son
 * brouillon ; l'utilisateur repasse ensuite par le parcours normal pour
 * vérifier et corriger, et rien n'est écrit en base avant l'enregistrement
 * explicite du parcours. Les lignes à faible confiance restent marquées
 * « À vérifier » jusque dans la liste des articles.
 *
 * Textes en français en clair ici : les ressources `R.string.ui_*` sont
 * générées et hors périmètre de cette modification ; à externaliser
 * lors d'une passe de localisation.
 */

/** Une ligne lue, éditable par l'utilisateur pendant la relecture. */
class OcrDraftLine(parsed: OcrInvoiceLine) {
    var designation by mutableStateOf(parsed.designation)
    var quantity by mutableStateOf(parsed.quantity)
    var unitPrice by mutableStateOf(parsed.unitPrice)
    var lineTotal by mutableStateOf(parsed.lineTotal)
    var confidence by mutableStateOf(parsed.confidence)
    var matchedProductId by mutableStateOf(parsed.matchedProductId)
    val rawText: String = parsed.rawText
}

/** Ce que la relecture remet à l'hôte : fournisseur lu, lignes éditées,
 * et fichier source (cache) — à supprimer par l'hôte après usage, une
 * fois copié comme justificatif si l'hôte le souhaite. */
data class OcrDraftResult(val supplierName: String?,val lines: List<OcrDraftLine>,val sourceFile: File?)

/** Décodage borné d'un fichier image pour l'OCR (plus grand côté 2048 px). */
suspend fun decodeOcrBitmap(file: File,maxDimension: Int = 2048): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
        BitmapFactory.decodeFile(file.absolutePath,bounds)
        if(bounds.outWidth<1 || bounds.outHeight<1) return@runCatching null
        var sample=1
        while(bounds.outWidth/sample>maxDimension || bounds.outHeight/sample>maxDimension) sample*=2
        BitmapFactory.decodeFile(file.absolutePath,BitmapFactory.Options().apply {inSampleSize=sample})
    }.getOrNull()
}

@Composable fun OcrConfidenceBadge(confidence: OcrFieldConfidence) {
    val c=MaterialTheme.colorScheme
    Text(if(confidence==OcrFieldConfidence.RECOGNIZED) "Reconnu" else "À vérifier",
        fontSize=11.sp,fontWeight=FontWeight.SemiBold,
        color=if(confidence==OcrFieldConfidence.RECOGNIZED) c.primary else c.error)
}

/**
 * Section d'import OCR à placer en tête d'un parcours de création
 * (commande fournisseur). [suppliers] et [items] servent au
 * rapprochement par nom ; [onApply] reçoit le brouillon relu.
 */
@Composable fun OcrInvoiceImportSection(busy: Boolean,suppliers: List<JSONObject>,items: List<JSONObject>,
    onApply: (OcrDraftResult)->Unit) {
    val scope=rememberCoroutineScope()
    var pendingPath by remember {mutableStateOf<String?>(null)}
    var running by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf("")}
    var invoice by remember {mutableStateOf<OcrInvoice?>(null)}
    var matchedSupplierName by remember {mutableStateOf<String?>(null)}
    var showRaw by remember {mutableStateOf(false)}
    val draftLines=remember {mutableStateListOf<OcrDraftLine>()}

    fun readInvoice() {
        val path=pendingPath ?: return
        if(running) return
        running=true;error=""
        scope.launch {
            val bitmap=decodeOcrBitmap(File(path))
            if(bitmap==null) {error=OcrFailureReason.IMAGE_UNREADABLE.messageFr();running=false;return@launch}
            val engine=OcrEngines.create()
            try {
                when(val outcome=engine.recognize(bitmap)) {
                    is OcrOutcome.Failure -> error=outcome.reason.messageFr()
                    is OcrOutcome.Success -> {
                        val parsed=OcrInvoiceParser.parse(outcome.result,
                            items.map {it.getString("product") to catalogItemName(it)})
                        if(parsed.lines.isEmpty() && parsed.supplierName==null) {
                            error=OcrFailureReason.NO_TEXT_FOUND.messageFr()
                        } else {
                            invoice=parsed
                            draftLines.clear()
                            draftLines.addAll(parsed.lines.map {OcrDraftLine(it)})
                            matchedSupplierName=parsed.supplierName?.let {name ->
                                val wanted=normalizeOcrName(name)
                                suppliers.firstOrNull {supplier ->
                                    val candidate=normalizeOcrName(supplier.getString("name"))
                                    candidate.isNotBlank() && (candidate==wanted || candidate.contains(wanted) || wanted.contains(candidate))
                                }?.getString("name")
                            }
                            showRaw=false
                        }
                    }
                }
            } finally {
                engine.close()
                runCatching {if(!bitmap.isRecycled) bitmap.recycle()}
                running=false
            }
        }
    }

    fun applyDraft() {
        val current=invoice ?: return
        val file=pendingPath?.let {File(it)}?.takeIf {it.isFile}
        onApply(OcrDraftResult(current.supplierName,draftLines.toList(),file))
        invoice=null;draftLines.clear();pendingPath=null;matchedSupplierName=null;error="";showRaw=false
    }

    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Importer une facture (OCR)",style=MaterialTheme.typography.titleMedium)
        Text("Photographiez ou importez la facture du fournisseur : la lecture pré-remplit le brouillon (fournisseur, articles, quantités, prix). Vous vérifiez tout avant d’enregistrer — rien n’est validé seul, et les lignes douteuses restent marquées « À vérifier ».",
            fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        PendingDocumentCapture(busy || running,pendingPath,{next ->
            pendingPath=next
            invoice=null;draftLines.clear();matchedSupplierName=null;error="";showRaw=false
        })
        if(pendingPath!=null && invoice==null) {
            Button(enabled=!busy && !running,onClick={readInvoice()},modifier=Modifier.fillMaxWidth()) {
                Text(if(running) "Lecture en cours…" else "Lire la facture")
            }
        }
        OpalineError(error)
    }

    invoice?.let {current ->
        OpalineDialog(onDismissRequest={if(!running) {invoice=null;draftLines.clear()}},
            title={Text("Facture lue — vérifiez avant d’appliquer")},
            text={
                Column(Modifier.heightIn(max=560.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    val supplierName=current.supplierName
                    if(supplierName!=null) {
                        Text("Fournisseur lu : $supplierName",style=MaterialTheme.typography.titleSmall)
                        if(matchedSupplierName!=null) Text("Rapproché du fournisseur : $matchedSupplierName",
                            fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
                        else Text("Fournisseur non reconnu : choisissez-le dans la liste des fournisseurs après application.",
                            fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    } else Text("Fournisseur non lu sur cette facture.",
                        fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    current.totalAmount?.let {Text("Total lu : $it — à titre indicatif, le total est recalculé à partir des lignes.",
                        fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                    if(draftLines.isEmpty()) Text("Aucune ligne d’article n’a été reconnue : ajoutez les articles à la main à l’étape suivante.",
                        fontSize=12.sp,color=MaterialTheme.colorScheme.error)
                    draftLines.forEachIndexed {index,line ->
                        key(line) {
                            OpalineCard(Modifier.fillMaxWidth()) {
                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    Text("Ligne ${index+1}",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                                    OcrConfidenceBadge(line.confidence)
                                    TextButton(enabled=!running,onClick={draftLines.remove(line)}) {Text("Retirer")}
                                }
                                OpalineField(line.designation,{line.designation=it},"Désignation *")
                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    OpalineField(line.quantity,{line.quantity=it},"Quantité",Modifier.weight(1f),keyboard=KeyboardType.Decimal)
                                    OpalineField(line.unitPrice,{line.unitPrice=it},"Prix unitaire",Modifier.weight(1f),keyboard=KeyboardType.Decimal)
                                    OpalineField(line.lineTotal,{line.lineTotal=it},"Total",Modifier.weight(1f),keyboard=KeyboardType.Decimal)
                                }
                                line.matchedProductId?.let {matchedId ->
                                    val name=items.firstOrNull {it.getString("product")==matchedId}?.let(::catalogItemName)
                                    if(name!=null) Text("Rapproché de l’article : $name",
                                        fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
                                }
                                Text("Lu : ${line.rawText}",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TextButton(onClick={showRaw=!showRaw}) {Text(if(showRaw) "Masquer le texte lu" else "Voir le texte lu")}
                    if(showRaw) Text(current.rawText,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton={Button(enabled=!running && (draftLines.isNotEmpty() || current.supplierName!=null),
                onClick={applyDraft()}) {Text("Appliquer au brouillon")}},
            dismissButton={TextButton(onClick={invoice=null;draftLines.clear()}) {Text("Annuler")}},
            wide=true)
    }
}
