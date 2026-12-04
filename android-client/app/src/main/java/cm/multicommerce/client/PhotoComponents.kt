package cm.multicommerce.client

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

/**
 * VF-5 — mécanisme unique d'attaches photo (interface).
 *
 * Deux entrées, toujours proposées ensemble : « Prendre une photo »
 * (contrat standard TakePicture, aucune dépendance lourde, repli propre
 * sans appareil photo) et « Importer une photo » (sélecteur de documents).
 * L'image normalisée part dans les fichiers de l'application
 * (photos/<boutique>/<id>.jpg) ; la base ne garde que la référence
 * (LocalCommerce.attachPhoto). Aucune photo n'est obligatoire.
 *
 * Sauvegarde T9a : les photos NE sont PAS dans l'archive (qui ne contient
 * que les deux bases). Après une restauration, une référence peut pointer
 * vers un fichier absent : l'affichage montre alors un texte discret,
 * jamais un plantage.
 */
object PhotoFiles {
    fun relativePath(store: String,id: String): String="photos/$store/$id.jpg"
    fun file(context: Context,relativePath: String): File=File(context.filesDir,relativePath)
    /** Écriture atomique (fichier temporaire puis renommage). */
    fun write(context: Context,relativePath: String,bytes: ByteArray): File {
        val target=file(context,relativePath);target.parentFile?.mkdirs()
        val tmp=File(target.parentFile,target.name+".tmp");tmp.writeBytes(bytes)
        check(tmp.renameTo(target)) {"ATTACHMENT_WRITE_FAILED"}
        return target
    }
    fun delete(context: Context,relativePath: String) {runCatching {file(context,relativePath).delete()}}
    fun sha256(bytes: ByteArray): String=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
    /** Décodage tolérant et borné : fichier absent ou illisible = null. */
    fun load(context: Context,relativePath: String,maxDimension: Int=1024): Bitmap? {
        val source=file(context,relativePath)
        if(!source.isFile)return null
        return runCatching {
            val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeFile(source.absolutePath,bounds)
            if(bounds.outWidth<1 || bounds.outHeight<1)return null
            var sample=1;while(bounds.outWidth/sample>maxDimension || bounds.outHeight/sample>maxDimension)sample*=2
            BitmapFactory.decodeFile(source.absolutePath,BitmapFactory.Options().apply {inSampleSize=sample})
        }.getOrNull()
    }
    /** Partage système d'une photo, via le FileProvider borné au dossier photos. */
    fun share(context: Context,relativePath: String,title: String): Boolean {
        val source=file(context,relativePath)
        if(!source.isFile)return false
        val uri=FileProvider.getUriForFile(context,context.packageName+".files",source)
        val intent=Intent(Intent.ACTION_SEND).apply {
            type="image/jpeg";putExtra(Intent.EXTRA_STREAM,uri);putExtra(Intent.EXTRA_SUBJECT,title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent,title).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if(context !is android.app.Activity)addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        return true
    }
}

/**
 * Modification n° 12 — capture d'un document « en attente », pour les
 * formulaires dont le dossier n'existe pas encore (la facture
 * fournisseur pendant l'assistant d'achat ou de commande) : les deux
 * entrées du mécanisme VF-5 — « Filmer la facture » (appareil photo) et
 * « Importer la facture » (fichier image) — sont proposées AU NIVEAU du
 * champ du numéro de facture. L'image est normalisée tout de suite
 * (même normalisation que les documents VF-5 : 1200 px) et gardée dans
 * le cache de l'appareil ; elle n'est rattachée au dossier qu'à
 * l'enregistrement réussi, par [attachPendingDocument] côté hôte, avec
 * les identifiants que l'assistant connaît déjà (ligne d'achat ou
 * commande). Si le formulaire est abandonné, l'hôte efface le fichier
 * en attente (discardPending) : rien n'est attaché à un dossier qui
 * n'existe pas.
 */
/** Aperçu d'un fichier image local quelconque (capture en attente dans
 * le cache) : décodage borné hors du fil principal, null si illisible. */
@Composable fun rememberLocalFileBitmap(file: File?): Bitmap? {
    var bitmap by remember(file?.absolutePath) {mutableStateOf<Bitmap?>(null)}
    LaunchedEffect(file?.absolutePath) {
        bitmap=file?.takeIf {it.isFile}?.let {target -> withContext(Dispatchers.IO) {
            runCatching {
                val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                BitmapFactory.decodeFile(target.absolutePath,bounds)
                if(bounds.outWidth<1 || bounds.outHeight<1)null else {
                    var sample=1;while(bounds.outWidth/sample>1024 || bounds.outHeight/sample>1024)sample*=2
                    BitmapFactory.decodeFile(target.absolutePath,BitmapFactory.Options().apply {inSampleSize=sample})
                }
            }.getOrNull()}}
    }
    return bitmap
}

@Composable fun PendingDocumentCapture(busy: Boolean,pendingPath: String?,onPending: (String?)->Unit) {
    val context=LocalContext.current
    var error by remember {mutableStateOf("")}
    val hasCamera=remember(context) {context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)}
    var cameraFile by remember {mutableStateOf<File?>(null)}
    fun cacheFile(): File=File(File(context.cacheDir,"pending-documents").apply {mkdirs()},"${newId()}.jpg")
    val cameraLauncher=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {success ->
        val file=cameraFile;cameraFile=null
        if(success && file!=null && file.isFile) {
            runCatching {
                val raw=file.readBytes()
                try {file.writeBytes(ByteArrayInputStream(raw).use {SectorPhotos.normalise(it,1200)})}
                finally {raw.fill(0)}
            }.onSuccess {error="";onPending(file.absolutePath)}
                .onFailure {file.delete();error="La photo n'a pas pu être préparée. Réessayez."}
        } else {file?.delete();error="Aucune photo enregistrée : la capture a été annulée ou refusée par l'appareil photo."}
    }
    val importLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        if(uri!=null) {
            runCatching {
                val bytes=context.contentResolver.openInputStream(uri)?.use {SectorPhotos.normalise(it,1200)} ?: error("SECTOR_PHOTO_FORMAT")
                val file=cacheFile()
                try {file.writeBytes(bytes)} finally {bytes.fill(0)}
                file.absolutePath
            }.onSuccess {error="";onPending(it)}
                .onFailure {error=photoError(it)}
        }
    }
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        if(pendingPath!=null) {
            // Défaut n° 4 : la facture capturée se VOIT, pas seulement une mention.
            val pendingBitmap=rememberLocalFileBitmap(File(pendingPath))
            if(pendingBitmap!=null)Image(pendingBitmap.asImageBitmap(),"Aperçu de la facture",Modifier.fillMaxWidth().heightIn(max=200.dp).clip(RoundedCornerShape(12.dp)),contentScale=ContentScale.Crop)
            else Text(androidx.compose.ui.res.stringResource(R.string.ui_6160bef9de41),fontSize=12.sp,color=MaterialTheme.colorScheme.error)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_80f1799691a9),fontSize=12.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
                TextButton(enabled=!busy,onClick={File(pendingPath).delete();onPending(null)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_41e22ed93372))}
            }
        } else {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(enabled=!busy && hasCamera,modifier=Modifier.weight(1f),onClick={
                    val file=cacheFile();cameraFile=file
                    runCatching {
                        val uri=FileProvider.getUriForFile(context,context.packageName+".files",file)
                        cameraLauncher.launch(uri)
                    }.onFailure {cameraFile=null;file.delete();error="Aucun appareil photo disponible sur cet appareil : utilisez « Importer la facture »."}
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_d1e9a04e7468))}
                OutlinedButton(enabled=!busy,modifier=Modifier.weight(1f),onClick={importLauncher.launch(arrayOf("image/*"))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_fe5023315e64))}
            }
            if(!hasCamera)OpalineHelp(text="Aucun appareil photo n'est disponible sur cet appareil : utilisez « Importer la facture ».")
        }
        OpalineError(error)
    }
}

/**
 * Rattachement d'un document capturé en attente (voir
 * [PendingDocumentCapture]) à son dossier fraîchement enregistré :
 * même écriture que les attaches VF-5 (fichier dans photos/<boutique>/,
 * référence en base via LocalCommerce.attachPhoto, droit de l'entité
 * hôte). À appeler DANS le travail d'une commande CommerceViewModel,
 * après le succès de l'enregistrement du dossier. Le fichier du cache
 * est toujours effacé ensuite.
 */
fun attachPendingDocument(context: Context,repository: LocalCommerce,cachePath: String,attachmentId: String,entity: String,entityId: String,caption: String) {
    val relative=PhotoFiles.relativePath(repository.actor.store,attachmentId)
    val bytes=File(cachePath).readBytes()
    try {
        PhotoFiles.write(context,relative,bytes)
        try {repository.attachPhoto(newId(),attachmentId,entity,entityId,null,caption,relative,PhotoFiles.sha256(bytes))}
        catch(t: Throwable) {PhotoFiles.delete(context,relative);throw t}
    } finally {bytes.fill(0);File(cachePath).delete()}
}

/** Bitmap d'une photo référencée, chargé hors du fil principal ; null tant
 * qu'il charge, si le chemin est vide ou si le fichier est absent. */
@Composable fun rememberPhotoBitmap(relativePath: String?): Bitmap? {
    val context=LocalContext.current
    var bitmap by remember(relativePath) {mutableStateOf<Bitmap?>(null)}
    LaunchedEffect(relativePath) {
        bitmap=if(relativePath.isNullOrBlank())null else withContext(Dispatchers.IO) {PhotoFiles.load(context,relativePath)}
    }
    return bitmap
}

/** Logo d'un établissement (fichier store-logos/), tolérant aux absences. */
@Composable fun StoreLogoImage(logoPath: String,modifier: Modifier=Modifier) {
    val bitmap=rememberPhotoBitmap(logoPath.ifBlank {null})
    if(bitmap!=null)Image(bitmap.asImageBitmap(),"Logo de l’établissement",modifier.clip(RoundedCornerShape(8.dp)),contentScale=ContentScale.Crop)
}

/** Une ligne d'attache : vignette (ou mention discrète si le fichier est
 * absent, par exemple après une restauration), légende, date, actions. */
@Composable private fun AttachmentRow(att: JSONObject,fallbackCaption: String,busy: Boolean,shareable: Boolean,
    onView: (String)->Unit,onShare: (String)->Unit) {
    val path=att.getString("path")
    val thumb=rememberPhotoBitmap(path)
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
        if(thumb!=null)Image(thumb.asImageBitmap(),"Photo",Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),contentScale=ContentScale.Crop)
        else Box(Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),contentAlignment=androidx.compose.ui.Alignment.Center) {
            Text("Photo\nabsente",fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(att.catalogText("caption").ifBlank {fallbackCaption},fontSize=12.sp,maxLines=1)
            Text(att.getString("at").take(10),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(enabled=!busy,onClick={onView(path)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_4a1e847ec470))}
        if(shareable)TextButton(enabled=!busy,onClick={onShare(path)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_1316622345e8))}
    }
}

fun photoError(error: Throwable?): String=when(error?.message) {
    "ATTACHMENT_LIMIT" -> "Il y a déjà beaucoup de photos ici. Regardez celles qui existent avant d'en ajouter."
    "ATTACHMENT_TARGET_UNKNOWN" -> "Le dossier auquel rattacher la photo n'existe plus. Actualisez l'écran."
    "ATTACHMENT_PATH_INVALID","ATTACHMENT_HASH_INVALID" -> "La photo n'a pas pu être préparée. Réessayez."
    "ATTACHMENT_CAPTION_TOO_LONG" -> "La légende est trop longue."
    "ATTACHMENT_WRITE_FAILED" -> "L'enregistrement de la photo a échoué sur cet appareil."
    "SECTOR_PHOTO_LIMIT" -> "Huit photos au plus pour cet article et cet approvisionnement."
    "SECTOR_PHOTO_SIZE" -> "Cette image est trop lourde (8 Mo au plus à l'import)."
    "SECTOR_PHOTO_FORMAT" -> "Ce fichier n'est pas une image lisible."
    "PERMISSION_DENIED" -> "Votre profil n'autorise pas l'ajout de photos ici."
    else -> catalogError(error ?: IllegalStateException("PHOTO_FAILED"))
}

/**
 * Section « photos » réutilisable : vignettes + voir/partager, et les deux
 * entrées d'ajout. [attachments] = lignes « attachments » de la vue hôte ;
 * le filtrage par entité/cible/sous-cible se fait ici. [onChanged] doit
 * rafraîchir la vue hôte après un ajout réussi.
 */
@Composable fun AttachmentsSection(commerce: CommerceViewModel,attachments: List<JSONObject>,
    entity: String,entityId: String,subId: String?=null,
    title: String,caption: String,canAttach: Boolean,busy: Boolean,
    maxDimension: Int=1200,shareable: Boolean=false,onChanged: ()->Unit) {
    val context=LocalContext.current
    val repository=commerce.repository
    val shown=attachments.filter {it.getString("entity")==entity && it.getString("entity_id")==entityId &&
        (it.optString("sub_id").ifBlank {null})==subId}
    var error by remember(entity,entityId,subId) {mutableStateOf("")}
    var viewing by remember(entity,entityId,subId) {mutableStateOf<String?>(null)}
    var pendingCamera by remember {mutableStateOf<Pair<String,File>?>(null)}
    val hasCamera=remember(context) {context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)}
    // Défaut n° 4 : aperçu IMMÉDIAT de la photo qui vient d'être prise ou
    // importée — l'utilisateur VOIT ce qu'il a capturé, sans attendre le
    // rechargement de la fiche. L'aperçu s'efface quand la photo
    // enregistrée apparaît dans la liste ; en cas d'échec, il RESTE
    // visible avec le message d'erreur (plus d'échec silencieux).
    var preview by remember(entity,entityId,subId) {mutableStateOf<Bitmap?>(null)}
    var previewFailed by remember(entity,entityId,subId) {mutableStateOf(false)}
    var countBefore by remember(entity,entityId,subId) {mutableIntStateOf(-1)}
    LaunchedEffect(shown.size) {
        if(preview!=null && !previewFailed && countBefore>=0 && shown.size>countBefore) {preview=null;countBefore=-1}
    }

    fun attach(id: String,read: ()->ByteArray) {
        if(commerce.state.busy) {error="L'application termine une autre opération : réessayez dans un instant.";return}
        val relative=PhotoFiles.relativePath(repository.actor.store,id)
        val sizeAtCapture=shown.size
        var decoded: Bitmap?=null
        commerce.execute({
            val bytes=read()
            decoded=runCatching {BitmapFactory.decodeByteArray(bytes,0,bytes.size)}.getOrNull()
            try {
                PhotoFiles.write(context,relative,bytes)
                try {repository.attachPhoto(newId(),id,entity,entityId,subId,caption,relative,PhotoFiles.sha256(bytes))}
                catch(t: Throwable) {PhotoFiles.delete(context,relative);throw t}
            } finally {bytes.fill(0)}
        }) {outcome ->
            preview=decoded;countBefore=sizeAtCapture
            if(outcome.commandSucceeded) {previewFailed=false;error="";onChanged()}
            else {previewFailed=true;PhotoFiles.delete(context,relative);error=photoError(outcome.commandError)}
        }
    }
    fun detach(att: JSONObject) {
        if(commerce.state.busy) {error="L'application termine une autre opération : réessayez dans un instant.";return}
        commerce.execute({
            val out=repository.detachPhoto(newId(),att.getString("id"))
            PhotoFiles.delete(context,out.getString("path"))
        }) {outcome ->
            if(outcome.commandSucceeded) {error="";onChanged()}
            else error=photoError(outcome.commandError)
        }
    }
    val importLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        if(uri!=null) {
            val id=newId()
            attach(id) {context.contentResolver.openInputStream(uri)?.use {SectorPhotos.normalise(it,maxDimension)} ?: error("SECTOR_PHOTO_FORMAT")}
        }
    }
    val cameraLauncher=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {success ->
        val pending=pendingCamera;pendingCamera=null
        if(success && pending!=null) {
            val (id,file)=pending
            attach(id) {
                val raw=file.readBytes()
                try {ByteArrayInputStream(raw).use {SectorPhotos.normalise(it,maxDimension)}}
                finally {raw.fill(0);file.delete()}
            }
        } else {pending?.second?.delete();if(pending!=null)error="Aucune photo enregistrée : la capture a été annulée ou refusée par l'appareil photo."}
    }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(title,fontWeight=FontWeight.SemiBold)
        preview?.let {bmp ->
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Image(bmp.asImageBitmap(),"Aperçu de la photo ajoutée",Modifier.fillMaxWidth().heightIn(max=220.dp).clip(RoundedCornerShape(12.dp)),contentScale=ContentScale.Crop)
                Text(if(previewFailed)"Cette photo n'a pas pu être enregistrée (voir le message ci-dessous) : reprenez-la ou importez-en une autre."
                    else "Photo ajoutée : la voici. Elle est enregistrée et reste visible dans cette fiche.",
                    fontSize=12.sp,fontWeight=FontWeight.SemiBold,
                    color=if(previewFailed)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        }
        if(shown.isEmpty() && preview==null)Text(androidx.compose.ui.res.stringResource(R.string.ui_fbf61af2a16e),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        shown.forEach {att ->
            Column {
                AttachmentRow(att=att,fallbackCaption=caption,busy=busy,shareable=shareable,
                    onView={viewing=it},
                    onShare={path -> if(!PhotoFiles.share(context,path,caption))error="Cette photo est absente de cet appareil (par exemple après une restauration) : elle ne peut pas être partagée."})
                if(canAttach)TextButton(enabled=!busy,onClick={detach(att)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_7100282d92f8))}
            }
        }
        if(canAttach) {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(enabled=!busy && hasCamera,modifier=Modifier.weight(1f),onClick={
                    val id=newId()
                    val dir=File(context.cacheDir,"camera").apply {mkdirs()}
                    val file=File(dir,"$id.jpg")
                    runCatching {
                        val uri=FileProvider.getUriForFile(context,context.packageName+".files",file)
                        pendingCamera=id to file
                        cameraLauncher.launch(uri)
                    }.onFailure {pendingCamera=null;error="Aucun appareil photo disponible sur cet appareil : utilisez « Importer une photo »."}
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_fd5fa1883451))}
                OutlinedButton(enabled=!busy,modifier=Modifier.weight(1f),onClick={importLauncher.launch(arrayOf("image/*"))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_1608b6cd976f))}
            }
            if(!hasCamera)OpalineHelp(text="Aucun appareil photo n'est disponible sur cet appareil : utilisez « Importer une photo ».")
            Text(androidx.compose.ui.res.stringResource(R.string.ui_22e0de4657b0),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OpalineError(error)
    }
    viewing?.let {path ->
        val bitmap=rememberPhotoBitmap(path)
        OpalineDialog(onDismissRequest={viewing=null},title={Text(caption)},text={
            if(bitmap!=null)Image(bitmap.asImageBitmap(),caption,Modifier.fillMaxWidth().heightIn(max=420.dp),contentScale=ContentScale.Fit)
            else Text(androidx.compose.ui.res.stringResource(R.string.ui_09651c4adef3))
        },confirmButton={TextButton(onClick={viewing=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}},
        dismissButton=if(shareable)({TextButton(onClick={
            if(!PhotoFiles.share(context,path,caption))error="Cette photo est absente de cet appareil : elle ne peut pas être partagée."
        }){Text(androidx.compose.ui.res.stringResource(R.string.ui_1316622345e8))}}) else null)
    }
    DocumentAttachmentsPanel(commerce,entity,entityId,subId,canAttach)

}
