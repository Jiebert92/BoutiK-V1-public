package cm.multicommerce.client

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Modification n° 6 — OCR au cœur de l'application.
 *
 * MOTEUR RETENU : ML Kit Text Recognition v2, modèle latin EMBARQUÉ
 * (`com.google.mlkit:text-recognition:16.0.1`, voir app/build.gradle.kts).
 *
 * Pourquoi pas tess-two (`com.rmtheis:tess-two:9.1.0`, pourtant résolvable
 * sur Maven Central) :
 * - projet ARCHIVÉ, non maintenu depuis octobre 2019 (dernière version
 *   9.1.0, février 2021, Tesseract 4.1.1) ;
 * - ses bibliothèques natives (.so) sont alignées sur des pages de 4 Ko :
 *   sur les appareils à pages de 16 Ko (Android 15+, et l'app cible
 *   l'API 36), le chargement natif échoue et l'app plante à la première
 *   lecture — problème prévisible et non corrigeable sans recompiler les
 *   natives, hors périmètre ;
 * - la seule voie Tesseract maintenue (Tesseract4Android) est publiée sur
 *   JitPack, ce qui exigerait d'ajouter un dépôt dans settings.gradle
 *   (fichier hors périmètre de cette modification).
 *
 * Le modèle latin ML Kit est EMBARQUÉ dans l'APK : la reconnaissance est
 * 100 % hors ligne, dès la première utilisation, sans services Google
 * Play et sans téléchargement (le latin couvre le français et l'anglais).
 * Rien ne sort du téléphone. Coût : environ +30 Mo sur l'APK (modèle
 * pour toutes les ABI). ML Kit est un SDK Google fermé ; ses journaux
 * d'usage anonymisés peuvent être envoyés à Google (firebaselogging) —
 * ce n'est pas le contenu des documents.
 *
 * Ce fichier ne connaît que l'OCR générique (image -> texte + positions).
 * L'interprétation « facture fournisseur » vit dans [OcrInvoiceParser],
 * l'interface de relecture dans [OcrReviewUi.kt]. Le moteur est
 * remplaçable ici sans toucher aux écrans : [OcrEngines.create] est le
 * seul point de choix.
 */

/** Un mot reconnu, avec sa confiance (0..1) et sa position approximative. */
data class OcrWord(val text: String,val confidence: Float,val left: Int,val top: Int,val right: Int,val bottom: Int)

/** Une ligne de texte reconnue, triée en ordre de lecture (haut puis gauche). */
data class OcrLine(val text: String,val words: List<OcrWord>,val top: Int,val left: Int) {
    /** Confiance moyenne des mots de la ligne (0 si aucun mot noté). */
    val meanConfidence: Float get() =
        if(words.isEmpty()) 0f else words.sumOf {it.confidence.toDouble()}.toFloat()/words.size
}

/** Résultat brut d'une lecture : lignes en ordre de lecture + texte complet. */
data class OcrResult(val lines: List<OcrLine>,val rawText: String)

/** Pourquoi une lecture a échoué (message français via [messageFr]). */
enum class OcrFailureReason { ENGINE_UNAVAILABLE, IMAGE_UNREADABLE, NO_TEXT_FOUND, UNKNOWN }

fun OcrFailureReason.messageFr(): String = when(this) {
    OcrFailureReason.ENGINE_UNAVAILABLE -> "La lecture de texte n’est pas disponible sur cet appareil pour le moment. Saisissez la facture à la main : votre brouillon est conservé."
    OcrFailureReason.IMAGE_UNREADABLE -> "Cette image n’a pas pu être lue. Reprenez la photo bien à plat, avec un bon éclairage, ou importez un autre fichier."
    OcrFailureReason.NO_TEXT_FOUND -> "Aucun texte lisible sur cette image. Vérifiez que la facture est nette et bien cadrée, puis réessayez."
    OcrFailureReason.UNKNOWN -> "La lecture de la facture a échoué. Saisissez-la à la main : votre brouillon est conservé."
}

sealed interface OcrOutcome {
    data class Success(val result: OcrResult) : OcrOutcome
    data class Failure(val reason: OcrFailureReason,val detail: String? = null) : OcrOutcome
}

/** Contrat minimal d'un moteur OCR : il ne fait que lire une image. */
interface OcrEngine {
    suspend fun recognize(bitmap: Bitmap): OcrOutcome
    fun close()
}

/** Point de choix du moteur : aujourd'hui ML Kit embarqué, voir l'en-tête. */
object OcrEngines {
    fun create(): OcrEngine = MlKitOcrEngine()
}

/** Moteur ML Kit (modèle latin embarqué). Aucun réseau, aucun Play Services. */
class MlKitOcrEngine : OcrEngine {
    private var recognizer: TextRecognizer? = null

    private fun client(): TextRecognizer? {
        if(recognizer==null) recognizer=runCatching {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        }.getOrNull()
        return recognizer
    }

    override suspend fun recognize(bitmap: Bitmap): OcrOutcome = withContext(Dispatchers.Default) {
        val client=client() ?: return@withContext OcrOutcome.Failure(OcrFailureReason.ENGINE_UNAVAILABLE)
        val image=runCatching {InputImage.fromBitmap(bitmap.fitWithin(2048),0)}.getOrNull()
            ?: return@withContext OcrOutcome.Failure(OcrFailureReason.IMAGE_UNREADABLE)
        try {
            val text=suspendCancellableCoroutine<com.google.mlkit.vision.text.Text> {cont ->
                client.process(image)
                    .addOnSuccessListener {cont.resume(it)}
                    .addOnFailureListener {cont.resumeWithException(it)}
            }
            val lines=text.textBlocks
                .flatMap {block -> block.lines.map {line ->
                    val box=line.boundingBox
                    val words=line.elements.map {element ->
                        val eBox=element.boundingBox ?: box
                        OcrWord(element.text,element.confidence,
                            eBox?.left ?: 0,eBox?.top ?: 0,eBox?.right ?: 0,eBox?.bottom ?: 0)
                    }
                    OcrLine(line.text,words,box?.top ?: 0,box?.left ?: 0)
                }}
                .filter {it.text.isNotBlank()}
                .sortedWith(compareBy({it.top},{it.left}))
            if(lines.isEmpty()) OcrOutcome.Failure(OcrFailureReason.NO_TEXT_FOUND)
            else OcrOutcome.Success(OcrResult(lines,lines.joinToString("\n") {it.text}))
        } catch(e: kotlinx.coroutines.CancellationException) {throw e}
        catch(ignored: Exception) {OcrOutcome.Failure(OcrFailureReason.UNKNOWN)}
    }

    override fun close() {
        runCatching {recognizer?.close()}
        recognizer=null
    }
}

/** Réduit le bitmap pour borner la mémoire (le plus grand côté <= [maxDimension]). */
internal fun Bitmap.fitWithin(maxDimension: Int): Bitmap {
    val longest=maxOf(width,height)
    if(longest<=maxDimension) return this
    val scale=maxDimension.toFloat()/longest
    return Bitmap.createScaledBitmap(this,(width*scale).toInt().coerceAtLeast(1),(height*scale).toInt().coerceAtLeast(1),true)
}
