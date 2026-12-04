package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable internal fun DailyCashExpenseCard(commerce:CommerceViewModel,session:String,available:Long,canWrite:Boolean):Long? {
    var data by remember(session){mutableStateOf<JSONObject?>(null)}
    var issue by remember(session){mutableStateOf("")}
    var expanded by remember(session){mutableStateOf(false)}
    var editing by remember(session){mutableStateOf(false)}
    var category by remember(session){mutableStateOf("Transport")}
    var custom by remember(session){mutableStateOf("")}
    var amount by remember(session){mutableStateOf("")}
    var note by remember(session){mutableStateOf("")}
    val options=listOf("Transport","Petites fournitures","Entretien","Livraison","Autre")
    val busy=commerce.state.busy
    fun refresh(){commerce.read(CommerceQuery.DailyCashExpenses(session),{data=it;issue=""},{issue=commercialError(it)})}
    LaunchedEffect(session,available){refresh()}
    OpalineCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Dépenses courantes",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
            data?.let {Text(moneyText(it.getLong("total")),style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Réduire" else "Afficher")}
            if(canWrite)TextButton(enabled=!busy && available>0,onClick={editing=true;issue=""}){Text("Ajouter")}
        }
        if(canWrite && available<=0L)Text("Pas d’espèces disponibles dans le tiroir.",style=MaterialTheme.typography.bodySmall)
        if(expanded) {
            val entries=data?.catalogRows("items").orEmpty()
            if(entries.isEmpty())Text("Aucune dépense enregistrée.")
            entries.forEach {row ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(row.getString("label"),Modifier.weight(1f));Text(moneyText(row.getLong("amount")))
                }
            }
            if(entries.size==30)Text("Affichage limité aux 30 dernières dépenses ; le total couvre toute la session.",style=MaterialTheme.typography.bodySmall)
        }
        if(!editing)OpalineError(issue)
    }
    if(editing) {
        val value=runCatching {parseMoney(amount)}.getOrNull()
        val label=if(category=="Autre")custom.trim() else category
        OpalineDialog(onDismissRequest={if(!busy)editing=false},title={Text("Dépense courante")},text={
            Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Espèces disponibles : ${moneyText(available)}")
                SearchCreateChoice("Catégorie",options.map {it to it},category,{category=it},!busy)
                if(category=="Autre")OpalineField(custom,{custom=it},"Libellé",enabled=!busy)
                OpalineMoneyField(amount,{amount=it},"Montant payé en espèces",enabled=!busy)
                if(value!=null && value>available)Text("Cette dépense dépasse le solde du tiroir.",color=MaterialTheme.colorScheme.error)
                OpalineField(note,{note=it},"Motif",enabled=!busy)
                OpalineError(issue)
            }
        },confirmButton={Button(enabled=!busy && value!=null && value in 1L..available && label.isNotBlank() && note.isNotBlank(),onClick={
            val op=newId();val reason=note.trim();val paid=checkNotNull(value)
            commerce.execute({commerce.repository.recordDailyCashExpense(op,session,label,paid,reason);Unit}){result ->
                if(result.commandSucceeded){editing=false;amount="";note="";custom="";expanded=true;refresh()}
                else issue=commercialError(result.commandError ?: IllegalStateException("Enregistrement impossible"))
            }
        }){Text("Enregistrer")}},dismissButton={TextButton(enabled=!busy,onClick={editing=false}){Text("Annuler")}})
    }
    return data?.optLong("total")
}
