package cm.multicommerce.client
import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

@Composable fun DocumentAttachmentsPanel(commerce: CommerceViewModel,entity: String,target: String,subId: String?,canWrite: Boolean) {
 val context=LocalContext.current;val scope=rememberCoroutineScope();val repo=commerce.repository
 var documents by remember(entity,target,subId){mutableStateOf<List<JSONObject>>(emptyList())}
 var message by remember(entity,target,subId){mutableStateOf("")};var importing by remember {mutableStateOf(false)}
 var remove by remember {mutableStateOf<JSONObject?>(null)};var reason by remember {mutableStateOf("")}
 fun refresh(){commerce.read(CommerceQuery.Documents(entity,target,subId),{documents=it.catalogRows("documents")},{message=governanceError(it)})}
 LaunchedEffect(entity,target,subId){refresh()}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri ->
  if(uri!=null)scope.launch {
   importing=true;message=""
   val loaded=withContext(Dispatchers.IO){runCatching {
    val name=context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {c ->if(c.moveToFirst())c.getString(0) else "document"} ?: "document"
    val declared=context.contentResolver.getType(uri).orEmpty()
    val mime=when {declared=="application/pdf" || name.endsWith(".pdf",true)->"application/pdf";declared=="text/csv" || name.endsWith(".csv",true)->"text/csv";declared=="text/plain" || name.endsWith(".txt",true)->"text/plain";else->error("DOCUMENT_TYPE")}
    val bytes=context.contentResolver.openInputStream(uri)?.use {input ->
     val out=ByteArrayOutputStream();val buffer=ByteArray(32768)
     while(true){val n=input.read(buffer);if(n<0)break;if(out.size()+n>8388608)error("DOCUMENT_SIZE");out.write(buffer,0,n)};out.toByteArray()
    } ?: error("DOCUMENT_UNKNOWN")
    try{GovernancePolicy.document(bytes,mime);Triple(name,mime,bytes)}catch(e: Exception){bytes.fill(0);throw e}
   }}
   loaded.fold(onSuccess={data ->
    if(commerce.state.busy){data.third.fill(0);message="Une opération est en cours. Réessayez après sa fin."}
    else {val op=newId();val id=newId();commerce.execute({try{repo.attachDocument(op,id,entity,target,subId,data.first,data.second,data.third);Unit}finally{data.third.fill(0)}}){result ->
     if(result.commandSucceeded){message="Document enregistré avec son empreinte.";refresh()}else message=governanceError(result.commandError ?: IllegalStateException("DOCUMENT_FAILED"))
    }}
   },onFailure={message=governanceError(it)});importing=false
  }
 }
 Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
  Text(androidx.compose.ui.res.stringResource(R.string.ui_a5d58dc5bcc1),style=MaterialTheme.typography.titleMedium)
  Text(androidx.compose.ui.res.stringResource(R.string.ui_85f04b5cdb2f),style=MaterialTheme.typography.bodySmall)
  if(canWrite)OutlinedButton(enabled=!commerce.state.busy && !importing && documents.size<20,onClick={runCatching{picker.launch(arrayOf("application/pdf","text/plain","text/csv"))}.onFailure{message="Aucun sélecteur de documents disponible."}}){Text(if(importing)"Import en cours…" else "Importer un document")}
  TextButton(enabled=!commerce.state.busy && !importing,onClick={refresh()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_aa067584335d))}
  documents.forEach {row ->
   Text("${row.getString("name")} · ${row.getLong("size")} octets")
   Row {
    TextButton(enabled=!commerce.state.busy && !importing,onClick={
     val id=row.getString("id");val name=row.getString("name")
     commerce.read(CommerceQuery.DocumentBytes(id),{(mime,bytes) ->scope.launch {
      val exported=withContext(Dispatchers.IO){runCatching {
       val dir=File(context.cacheDir,"exports/documents").apply{mkdirs()}
       dir.listFiles()?.filter {System.currentTimeMillis()-it.lastModified()>3600000L}?.forEach {it.delete()}
       val file=File(dir,id+"-"+GovernancePolicy.filename(name,mime));try{file.writeBytes(bytes)}finally{bytes.fill(0)};file
      }}
      exported.fold(onSuccess={file ->runCatching {
       val uri=FileProvider.getUriForFile(context,context.packageName+".files",file)
       context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
      }.onFailure {message="Aucune application ne peut ouvrir ce format. Le document reste enregistré."}},onFailure={message=governanceError(it)})
     }},{message=governanceError(it)})
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_9fb440435a04))}
    if(canWrite)TextButton(enabled=!commerce.state.busy,onClick={remove=row;reason=""}){Text(androidx.compose.ui.res.stringResource(R.string.ui_725c59df4615))}
   }
  }
  if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
 }
 remove?.let {row ->AlertDialog(onDismissRequest={if(!commerce.state.busy)remove=null},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_8b580321aa82))},text={Column{Text(androidx.compose.ui.res.stringResource(R.string.ui_318cd24d48eb));OpalineField(reason,{reason=it},"Motif obligatoire")}},confirmButton={TextButton(enabled=!commerce.state.busy && reason.isNotBlank(),onClick={val op=newId();val id=row.getString("id");val why=reason;commerce.execute({repo.detachDocument(op,id,why);Unit}){result ->if(result.commandSucceeded){remove=null;refresh()}else message=governanceError(result.commandError ?: IllegalStateException("DOCUMENT_FAILED"))}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_41e22ed93372))}},dismissButton={TextButton(enabled=!commerce.state.busy,onClick={remove=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_869e92a490d9))}})}
}
