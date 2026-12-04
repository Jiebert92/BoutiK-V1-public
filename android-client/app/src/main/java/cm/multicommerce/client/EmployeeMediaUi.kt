package cm.multicommerce.client

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun portraitCrop(bitmap:Bitmap,x:Float,y:Float):Bitmap {
    val width=minOf(bitmap.width,(bitmap.height*0.9f).toInt().coerceAtLeast(1))
    val height=minOf(bitmap.height,(width/0.9f).toInt().coerceAtLeast(1))
    return Bitmap.createBitmap(bitmap,((bitmap.width-width)*x).toInt(),((bitmap.height-height)*y).toInt(),width,height)
}
private fun encodeEmployeeImage(bitmap:Bitmap)=ByteArrayOutputStream().use {out ->
    check(bitmap.compress(Bitmap.CompressFormat.JPEG,90,out));out.toByteArray()
}
@Composable internal fun EmployeePortraitEditor(vm:SecurityViewModel,uid:String,path:String?,close:()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val current=rememberPhotoBitmap(path)
    var image by remember(uid){mutableStateOf<Bitmap?>(null)}
    var x by remember(uid){mutableFloatStateOf(0.5f)}
    var y by remember(uid){mutableFloatStateOf(0.5f)}
    var password by remember(uid){mutableStateOf("")}
    var message by remember(uid){mutableStateOf("")}
    var submitted by remember(uid){mutableStateOf(false)}
    val busy=vm.state.loading
    LaunchedEffect(busy,submitted){if(submitted && !busy){submitted=false;if(vm.state.message.isBlank())close()}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri ->
        if(uri!=null)scope.launch {
            runCatching {withContext(Dispatchers.IO){
                val bytes=context.contentResolver.openInputStream(uri)?.use {SectorPhotos.normalise(it,1200)} ?: error("SECTOR_PHOTO_FORMAT")
                try {BitmapFactory.decodeByteArray(bytes,0,bytes.size) ?: error("SECTOR_PHOTO_FORMAT")} finally {bytes.fill(0)}
            }}.onSuccess {image=it;x=0.5f;y=0.5f;message=""}.onFailure {message="Image illisible."}
        }
    }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap -> if(bitmap!=null){image=bitmap;x=0.5f;y=0.5f;message=""}}
    val source=image ?: current
    val preview=remember(source,x,y){source?.let {portraitCrop(it,x,y)}}
    fun save(remove:Boolean) {
        val secret=password.toCharArray();password="";submitted=true
        val bytes=if(remove)null else preview?.let(::encodeEmployeeImage)
        vm.mutate(cleanup={secret.fill('\u0000');bytes?.fill(0)}){repo,token ->
            repo.reauthenticateOwner(token,secret)
            if(remove)repo.removeEmployeePhoto(token,uid) else repo.setEmployeePhoto(token,uid,checkNotNull(bytes))
        }
    }
    OpalineDialog(onDismissRequest={if(!busy)close()},title={Text("Portrait de la personne")},text={
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
            preview?.let {Image(it.asImageBitmap(),"Aperçu du portrait",Modifier.fillMaxWidth().height(104.dp),contentScale=ContentScale.Fit)}
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                TextButton(enabled=!busy,onClick={picker.launch(arrayOf("image/*"))}){Text("Importer")}
                TextButton(enabled=!busy,onClick={runCatching {camera.launch(null)}.onFailure {message="Appareil photo indisponible."}}){Text("Photographier")}
            }
            source?.let {
                if(it.width>it.height*0.9f){Text("Position horizontale");Slider(x,{x=it},enabled=!busy)}
                else {Text("Position verticale");Slider(y,{y=it},enabled=!busy)}
            }
            SecretField(password,{password=it},"Mot de passe propriétaire")
            if(!path.isNullOrBlank())TextButton(enabled=!busy && password.isNotBlank(),onClick={save(true)}){Text("Retirer le portrait")}
            OpalineError(message.ifBlank {vm.state.message})
        }
    },confirmButton={Button(enabled=!busy && password.isNotBlank() && preview!=null,onClick={save(false)}){Text("Enregistrer")}},
        dismissButton={TextButton(enabled=!busy,onClick=close){Text("Fermer")}})
}
