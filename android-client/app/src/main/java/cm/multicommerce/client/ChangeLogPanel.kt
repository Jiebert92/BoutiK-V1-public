package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

private val auditLabels=mapOf("outcome" to "Décision","quantity" to "Quantité (milli-unités)","accepted" to "Accepté (milli-unités)","refused" to "Refusé (milli-unités)","pending" to "À statuer (milli-unités)","title" to "Inventaire","counted" to "Quantité comptée (milli-unités)","expected" to "Quantité attendue (milli-unités)","status" to "État","pickup" to "Retrait prévu","deposit" to "Acompte","value" to "Choix","parent" to "Référentiel","active" to "État actif","name" to "Nom","phone" to "Téléphone","address" to "Adresse","notes" to "Notes","country" to "Pays","kind" to "Type","currency" to "Devise","contact" to "Contact","city" to "Ville","lead_days" to "Délai","terms" to "Conditions","label" to "Libellé","amount" to "Montant","basis" to "Ventilation","reference" to "Référence","effectiveDate" to "Date effective","archived" to "Archivé")
private fun auditFields(raw: String): List<Pair<String,String>> {
    val data=runCatching {JSONObject(raw)}.getOrDefault(JSONObject())
    val profile=data.optJSONObject("profil")
    return auditLabels.mapNotNull { (key,label) -> (data.catalogText(key).ifBlank {profile?.catalogText(key).orEmpty()}).takeIf {it.isNotBlank()}?.let {label to it.take(1000)} }
}
@Composable internal fun ChangeLogPanel(commerce: CommerceViewModel,actorName: String) {
    val store=commerce.repository.actor.store
    var rows by remember(commerce,store) {mutableStateOf<List<JSONObject>>(emptyList())}
    var selection by remember(commerce,store) {mutableStateOf<JSONObject?>(null)}
    var error by remember(commerce,store) {mutableStateOf("")}
    var loading by remember(commerce,store) {mutableStateOf(false)}
    var pages by remember(commerce,store) {mutableStateOf(listOf(Long.MAX_VALUE))}
    var hasMore by remember(commerce,store) {mutableStateOf(false)}
    var category by remember(commerce,store) {mutableStateOf("ALL")}
    var day by remember(commerce,store) {mutableStateOf("")}
    var endDay by remember(commerce,store) {mutableStateOf("")}
    var appliedCategory by remember(commerce,store) {mutableStateOf("ALL")}
    var appliedDay by remember(commerce,store) {mutableStateOf("")}
    var appliedEnd by remember(commerce,store) {mutableStateOf("")}
    var search by remember(commerce,store) {mutableStateOf("")}
    var appliedSearch by remember(commerce,store) {mutableStateOf("")}
    var authorId by remember(commerce,store) {mutableStateOf("")}
    var appliedAuthorId by remember(commerce,store) {mutableStateOf("")}
    var focusedObjectId by remember(commerce,store) {mutableStateOf("")}
    fun load(target: List<Long>,kind: String=appliedCategory,from: String=appliedDay,to: String=appliedEnd,term: String=appliedSearch,author: String=appliedAuthorId,objectId: String=focusedObjectId) {
        if(loading)return
        loading=true;error=""
        commerce.read(CommerceQuery.ChangeLog(target.last(),kind,from,to,term,author,objectId),{value ->
            rows=value.catalogRows("entries");pages=target;hasMore=value.optBoolean("hasMore");selection=null
            appliedCategory=kind;appliedDay=from;appliedEnd=to;appliedSearch=term;focusedObjectId=objectId;appliedAuthorId=author;loading=false
        },{loading=false;error="Impossible de lire le journal. Les résultats précédents sont conservés."})
    }
    LaunchedEffect(commerce,store) {load(listOf(Long.MAX_VALUE))}
    SearchCreateChoice("Type d’action",listOf("ALL" to "Toutes","ARCHIVE" to "Archives et retraits","TARIFF" to "Tarifs de conditionnement","RESERVATION" to "Réservations","TRANSFER" to "Transferts","STOCKTAKE" to "Inventaires","STOCK_DECISION" to "Décisions de stock","AFTERCARE" to "Retours, avoirs et remboursements","CASH_SESSION" to "Sessions de caisse","EXPORT" to "Exports"),category,{category=it},!loading)
    OutlinedTextField(value=search,onValueChange={search=it.take(160)},label={Text("Identifiant du dossier ou motif")},enabled=!loading,singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(value=authorId,onValueChange={authorId=it.take(160)},label={Text("Identifiant du compte auteur")},enabled=!loading,singleLine=true,modifier=Modifier.fillMaxWidth())
    if(appliedAuthorId.isNotBlank())Text("Auteur filtré : ${if(appliedAuthorId==commerce.repository.actor.id)actorName else appliedAuthorId}",style=MaterialTheme.typography.bodySmall)
    if(focusedObjectId.isNotBlank()) {
        JourneyCompactRow("Dossier ciblé",focusedObjectId)
        TextButton(enabled=!loading,onClick={load(listOf(Long.MAX_VALUE),objectId="")}) {Text("Retirer le filtre dossier")}
    }
    OpalineDateField(day,{day=it},"Du · facultatif")
    OpalineDateField(endDay,{endDay=it},"Au · facultatif")
    val startValid=day.isBlank() || runCatching {java.time.LocalDate.parse(day)}.isSuccess
    val endValid=endDay.isBlank() || runCatching {java.time.LocalDate.parse(endDay)}.isSuccess
    val ordered=day.isBlank() || endDay.isBlank() || day<=endDay
    if(startValid && endValid && !ordered)Text("La date de début doit précéder ou égaler la date de fin.")
    OutlinedButton(enabled=!loading && startValid && endValid && ordered,onClick={load(listOf(Long.MAX_VALUE),category,day,endDay,search.trim(),authorId.trim())}) {Text("Appliquer les filtres")}
    if(category!=appliedCategory || day!=appliedDay || endDay!=appliedEnd || search.trim()!=appliedSearch || authorId.trim()!=appliedAuthorId)Text("Filtres modifiés, pas encore appliqués.",style=MaterialTheme.typography.bodySmall)
    TextButton(enabled=!loading && (category!="ALL" || day.isNotBlank() || endDay.isNotBlank() || appliedCategory!="ALL" || appliedDay.isNotBlank() || appliedEnd.isNotBlank() || search.isNotBlank() || appliedSearch.isNotBlank() || authorId.isNotBlank() || appliedAuthorId.isNotBlank() || focusedObjectId.isNotBlank()),onClick={
        category="ALL";day="";endDay="";search="";authorId="";load(listOf(Long.MAX_VALUE),kind="ALL",from="",to="",term="",author="",objectId="")
    }) {Text("Réinitialiser les filtres")}
    if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
    OpalineError(error)
    if(rows.isEmpty() && !loading && error.isBlank())Text("Aucune action enregistrée sur cette page.")
    rows.forEach {row ->
        val before=runCatching {JSONObject(row.catalogText("before_state"))}.getOrDefault(JSONObject())
        val event=row.catalogText("event")
        val label=when(event){"REPORT_EXPORTED" -> {
            val details=runCatching {JSONObject(row.catalogText("after_state"))}.getOrDefault(JSONObject())
            val report=when(details.optString("report")){"ACTIVITY" -> "Rapport d’activité";"CATALOG" -> "Catalogue";else -> "Rapport"}
            listOf("Export · $report",details.optString("format")).filter {it.isNotBlank()}.joinToString(" · ")
        };"PHOTO_REMOVED" -> "Photo retirée";"DOCUMENT_REMOVED" -> "Document retiré";"CASH_OPENED" -> "Caisse ouverte";"CASH_CLOSED" -> if(runCatching {JSONObject(row.catalogText("after_state")).optBoolean("alert_required")}.getOrDefault(false))"Caisse clôturée avec écart" else "Caisse clôturée";"CUSTOMER_RETURN_ACCEPTED" -> "Retour client accepté";"COMMERCIAL_CREDIT_ISSUED" -> "Avoir sans retour émis";"SALE_REFUNDED" -> "Remboursement enregistré";"STOCK_RISK_OPENED" -> "Dossier de stock ouvert";"STOCK_RISK_DECIDED" -> "Décision de stock enregistrée";"PENDING_RESOLVED" -> "Quantité reçue traitée";"QUARANTINE_RELEASED" -> "Quarantaine levée";"STOCK_QUARANTINED" -> "Stock mis en quarantaine";"STOCKTAKE_ADJUSTED" -> "Écart d’inventaire appliqué";"STOCKTAKE_STARTED" -> "Inventaire démarré";"STOCKTAKE_LINE_SAVED" -> "Comptage enregistré";"STOCKTAKE_RECOUNTED" -> "Nouveau comptage enregistré";"STOCKTAKE_CLOSED" -> if(runCatching {JSONObject(row.catalogText("after_state")).optString("status")=="CANCELLED"}.getOrDefault(false))"Inventaire annulé" else "Inventaire validé";"CATALOG_ARCHIVE_CHANGED" -> if(runCatching {JSONObject(row.catalogText("after_state")).optBoolean("archived")}.getOrDefault(false))"Archivage du catalogue" else "Réactivation du catalogue";"SALE_PACKAGE_TARIFF_CHANGED" -> "Tarif du conditionnement modifié";"REFERENCE_REMOVED" -> "Choix archivé";"REFERENCE_RESTORED" -> "Choix réactivé";"RESERVATION_STATUS_CHANGED" -> "État de réservation modifié";"CUSTOMER_STOCK_RESERVED" -> "Réservation créée";"TRANSFER_REQUESTED" -> "Transfert demandé";"TRANSFER_RESPONSE" -> "Réponse au transfert";"TRANSFER_CANCELLED" -> "Transfert annulé";"TRANSFER_DISPATCHED" -> "Transfert expédié";"TRANSFER_RECEIVED","TRANSFER_RECEIVED_AT_DESTINATION" -> "Réception de transfert";"TRANSFER_INCIDENT_RECORDED" -> "Incident en transit";"SUPPLY_DRAFT_DISCARDED" -> "Brouillon d’approvisionnement abandonné";"LOT_CHARGE_WITHDRAWN" -> "Charge retirée";"LOT_REFERENCE_RESERVED" -> "Numéro de lot réservé";else -> event.replace('_',' ').lowercase().replaceFirstChar {it.uppercase()}}
        val actor=row.catalogText("actor").let {if(it==commerce.repository.actor.id)actorName else it}
        val item=before.catalogText("name").ifBlank {before.catalogText("label")}.ifBlank {before.catalogText("value")}.ifBlank {before.catalogText("title")}
        JourneyCompactRow(if(item.isBlank())label else "$label · $item","${row.catalogText("at").take(16).replace('T',' ')} · $actor") {JourneyInfo {selection=row}}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        TextButton(enabled=!loading,onClick={load(listOf(Long.MAX_VALUE))}){Text(if(pages.size==1)"Actualiser" else "Revenir au début")}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        TextButton(enabled=!loading && pages.size>1,onClick={load(pages.dropLast(1))}){Text("Plus récent")}
        TextButton(enabled=!loading && hasMore && rows.isNotEmpty(),onClick={load(pages+rows.last().getLong("cursor"))}){Text("Plus ancien") }
    }
    selection?.let {row -> OpalineDialog(onDismissRequest={selection=null},title={Text("Détails de l’action")},text={
        Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            val entryAuthor=row.catalogText("actor")
            val entryName=if(entryAuthor==commerce.repository.actor.id)actorName else entryAuthor
            Text("Auteur : $entryName")
            if(entryAuthor.isNotBlank() && entryAuthor!=entryName)Text("Identifiant du compte : $entryAuthor",style=MaterialTheme.typography.bodySmall)
            if(entryAuthor.isNotBlank())TextButton(enabled=!loading,onClick={
                // Keep the other applied criteria, not edits still waiting to be applied.
                authorId=entryAuthor;load(listOf(Long.MAX_VALUE),author=entryAuthor)
            }) {Text("Filtrer sur cet auteur")}
            val entryObjectId=row.catalogText("object_id")
            Text(row.catalogText("at"));Text("Objet : $entryObjectId");Text(row.catalogText("reason"))
            if(entryObjectId.isNotBlank() && entryObjectId.length<=512 && entryObjectId!=focusedObjectId)TextButton(enabled=!loading,onClick={
                load(listOf(Long.MAX_VALUE),objectId=entryObjectId)
            }) {Text("Filtrer sur ce dossier")}
            if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(error.isNotBlank())OpalineError(error)
            if(row.catalogText("event")=="REPORT_EXPORTED") {
                val details=runCatching {JSONObject(row.catalogText("after_state"))}.getOrDefault(JSONObject())
                val start=details.optString("start");val end=details.optString("end")
                if(details.optString("report")=="ACTIVITY" && details.has("start") && details.has("end")) {
                    Text(if(start.isBlank() && end.isBlank())"Période : tout l’historique" else "Période : ${start.ifBlank {"Début"}} au ${end.ifBlank {"Sans fin"}}")
                }
                if(details.optString("report")=="CATALOG" && details.has("lines"))Text("Lignes : ${details.optInt("lines")}")
                Text("Cette trace ne confirme pas la remise du fichier à un destinataire.",style=MaterialTheme.typography.bodySmall)
            }
            if(row.catalogText("event")=="CASH_CLOSED") {
                val snapshot=runCatching {JSONObject(row.catalogText("after_state"))}.getOrDefault(JSONObject())
                val expected=snapshot.optJSONObject("expected")
                val counted=snapshot.optJSONObject("counted")
                val differences=snapshot.optJSONObject("differences")
                if(expected!=null && counted!=null && differences!=null)cashChannels.forEach {(code,label) ->
                    if(expected.has(code) && counted.has(code) && differences.has(code))JourneyCompactRow(label,
                        "Attendu : ${moneyText(expected.getLong(code))} · Déclaré : ${moneyText(counted.getLong(code))} · Écart : ${moneyText(differences.getLong(code))}")
                }
            }
            listOf("Avant" to "before_state","Après" to "after_state").forEach {(title,key) ->
                val fields=auditFields(row.catalogText(key))
                if(fields.isNotEmpty()) {Text(title,style=MaterialTheme.typography.titleSmall);fields.forEach {(label,value) ->Text("$label : $value")}}
            }
        }
    },confirmButton={TextButton(onClick={selection=null}){Text("Fermer")}}) }
}
