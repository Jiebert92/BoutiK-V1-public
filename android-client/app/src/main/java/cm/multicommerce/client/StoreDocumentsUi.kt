package cm.multicommerce.client

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Modification n° 8 — établissement : documents de la boutique.
 *
 * Même patron que les pièces d'identité des employés
 * ([EmployeeDocumentsPanel]) : import (fichier ou photo), consultation,
 * partage / export et retrait, avec le mot de passe propriétaire comme
 * confirmation. Le contenu est chiffré par le dépôt (vault.seal) et
 * reste EN PERMANENCE dans l'application ; seules les métadonnées
 * (catégorie, nom, type, taille, date) sont lisibles sans déchiffrement.
 * Limites : 20 documents, 2 Mo chacun, avec un message clair quand
 * elles sont dépassées. Une icône par catégorie de document.
 */
private fun encodeStoreJpeg(bitmap: Bitmap)=ByteArrayOutputStream().use { out ->
    check(bitmap.compress(Bitmap.CompressFormat.JPEG,90,out));out.toByteArray()
}

private fun storeDocIcon(doc: StoreDocument): Int = when(doc.category) {
    "Création de l'entreprise" -> R.drawable.ic_store
    "Douane" -> R.drawable.ic_receive
    "Impôts" -> R.drawable.ic_cash
    "Régularisation / paiement" -> R.drawable.ic_reports
    "Autre" -> R.drawable.ic_invoice
    else -> if(doc.mime=="application/pdf") R.drawable.ic_invoice else R.drawable.ic_reports
}

private fun safeExportName(doc: StoreDocument): String {
    val ext=when(doc.mime) {
        "image/jpeg" -> ".jpg";"image/png" -> ".png";"image/webp" -> ".webp"
        "application/pdf" -> ".pdf";"text/csv" -> ".csv";else -> ".txt"
    }
    val base=doc.name.replace('\\','_').replace('/','_').replace(Regex("[\\p{Cntrl}]"),"_").trim().take(100).ifBlank {"document"}
    return if(base.lowercase().endsWith(ext)) base else base+ext
}

private fun storeDocSizeText(size: Long): String = if(size<1024) "$size o" else "${size/1024} Ko"

@Composable fun StoreDocumentsPanel(vm: SecurityViewModel,storeId: String,ownerPassword: String) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var documents by remember(storeId){mutableStateOf<List<StoreDocument>>(emptyList())}
    var message by remember(storeId){mutableStateOf("")}
    var viewing by remember(storeId){mutableStateOf<Bitmap?>(null)}
    var viewingName by remember(storeId){mutableStateOf("")}
    var awaitingRemove by remember(storeId){mutableStateOf<StoreDocument?>(null)}
    var category by remember(storeId){mutableStateOf(AccessPolicy.storeDocumentCategories.first())}
    var customCategory by remember(storeId){mutableStateOf("")}
    val busy=vm.state.loading
    fun refresh(){vm.readEmployeeData({repo,t -> repo.storeDocuments(t,storeId)}){it.onSuccess {documents=it}.onFailure {message=accessError(it)}}}
    LaunchedEffect(storeId,busy){if(!busy)refresh()}
    val currentPassword by rememberUpdatedState(ownerPassword)
    val enabled=!busy && ownerPassword.isNotBlank()
    val categories=remember(documents){(AccessPolicy.storeDocumentCategories+documents.map {it.category}).distinct()}
    val effectiveCategory=if(category=="__NEW__") customCategory.trim() else category
    /** Déchiffre un document (après réauthentification propriétaire) et
     * remet ses octets au rappel ; les octets sont effacés par l'appelant. */
    fun decrypt(doc: StoreDocument,done: (ByteArray)->Unit) {
        val secret=currentPassword.toCharArray()
        vm.readEmployeeData({repo,t -> try {repo.reauthenticateOwner(t,secret);repo.viewStoreDocument(t,storeId,doc.id)} finally {secret.fill('\u0000')}}){res ->
            res.onSuccess {done(it)}.onFailure {message=accessError(it)}
        }
    }
    /** Copie déchiffrée dans le cache, puis ouverture ou partage par
     * FileProvider — c'est l'export : le fichier sort de l'application
     * par l'application choisie, l'original chiffré reste en place. */
    fun openOrShare(doc: StoreDocument,share: Boolean) {
        decrypt(doc) {bytes ->
            scope.launch {
                val file=withContext(Dispatchers.IO){runCatching {
                    val dir=File(context.cacheDir,"exports/store-docs").apply {mkdirs()}
                    dir.listFiles()?.filter {System.currentTimeMillis()-it.lastModified()>3600000L}?.forEach {it.delete()}
                    val f=File(dir,doc.id+"-"+safeExportName(doc))
                    try {f.writeBytes(bytes)} finally {bytes.fill(0)};f
                }}
                file.fold(onSuccess={f ->
                    runCatching {
                        val uri=FileProvider.getUriForFile(context,context.packageName+".files",f)
                        val intent=if(share) Intent(Intent.ACTION_SEND).setType(doc.mime)
                            .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        else Intent(Intent.ACTION_VIEW).setDataAndType(uri,doc.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        context.startActivity(if(share) Intent.createChooser(intent,"Partager le document") else intent)
                    }.onFailure {message=if(share)"Le partage a échoué." else "Aucune application ne peut ouvrir ce format. Le document reste enregistré."}
                },onFailure={message="Impossible de préparer le document."})
            }
        }
    }
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri ->
        if(uri!=null)scope.launch {
            val secret=currentPassword.toCharArray()
            try {
                require(documents.size<20) {"STORE_DOCUMENT_LIMIT"}
                if(effectiveCategory.isBlank()){secret.fill('\u0000');message="Choisissez ou saisissez une catégorie pour ce document.";return@launch}
                val loaded=withContext(Dispatchers.IO){runCatching {
                    val name=context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {c -> if(c.moveToFirst())c.getString(0) else "Document"} ?: "Document"
                    val declared=context.contentResolver.getType(uri).orEmpty()
                    val mime=when {
                        declared in setOf("image/jpeg","image/png","image/webp","application/pdf","text/plain","text/csv") -> declared
                        name.endsWith(".pdf",true) -> "application/pdf"
                        name.endsWith(".png",true) -> "image/png"
                        name.endsWith(".webp",true) -> "image/webp"
                        name.endsWith(".jpg",true) || name.endsWith(".jpeg",true) -> "image/jpeg"
                        name.endsWith(".csv",true) -> "text/csv"
                        name.endsWith(".txt",true) -> "text/plain"
                        else -> error("INVALID_DOCUMENT")
                    }
                    val bytes=context.contentResolver.openInputStream(uri)?.use {input ->
                        val out=ByteArrayOutputStream();val buffer=ByteArray(32768)
                        while(true){val n=input.read(buffer);if(n<0)break;if(out.size()+n>2*1024*1024)error("STORE_DOCUMENT_SIZE");out.write(buffer,0,n)}
                        out.toByteArray()
                    } ?: error("INVALID_DOCUMENT")
                    Triple(name,mime,bytes)
                }}
                loaded.fold(onSuccess={data ->
                    vm.mutate(cleanup={secret.fill('\u0000');data.third.fill(0)}){repo,t ->
                        repo.reauthenticateOwner(t,secret)
                        repo.addStoreDocument(t,storeId,data.third,effectiveCategory,data.first,data.second)
                    }
                },onFailure={secret.fill('\u0000');message=accessError(it)})
            } catch(e: Exception) {secret.fill('\u0000');message=accessError(e)}
        }
    }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap ->
        if(bitmap!=null) {
            val secret=currentPassword.toCharArray();val bytes=encodeStoreJpeg(bitmap)
            if(effectiveCategory.isBlank()){secret.fill('\u0000');bytes.fill(0);message="Choisissez ou saisissez une catégorie pour ce document."}
            else vm.mutate(cleanup={secret.fill('\u0000');bytes.fill(0)}){repo,t ->
                repo.reauthenticateOwner(t,secret)
                repo.addStoreDocument(t,storeId,bytes,effectiveCategory,"Photo · ${java.time.LocalDate.now()}","image/jpeg")
            }
        }
    }
    Text("Documents de l’établissement · ${documents.size}/20",style=MaterialTheme.typography.titleSmall)
    Text("Création, douane, impôts, régularisation… Ils restent chiffrés dans l’application, sans limite de durée. 2 Mo maximum par document.",
        style=MaterialTheme.typography.bodySmall)
    if(ownerPassword.isBlank())Text("Confirmez votre mot de passe propriétaire pour gérer les documents.",style=MaterialTheme.typography.bodySmall)
    AccessChoice("Catégorie du prochain document",categories.map {it to it}+listOf("__NEW__" to "Nouvelle catégorie…"),category,{category=it})
    if(category=="__NEW__")OpalineField(customCategory,{customCategory=it},"Nom de la nouvelle catégorie")
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        TextButton(enabled=enabled && documents.size<20,onClick={runCatching {pick.launch(arrayOf("image/*","application/pdf","text/plain","text/csv"))}.onFailure {message="Aucun sélecteur de documents disponible."}}){Text("Importer")}
        TextButton(enabled=enabled && documents.size<20,onClick={runCatching {camera.launch(null)}.onFailure {message="Appareil photo indisponible."}}){Text("Photographier")}
    }
    documents.forEach {doc ->
        Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(storeDocIcon(doc)),null,Modifier.size(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(doc.name,style=MaterialTheme.typography.bodyMedium)
                    Text("${doc.category} · ${storeDocSizeText(doc.size)} · ${doc.addedAt.take(10)}",style=MaterialTheme.typography.bodySmall)
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                TextButton(enabled=enabled,onClick={
                    if(doc.mime.startsWith("image/"))decrypt(doc) {bytes ->
                        try {viewing=BitmapFactory.decodeByteArray(bytes,0,bytes.size);viewingName=doc.name} finally {bytes.fill(0)}
                    } else openOrShare(doc,false)
                }){Text("Voir")}
                TextButton(enabled=enabled,onClick={openOrShare(doc,true)}){Text("Partager")}
                TextButton(enabled=enabled,onClick={awaitingRemove=doc}){Text("Retirer")}
            }
        }
    }
    OpalineError(message)
    awaitingRemove?.let {doc -> OpalineDialog(onDismissRequest={awaitingRemove=null},title={Text("Retirer le document ?")},
        text={Text("« ${doc.name} » sera supprimé définitivement de cet établissement.")},
        confirmButton={TextButton(enabled=enabled,onClick={
            awaitingRemove=null;val secret=ownerPassword.toCharArray()
            vm.mutate(cleanup={secret.fill('\u0000')}){repo,t -> repo.reauthenticateOwner(t,secret);repo.removeStoreDocument(t,storeId,doc.id)}
        }){Text("Retirer")}},dismissButton={TextButton(onClick={awaitingRemove=null}){Text("Annuler")}}) }
    viewing?.let {image -> OpalineDialog(onDismissRequest={viewing=null},title={Text(viewingName)},text={Image(image.asImageBitmap(),viewingName,Modifier.fillMaxWidth().heightIn(max=360.dp),contentScale=ContentScale.Fit)},confirmButton={TextButton(onClick={viewing=null}){Text("Fermer")}}) }
}
