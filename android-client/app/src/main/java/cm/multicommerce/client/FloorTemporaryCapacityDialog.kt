package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/** Session-only layout. Never writes the permanent table document. */
@Composable fun FloorTemporaryCapacityDialog(table: JSONObject,tables: List<JSONObject>,sessions: List<JSONObject>,busy: Boolean,
    onDismiss: ()->Unit,onCapacity: (Int)->Unit,onTransfer: (JSONObject)->Unit,onCloseSession: (String)->Unit) {
    val data=runCatching {JSONObject(table.optString("data"))}.getOrDefault(JSONObject())
    val current=data.optInt("capacity",0);val base=data.optInt("baseCapacity",current)
    val session=sessions.firstOrNull {it.optString("table_id")==table.optString("id") && it.optString("status")=="OPEN"}
    var next by remember(table.optString("id"),current){mutableIntStateOf(current)}
    var targetId by remember {mutableStateOf("")}
    var confirm by remember {mutableStateOf<String?>(null)}
    val targets=tables.filter {it.optString("id")!=table.optString("id") && runCatching {JSONObject(it.optString("data")).optString("zone")==data.optString("zone")}.getOrDefault(false)}
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text("Places pour cette séance · ${table.optString("label")}")},text={
        Column(Modifier.heightIn(max=560.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Plan permanent : $base place(s). Séance : $current place(s).")
            Text(androidx.compose.ui.res.stringResource(R.string.ui_cc429a6822d7))
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                OutlinedButton(enabled=!busy && next>0,onClick={next--}){Text(androidx.compose.ui.res.stringResource(R.string.ui_721e085b0cc0))}
                Text("$next place(s)",modifier=Modifier.padding(top=12.dp))
                OutlinedButton(enabled=!busy && next<24,onClick={next++}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c59dc4e44ff9))}
            }
            Text(androidx.compose.ui.res.stringResource(R.string.ui_8903388b2edd),style=MaterialTheme.typography.bodySmall)
            TextButton(enabled=!busy,onClick={next=base}){Text("Revenir à la capacité du plan ($base)")}
            HorizontalDivider()
            Text(androidx.compose.ui.res.stringResource(R.string.ui_406c28749e34),style=MaterialTheme.typography.titleSmall)
            CatalogChoice(CatalogField("Table de destination",choices=targets.map {it.optString("id") to it.optString("label")}),targetId,{targetId=it},!busy)
            OutlinedButton(enabled=!busy && current>0 && targets.any {it.optString("id")==targetId},onClick={confirm="TRANSFER"}){Text(androidx.compose.ui.res.stringResource(R.string.ui_e3b58850e064))}
            Text(androidx.compose.ui.res.stringResource(R.string.ui_3f6bf38a8187),style=MaterialTheme.typography.bodySmall)
            if(session!=null)TextButton(enabled=!busy,onClick={confirm="CLOSE"}){Text(androidx.compose.ui.res.stringResource(R.string.ui_8b75012a7521))}
        }
    },confirmButton={Button(enabled=!busy && next!=current,onClick={confirm="CAPACITY"}){Text(androidx.compose.ui.res.stringResource(R.string.ui_e07b996ffbe0))}},dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})
    confirm?.let {action ->
        val target=targets.firstOrNull {it.optString("id")==targetId}
        val text=when(action){"TRANSFER"->"Prêter une place de ${table.optString("label")} à ${target?.optString("label").orEmpty()} ? Le plan permanent ne changera pas.";"CLOSE"->"Clôturer cette séance ? L’opération sera refusée si une personne, un groupe ou une commande reste actif.";else->"Passer de $current à $next place(s) pour cette séance uniquement ?"}
        AlertDialog(onDismissRequest={if(!busy)confirm=null},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_30a8b7846961))},text={Text(text)},confirmButton={Button(enabled=!busy,onClick={
            confirm=null
            when(action){"TRANSFER"->if(target!=null)onTransfer(target);"CLOSE"->if(session!=null)onCloseSession(session.getString("id"));else->onCapacity(next)}
        }){Text(androidx.compose.ui.res.stringResource(R.string.ui_30a8b7846961))}},dismissButton={TextButton(enabled=!busy,onClick={confirm=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
    }
}
