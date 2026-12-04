package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

class CostWorkspace {
    var view by mutableStateOf<JSONObject?>(null)
    var attempted by mutableStateOf(false)
    var tab by mutableIntStateOf(0)
    var form by mutableStateOf<CatalogEditor?>(null)
    var result by mutableStateOf<JSONObject?>(null)
    var message by mutableStateOf("")
    var referenceDraft by mutableStateOf<List<String>?>(null)
    var quoteDraft by mutableStateOf<List<String>?>(null)
    var valuationDraft by mutableStateOf<List<String>?>(null)
    /** Section Expert repliée de « Frais d'achat » : la valorisation du stock (MOD-001). */
    var expertOpen by mutableStateOf(false)
    fun clear() {form?.clear();form=null;view=null;result=null;referenceDraft=null;quoteDraft=null;valuationDraft=null;message="";attempted=false;tab=0;expertOpen=false}
}
fun costError(error: Throwable): String=when {
    error.message=="COST_PURCHASE_UNKNOWN" -> "Un prix d’achat ou un coût rendu manque. Il n’est pas remplacé par zéro."
    error.message=="COST_CHARGES_UNKNOWN" -> "Aucune charge de cette nature n’est connue pour cet horizon. Saisissez les charges, même si leur total est explicitement nul."
    error.message=="COST_BASE_ZERO" -> "La base de répartition ou de référence doit être supérieure à zéro."
    error.message=="COST_WEIGHT_DIMENSION_MISMATCH" -> "Ces quantités n’ont pas la même unité. Utilisez la valeur ou des poids comparables."
    error.message=="COST_PERIOD_PARTIAL_SOURCE" -> "Une charge chevauche les bornes choisies. Choisissez son horizon complet ou ventilez-la explicitement avant publication."
    error.message=="COST_PREVIEW_CHANGED" -> "Les charges ont changé depuis la simulation. Recalculez avant de publier."
    error.message=="COST_PRICE_EFFECTIVE_TODAY_REQUIRED" -> "L’application du prix prend effet aujourd’hui. Recalculez à la date du jour."
    error.message=="COST_PERIOD_CLOSED" -> "Cette période est clôturée. Son historique ne peut plus être modifié."
    error.message=="COST_SALARY_AUTOMATIC" -> "La ligne « Salaires & charges de personnel » est calculée automatiquement depuis les fiches employés : modifiez les salaires dans la fiche de chaque employé, jamais ici."
    error.message=="COST_REFERENCE_NOT_EFFECTIVE" -> "Cette référence n’est pas encore applicable à la date choisie."
    error.message=="COST_VOID_AT_ORIGIN_REQUIRED" -> "Cette charge commune doit être annulée depuis son établissement d’origine."
    error.message=="COST_INSUFFICIENT_STOCK" || error.message=="COST_SPECIFIC_UNAVAILABLE" -> "La quantité demandée dépasse le stock valorisable de la couche choisie."
    error.message?.startsWith("COST_")==true -> "Calcul refusé : vérifiez la période, les quantités, les bases et les droits. Aucun prix n’est modifié par une simulation."
    else -> catalogError(error)
}
@Composable fun CostScreen(commerce: CommerceViewModel,stores: List<StoreAccess>) {
    val ui=commerce.workspace.costs;val repo=commerce.repository;val busy=commerce.state.busy
    val write="cost.write" in repo.actor.permissions;val publish="cost.publish" in repo.actor.permissions
    fun refresh() {ui.attempted=true;if(!commerce.state.busy)commerce.read(CommerceQuery.Costs,{ui.view=it},{ui.message=costError(it)})}
    fun submit(work: ()->Unit) {
        if(commerce.state.busy)return
        commerce.execute(work) {outcome ->
            if(outcome.commandSucceeded) {ui.form?.clear();ui.form=null;ui.result=null;ui.referenceDraft=null;ui.quoteDraft=null;ui.valuationDraft=null;ui.message="Enregistré. Aucun paiement fictif n’a été créé.";refresh()}
            else {val text=costError(outcome.commandError ?: IllegalStateException("COST_FAILED"));ui.message=text;ui.form?.error=text}
        }
    }
    fun <T> read(request: CommerceQuery<T>,done: (T)->Unit) {if(!commerce.state.busy)commerce.read(request,done,{ui.message=costError(it)})}
    LaunchedEffect(busy) {if(ui.view==null && !ui.attempted && !busy)refresh()}
    val view=ui.view ?: JSONObject();val sources=view.catalogRows("sources");val landed=view.catalogRows("landed");val refs=view.catalogRows("references");val supplies=view.catalogRows("supplies")
    val today=LocalDate.now().toString()
    fun required(label: String,value: String="")=CatalogField(label,value,required=true)
    fun reason()=required("Motif / justification")
    fun monthField(label: String,value: String=monthChoices().first().first)=CatalogField(label,value,monthChoices(),required=true)
    var chargeKind by remember {mutableStateOf<String?>(null)}
    /** Volet « Employés Bento & Salaires » : boîte ⓘ du détail des
     * salaires de la ligne automatique. */
    var salaryDialog by remember {mutableStateOf(false)}
    fun sourceForm(kind:String){ui.message="";chargeKind=kind}
    chargeKind?.let {kind ->
        val op=remember(kind){newId()};val id=remember(kind){newId()}
        val types=if(kind=="DIRECT")CatalogPresets.directChargeTypes else CatalogPresets.operatingChargeTypes
        var month by remember(kind){mutableStateOf(monthChoices().first().first)}
        var reference by remember(kind){mutableStateOf("")}
        var nature by remember(kind){mutableStateOf("ACTUAL")}
        var reasonText by remember(kind){mutableStateOf("Saisie dans Coûts & prix")}
        ChargeEditor(if(kind=="DIRECT")"Frais d’achat" else "Charge de la boutique",busy,types,error=ui.message,detail={
            SearchCreateChoice("Mois couvert",monthChoices(),month,{month=it},!busy)
            if(kind!="DIRECT")SearchCreateChoice("Nature",listOf("ACTUAL" to "Charge réelle","BUDGET" to "Prévision"),nature,{nature=it},!busy)
            OpalineField(reference,{reference=it},"Référence du justificatif · facultative")
            OpalineField(reasonText,{reasonText=it},"Motif *")
            // Volet « Employés Bento & Salaires » : une ligne de salaire
            // manuelle s'ajoute au K EN PLUS de la ligne automatique —
            // ne la créer que pour des salaires hors fiches employés.
            if(kind!="DIRECT")Text("Ligne de salaire manuelle : elle s'ajoute au coefficient K en plus de la ligne automatique calculée depuis les fiches employés. Ne créez une ligne de salaire ici que pour des salaires hors fiches (ex. intérim, salaire du propriétaire non renseigné) — sinon vous comptez deux fois les mêmes personnes.",fontSize=12.sp)
            Text("Cette charge ne crée pas de paiement.")
        },onClose={chargeKind=null}) {label,amount ->
            // Modification n° 4 — salaires : la ligne automatique ne se
            // saisit pas ici (le dépôt la refuserait aussi) — message clair
            // sans appel réseau.
            if(kind!="DIRECT" && label.trim()==CatalogPresets.salaryOperatingLabel)ui.message="La ligne « Salaires & charges de personnel » est calculée automatiquement depuis les fiches employés. Saisissez les salaires dans la fiche de chaque employé."
            else if(reasonText.isBlank())ui.message="Indiquez le motif de la charge."
            else {
                val (from,to)=monthRange(month);val doc=reference.ifBlank {null};val why=reasonText;val type=nature
                commerce.execute({repo.addCostSource(op,id,"DEP-"+id.take(13).uppercase(),kind,label,amount,from,to,doc,why,type);Unit}) {result ->
                    if(result.commandSucceeded){chargeKind=null
                        // Volet « Employés Bento & Salaires » : rappel anti
                        // double comptage quand la ligne manuelle parle de
                        // salaires — la ligne automatique compte déjà les
                        // fiches employés.
                        ui.message=if(kind!="DIRECT" && CatalogPolicy.searchKey(label).contains("salair"))"Charge enregistrée. Rappel : la ligne automatique « Salaires & charges de personnel » compte déjà les salaires des fiches employés — vérifiez que cette ligne manuelle ne les compte pas une deuxième fois (boîte ⓘ)." else "Charge enregistrée.";refresh()}
                    else ui.message=costError(result.commandError ?: IllegalStateException("COST_FAILED"))
                }
            }
        }
    }
    fun exactText(result: JSONObject,key: String)=result.optJSONObject(key)?.catalogText("display").orEmpty()
    val activeTab=ui.tab.coerceIn(0,3)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        OpalinePageHeader("Coûts & prix","Le moteur calcule le coût rendu et le prix conseillé ; vous décidez du prix final.")
        OpalineTabs(listOf("Frais d’achat","Charges de référence","Prix de vente","Dépenses"),activeTab,{ui.tab=it;ui.result=null;ui.referenceDraft=null;ui.quoteDraft=null;ui.valuationDraft=null})
        TextButton(enabled=!busy,onClick={refresh()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d7d646faaecb))}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(ui.message.isNotBlank())Text(ui.message,fontSize=12.sp)
        when(activeTab) {
            3 -> OperatingPanel(commerce)
            0 -> {
                if(write)Button(enabled=!busy,onClick={sourceForm("DIRECT")}){Text(androidx.compose.ui.res.stringResource(R.string.ui_54db7a67e120))}
                if(write)TextButton(enabled=!busy,onClick={
                    val available=sources.filter {it.getString("classification")=="DIRECT" && it.optInt("voided")==0}
                    val op=newId();val id=newId()
                    ui.form=CatalogEditor("Partager ce frais entre des achats",listOf(CatalogField("Frais",choices=available.map {it.getString("id") to "${it.getString("label")} · ${moneyText(it.getLong("amount"))}"},required=true),CatalogField("Méthode","PURCHASE_VALUE",listOf("PURCHASE_VALUE" to "Au prorata des prix d’achat","QUANTITY" to "Au prorata des quantités · même unité seulement","WEIGHT" to "Au prorata du poids","VOLUME" to "Au prorata du volume","CARTONS" to "Au prorata des cartons","CUSTOM" to "À parts que je définis","DIRECT" to "Tout sur un seul achat")),CatalogField("Unité des poids saisis","kg",listOf("kg" to "Poids · kg","L" to "Volume · L","cartons" to "Cartons"))),"Le total partagé égale exactement le frais.",next={v ->
                        val source=v[0];val basis=v[1];val dimension=v[2]
                        ui.form=CatalogEditor("Achats concernés",supplies.map {required("${it.getString("name")} · lot ${it.getString("lot")}","0")}+reason(),"0 = exclure. Pour prix d’achat/quantités, mettez 1 pour inclure : la base réelle est calculée. Sinon saisissez un poids entier ou une fraction n/d.") {weights ->
                            val targets=supplies.mapIndexedNotNull {i,s->weights[i].takeIf {it.isNotBlank() && it!="0"}?.let {s.getString("id") to it}}.toMap()
                            val work: ()->Unit={repo.allocateDirectCost(op,id,source,basis,dimension,targets,weights.last());Unit};work
                        }
                    },build={ { } })
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_1826eacf23b7))}
                CostRows(sources.filter {it.getString("classification")=="DIRECT"},{"${it.getString("label")} · ${moneyText(it.getLong("amount"))}"}) {source ->
                    ui.result=source
                    if(write && source.optInt("voided")==0) {val op=newId();ui.form=CatalogEditor("Annuler ce frais pour les prochains calculs",listOf(reason()),"Les anciennes versions de coût restent reproductibles. Recréez une dépense corrigée.") {v -> {repo.voidCostSource(op,source.getString("id"),v[0]);Unit}}}
                }
                Text(androidx.compose.ui.res.stringResource(R.string.ui_c93889ba6685),fontWeight=FontWeight.Bold)
                if(publish)Button(enabled=!busy,onClick={
                    val op=newId();val id=newId()
                    ui.form=CatalogEditor("Figer un coût rendu",listOf(CatalogField("Ligne d’achat",choices=supplies.map {it.getString("id") to "${it.getString("name")} · ${it.getString("lot")}"},required=true),moneyField("Achat net connu · vide = montant d’origine",required=false),CatalogField("Quantité retenue","ACCEPTED",listOf("ACCEPTED" to "Acceptée à la réception","ORDERED" to "Commandée · estimation avant réception","MANUAL" to "Quantité justifiée manuellement")),CatalogField("Quantité manuelle · unité de base"),reason()),"Coût rendu = achat net + frais d’achat attribués. Refus, pertes et remboursements ne sont pas inventés : justifiez le montant net et la quantité retenue. Un coût sur quantité commandée reste prévisionnel.") {v ->
                        val amount=v[1].takeIf {it.isNotBlank()}?.let(::parseMoney);val qty=v[3].takeIf {it.isNotBlank()}?.let(::parseQty)
                        val work: ()->Unit={repo.publishLandedCost(op,id,v[0],amount,v[2],qty,v[4]);Unit};work
                    }
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_61b2ecb6de8b))}
                CostRows(landed,{"${it.getString("name")} · Achat ${moneyText(it.getLong("purchase_amount"))} + frais ${moneyText(it.getLong("fees"))} = coût rendu ${moneyText(it.getLong("purchase_amount")+it.getLong("fees"))} (${CostEngine.Exact(java.math.BigInteger(it.getString("unit_numerator")),java.math.BigInteger(it.getString("unit_denominator"))).decimal(4)} F/pièce)"}) {row ->
                    ui.result=json("Achat net" to row.getLong("purchase_amount"),"Frais d’achat" to row.getLong("fees"),"Quantité retenue" to qtyText(row.getLong("quantity_milli")),"Coût rendu unitaire" to CostEngine.Exact(java.math.BigInteger(row.getString("unit_numerator")),java.math.BigInteger(row.getString("unit_denominator"))).decimal(4),"Version" to row.getString("id"),"Motif" to row.getString("reason"))
                }
                // MOD-001: stock valuation and period closing are an Expert
                // capability — hidden entirely in Standard mode unless carved.
                if(ModePolicy.isExpertVisible(ModePolicy.COST_VALUATION,LocalOpalineModeConfig.current)) {
                TextButton(enabled=!busy,onClick={ui.expertOpen=!ui.expertOpen}){Text(if(ui.expertOpen)"Masquer la section Expert" else "Section Expert · Valeur du stock")}
                if(ui.expertOpen) {
                    val products=supplies.distinctBy {it.getString("product")}
                    Button(enabled=!busy,onClick={
                        ui.form=CatalogEditor("Valoriser une quantité en stock",listOf(CatalogField("Article",choices=products.map {it.getString("product") to it.getString("name")},required=true),required("Quantité · unité de base"),CatalogField("Méthode","WEIGHTED_AVERAGE",listOf("WEIGHTED_AVERAGE" to "Coût moyen pondéré","FIFO" to "FIFO · plus ancien d’abord","SPECIFIC" to "Identification de la couche")),CatalogField("Couche spécifique · facultative",choices=listOf("" to "Sans couche spécifique")+supplies.map {it.getString("id") to "${it.getString("name")} · ${it.getString("lot")}"})),"Simulation à partir des couches actuellement présentes et des dernières versions du coût rendu. Aucun mouvement de stock ni coût historique de vente n’est réécrit.",next={v ->
                            read(CommerceQuery.CostValuation(v[0],parseQty(v[1]),v[2],v[3].ifBlank {null})) {ui.result=it;ui.valuationDraft=v.toList()}
                        },build={ { } })
                    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_cf8f71383221))}
                    if(ui.valuationDraft!=null && ui.result!=null) {
                        Text("Valeur simulée : ${exactText(ui.result!!,"total")} ${LocaleSettingsHolder.currencySymbol}",fontWeight=FontWeight.Bold)
                        if(publish)TextButton(enabled=!busy,onClick={val v=ui.valuationDraft!!.toList();val op=newId();val id=newId();ui.form=CatalogEditor("Conserver cette valorisation",listOf(reason())) {why -> {repo.saveCostValuation(op,id,v[0],parseQty(v[1]),v[2],v[3].ifBlank {null},why[0]);Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d241409828fb))}
                    }
                    if(publish)TextButton(enabled=!busy,onClick={
                        val op=newId();val id=newId()
                        ui.form=CatalogEditor("Clôturer une période",listOf(dateField("Début"),dateField("Fin"),CatalogField("Coefficient K applicable",choices=refs.map {it.getString("id") to "${it.getString("effective")} · ${it.getString("method")}"},required=true),CatalogField("Méthode","WEIGHTED_AVERAGE",listOf("WEIGHTED_AVERAGE" to "CMP","FIFO" to "FIFO","SPECIFIC" to "Spécifique")),reason()),"La période doit être terminée. Les sources et références closes ne pourront plus être modifiées. L’instantané est conservé avec son empreinte.") {v -> {repo.closeCostPeriod(op,id,v[0],v[1],v[2],v[3],v[4]);Unit}}
                    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_b7e6f6177984))}
                    CostRows(view.catalogRows("valuations"),{"${it.getString("method")} · ${it.getString("at").take(10)}"}) {ui.valuationDraft=null;ui.result=JSONObject(it.getString("result_json"))}
                    CostRows(view.catalogRows("closures"),{"${it.getString("period_from")} → ${it.getString("period_to")}"}) {ui.result=it}
                }
                }
            }
            1 -> {
                val currentRef=refs.firstOrNull {it.catalogText("effective")<=today} ?: refs.firstOrNull()
                if(currentRef!=null) {
                    val kNum=currentRef.catalogText("k_numerator").toDoubleOrNull();val kDen=currentRef.catalogText("k_denominator").toDoubleOrNull()
                    val kText=if(kNum!=null && kDen!=null && kDen!=0.0)String.format(Locale.FRANCE,"%.1f",kNum/kDen*100) else "?"
                    OpalineCard(Modifier.fillMaxWidth()) {
                        Text("Coefficient de la boutique (K) : $kText %",fontWeight=FontWeight.Bold)
                        Text("Calculé sur : charges retenues ${moneyText(currentRef.getLong("operating_total"))} ÷ coûts rendus ${moneyText(currentRef.getLong("landed_base"))}",fontSize=13.sp)
                        Text("Période : ${currentRef.getString("period_from")} → ${currentRef.getString("period_to")} · Version du ${currentRef.getString("effective")}",fontSize=12.sp)
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_57254bac9526),fontSize=12.sp)
                    }
                } else OpalineHelp(text="Le coefficient de la boutique n’est pas encore réglé : saisissez vos charges, puis simulez et publiez le coefficient. Les prix conseillés restent provisoires jusque-là.")
                if(write)Button(enabled=!busy,onClick={sourceForm("OPERATING")}){Text(androidx.compose.ui.res.stringResource(R.string.ui_65eefc86e736))}
                // Modification n° 4 — salaires : ligne automatique visible
                // ici (total mensuel depuis les fiches employés) ; elle
                // entre dans le coefficient K via operatingSources.
                // Volet « Employés Bento & Salaires » : ⓘ ouvre le détail
                // par salarié ; alerte non bloquante quand aucun salaire
                // n'est défini nulle part.
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("Salaires & charges de personnel (calculé) : ${moneyText(view.optLong("salaryMonthlyTotal"))} / mois",fontSize=12.sp,modifier=Modifier.weight(1f))
                    JourneyInfo {salaryDialog=true}
                }
                if(salaryDialog)SalaryBreakdownDialog(view.optJSONArray("salaryBreakdown") ?: org.json.JSONArray(),view.optLong("salaryMonthlyTotal")) {salaryDialog=false}
                if(!view.optBoolean("hasAnySalary",true))NoSalaryAlert()
                Text("Calculé depuis les fiches employés, il entre dans le coefficient K. Ne se saisit pas ici. Les autres lignes de salaire que vous créez manuellement s'ajoutent au coefficient — vérifiez dans la boîte ⓘ que vous ne comptez pas deux fois les mêmes personnes.",fontSize=12.sp)
                // MOD-001: simulating/publishing the K coefficient and checking
                // its drift are Expert capabilities (engine parameters).
                if(ModePolicy.isExpertVisible(ModePolicy.COST_COEFFICIENT,LocalOpalineModeConfig.current)) {
                if(publish)TextButton(enabled=!busy,onClick={
                    ui.form=CatalogEditor("Simuler un coefficient K",listOf(CatalogField("Méthode","BUDGET_ANNUAL",listOf("BUDGET_ANNUAL" to "Budget annuel de démarrage","ROLLING_ACTUAL" to "Historique glissant · cible 12 mois")),monthField("Premier mois"),monthField("Dernier mois"),dateField("Date d’effet",today),moneyField("Base des coûts rendus du même horizon")),"Les charges retenues sont calculées depuis les sources actives. La base doit être un budget annuel cohérent ou un total des coûts rendus rapproché du même horizon. K n’est jamais saisi directement.",next={v ->
                        val from=monthRange(v[1]).first;val to=monthRange(v[2]).second;val base=parseMoney(v[4])
                        read(CommerceQuery.CostReferencePreview(v[0],from,to,v[3],base)) {ui.result=it;ui.referenceDraft=v.toList()}
                    },build={ { } })
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_cf9179351dd7))}
                if(ui.referenceDraft!=null && ui.result?.optBoolean("simulation")==true) {
                    val v=ui.referenceDraft!!;val result=ui.result!!
                    Text("K proposé : ${exactText(result,"k")} · Charges ${moneyText(result.getLong("charges"))}",fontWeight=FontWeight.Bold)
                    OpalineHelp(label="Impact estimé sur les coûts connus",text=result.catalogRows("impacts").joinToString("\n") {"${it.getString("name")} : coût rendu ${it.getJSONObject("cd1").getString("display")} → coût complet estimé ${it.getJSONObject("cc2EstimatedCandidate").getString("display")}"}.ifBlank {"Aucun coût rendu publié à comparer. Les prix catalogue restent inchangés."})
                    if(result.optBoolean("shortHorizon"))Text(androidx.compose.ui.res.stringResource(R.string.ui_f4fa29b28f3a),color=MaterialTheme.colorScheme.error)
                    Button(enabled=!busy,onClick={val op=newId();val id=newId();ui.form=CatalogEditor("Publier cette nouvelle version K",listOf(reason()),"Les anciens K et prix restent inchangés. Cette publication ne modifie aucun prix.") {why -> {repo.publishCostReference(op,id,v[0],monthRange(v[1]).first,monthRange(v[2]).second,v[3],parseMoney(v[4]),why[0],canonicalJson(result));Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_b257fc8c65da))}
                }
                if(refs.isNotEmpty())TextButton(enabled=!busy,onClick={
                    ui.form=CatalogEditor("Comparer K observé et K de référence",listOf(CatalogField("Référence",choices=refs.map {it.getString("id") to "${it.getString("effective")} · ${it.getString("method")}"},required=true),dateField("Début observé"),dateField("Fin observée"),moneyField("Base des coûts rendus observée"),required("Seuil d’alerte · points de pourcentage","5")),next={v -> read(CommerceQuery.CostObserved(v[0],v[1],v[2],parseMoney(v[3]),v[4])) {ui.result=it;ui.referenceDraft=null}},build={ { } })
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_6053619891b2))}
                }
                CostRows(refs,{"Référence ${it.getString("effective")} · ${it.getString("method")}"}) {ui.referenceDraft=null;ui.result=it}
                Text(androidx.compose.ui.res.stringResource(R.string.ui_d973fc6e3e3f),fontWeight=FontWeight.Bold)
                if("cost.company.write" in repo.actor.permissions && ModePolicy.isExpertVisible(ModePolicy.COST_COMPANY,LocalOpalineModeConfig.current))TextButton(enabled=!busy,onClick={
                    val op=newId();val id=newId();val authorized=stores.distinctBy {it.id}
                    ui.form=CatalogEditor("Charge commune",listOf(required("Libellé"),moneyField("Montant total"),monthField("Premier mois"),monthField("Dernier mois"),CatalogField("Justificatif"),CatalogField("Nature","ACTUAL",listOf("ACTUAL" to "Charge réelle","BUDGET" to "Prévision (budget)"))),"La répartition est contrôlée pour chaque établissement. Les poids peuvent représenter les coûts rendus, le chiffre d’affaires, la surface ou une clé justifiée.",next={v ->
                        val amount=parseMoney(v[1]);val from=monthRange(v[2]).first;val to=monthRange(v[3]).second
                        ui.form=CatalogEditor("Répartition entre établissements",authorized.map {required("Poids · ${it.name}","0")}+reason(),"0 = non concerné. Les parts totalisent exactement la dépense. Aucune part ne crée de paiement.") {w ->
                            val weights=authorized.mapIndexedNotNull {i,s->w[i].trim().toLong().also {checkRule(it>=0,"COST_WEIGHT_INVALID")}.takeIf {it>0}?.let {s.id to it}}.toMap()
                            val key="DEP-"+id.take(13).uppercase()
                            val work: ()->Unit={repo.allocateCompanyCost(op,id,key,v[0],amount,from,to,weights,v[4].ifBlank {null},w.last(),v[5]);Unit};work
                        }
                    },build={ { } })
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_936cbfb5de53))}
                CostRows(sources.filter {it.getString("classification")=="OPERATING"},{"${it.getString("label")} · ${moneyText(it.getLong("amount"))}"}) {source ->
                    ui.result=source
                    if(write && source.optInt("voided")==0) {val op=newId();ui.form=CatalogEditor("Annuler cette charge pour le futur",listOf(reason()),"Les références publiées et périodes closes restent immuables.") {v -> {repo.voidCostSource(op,source.getString("id"),v[0]);Unit}}}
                }
            }
            2 -> {
                Button(enabled=!busy,onClick={
                    ui.form=CatalogEditor("Simuler un prix",listOf(CatalogField("Version du coût rendu",choices=landed.map {it.getString("id") to "${it.getString("name")} · ${it.getString("at").take(10)}"},required=true),CatalogField("Coefficient K",choices=refs.map {it.getString("id") to "${it.getString("effective")} · ${it.getString("method")}"},required=true),dateField("Date du calcul",today),CatalogField("Marge cible","MARKUP_PERCENT",listOf("MARKUP_PERCENT" to "Majoration du coût · %","FIXED" to "Montant fixe · ${LocaleSettingsHolder.currencySymbol}")),required("Valeur de marge · entier ou n/d","30"),moneyField("Pas d’arrondi commercial","50"),CatalogField("Arrondi","CEILING",listOf("CEILING" to "Au-dessus","HALF_UP" to "Au plus proche")),moneyField("Prix décidé par le propriétaire")),"Le coût complet reste estimé. Une majoration de 30 % du coût n’est pas un taux de marge de 30 % du chiffre d’affaires. La simulation ne publie rien.",next={v ->
                        read(CommerceQuery.CostQuote(v[0],v[1],v[2],v[3],v[4],v[5].toLong(),v[6],parseMoney(v[7]))) {ui.result=it;ui.quoteDraft=v.toList()}
                    },build={ { } })
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_24d0a9474f65))}
                val result=ui.result
                if(ui.quoteDraft!=null && result!=null) {
                    OpalineCard(Modifier.fillMaxWidth()) {
                        Text("Coût complet estimé : ${exactText(result,"cc2Estimated")} ${LocaleSettingsHolder.currencySymbol}",fontWeight=FontWeight.Bold)
                        Text("Prix conseillé : ${moneyText(result.getLong("suggestedRounded"))}")
                        Text("Prix décidé : ${moneyText(result.getLong("ownerPrice"))}")
                        OpalineHelp(label="Voir le calcul",text="Coût rendu : ${exactText(result,"cd1")}\nPart des charges d'exploitation estimée : ${exactText(result,"operatingEstimated")}\nCoût complet estimé : ${exactText(result,"cc2Estimated")}\nPrix source avant arrondi : ${exactText(result,"suggestedSource")}\nMarge brute : ${exactText(result,"grossMargin")}\nContribution estimée : ${exactText(result,"estimatedContribution")}\nRéférence : ${result.getString("reference")}\nPériode : ${result.getString("periodFrom")} → ${result.getString("periodTo")}")
                        if(publish && "catalog.write" in repo.actor.permissions)Button(enabled=!busy,onClick={
                            val v=ui.quoteDraft!!.toList();val op=newId();val id=newId()
                            ui.form=CatalogEditor("Appliquer le prix décidé",listOf(reason()),"Seul cet article du magasin courant change de prix. Les factures et calculs antérieurs restent inchangés.") {why -> {repo.decideCostPrice(op,id,v[0],v[1],v[2],v[3],v[4],v[5].toLong(),v[6],parseMoney(v[7]),why[0]);Unit}}
                        }){Text(androidx.compose.ui.res.stringResource(R.string.ui_c927d3723187))}
                    }
                }
                Text(androidx.compose.ui.res.stringResource(R.string.ui_7cd6caff49bc),fontWeight=FontWeight.Bold)
                OpalineHelp(text="Un palier gros / semi-gros est proposé dans la finalisation avancée de la vente, sans modifier le prix catalogue de détail.")
                if("catalog.write" in repo.actor.permissions)TextButton(enabled=!busy,onClick={val op=newId();val tierProducts=supplies.distinctBy {it.getString("product")};ui.form=CatalogEditor("Palier gros / semi-gros",listOf(CatalogField("Article",choices=tierProducts.map {it.getString("product") to it.getString("name")},required=true),required("Quantité minimale · unité de base"),moneyField("Prix unitaire"),CatalogField("État","YES",listOf("YES" to "Actif","NO" to "Désactivé")),reason()),"Le palier est proposé dans la finalisation avancée, sans modifier le prix catalogue de détail."){v->val qty=parseQty(v[1]);val price=parseMoney(v[2]);val work: ()->Unit={repo.saveWholesaleTier(op,v[0],qty,price,v[3]=="YES",v[4]);Unit};work}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_335ffcdee7f0))}
            }
        }
        if(ui.result!=null && ui.quoteDraft==null && ui.referenceDraft==null && ui.valuationDraft==null) {
            val result=ui.result!!
            OpalineHelp(label="Détails et traçabilité",text=result.keys().asSequence().filter {it !in setOf("snapshot_json","inputs_json")}.joinToString("\n") {key->"$key : ${result.opt(key)}"})
            // VF-5 (b): justificatif photo de la charge sélectionnée — par
            // exemple la facture d'électricité photographiée pour une charge
            // pré-chargée « Électricité ». Le champ texte « Justificatif ·
            // référence » reste pour les numéros de document.
            if(result.has("classification") && result.has("id")) {
                AttachmentsSection(commerce,view.catalogRows("attachments"),"CHARGE",result.getString("id"),null,
                    "Justificatif de cette charge","Justificatif · facture, reçu, quittance…",write,busy,1200,false) {refresh()}
            }
        }
    }
    ui.form?.let {form -> CatalogEditorDialog(form,busy,{if(ui.form===form) {form.clear();ui.form=null}},{submit(it)})}
}
@Composable private fun CostRows(rows: List<JSONObject>,label: (JSONObject)->String,onSelect: (JSONObject)->Unit) {
    // VF-4: continuous scrolling replaces the 5-by-5 pagination — the cost
    // screens own their scrolling column, so the whole list renders in the
    // flow. The element count stays visible.
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        if(rows.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_218bbe58eb20),fontSize=12.sp)
        else {
            Text("${rows.size} élément(s)",fontSize=12.sp)
            rows.forEach {row->OutlinedButton(onClick={onSelect(row)},modifier=Modifier.fillMaxWidth()){Text(label(row),modifier=Modifier.fillMaxWidth())}}
        }
    }
}
