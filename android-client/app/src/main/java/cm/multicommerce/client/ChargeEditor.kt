package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable internal fun ChargeEditor(title:String,busy:Boolean,types:List<String>,initialLabel:String="",initialAmount:String="",
    error:String="",detail:@Composable ColumnScope.()->Unit={},onClose:()->Unit,onRemove:(()->Unit)?=null,onSave:(String,Long)->Unit) {
    var label by remember {mutableStateOf(initialLabel)}
    var amount by remember {mutableStateOf(initialAmount)}
    var create by remember {mutableStateOf(false)}
    var custom by remember {mutableStateOf("")}
    val parsed=runCatching {parseMoney(amount)}.getOrNull()
    OpalineDialog(onDismissRequest={if(!busy)onClose()},title={Text(title)},text={
        Column(Modifier.heightIn(max=530.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            SearchCreateChoice("Type de charge *",(types+label).filter {it.isNotBlank()}.distinct().map {it to it},label,{label=it},!busy,{create=true})
            OpalineMoneyField(amount,{amount=it},"Montant *",enabled=!busy)
            detail()
            OpalineError(error)
        }
    },confirmButton={Button(enabled=!busy && parsed!=null && parsed>0 && label.isNotBlank(),onClick={onSave(label,checkNotNull(parsed))}){Text("Enregistrer")}},
        dismissButton={if(onRemove!=null)TextButton(enabled=!busy,onClick=onRemove){Text("Retirer la charge")};TextButton(enabled=!busy,onClick=onClose){Text("Fermer")}})
    if(create)OpalineDialog(onDismissRequest={create=false},title={Text("Nouveau type de charge")},text={OpalineField(custom,{custom=it},"Nom du type *")},
        confirmButton={Button(enabled=runCatching {GovernancePolicy.label(custom)}.isSuccess,onClick={label=GovernancePolicy.label(custom);custom="";create=false}){Text("Utiliser ce type")}})
}
