package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/** Snapshots win over current configuration, including after a rename or product-rule edit. */
fun preparationSnapshot(order: JSONObject): JSONObject = runCatching {
    JSONObject(order.optString("data","{}")).optJSONObject("preparation")
}.getOrNull() ?: JSONObject().put("requiresPreparation",order.optString("route")=="KITCHEN")
    .put("stationId",if(order.optString("route")=="KITCHEN")"LEGACY_KITCHEN" else "LEGACY_DIRECT")
    .put("stationLabel",if(order.optString("route")=="KITCHEN")"Cuisine · historique" else "Service direct · historique")

@Composable fun PreparationSettings(commerce: CommerceViewModel,view: JSONObject,error: String,
    onWork: (()->Unit,()->Unit)->Unit) {
    val repo=commerce.repository;val busy=commerce.state.busy
    val stations=view.catalogRows("preparationStations");val products=view.catalogRows("products");val rules=view.catalogRows("preparationRules")
    var stationEdit by remember {mutableStateOf<JSONObject?>(null)}
    var stationOpen by remember {mutableStateOf(false)}
    var productOpen by remember {mutableStateOf(false)}
    OpalineCard(Modifier.fillMaxWidth()) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_5d78e9f60bb9),style=MaterialTheme.typography.titleMedium)
        Text(androidx.compose.ui.res.stringResource(R.string.ui_6e5e4d126248))
        Text("${rules.size} produit(s) configuré(s) · ${stations.count {it.optInt("active")==1}} station(s) active(s)",style=MaterialTheme.typography.bodySmall)
        if("catalog.write" in repo.actor.permissions) {
            if(stations.isEmpty())Button(enabled=!busy,onClick={onWork({repo.initializePreparationStations(newId());Unit},{})}){Text(androidx.compose.ui.res.stringResource(R.string.ui_9facf842bc6d))}
            else TextButton(enabled=!busy,onClick={onWork({repo.initializePreparationStations(newId());Unit},{})}){Text(androidx.compose.ui.res.stringResource(R.string.ui_e9663a11fc84))}
            Text(androidx.compose.ui.res.stringResource(R.string.ui_babcfef4e558),style=MaterialTheme.typography.bodySmall)
            OutlinedButton(enabled=!busy && stations.isNotEmpty(),onClick={productOpen=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_5e9b6b1225d2))}
            TextButton(enabled=!busy && stations.size<32,onClick={stationEdit=null;stationOpen=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_dd60e0df1201))}
            stations.forEach {station ->
                OutlinedButton(enabled=!busy,onClick={stationEdit=station;stationOpen=true},modifier=Modifier.fillMaxWidth()) {
                    Text(station.optString("label")+" · "+if(station.optInt("active")==0)"Inactive" else if(station.optInt("requires_preparation")==1)"Préparation" else "Service direct")
                }
            }
        } else Text(androidx.compose.ui.res.stringResource(R.string.ui_df27e5fbedc5))
    }
    if(stationOpen)PreparationStationDialog(stationEdit,busy,error,{stationOpen=false}) {id,label,prep,active,rev ->
        onWork({repo.savePreparationStation(newId(),id,label,prep,active,rev,"Configuration des stations");Unit},{stationOpen=false})
    }
    if(productOpen)PreparationProductDialog(products,rules,stations,"",busy,error,{productOpen=false}) {product,prep,station,rev,srev ->
        onWork({repo.saveProductPreparation(newId(),product,prep,station,rev,srev,"Configuration du service produit");Unit},{productOpen=false})
    }
}

@Composable private fun PreparationStationDialog(old: JSONObject?,busy: Boolean,error: String,onDismiss: ()->Unit,
    onSave: (String,String,Boolean,Boolean,Long)->Unit) {
    val id=remember {old?.optString("id") ?: newId()}
    var label by remember {mutableStateOf(old?.optString("label").orEmpty())}
    var prep by remember {mutableStateOf(old?.optInt("requires_preparation")!=0)}
    var active by remember {mutableStateOf(old?.optInt("active")!=0)}
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(if(old==null)"Créer une station" else "Modifier la station")},text={
        Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            OpalineField(label,{label=it.take(80)},"Nom de la station")
            Row {Text(androidx.compose.ui.res.stringResource(R.string.ui_e529db349dab),modifier=Modifier.weight(1f));Switch(prep,{prep=it},enabled=!busy)}
            Text(if(prep)"Les commandes passent par À préparer → En préparation → Prêt → Servi." else "Les commandes vont directement du statut Commandé au statut Servi, sans étape de préparation.",style=MaterialTheme.typography.bodySmall)
            Row {Text(androidx.compose.ui.res.stringResource(R.string.ui_e4c837625e58),modifier=Modifier.weight(1f));Switch(active,{active=it},enabled=!busy)}
            Text(androidx.compose.ui.res.stringResource(R.string.ui_b47362b1be06),style=MaterialTheme.typography.bodySmall)
            OpalineError(error)
        }
    },confirmButton={Button(enabled=!busy && label.isNotBlank(),onClick={onSave(id,label.trim(),prep,active,old?.optLong("revision") ?: -1L)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_71dc74873e23))}},dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
}

@Composable fun PreparationProductDialog(products: List<JSONObject>,rules: List<JSONObject>,stations: List<JSONObject>,initial: String,
    busy: Boolean,error: String,onDismiss: ()->Unit,onSave: (String,Boolean,String,Long,Long)->Unit) {
    var product by remember {mutableStateOf(initial)}
    val rule=rules.firstOrNull {it.optString("product")==product}
    var prep by remember(product){mutableStateOf(rule?.optInt("requires_preparation")==1)}
    var station by remember(product){mutableStateOf(rule?.optString("station").orEmpty())}
    val choices=stations.filter {it.optInt("active")==1 && (it.optInt("requires_preparation")==1)==prep}
    val selected=choices.firstOrNull {it.optString("id")==station}
    val expectedRuleRevision=remember(product){rule?.optLong("revision") ?: -1L}
    val expectedStationRevision=remember(product,station){selected?.optLong("revision") ?: -1L}
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_ea39e73a9835))},text={
        Column(Modifier.heightIn(max=500.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            CatalogChoice(CatalogField("Produit / variante",choices=products.map {it.optString("product") to it.optString("name")}),product,{product=it},!busy)
            Row {Text(androidx.compose.ui.res.stringResource(R.string.ui_b2e93fd401ed),modifier=Modifier.weight(1f));Switch(prep,{prep=it;station=""},enabled=!busy)}
            Text(if(prep)"Exemples : plat à dresser, cocktail, grillade. La station de préparation recevra la commande." else "Exemples : bouteille ou article prêt à remettre. Aucune étape de préparation n’est imposée.",style=MaterialTheme.typography.bodySmall)
            CatalogChoice(CatalogField(if(prep)"Station de préparation" else "Point de service direct",choices=choices.map {it.optString("id") to it.optString("label")}),station,{station=it},!busy)
            if(choices.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_c791a2256db8),color=MaterialTheme.colorScheme.error)
            Text(androidx.compose.ui.res.stringResource(R.string.ui_bdbc715e33ea),style=MaterialTheme.typography.bodySmall)
            OpalineError(error)
        }
    },confirmButton={Button(enabled=!busy && products.any {it.optString("product")==product} && selected!=null,onClick={onSave(product,prep,station,expectedRuleRevision,expectedStationRevision)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_72f55564ccdf))}},dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
}

@Composable fun AutomaticServiceOrderDialog(session: String,initialSeat: String,allowSeatEdit: Boolean,view: JSONObject,
    busy: Boolean,error: String,canConfigure: Boolean,onDismiss: ()->Unit,onConfigure: (String)->Unit,onInitialize: ()->Unit,onReload: ()->Unit,onOrder: (JSONObject)->Unit) {
    val supplies=view.catalogRows("supplies").filter {it.optLong("available")>0}
    val rules=view.catalogRows("preparationRules");val stations=view.catalogRows("preparationStations")
    var supply by remember {mutableStateOf("")};var quantity by remember {mutableStateOf("1")}
    val granularity=view.catalogRows("documents").firstOrNull {it.optString("kind")=="CONFIG"}?.let {runCatching {JSONObject(it.optString("data")).optString("granularity")}.getOrDefault("")}.orEmpty()
    var seat by remember {mutableStateOf(if(granularity=="TABLE")"" else initialSeat)};var reason by remember {mutableStateOf("Commande de service")}
    var localError by remember {mutableStateOf("")}
    val op=remember {newId()}
    val source=supplies.firstOrNull {it.optString("id")==supply}
    var packId by remember(supply) {mutableStateOf("")}
    val active=view.catalogRows("salePackagingIds").map {it.getString("value")}.toSet()
    val packOptions=view.catalogRows("packaging").filter {it.optString("product")==source?.optString("product") && it.optString("id") in active && it.optInt("archived")==0 && it.optString("kind")=="DETERMINISTIC"}
    val pack=packOptions.firstOrNull {it.optString("id")==packId}
    val tariff=pack?.let {packageTariff(view.catalogRows("saleTariffs"),it.getString("id"))}
    val converted=runCatching {if(packId.isBlank())parseQty(quantity) else packQuantity(quantity,checkNotNull(pack),checkNotNull(source).getString("product"))}.getOrNull()
    val rule=rules.firstOrNull {it.optString("product")==source?.optString("product")}
    val station=stations.firstOrNull {it.optString("id")==rule?.optString("station") && it.optInt("active")==1}
    val valid=(granularity!="SEAT" || seat.isNotBlank()) && source!=null && rule!=null && station!=null && (rule.optInt("requires_preparation")==station.optInt("requires_preparation"))
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(if(seat.isBlank())"Commander pour la table" else "Commander · $seat")},text={
        Column(Modifier.heightIn(max=540.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            CatalogChoice(CatalogField("Article et approvisionnement",choices=supplies.map {it.optString("id") to "${it.optString("name")} · ${qtyText(it.optLong("available"))} ${it.optString("unit")}"}),supply,{supply=it;localError=""},!busy)
            if(packOptions.isNotEmpty())SearchCreateChoice("Conditionnement",listOf("" to (source?.optString("unit") ?: "Unité"))+packOptions.map {it.getString("id") to it.getString("label")},packId,{packId=it;localError=""},!busy)
            OpalineField(quantity,{quantity=it;localError=""},"Quantité · ${pack?.optString("label") ?: source?.optString("unit").orEmpty()}")
            if(tariff!=null)runCatching {packagePrice(quantity,tariff)}.getOrNull()?.let {JourneyCompactRow(moneyText(it),"Tarif du conditionnement")}
            if(converted!=null && source!=null)JourneyCompactRow("${qtyText(converted)} ${source.optString("unit")}",if(converted>source.optLong("available"))"Stock insuffisant sur cet approvisionnement" else "Équivalent stock")
            if(allowSeatEdit && granularity!="TABLE")OpalineField(seat,{seat=it},"Place / groupe · facultatif")
            if(granularity=="SEAT" && seat.isBlank())Text(androidx.compose.ui.res.stringResource(R.string.ui_662dc9bbab68),color=MaterialTheme.colorScheme.error)
            if(canConfigure && stations.isEmpty())OutlinedButton(enabled=!busy,onClick=onInitialize){Text(androidx.compose.ui.res.stringResource(R.string.ui_9facf842bc6d))}
            if(source!=null) {
                if(rule!=null && station!=null) {
                    Text("Destination automatique : ${station!!.optString("label")}",fontWeight=FontWeight.SemiBold)
                    Text(if(rule!!.optInt("requires_preparation")==1)"Préparation requise avant service." else "Service direct : aucune étape de préparation.")
                } else Text(androidx.compose.ui.res.stringResource(R.string.ui_77ac7ce59855),color=MaterialTheme.colorScheme.error)
                if(canConfigure)TextButton(enabled=!busy && stations.isNotEmpty(),onClick={onConfigure(source.getString("product"))}){Text(if(rule==null)"Configurer ce produit" else "Modifier sa règle de service")}
                else if(!valid)Text(androidx.compose.ui.res.stringResource(R.string.ui_bed18775677f))
            }
            OpalineField(reason,{reason=it.take(500)},"Motif / remarque")
            Text(androidx.compose.ui.res.stringResource(R.string.ui_238d376ed60f),style=MaterialTheme.typography.bodySmall)
            TextButton(enabled=!busy,onClick={localError="";onReload()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_8f945bc10361))}
            OpalineError(localError.ifBlank {error})
        }
    },confirmButton={Button(enabled=!busy && valid && quantity.isNotBlank() && reason.isNotBlank(),onClick={
        runCatching {
            val qty=checkNotNull(converted);checkRule(qty<=source!!.optLong("available"),"INSUFFICIENT_AVAILABLE_STOCK")
            onOrder(json("id" to op,"session" to session,"supply" to supply,"quantity" to qty,"price" to source!!.getLong("price"),"seat" to seat,"reason" to reason.trim(),"ruleRevision" to rule!!.getLong("revision"),"stationRevision" to station!!.getLong("revision"),"salePackaging" to packId,"expectedPackTariff" to tariff,"saleQuantity" to quantity.trim().replace(',','.')))
        }.onFailure {localError=sectorError(it)}
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_6a564a1e4b6c))}},dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
}

@Composable fun PreparationQueue(view: JSONObject,busy: Boolean,canServe: Boolean,onTransition: (JSONObject,String)->Unit) {
    val orders=view.catalogRows("orders").filter {it.optString("status") in setOf("ORDERED","PREPARING","READY")}
    val supplies=view.catalogRows("supplies");val sessions=view.catalogRows("sessions");val tables=view.catalogRows("documents")
    var filter by remember {mutableStateOf("PREPARATION")}
    val snapshots=orders.map {preparationSnapshot(it)}
    val stations=snapshots.map {it.optString("stationId") to it.optString("stationLabel")}.distinctBy {it.first}
    val options=listOf("PREPARATION" to "Toutes les préparations","DIRECT" to "Service direct","ALL" to "Toutes les commandes en cours")+stations.map {"STATION:"+it.first to it.second}
    CatalogChoice(CatalogField("File de service",choices=options),filter,{filter=it},!busy)
    val shown=orders.filter {order ->val meta=preparationSnapshot(order);when(filter){"PREPARATION"->meta.optBoolean("requiresPreparation");"DIRECT"->!meta.optBoolean("requiresPreparation");"ALL"->true;else->filter=="STATION:"+meta.optString("stationId")}}.sortedBy {it.optString("at")}
    if(shown.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_f4317255182e))
    val columns=if(LocalOpalineWindowWidth.current>=900.dp)2 else 1
    shown.chunked(columns).forEach {chunk ->
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
       chunk.forEach {line ->
        Box(Modifier.weight(1f)) {
        val meta=preparationSnapshot(line);val session=sessions.firstOrNull {it.optString("id")==line.optString("session")}
        val table=tables.firstOrNull {it.optString("id")==session?.optString("table_id")}
        OpalineCard(Modifier.fillMaxWidth()) {
            Text(supplies.firstOrNull {it.optString("id")==line.optString("supply")}?.optString("name") ?: "Article",style=MaterialTheme.typography.titleSmall)
            Text("${qtyText(line.optLong("quantity"))} · ${table?.optString("label") ?: "Séance"} · ${line.optString("seat").ifBlank {"Table"}}")
            Text(meta.optString("stationLabel")+" · "+sectorStatus(line.optString("status")),style=MaterialTheme.typography.bodySmall)
            if(canServe) {
                val next=PreparationPolicy.next(meta.optBoolean("requiresPreparation"),line.optString("status"))
                if(next!=null)Button(enabled=!busy,onClick={onTransition(line,next)}){Text(sectorStatus(next))}
                if(line.optString("status")=="ORDERED")TextButton(enabled=!busy,onClick={onTransition(line,"CANCELLED")}){Text(androidx.compose.ui.res.stringResource(R.string.ui_895527b6918e))}
            }
        }
        }
       }
      }
    }
}
