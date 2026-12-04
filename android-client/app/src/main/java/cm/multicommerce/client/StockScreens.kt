package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

class StockWorkspace {
    var view by mutableStateOf<JSONObject?>(null)
    var attempted by mutableStateOf(false)
    var tab by mutableIntStateOf(0)
    var selected by mutableStateOf<String?>(null)
    var query by mutableStateOf("")
    /** États-tab focus set by cross-screen links (alerts): "", "EXPIRED", "QUARANTINE" or "TO_DECIDE". */
    var focus by mutableStateOf("")
    var history by mutableStateOf<JSONObject?>(null)
    /** Chantier 2 ter : produit dont la fiche partagée est ouverte depuis le détail d'un lot. */
    var productSheet by mutableStateOf<String?>(null)
    var form by mutableStateOf<CatalogEditor?>(null)
    var result by mutableStateOf<JSONObject?>(null)
    var stocktake by mutableStateOf<JSONObject?>(null)
    var transferDraft by mutableStateOf<TransferDraft?>(null)
    var message by mutableStateOf("")
    fun clear(){form?.clear();transferDraft?.clear();form=null;transferDraft=null;view=null;result=null;stocktake=null;selected=null;query="";focus="";history=null;productSheet=null;message="";attempted=false;tab=0}
}
fun stockBucketLabel(value: String)=mapOf("AVAILABLE" to "Disponible","RESERVED" to "Réservé","QUARANTINE" to "Quarantaine","IN_TRANSIT" to "En transfert","TO_DECIDE" to "À statuer")[value] ?: value
fun transferStatus(value: String)=mapOf("REQUESTED" to "Demandé · réservé","ACCEPTED" to "Accepté","DISPATCHED" to "Expédié / en transit","PARTIAL" to "Réception partielle / incident","RECEIVED" to "Transit soldé · contrôles à vérifier","CANCELLED" to "Annulé","REJECTED" to "Refusé")[value] ?: value
/** VF-8 : libellés commerçants des décisions sur stock à statuer (les codes bruts ne s'affichent plus). */
fun riskOutcomeLabel(value: String)=mapOf("RELEASE" to "Réintégré au stock","QUARANTINE" to "Maintenu en quarantaine","LOSS" to "Perte confirmée","SUPPLIER_RETURN" to "Retour fournisseur")[value] ?: value
fun stockError(error: Throwable): String=when {
    error.message=="STOCK_TRANSFER_CHANGED" || error.message=="STOCKTAKE_CHANGED" -> "Le dossier a changé. Actualisez avant de poursuivre."
    error.message=="STOCK_TRANSFER_OVER_RECEIPT" -> "Cette quantité dépasse le solde restant en transit."
    error.message=="STOCKTAKE_RECOUNT_REQUIRED" -> "Le stock a bougé depuis le relevé. Recomptez les lignes concernées et actualisez leur référence."
    error.message=="STOCKTAKE_PENDING_DECISION_REQUIRED" -> "Un écart sur le stock à statuer nécessite d’abord une décision sur les dossiers concernés, puis un nouveau comptage."
    error.message=="STOCKTAKE_INCOMPLETE" -> "Comptez toutes les lignes et tous les états, y compris les quantités nulles."
    error.message=="STOCK_RISK_DECISION_REQUIRED" -> "Cette quantité est liée à un dossier à statuer. Utilisez sa décision autorisée."
    error.message=="STOCK_INITIALIZATION_NOT_EMPTY" || error.message=="STOCK_ALREADY_INITIALIZED" -> "Le stock initial ne peut être chargé qu’une fois, avant le premier mouvement du magasin."
    error.message=="STOCK_TRANSFER_UNIT_MISMATCH" -> "Les unités de base des deux articles ne correspondent pas. Aucune conversion implicite n’est faite."
    error.message=="INSUFFICIENT_SOURCE_STOCK" || error.message=="STOCK_QUANTITY_INVALID" -> "Quantité indisponible ou invalide. Vérifiez le solde et l’unité de base."
    error.message=="EXPIRED_NOT_SELLABLE" -> "Un stock expiré ne peut pas redevenir vendable. Isolez-le pour décision."
    error.message?.startsWith("STOCK_")==true -> "Opération refusée : vérifiez le dossier, les quantités, les droits et les états. Aucune validation partielle n’est conservée."
    else -> catalogError(error)
}
@Composable fun StockOperationsScreen(commerce: CommerceViewModel,stores: List<StoreAccess>) {
    val ui=commerce.workspace.stockOps;val repo=commerce.repository;val busy=commerce.state.busy;val rights=repo.actor.permissions
    fun refresh(after: ()->Unit={}){ui.attempted=true;if(!commerce.state.busy)commerce.read(CommerceQuery.StockOperations,{ui.view=it;after()},{ui.message=stockError(it)})}
    fun <T> read(request: CommerceQuery<T>,done: (T)->Unit){if(!commerce.state.busy)commerce.read(request,done,{ui.message=stockError(it)})}
    fun submit(work: ()->Unit){if(commerce.state.busy)return;commerce.execute(work){outcome->
        if(outcome.commandSucceeded){ui.form?.clear();ui.form=null;ui.transferDraft?.clear();ui.transferDraft=null;ui.message="Enregistré et tracé.";refresh {ui.stocktake?.getString("id")?.let {id->read(CommerceQuery.Stocktake(id)){ui.stocktake=it}}}}
        else {val message=stockError(outcome.commandError ?: IllegalStateException("STOCK_FAILED"));ui.message=message;ui.form?.error=message;ui.transferDraft?.error=message}
    }}
    LaunchedEffect(busy){if(ui.view==null && !ui.attempted && !busy)refresh()}
    // Chantier 2 ter : vue catalogue chargée à la demande pour la fiche
    // produit ouverte depuis un lot (même patron que la porte Vente).
    var sheetCatalog by remember {mutableStateOf<JSONObject?>(null)}
    LaunchedEffect(ui.productSheet){if(ui.productSheet!=null && sheetCatalog==null && !busy)commerce.read(CommerceQuery.Catalog,{sheetCatalog=it},{ui.message=stockError(it)})}
    val view=ui.view ?: JSONObject();val items=view.catalogRows("items");val products=view.catalogRows("products")
    fun field(label: String,value: String="")=CatalogField(label,value,required=true)
    fun reason()=field("Motif / constat")
    // The unique stocktake engine (Inventaires tab). "Compter ce lot" from a
    // lot sheet reuses it with a targeted PARTIAL scope preselected.
    fun openStocktake(preselect: String?=null) {
        ui.form=CatalogEditor("Périmètre d’inventaire",listOf(field("Titre"),CatalogField("Type",if(preselect!=null)"PARTIAL" else "FULL",listOf("FULL" to "Complet","CATEGORY" to "Catégorie","BRAND" to "Marque","ZONE" to "Zone","PARTIAL" to "Partiel / ciblé"))),"Disponible, quarantaine et à statuer sont comptés séparément. Réservations et transit restent contrôlés par leurs dossiers de transfert.",next={v->
            val title=v[0];val scope=v[1];val op=newId();val id=newId()
            val options=when(scope){"CATEGORY"->view.catalogRows("categories").map {it.getString("id") to it.getString("name")};"BRAND"->view.catalogRows("brands").map {it.getString("brand") to it.getString("brand")};"ZONE"->items.map {it.getString("zone")}.distinct().map {it to it.ifBlank {"Sans zone"}};else->emptyList()}
            if(scope=="FULL")submit {repo.startStocktake(op,id,title,scope,"",emptyList());Unit}
            else if(scope=="PARTIAL")ui.form=CatalogEditor("Lignes à compter",items.map {CatalogField(it.getString("name")+" · "+it.getString("lot"),if(it.getString("id")==preselect)"YES" else "NO",listOf("NO" to "Exclure","YES" to "Inclure"))}){chosen->val ids=items.mapIndexedNotNull {i,item->if(chosen[i]=="YES")item.getString("id") else null};val work: ()->Unit={repo.startStocktake(op,id,title,scope,"",ids);Unit};work}
            else ui.form=CatalogEditor("Choisir le filtre",listOf(CatalogField("Filtre",choices=options,required=scope!="ZONE"))){filter->{repo.startStocktake(op,id,title,scope,filter[0],emptyList());Unit}}
        },build={ { } })
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        OpalinePageHeader("Stock","Chaque quantité est expliquée par ses mouvements et ses décisions.")
        JourneyTiles(listOf("États","À statuer","Transferts","Inventaires"),ui.tab,{ui.tab=it;ui.selected=null;ui.result=null;ui.stocktake=null})
        TextButton(enabled=!busy,onClick={refresh()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d7d646faaecb))}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(ui.message.isNotBlank())Text(ui.message,fontSize=12.sp)
        when(ui.tab) {
            0 -> {
                OpalineField(ui.query,{ui.query=it},"Article, lot ou zone")
                if(ui.focus.isNotBlank())Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    Text(when(ui.focus){"EXPIRED"->"Filtre : lots expirés";"QUARANTINE"->"Filtre : lots en quarantaine";"TO_DECIDE"->"Filtre : lots à statuer";else->"Filtre actif"},fontSize=12.sp,fontWeight=FontWeight.Bold)
                    TextButton(enabled=!busy,onClick={ui.focus=""}){Text(androidx.compose.ui.res.stringResource(R.string.ui_18cab2889216))}
                }
                if(view.optBoolean("canInitialize") && ModePolicy.isExpertVisible(ModePolicy.STOCK_INITIALIZE,LocalOpalineModeConfig.current))TextButton(enabled=!busy,onClick={
                    val op=newId();val id=newId();val lot=newId();val supplyIds=products.map {newId()}
                    ui.form=CatalogEditor("Initialisation officielle",products.flatMap {p->listOf(field("${p.getString("name")} · quantité en ${p.getString("base_unit")}","0"),dateField("Date d’expiration · facultative",required=false),moneyField("Valeur d’achat totale connue · facultative",required=false))}+reason(),"Une seule validation avant tout mouvement. 0 = non chargé. Les quantités expirées sont isolées, jamais rendues vendables. Un coût vide reste inconnu.") {v->
                        val entries=products.mapIndexedNotNull {i,p->val qty=parseQtyZero(v[i*3]);if(qty==0L)null else StockInitialInput(supplyIds[i],lot,p.getString("product"),qty,v[i*3+1].ifBlank {null},v[i*3+2].takeIf {it.isNotBlank()}?.let(::parseMoney))}
                        val work: ()->Unit={repo.initializeStock(op,id,entries,v.last());Unit};work
                    }
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_d71332825a7a))}
                StockRows(items.filter {("${it.getString("name")} ${it.getString("lot")} ${it.getString("zone")}").contains(ui.query,true) && when(ui.focus){"EXPIRED"->it.optBoolean("expired");"QUARANTINE"->it.getJSONObject("buckets").getLong("QUARANTINE")>0;"TO_DECIDE"->it.getJSONObject("buckets").getLong("TO_DECIDE")>0;else->true}},{it.getString("id")},{"${it.getString("name")} · ${it.getString("lot")}\n${qtyText(it.getJSONObject("buckets").getLong("AVAILABLE"))} ${it.getString("unit")} disponibles"}){ui.selected=it.getString("id")}
                items.firstOrNull {it.getString("id")==ui.selected}?.let {item->
                    val sid=item.getString("id");val buckets=item.getJSONObject("buckets")
                    OpalineCard(Modifier.fillMaxWidth()) {
                        Text(item.getString("name"),fontWeight=FontWeight.Bold)
                        listOf("AVAILABLE","RESERVED","QUARANTINE","IN_TRANSIT","TO_DECIDE").forEach {b->Text("${stockBucketLabel(b)} : ${qtyText(buckets.getLong(b))} ${item.getString("unit")}",fontSize=13.sp)}
                        if(item.optBoolean("expired"))Text(androidx.compose.ui.res.stringResource(R.string.ui_55e41c79b5c9),color=MaterialTheme.colorScheme.error)
                        Text("Zone : ${item.catalogText("zone")} · Emplacement : ${item.catalogText("bin")}",fontSize=12.sp)
                        // Refonte, Chantier 2 ter (§4 ter) : LA fiche du
                        // produit, la même qu'au Catalogue et à la vente,
                        // ouverte par-dessus le stock, en lecture seule.
                        TextButton(enabled=!busy,onClick={ui.productSheet=item.getString("product")}){Text(androidx.compose.ui.res.stringResource(R.string.ui_2566c6a4e4fd))}
                        if("buy.write" in rights)TextButton(enabled=!busy,onClick={commerce.workspace.openSupply(false,product=item.getString("product"))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c3a72b2822d1))}
                        if("stock.hold" in rights) {
                            TextButton(enabled=!busy,onClick={val op=newId();val id=newId();ui.form=CatalogEditor("Isoler pour décision",listOf(field("Quantité · ${item.getString("unit")}"),CatalogField("État source","AVAILABLE",listOf("AVAILABLE" to "Disponible","QUARANTINE" to "Quarantaine")),CatalogField("Constat","QUALITY",listOf("QUALITY" to "Qualité à vérifier","DAMAGE" to "Casse constatée","SUSPECTED_LOSS" to "Manquant à vérifier","THEFT" to "Vol constaté","OTHER" to "Autre")),reason()),"La quantité quitte le vendable, mais aucune perte financière n’est confirmée avant décision autorisée."){v->val qty=parseQty(v[0]);val work: ()->Unit={repo.isolateStock(op,id,sid,qty,v[1],v[2],v[3]);Unit};work}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_7a81bce11b9f))}
                            if(item.optBoolean("expired") && buckets.getLong("AVAILABLE")>0)TextButton(enabled=!busy,onClick={val op=newId();ui.form=CatalogEditor("Isoler ce stock expiré",listOf(reason())){v->{repo.isolateExpiredStock(op,listOf(sid),v[0]);Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_9e79ea6b9a81))}
                            TextButton(enabled=!busy,onClick={val op=newId();ui.form=CatalogEditor("Zone et emplacement",listOf(CatalogField("Zone",item.getString("zone")),CatalogField("Emplacement",item.getString("bin")),reason())){v->{repo.locateStock(op,sid,v[0],v[1],v[2]);Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_2610caff395a))}
                        }
                        if("stock.hold" in rights && buckets.getLong("AVAILABLE")>0)TextButton(enabled=!busy,onClick={val op=newId();ui.form=CatalogEditor("Mettre en quarantaine",listOf(field("Quantité · ${item.getString("unit")}"),reason()),"La quantité quitte le vendable et reste tracée dans l’état Quarantaine jusqu’à libération ou décision."){v->val qty=parseQty(v[0]);{repo.quarantineStock(op,sid,qty,false,v[1]);Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_541ca9e046aa))}
                        if("stock.release" in rights && buckets.getLong("QUARANTINE")>0)TextButton(enabled=!busy,onClick={val op=newId();ui.form=CatalogEditor("Libérer la quarantaine",listOf(field("Quantité · ${item.getString("unit")}"),reason()),"Seul un lot non expiré peut redevenir vendable."){v->val qty=parseQty(v[0]);{repo.quarantineStock(op,sid,qty,true,v[1]);Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_71e53937ef5a))}
                        if("stock.read" in rights && "audit.read" in rights)TextButton(enabled=!busy,onClick={read(CommerceQuery.StockHistory(sid)){ui.history=it}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3c9521044de2))}
                        if("stock.count" in rights)TextButton(enabled=!busy,onClick={ui.tab=3;ui.selected=null;openStocktake(sid)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3dc9e05aa29d))}
                        TextButton(enabled=!busy,onClick={ui.form=CatalogEditor("Suggestion FEFO",listOf(field("Quantité recherchée · ${item.getString("unit")}")),"Recommande les lots expirant le plus tôt. Ne valide aucune vente et ne change pas la valorisation financière.",next={v->read(CommerceQuery.Fefo(item.getString("product"),parseQty(v[0]))){ui.result=it}},build={ { } })}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c2cdcfea339c))}
                    }
                }
            }
            1 -> {
                val risks=view.catalogRows("risks");val decisions=view.catalogRows("decisions")
                view.optJSONObject("summary")?.let {summary->
                    OpalineCard(Modifier.fillMaxWidth()) {
                        Text("Valeur à risque connue : ${summary.getJSONObject("riskValueKnown").getString("display")} ${LocaleSettingsHolder.currencySymbol}")
                        Text("Pertes confirmées connues : ${summary.getJSONObject("confirmedLossValueKnown").getString("display")} ${LocaleSettingsHolder.currencySymbol}")
                        Text("Coûts inconnus : ${summary.getInt("riskUnknownCount")} dossier(s) à risque · ${summary.getInt("lossUnknownCount")} perte(s). Ils ne sont pas assimilés à zéro.",fontSize=12.sp)
                    }
                }
                // Reception quantities still waiting for a decision live in
                // the same queue (spec): the part of "à statuer" not covered
                // by an open risk dossier is decided here, per lot.
                val riskCovered=risks.filter {it.getLong("remaining")>0}.groupBy {it.getString("supply")}.mapValues {(_,rows)->rows.sumOf {it.getLong("remaining")}}
                val receptionPending=items.mapNotNull {item->val free=item.getJSONObject("buckets").getLong("TO_DECIDE")-(riskCovered[item.getString("id")] ?: 0L);if(free>0)item to free else null}
                if(receptionPending.isNotEmpty()) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_12750c35d29a),fontWeight=FontWeight.Bold)
                    StockRows(receptionPending.map {it.first},{it.getString("id")},{"${it.getString("name")} · ${it.getString("lot")}\n${qtyText(receptionPending.first {p->p.first===it}.second)} ${it.getString("unit")} à statuer"}){row->
                        val free=receptionPending.first {it.first===row}.second;val sid=row.getString("id")
                        if("receive.validate" in rights){val op=newId();ui.form=CatalogEditor("Décider cette quantité reçue",listOf(field("Acceptées · ${row.getString("unit")}","0"),field("Refusées · ${row.getString("unit")}","0"),reason()),"Au plus ${qtyText(free)} ${row.getString("unit")} pour ce lot. L’accepté devient vendable ; le refusé sort du stock sans être vendu."){v->val accepted=parseQtyZero(v[0]);val refused=parseQtyZero(v[1]);checkRule(accepted+refused in 1..free,"PENDING_QUANTITY_EXCEEDED");{repo.resolvePending(op,sid,accepted,refused,v[2]);Unit}}}
                    }
                }
                Text("Dossiers ouverts · ${risks.count {it.getLong("remaining")>0}}",fontWeight=FontWeight.Bold)
                fun decide(risk: JSONObject) {val op=newId();val id=newId();ui.form=CatalogEditor("Décision sur la quantité isolée",listOf(field("Quantité · ${risk.getString("unit")}",qtyText(risk.getLong("remaining"))),CatalogField("Décision","QUARANTINE",listOf("RELEASE" to "Réintégrer si non expiré","QUARANTINE" to "Maintenir en quarantaine","LOSS" to "Confirmer la perte","SUPPLIER_RETURN" to "Retour fournisseur constaté")),reason()),"La perte n’est confirmée qu’ici. Un retour fournisseur sort le stock mais ne crée ni avoir ni remboursement fictif."){v->val qty=parseQty(v[0]);val work: ()->Unit={repo.decideStockRisk(op,id,risk.getString("id"),qty,v[1],v[2]);Unit};work}}
                risks.filter {it.getLong("remaining")>0}.forEach {risk ->key(risk.getString("id")) {
                    JourneyCompactRow(risk.getString("name"),"${qtyText(risk.getLong("remaining"))} ${risk.getString("unit")} à statuer",onOpen={ui.result=risk}) {
                        JourneyInfo {ui.result=risk}
                        if("stock.risk.decide" in rights)JourneyActions(enabled=!busy,onEdit={decide(risk)},editLabel="Statuer")
                    }
                }}
                Text("Décisions enregistrées",fontWeight=FontWeight.Bold)
                decisions.forEach {row ->key(row.getString("id")) {
                    val ref=row.catalogText("reference")
                    JourneyCompactRow(row.getString("name"),listOf(riskOutcomeLabel(row.getString("outcome")),"${qtyText(row.getLong("quantity"))} ${row.getString("unit")}",ref).filter {it.isNotBlank()}.joinToString(" · "),onOpen={ui.result=row}) {
                        JourneyInfo {ui.result=row}
                    }
                }}
                // VF-5 (c): justificatif photo du dossier sélectionné —
                // casse, perte, écart constaté : la photo prouve le constat,
                // elle reste facultative.
                ui.result?.let {sel ->
                    if(sel.has("remaining") || sel.has("outcome")) {
                        val dossier=if(sel.has("outcome"))sel.getString("risk") else sel.getString("id")
                        val title=if(sel.has("outcome"))riskOutcomeLabel(sel.getString("outcome")) else "Dossier à statuer"
                        JourneyCompactRow(title,sel.catalogText("name")) {TextButton(onClick={ui.result=null}){Text("Fermer")}}
                        sel.catalogText("reason").takeIf {it.isNotBlank()}?.let {Text("Motif : $it",style=MaterialTheme.typography.bodySmall)}
                        AttachmentsSection(commerce,view.catalogRows("attachments"),"RISK",dossier,null,
                            "Justificatif du dossier","Justificatif · photo de la casse, constat…","stock.hold" in rights,busy,1200,false) {refresh()}
                    }
                }
            }
            2 -> {
                if("stock.transfer.send" in rights)Button(enabled=!busy,onClick={
                    ui.form=CatalogEditor("Destination du transfert",listOf(CatalogField("Magasin",choices=stores.filter {it.id!=repo.actor.store}.map {it.id to it.name},required=true)),"Les deux magasins doivent appartenir à la même société et être accessibles. Aucun transfert entre appareils non synchronisés n’est simulé.",next={v->read(CommerceQuery.StockTargets(v[0])){targets->ui.transferDraft=TransferDraft(v[0],targets,stores.firstOrNull {it.id==v[0]}?.name ?: v[0])}},build={ { } })
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_0c424dd37d7e))}
                val transfers=view.catalogRows("transfers")
                var transferQuery by remember(repo.actor.store){mutableStateOf("")}
                var transferFilter by remember(repo.actor.store){mutableStateOf("")}
                fun storeName(id: String)=stores.firstOrNull {it.id==id}?.name ?: id
                fun route(row: JSONObject)="${storeName(row.getString("origin"))} → ${storeName(row.getString("destination"))}"
                fun cancel(row: JSONObject) {
                    val id=row.getString("id");val revision=row.getLong("revision");val op=newId()
                    ui.form=CatalogEditor("Annuler le transfert",listOf(reason()),
                        "Le stock réservé sera libéré selon son état. Un transfert déjà expédié ne peut pas être annulé ici."){v ->
                        {repo.cancelStockTransfer(op,id,revision,v[0]);Unit}
                    }
                }
                OpalineField(transferQuery,{transferQuery=it;ui.selected=null},"Référence ou magasin")
                SearchCreateChoice("État du transfert",listOf("" to "Tous")+listOf("REQUESTED","ACCEPTED","DISPATCHED","PARTIAL","RECEIVED","CANCELLED","REJECTED").map {it to transferStatus(it)},transferFilter,{transferFilter=it;ui.selected=null},!busy)
                val currentTransfer=transfers.firstOrNull {it.getString("id")==ui.selected}
                val transferMode=tabletWorkbenchMode()
                val transferList: @Composable ()->Unit = {
                val visible=transfers.filter {row ->
                    (transferFilter.isBlank() || row.getString("status")==transferFilter) &&
                        (row.catalogText("reference")+" "+route(row)).contains(transferQuery.trim(),ignoreCase=true)
                }
                if(visible.isEmpty())Text("Aucun transfert correspondant.",style=MaterialTheme.typography.bodySmall)
                visible.forEach {row ->key(row.getString("id")) {
                    val open={ui.selected=row.getString("id")}
                    val status=row.getString("status")
                    val canCancel=row.getString("origin")==repo.actor.store && status in setOf("REQUESTED","ACCEPTED") && "stock.transfer.send" in rights
                    JourneyCompactRow(row.catalogText("reference").ifBlank {route(row)},listOf(route(row).takeIf {row.catalogText("reference").isNotBlank()}.orEmpty(),transferStatus(status)).filter {it.isNotBlank()}.joinToString(" · "),onOpen=open) {
                        JourneyInfo(onClick=open)
                        if(canCancel)JourneyActions(enabled=!busy,onRemove={cancel(row)},removeLabel="Annuler le transfert")
                    }
                }}
                }
                val transferDetail: @Composable ()->Unit = {
                transfers.firstOrNull {it.getString("id")==ui.selected}?.let {transfer->
                    val id=transfer.getString("id");val revision=transfer.getLong("revision");val status=transfer.getString("status");val origin=transfer.getString("origin")==repo.actor.store
                    OpalineCard(Modifier.fillMaxWidth()) {
                        Text(transferStatus(status),fontWeight=FontWeight.Bold)
                        if(transfer.catalogText("reference").isNotBlank())Text("Référence ${transfer.catalogText("reference")}",fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                        Text("${stores.firstOrNull {s -> s.id==transfer.getString("origin")}?.name ?: transfer.getString("origin")} → ${stores.firstOrNull {s -> s.id==transfer.getString("destination")}?.name ?: transfer.getString("destination")}",fontSize=12.sp)
                        if(!origin && status=="REQUESTED" && "stock.transfer.receive" in rights) {
                            TextButton(enabled=!busy,onClick={val op=newId();ui.form=CatalogEditor("Répondre à la demande",listOf(CatalogField("Réponse","ACCEPT",listOf("ACCEPT" to "Accepter","REJECT" to "Refuser")),reason())){v->{repo.respondStockTransfer(op,id,revision,v[0]=="ACCEPT",v[1]);Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_1298f9be8b11))}
                        }
                        if(origin && status=="ACCEPTED" && "stock.transfer.send" in rights)Button(enabled=!busy,onClick={val op=newId();ui.form=CatalogEditor("Confirmer l’expédition",listOf(reason()),"Les quantités réservées passent en transit. Les coûts d’origine connus et les frais sont figés ; le prix de vente destination ne change pas."){v->{repo.dispatchStockTransfer(op,id,revision,v[0]);Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_f94cc22c09fc))}
                    }
                    StockRows(transfer.catalogRows("lines"),{it.getString("id")},{line->val source=JSONObject(line.getString("source_snapshot"));"${source.getString("name")} · ${qtyText(line.getLong("quantity"))} ${source.getString("unit")}\nReste en transit : ${qtyText(line.getLong("remaining"))}"}){line->
                        ui.result=line
                        if(status in setOf("DISPATCHED","PARTIAL") && line.getLong("remaining")>0) {
                            val op=newId();val lineId=line.getString("id")
                            if(!origin && "stock.transfer.receive" in rights)ui.form=CatalogEditor("Contrôler la réception",listOf(field("Accepté","0"),field("À statuer","0"),field("Quarantaine","0"),reason()),"Le manque reste en transit. Une quantité refusée ou douteuse doit être placée à statuer, pas effacée. Seul l’accepté devient vendable."){v->val accepted=parseQtyZero(v[0]);val pending=parseQtyZero(v[1]);val quarantine=parseQtyZero(v[2]);val work: ()->Unit={repo.receiveStockTransfer(op,id,revision,lineId,accepted,pending,quarantine,v[3]);Unit};work}
                            if(origin && "stock.transfer.send" in rights && "stock.hold" in rights)ui.form=CatalogEditor("Constater un incident en transit",listOf(field("Quantité concernée"),reason()),"La quantité quitte le transit et ouvre un dossier à statuer à l’origine. Aucune perte n’est confirmée automatiquement."){v->val qty=parseQty(v[0]);val work: ()->Unit={repo.reportTransitIncident(op,id,revision,lineId,qty,v[1]);Unit};work}
                        }
                    }
                }
                }
                if(transferMode==2)TabletListDetail(transferMode,currentTransfer!=null,"Sélectionnez un transfert.",transferList,transferDetail)
                else {transferList();transferDetail()}
            }
            3 -> if("stock.count" in rights) {
                fun stateLabel(status: String)=when(status){"DRAFT" -> "En cours";"VALIDATED" -> "Validé";"CANCELLED" -> "Annulé";else -> status}
                fun cancelInventory(session: JSONObject) {
                    val op=newId();val id=session.getString("id");val revision=session.getLong("revision")
                    ui.form=CatalogEditor("Annuler l’inventaire",listOf(reason()),"Les comptages restent consultables. Aucun écart ne sera appliqué au stock."){v ->
                        {repo.finishStocktake(op,id,revision,true,v[0]);Unit}
                    }
                }
                val inventoryMode=tabletWorkbenchMode()
                var filter by remember(repo.actor.store){mutableStateOf("")}
                TabletListDetail(inventoryMode,ui.stocktake!=null,"Sélectionnez un inventaire pour compter ou consulter les écarts.",list={
                    JourneyAdd("Démarrer un inventaire",!busy){openStocktake()}
                    SearchCreateChoice("État de l’inventaire",listOf("" to "Tous")+listOf("DRAFT","VALIDATED","CANCELLED").map {it to stateLabel(it)},filter,{filter=it},!busy)
                    val visible=view.catalogRows("stocktakes").filter {filter.isBlank() || it.getString("status")==filter}
                    if(visible.isEmpty())Text("Aucun inventaire dans cet état.",style=MaterialTheme.typography.bodySmall)
                    visible.forEach {session ->key(session.getString("id")) {
                        val open: ()->Unit={read(CommerceQuery.Stocktake(session.getString("id"))){ui.stocktake=it}}
                        JourneyCompactRow(session.getString("title"),stateLabel(session.getString("status")),onOpen=open) {
                            JourneyInfo(onClick=open)
                            if(session.getString("status")=="DRAFT")JourneyActions(enabled=!busy,onRemove={cancelInventory(session)},removeLabel="Annuler l’inventaire")
                        }
                    }}
                },detail={
                    val session=requireNotNull(ui.stocktake);val id=session.getString("id");val revision=session.getLong("revision");val draft=session.getString("status")=="DRAFT"
                    TextButton(onClick={ui.stocktake=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_a8fff25447a7))}
                    val allLines=session.catalogRows("lines")
                    val remaining=allLines.count {it.isNull("counted")}
                    var onlyRemaining by remember(id){mutableStateOf(false)}
                    JourneyCompactRow(session.getString("title"),"${stateLabel(session.getString("status"))} · ${allLines.size-remaining}/${allLines.size} lignes comptées") {
                        if(draft)JourneyActions(enabled=!busy,onRemove={cancelInventory(session)},removeLabel="Annuler l’inventaire")
                    }
                    if(draft)Row {Text("Afficher les lignes non comptées",Modifier.weight(1f));Switch(onlyRemaining,{onlyRemaining=it})}
                    val displayed=if(draft && onlyRemaining)allLines.filter {it.isNull("counted")} else allLines
                    if(draft && onlyRemaining && displayed.isEmpty())Text("Toutes les lignes ont un comptage saisi.",style=MaterialTheme.typography.bodySmall)
                    TextButton(enabled=!busy,onClick={read(CommerceQuery.Stocktake(id)){ui.stocktake=it}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_379cd41d6bdf))}
                    StockRows(displayed,{it.getString("supply")+it.getString("bucket")},{"${it.getString("name")} · ${stockBucketLabel(it.getString("bucket"))}\nThéorique ${qtyText(it.getLong("expected"))} · compté ${if(it.isNull("counted"))"non saisi" else qtyText(it.getLong("counted"))}"}){line->if(draft){val op=newId();val sid=line.getString("supply");val bucket=line.getString("bucket");ui.form=CatalogEditor("Comptage · ${stockBucketLabel(bucket)}",listOf(field("Quantité comptée · ${line.getString("unit")}"),reason(),CatalogField("Référence","KEEP",listOf("KEEP" to "Conserver le relevé initial","REBASE" to "Recompter après mouvement"))),"Un mouvement intervenu depuis le relevé impose un nouveau comptage. Les manquants validés ouvrent un dossier à statuer, pas une perte automatique."){v->val qty=parseQtyZero(v[0]);val work: ()->Unit={repo.saveStocktakeLine(op,id,revision,sid,bucket,qty,v[1],v[2]=="REBASE");Unit};work}}}
                    if(draft)Row {
                        TextButton(enabled=!busy && allLines.isNotEmpty() && remaining==0,onClick={val op=newId();ui.form=CatalogEditor("Valider les écarts",listOf(reason()),"Toutes les lignes doivent être comptées. Un écart à statuer nécessite d’abord de traiter les dossiers puis de recompter."){v->{repo.finishStocktake(op,id,revision,false,v[0]);Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_626ba7a89fc2))}
                    }
                })
            } else OpalineHelp(text="Votre profil ne permet pas les inventaires.")
        }
        ui.result?.takeUnless {ui.tab==1 && (it.has("remaining") || it.has("outcome"))}?.let {result->OpalineHelp(label="Origine, calcul et traçabilité",text=result.toString(2))}
    }
    ui.history?.let {h->
        OpalineDialog(onDismissRequest={ui.history=null},icon=R.drawable.ic_stock,title={Text("Mouvements · ${h.getString("name")}")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Disponible : ${qtyText(h.getLong("available"))} · À statuer : ${qtyText(h.getLong("pending"))} · Quarantaine : ${qtyText(h.getLong("quarantine"))} ${h.getString("unit")}",fontSize=12.sp)
                h.catalogRows("entries").forEach {entry->
                    Column {
                        Text("${entry.getString("at")} · ${stockBucketLabel(entry.getString("bucket"))} · ${qtyText(entry.getLong("qty"))} → solde ${qtyText(entry.getLong("balance"))}",fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                        Text(entry.getString("reason"),fontSize=11.sp)
                    }
                }
                if(h.getLong("next")>0)TextButton(enabled=!busy,onClick={read(CommerceQuery.StockHistory(h.getString("supply"),h.getLong("next"))){ui.history=it}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_2933fe5888c5))}
            }
        },confirmButton={TextButton(onClick={ui.history=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})
    }
    ui.form?.let {form->CatalogEditorDialog(form,busy,{if(ui.form===form){form.clear();ui.form=null}},{submit(it)})}
    // Chantier 2 ter : LA fiche du produit (composant partagé
    // ProductSheetContent, préparation partagée prepareProductSheet),
    // en lecture seule, par-dessus l'écran Stock. Les coûts ne sont
    // préparés que sous le droit cost.read, comme aux autres portes.
    ui.productSheet?.let {sku ->
        val sheetRow=sheetCatalog?.catalogRows("items")?.firstOrNull {it.getString("product")==sku}
        val sheetAvailable=(commerce.state.snapshot?.let {snap -> filterStock(snap.stock,"",StockFilter.AVAILABLE)} ?: emptyList())
            .groupBy {it.product}.mapValues {(_,ls) -> ls.fold(0L) {a,l -> a+l.available}}
        val sheetData=if(sheetCatalog!=null && sheetRow!=null)prepareProductSheet(sheetCatalog!!,sheetRow,sheetAvailable,{code -> code}) else null
        OpalineDialog(onDismissRequest={ui.productSheet=null},title={Text(sheetData?.name ?: "Fiche du produit")},text={
            Column(Modifier.heightIn(max=520.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if(sheetData==null)Text(androidx.compose.ui.res.stringResource(R.string.ui_f548eda8d64f),fontSize=13.sp)
                else ProductSheetContent(
                    name=sheetData.name,brand=sheetData.brand,model=sheetData.model,segment=sheetData.segment,
                    photoPaths=sheetData.photoPaths,price=sheetData.price,unit=sheetData.unit,
                    categoryName=sheetData.categoryName,thumbSlug=sheetData.thumbSlug,aliases=sheetData.aliases,
                    variants=sheetData.variants,available=sheetData.available,packagingLines=sheetData.packagingLines,
                    archived=sheetData.archived,
                    costLines=if("cost.read" in rights && sheetCatalog!=null)productSheetCostLines(sheetCatalog!!,sku) else emptyList(),
                    canSeeCosts="cost.read" in rights)
                if(sheetData!=null && "buy.write" in rights)OutlinedButton(enabled=!busy,onClick={ui.productSheet=null;commerce.workspace.openSupply(false,product=sku)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c3a72b2822d1))}
            }
        },confirmButton={TextButton(onClick={ui.productSheet=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}},wide=true)
    }
    ui.transferDraft?.let {draft->TransferDraftDialog(draft,items,busy,{draft.clear();ui.transferDraft=null}){entries,fees,reason->val op=draft.operation;val id=draft.id;val destination=draft.destination;submit {repo.requestStockTransfer(op,id,destination,fees,entries,reason);Unit}}}
}
@Composable internal fun StockRows(rows: List<JSONObject>,keyOf: (JSONObject)->String,label: (JSONObject)->String,onSelect: (JSONObject)->Unit) {
    // VF-4: continuous scrolling replaces the 5-by-5 pagination — every host
    // screen already owns a scrolling column, so the whole list renders in
    // the flow and scrolls with the page. The element count stays visible.
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        if(rows.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_0b2e2b73d498),fontSize=12.sp)
        else {
            Text("${rows.size} élément(s)",fontSize=12.sp)
            rows.forEach {row->key(keyOf(row)) {
                val copy=label(row)
                JourneyCompactRow(copy.substringBefore('\n'),copy.substringAfter('\n',""),onOpen={onSelect(row)}) {Text("›",Modifier.padding(horizontal=10.dp))}
            }}
        }
    }
}
