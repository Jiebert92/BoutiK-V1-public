package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable internal fun SupervisedCashPanel(commerce:CommerceViewModel) {
    var expanded by remember {mutableStateOf(false)}
    var sessions by remember {mutableStateOf<List<JSONObject>>(emptyList())}
    var selected by remember {mutableStateOf<JSONObject?>(null)}
    var message by remember {mutableStateOf("")}
    val busy=commerce.state.busy
    fun refresh(){commerce.read(CommerceQuery.SupervisedCash,{sessions=it.catalogRows("items")},{message=commercialError(it)})}
    OpalineCard(Modifier.fillMaxWidth()) {
        Text("Caisses de l’équipe",style=MaterialTheme.typography.titleSmall)
        TextButton(enabled=!busy,onClick={expanded=!expanded;if(expanded)refresh()}){Text(if(expanded)"Réduire" else "Afficher")}
        if(expanded) {
            TextButton(enabled=!busy,onClick={refresh()}){Text("Actualiser")}
            if(!busy && sessions.isEmpty())Text("Aucune autre caisse ouverte dans cette boutique.")
            sessions.take(30).forEach {s ->
                TextButton(enabled=!busy,onClick={selected=s;message=""}){Text("${s.getString("actor")} · ${s.getString("at").take(16)} · ${moneyText(s.getJSONObject("expected").optLong("CASH"))}")}
            }
            if(sessions.size>30)Text("30 premières sessions ouvertes affichées.")
        }
        OpalineError(message)
    }
    selected?.let {s ->
        val id=s.getString("id")
        CashCloseReview(id,s.getJSONObject("expected"),busy,onDismiss={selected=null},dailyExpenses=s.getLong("dailyExpenses")) {op,c,reason ->
            commerce.execute({commerce.repository.closeCash(op,id,c[0],c[1],c[2],reason,c[3]);Unit}){result ->
                selected=null
                message=if(result.commandSucceeded)"Clôture enregistrée." else commercialError(result.commandError ?: IllegalStateException("Clôture impossible"))
                refresh()
            }
        }
    }
}
