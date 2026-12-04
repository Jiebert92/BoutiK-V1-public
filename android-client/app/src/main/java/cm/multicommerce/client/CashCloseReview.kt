package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

internal val cashChannels=listOf("CASH" to "Espèces", "MOBILE_MONEY" to "Mobile Money", "CARD" to "Carte", "BANK" to "Virement")

@Composable internal fun CashCloseReview(session: String,expected: JSONObject,busy: Boolean,onDismiss: ()->Unit,dailyExpenses: Long?=null,
    onConfirm: (String,List<Long>,String)->Unit) {
    var entries by remember(session){mutableStateOf(List(4){""})}
    var reason by remember(session){mutableStateOf("")}
    var operation by remember(session){mutableStateOf(newId())}
    val amounts=entries.map {raw->if(raw.isBlank())null else runCatching {parseMoney(raw)}.getOrNull()?.takeIf {it>=0L}}
    val diffs=cashChannels.mapIndexed {index,(code,_) -> amounts[index]?.let {it-expected.getLong(code)}}
    val mismatch=diffs.any {it!=null && it!=0L}
    val valid=amounts.all {it!=null} && reason.length<=500 && (!mismatch || reason.isNotBlank())
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text("Clôturer la caisse")},text={
        Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Saisissez les montants vérifiés. Entrez 0 pour un moyen non utilisé.")
            dailyExpenses?.let {Text("Dépenses courantes déjà déduites : ${moneyText(it)}",style=MaterialTheme.typography.titleSmall)}
            cashChannels.forEachIndexed {index,(code,label) ->
                OpalineMoneyField(entries[index],{next->entries=entries.toMutableList().apply {set(index,next)};operation=newId()},label,enabled=!busy)
                val diff=diffs[index]
                Text("Attendu : ${moneyText(expected.getLong(code))}"+(if(diff==null)"" else " · Écart : ${if(diff>0)"+" else ""}${moneyText(diff)}"),
                    style=MaterialTheme.typography.bodySmall,color=if(diff!=null && diff!=0L)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OpalineField(reason,{reason=it;operation=newId()},if(mismatch)"Motif de l’écart (obligatoire)" else "Motif (facultatif)",enabled=!busy)
            if(reason.length>500)Text("Le motif ne peut pas dépasser 500 caractères.",color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={Button(enabled=!busy && valid,onClick={onConfirm(operation,amounts.filterNotNull(),reason.trim())}){Text("Confirmer la clôture")}},
        dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text("Revenir")}})
}
