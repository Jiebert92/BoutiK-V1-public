package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable internal fun ReferenceCopyDialog(commerce:CommerceViewModel,targets:List<Pair<String,String>>,close:()->Unit) {
    var kind by remember {mutableStateOf("suppliers")}
    var target by remember {mutableStateOf("")}
    var item by remember {mutableStateOf("")}
    var data by remember {mutableStateOf<JSONObject?>(null)}
    var message by remember {mutableStateOf("")}
    var copied by remember {mutableStateOf(false)}
    val busy=commerce.state.busy
    LaunchedEffect(Unit){commerce.read(CommerceQuery.ReferenceCopyOptions,{data=it},{message=commercialError(it)})}
    OpalineDialog(onDismissRequest={if(!busy)close()},title={Text("Copier une fiche")},text={
        Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Crée une fiche indépendante, sans historique, stock, dette ni limite de crédit. Les catégories sont copiées au premier niveau.")
            if(!copied){
                SearchCreateChoice("Type",listOf("suppliers" to "Fournisseur","clients" to "Client","categories" to "Catégorie"),kind,{kind=it;item=""},!busy)
                SearchCreateChoice("Fiche source",data?.optJSONArray(kind)?.let {arr -> List(arr.length()){i -> arr.getJSONObject(i).let {it.getString("id") to it.getString("name")}}}.orEmpty(),item,{item=it},!busy)
                SearchCreateChoice("Boutique de destination",targets,target,{target=it},!busy)
                OpalineError(message)
            } else Text("Fiche copiée. Ouvrez la boutique de destination pour la consulter.")
        }
    },confirmButton={Button(enabled=!busy && (copied || (target.isNotBlank() && item.isNotBlank())),onClick={
        if(copied)close() else {
            val op=newId();val dst=target;val type=kind;val id=item
            commerce.execute({commerce.repository.copyStoreReference(op,dst,type,id);Unit}){result ->
                if(result.commandSucceeded)copied=true else message="Copie impossible. Vérifiez la boutique et la fiche choisies."
            }
        }
    }){Text(if(copied)"Fermer" else "Copier")}},dismissButton={if(!copied)TextButton(enabled=!busy,onClick=close){Text("Annuler")}})
}
