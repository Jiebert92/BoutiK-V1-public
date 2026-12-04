package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable internal fun LifecycleJournalSection(commerce:CommerceViewModel,actorName:String) {
    var removed by remember(commerce.repository.actor.store) {mutableStateOf(false)}
    OutlinedButton(onClick={removed=!removed}) {Text(if(removed) "Revenir au journal complet" else "Éléments supprimés")}
    if(removed) DeletedItemsPanel(commerce) else ChangeLogPanel(commerce,actorName)
}

@Composable private fun DeletedItemsPanel(commerce:CommerceViewModel) {
    val store=commerce.repository.actor.store
    var entries by remember(store) {mutableStateOf<List<JSONObject>>(emptyList())}
    var detail by remember(store) {mutableStateOf<JSONObject?>(null)}
    var loading by remember(store) {mutableStateOf(false)}
    var error by remember(store) {mutableStateOf("")}
    fun load(){loading=true;error="";commerce.read(CommerceQuery.DeletedItems(),
        {entries=it.catalogRows("items");loading=false},
        {error=it.message ?: "Lecture impossible";loading=false})}
    LaunchedEffect(store){load()}
    Text("Éléments supprimés",style=MaterialTheme.typography.titleMedium)
    Text("Historique des retraits, annulations et corrections. Les documents originaux sont conservés.")
    if(loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(error.isNotBlank()) OpalineError(error)
    if(!loading && error.isBlank() && entries.isEmpty()) Text("Aucune opération enregistrée.")
    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().heightIn(max=360.dp)) {
        items(entries.size) {index ->
            val row=entries[index]
            val title=when(row.catalogText("event")) {
                "CUSTOMER_ARCHIVED" -> "Client archivé"
                "ORDER_STATUS_CHANGED" -> "Commande annulée"
                "ORDER_REMAINDER_CANCELLED" -> "Reliquat annulé"
                "TRANSFER_CANCELLED" -> "Transfert annulé"
                "INVENTORY_CANCELLED" -> "Inventaire annulé"
                "SALE_REFUNDED" -> "Remboursement enregistré"
                "COMMERCIAL_CREDIT_ISSUED" -> "Avoir émis"
                "CATALOG_ARCHIVE_CHANGED" -> "Élément du catalogue archivé"
                "LOT_CHARGE_WITHDRAWN" -> "Charge retirée"
                else -> "Élément retiré"
            }
            JourneyCompactRow(title,"${row.catalogText("object_id")} · ${row.catalogText("at")}",actions={JourneyInfo {detail=row}})
        }
    }
    TextButton(enabled=!loading,onClick={load()}){Text("Actualiser")}
    detail?.let {row ->
        OpalineDialog(onDismissRequest={detail=null},title={Text("Détails de l’opération")},text={
            Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Référence : ${row.catalogText("object_id")}")
                Text("Date : ${row.catalogText("at")}")
                Text("Auteur : ${row.catalogText("actor")}")
                Text("Motif : ${row.catalogText("reason")}")
            }
        },confirmButton={TextButton(onClick={detail=null}){Text("Fermer")}})
    }
}
