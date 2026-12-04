package cm.multicommerce.client

import android.graphics.BitmapFactory
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

private fun readInvoice(stream: InputStream): ByteArray {
    val out=ByteArrayOutputStream()
    val buffer=ByteArray(16384)
    while(true) {
        val n=stream.read(buffer)
        if(n<0)break
        require(out.size()+n<=8*1024*1024)
        out.write(buffer,0,n)
    }
    return out.toByteArray()
}

private fun invoicePdf(bytes: ByteArray): ByteArray {
    val clean=bytes.inputStream().use {SectorPhotos.normalise(it,1400)}
    val bitmap=checkNotNull(BitmapFactory.decodeByteArray(clean,0,clean.size))
    val pdf=PdfDocument()
    try {
        val page=pdf.startPage(PdfDocument.PageInfo.Builder(bitmap.width,bitmap.height,1).create())
        page.canvas.drawBitmap(bitmap,null,Rect(0,0,bitmap.width,bitmap.height),null)
        pdf.finishPage(page)
        return ByteArrayOutputStream().use {pdf.writeTo(it);it.toByteArray()}
    } finally {pdf.close();bitmap.recycle()}
}

@Composable internal fun SupplyProofPicker(busy: Boolean,proof: SupplyProofInput?,name: String,onSelect: (SupplyProofInput?)->Unit,onError: (String)->Unit,onBusy: (Boolean)->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var captureName by rememberSaveable {mutableStateOf("")}
    var loading by remember {mutableStateOf(false)}
    fun setLoading(value: Boolean) {loading=value;onBusy(value)}
    fun load(uri: Uri,photo: Boolean,cleanup: File?=null) {
        setLoading(true)
        scope.launch {
            try {
                val result=withContext(Dispatchers.IO) {
                    val mime=if(photo)"image/jpeg" else context.contentResolver.getType(uri)
                    val raw=if(cleanup!=null)cleanup.inputStream().use(::readInvoice) else
                        checkNotNull(context.contentResolver.openInputStream(uri)).use(::readInvoice)
                    val bytes=if(mime=="application/pdf")raw else invoicePdf(raw)
                    GovernancePolicy.document(bytes,"application/pdf")
                    SupplyProofInput(newId(),name.trim().ifBlank {"Justificatif d’approvisionnement"},"application/pdf",bytes)
                }
                onSelect(result)
            } catch(e: kotlinx.coroutines.CancellationException) {throw e} catch(ignored: Exception) {onError("Impossible de lire cette pièce. Choisissez un PDF ou une image de moins de 8 Mo.")} finally {cleanup?.delete();setLoading(false)}
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        if(uri!=null)load(uri,false) else setLoading(false)
    }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {ok ->
        val file=captureName.takeIf {it.isNotBlank()}?.let {File(File(context.cacheDir,"camera"),it)}
        captureName=""
        if(ok && file?.isFile==true)load(Uri.fromFile(file),true,file)
        else {file?.delete();setLoading(false)}
    }
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled=!busy && !loading,onClick={
                val dir=File(context.cacheDir,"camera").apply {mkdirs()}
                val file=File(dir,"${newId()}.jpg")
                captureName=file.name;setLoading(true)
                runCatching {camera.launch(FileProvider.getUriForFile(context,context.packageName+".files",file))}
                    .onFailure {file.delete();captureName="";setLoading(false);onError("Appareil photo indisponible. Importez une pièce à la place.")}
            }){Text("Photo")}
            OutlinedButton(enabled=!busy && !loading,onClick={
                setLoading(true)
                runCatching {picker.launch(arrayOf("application/pdf","image/jpeg","image/png"))}
                    .onFailure {setLoading(false);onError("Impossible d’ouvrir le sélecteur de fichiers.")}
            }){Text("Importer")}
        }
        if(loading)Text("Préparation du justificatif…")
        if(proof!=null) {
            Text("${proof.name} · prêt à joindre")
            TextButton(enabled=!busy && !loading,onClick={onSelect(null)}){Text("Retirer la pièce")}
        }
    }
}
