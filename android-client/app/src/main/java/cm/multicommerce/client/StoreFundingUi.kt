package cm.multicommerce.client

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Trésorerie du magasin — refonte « Néobanque » v2 (modification 2, version finale).
 *
 * Structure reprise de la référence HTML (héros, actions rapides en pilules, grille 2×2 des
 * comptes avec filtre, 4 onglets, bottom sheets, recherche + filtres, toasts), adaptée à la
 * charte actuelle de l'app : couleurs MaterialTheme (aucun hex du HTML), composants existants
 * (JourneyActions, JourneyInfo, JourneySteps, OpalineDateField, OpalineMoneyField, OpalineField,
 * FundingSourceChoice) et icônes vectorielles de l'app (R.drawable, zéro emoji, règle G3).
 *
 * Exigence du 04/12/2026 (modification n° 2, complément) : capital initial, apports et
 * retraits sont MODIFIABLES et SUPPRIMABLES depuis cet écran (menu ⋮ de chaque ligne) —
 * la suppression est une écriture inverse tracée (voidFunding), jamais un effacement :
 * la ligne disparaît des listes actives et reste consultable dans l'onglet Historique
 * (journal funding_history : date + heure, jour, auteur, valeur initiale → nouvelle valeur,
 * type d'action, compte, motif). Toute modification ou suppression d'une ligne de capital
 * ou d'apport — et toute suppression de mouvement — passe d'abord par un dialogue
 * d'avertissement (« Oui, continuer » / « Non, annuler ») qui rappelle que l'ensemble des
 * valeurs du tableau de bord sera recalculé avec la nouvelle valeur.
 *
 * Données : uniquement fundingView() — soldes fundingBalance, mouvements store_funding,
 * capital INITIAL/CONTRIBUTION, retraits WITHDRAWAL + motifs, dettes supplierDebts. Aucun
 * montant de la démo HTML n'apparaît : tout vient de la base de la boutique.
 */
internal val fundingSourceOptions=listOf("CAPITAL" to "Trésorerie du magasin","EXTERNAL" to "Paiement effectué hors trésorerie")
private val fundingMethods=listOf("CASH" to "Espèces","MOBILE_MONEY" to "Mobile Money","BANK" to "Banque","CARD" to "Carte")
private val fundingNames=mapOf("ADJUSTMENT" to "Ajuster le solde","INITIAL" to "Capital initial","CONTRIBUTION" to "Apport","WITHDRAWAL" to "Retrait","CASH_OPENING" to "Fonds transféré à la caisse","SUPPLIER_PAYMENT" to "Règlement fournisseur","SUPPLIER_REFUND" to "Remboursement fournisseur","EXTERNAL_PAYMENT" to "Paiement hors trésorerie")
private val supplierEntryNames=mapOf("INVOICE" to "Facture","PAYMENT" to "Paiement","CREDIT" to "Avoir","REFUND" to "Remboursement","ADJUSTMENT" to "Ajustement")
/** Icônes vectorielles de l'app par canal. Pas de glyphe « banque » dans l'app : la Banque utilise le coffre (ic_lock). */
private val fundingChannelIcons=mapOf("CASH" to R.drawable.ic_cash,"MOBILE_MONEY" to R.drawable.ic_phone,"BANK" to R.drawable.ic_lock,"CARD" to R.drawable.ic_wallet)
/** Icônes vectorielles de l'app par clé de motif de retrait (clés stockées en base, jamais d'emoji). */
private val fundingMotifIcons=mapOf("home" to R.drawable.ic_home,"costs" to R.drawable.ic_costs,"receive" to R.drawable.ic_receive,"team" to R.drawable.ic_team,"buy" to R.drawable.ic_buy,"wallet" to R.drawable.ic_wallet,"tool" to R.drawable.ic_tool,"cash" to R.drawable.ic_cash,"invoice" to R.drawable.ic_invoice,"phone" to R.drawable.ic_phone)
private val fundingMotifIconOrder=listOf("home","costs","receive","team","buy","wallet","tool","cash","invoice","phone")
private fun fundingMotifIcon(key:String)=fundingMotifIcons[key] ?: R.drawable.ic_tag
private fun fundingMotifLabel(motifId:String,motifs:List<JSONObject>):String =
    motifs.firstOrNull {it.optString("id")==motifId}?.optString("label").orEmpty()
private fun fundingRowTitle(row:JSONObject,motifs:List<JSONObject>):String {
    val kind=row.optString("kind")
    return when(kind){
        "INITIAL"->"Capital initial"
        "CONTRIBUTION"->"Apport en capital"
        "WITHDRAWAL"->{val label=fundingMotifLabel(row.optString("motif"),motifs);"Retrait"+if(label.isNotBlank())" • $label" else ""}
        "SUPPLIER_PAYMENT"->"Règlement • ${row.optString("supplierName").ifBlank {"Fournisseur"}}"
        "SUPPLIER_REFUND"->"Remboursement • ${row.optString("supplierName").ifBlank {"Fournisseur"}}"
        "EXTERNAL_PAYMENT"->"Paiement hors trésorerie • ${row.optString("supplierName").ifBlank {"Fournisseur"}}"
        "CASH_OPENING"->"Fonds transféré à la caisse"
        else->fundingNames[kind] ?: kind
    }
}
private fun fundingCategoryLabel(kind:String)=when(kind){
    "INITIAL"->"Capital Init."
    "CONTRIBUTION"->"Apport"
    "WITHDRAWAL"->"Retrait"
    "SUPPLIER_PAYMENT"->"Dette payée"
    "SUPPLIER_REFUND"->"Remboursement"
    "EXTERNAL_PAYMENT"->"Hors trésorerie"
    "CASH_OPENING"->"Fonds de caisse"
    else->kind
}
fun fundingError(error:Throwable):String=when(error.message){
    "CAPITAL_INSUFFICIENT" -> "Trésorerie insuffisante pour ce moyen. Enregistrez un apport, choisissez un autre moyen réellement utilisé ou enregistrez sans paiement."
    "CAPITAL_ALREADY_INITIALIZED" -> "Le capital initial est déjà enregistré. Utilisez un apport."
    "FUNDING_ALREADY_CORRECTED" -> "Ce mouvement a déjà été corrigé ou annulé : il ne peut plus être modifié."
    "FUNDING_NOT_CORRECTABLE" -> "Ce mouvement ne peut pas être modifié (mouvement généré par un autre flux, ou ligne corrective)."
    "FUNDING_CORRECTION_NO_CHANGE" -> "Le nouveau montant est identique au montant actuel : modifiez le montant pour enregistrer une correction (le motif, la date et le détail suivent le montant corrigé)."
    "FUNDING_VOID_BLOCKED" -> "Suppression impossible : l'argent de ce mouvement a déjà été utilisé (le solde du moyen est inférieur au montant à supprimer)."
    "FUNDING_UNKNOWN" -> "Mouvement introuvable."
    "FUNDING_DATE_FUTURE" -> "La date ne peut pas être dans le futur."
    "FUNDING_DATE_INVALID" -> "La date est invalide (JJ/MM/AAAA)."
    "FUNDING_MOTIF_REQUIRED" -> "Choisissez un motif de retrait."
    "FUNDING_MOTIF_UNKNOWN" -> "Ce motif de retrait n'existe plus. Choisissez-en un autre."
    "FUNDING_MOTIF_ICON_UNKNOWN" -> "Choisissez une icône parmi celles proposées."
    else -> commercialError(error)
}
@Composable internal fun FundingSourceChoice(value:String,onChange:(String)->Unit,busy:Boolean) {
    SearchCreateChoice("Origine du paiement",fundingSourceOptions,value,onChange,!busy)
    if(value=="EXTERNAL")Text("À utiliser uniquement si le paiement a réellement été effectué avec des fonds externes. Le compte fournisseur est mis à jour, pas la trésorerie du magasin.")
}
private data class CapitalSheetState(val editRow: JSONObject?=null)
private data class RetraitSheetState(val editRow: JSONObject?=null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun StoreFundingDialog(commerce:CommerceViewModel,onClose:()->Unit) {
    val busy=commerce.state.busy; val repo=commerce.repository
    var data by remember {mutableStateOf<JSONObject?>(null)}
    var error by remember {mutableStateOf("")}
    var tab by remember {mutableIntStateOf(0)}
    var filterChannel by remember {mutableStateOf<String?>(null)}
    var search by remember {mutableStateOf("")}
    var category by remember {mutableStateOf("ALL")}
    var expandedDebt by remember {mutableStateOf<String?>(null)}
    var capitalSheet by remember {mutableStateOf<CapitalSheetState?>(null)}
    var retraitSheet by remember {mutableStateOf<RetraitSheetState?>(null)}
    var paySheet by remember {mutableStateOf<JSONObject?>(null)}
    var voiding by remember {mutableStateOf<JSONObject?>(null)}
    var voidReason by remember {mutableStateOf("")}
    val canApprove="credit.approve" in repo.actor.permissions
    fun refresh(){commerce.read(CommerceQuery.Funding,{data=it},{error=fundingError(it)})}
    fun toast(message:String){commerce.workspace.message.value=message}
    fun methodLabel(code:String)=fundingMethods.firstOrNull {it.first==code}?.second ?: code
    LaunchedEffect(Unit){refresh()}
    val balances=data?.optJSONObject("balances")
    val available=data?.optLong("available") ?: 0L
    val supplierDue=data?.optLong("supplierDue") ?: 0L
    val net=data?.optLong("afterSupplierDue") ?: 0L
    val debts=data?.catalogRows("supplierDebts") ?: emptyList()
    val entries=data?.catalogRows("entries") ?: emptyList()
    val capitalEntries=data?.catalogRows("capitalEntries") ?: emptyList()
    val withdrawalEntries=data?.catalogRows("withdrawalEntries") ?: emptyList()
    val history=data?.catalogRows("history") ?: emptyList()
    val motifs=data?.catalogRows("withdrawalMotifs") ?: emptyList()
    val initialized=data?.optBoolean("initialized") ?: false
    val capitalTotal=capitalEntries.fold(0L){total,row->Math.addExact(total,row.optLong("effectiveAmount"))}
    val capitalInitial=capitalEntries.filter {it.optString("kind")=="INITIAL"}.fold(0L){total,row->Math.addExact(total,row.optLong("effectiveAmount"))}
    val capitalApports=capitalEntries.filter {it.optString("kind")=="CONTRIBUTION"}.fold(0L){total,row->Math.addExact(total,row.optLong("effectiveAmount"))}
    val withdrawalsTotal=data?.optLong("withdrawalsTotal") ?: 0L
    fun openEdit(row:JSONObject){
        when(row.optString("kind")){
            "INITIAL","CONTRIBUTION"->capitalSheet=CapitalSheetState(row)
            "WITHDRAWAL"->retraitSheet=RetraitSheetState(row)
        }
    }
    // Ligne modifiable : origine manuelle (INITIAL / CONTRIBUTION / WITHDRAWAL), jamais corrigée
    // ni annulée, jamais une ligne corrective. Les règlements et transferts de caisse ne le sont
    // pas : supprimer un règlement déséquilibrerait le compte fournisseur, immuable lui aussi
    // (sa correction passe par le compte fournisseur, pas par la trésorerie).
    fun editFor(row:JSONObject):(()->Unit)? {
        if(!canApprove)return null
        if(row.optString("origin")!="1")return null
        if(row.optString("corrected")=="1"||row.optString("voided")=="1")return null
        if(row.optString("kind") !in setOf("INITIAL","CONTRIBUTION","WITHDRAWAL"))return null
        return {openEdit(row)}
    }
    // Suppression (écriture inverse tracée, jamais un effacement) : mêmes lignes que la
    // modification, capital initial compris depuis la v29 (la migration a supprimé l'index
    // funding_one_initial qui interdisait tout nouveau capital après suppression).
    fun removeFor(row:JSONObject):(()->Unit)? {
        if(editFor(row)==null)return null
        return {voiding=row;voidReason="";error=""}
    }
    val shownEntries=entries.filter {row ->
        (filterChannel==null||row.optString("method")==filterChannel) &&
        when(category){
            "ENTRIES"->row.optString("kind") in setOf("INITIAL","CONTRIBUTION")
            "WITHDRAWALS"->row.optString("kind")=="WITHDRAWAL"
            "PAYMENTS"->row.optString("kind") in setOf("SUPPLIER_PAYMENT","SUPPLIER_REFUND","EXTERNAL_PAYMENT")
            else->true
        } &&
        run {val q=search.trim().lowercase();q.isBlank()||listOf(fundingRowTitle(row,motifs),row.optString("reason"),fundingMotifLabel(row.optString("motif"),motifs),methodLabel(row.optString("method"))).any {it.lowercase().contains(q)}}
    }
    val shownCapital=capitalEntries.filter {filterChannel==null||it.optString("method")==filterChannel}
    val shownWithdrawals=withdrawalEntries.filter {filterChannel==null||it.optString("method")==filterChannel}
    OpalineDialog(onDismissRequest={if(!busy)onClose()},title={Text("Trésorerie du magasin")},text={
        Column(Modifier.heightIn(max=530.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            OpalineHelp(text="Soldes disponibles par moyen de paiement. La trésorerie n’est ni le chiffre d’affaires ni le bénéfice.")
            if(data!=null) {
                // Carte héros : trésorerie nette après dettes, badges Capital / Retraits, Disponible vs Dettes.
                Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline)) {
                    Column(Modifier.background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer,MaterialTheme.colorScheme.surface))).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text("Trésorerie nette (après dettes)",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(moneyText(net),style=MaterialTheme.typography.headlineMedium.copy(fontWeight=FontWeight.ExtraBold))
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Surface(shape=RoundedCornerShape(8.dp),color=MaterialTheme.colorScheme.primaryContainer){Text("Capital : ${moneyText(capitalTotal)}",Modifier.padding(horizontal=8.dp,vertical=4.dp),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onPrimaryContainer)}
                            Surface(shape=RoundedCornerShape(8.dp),color=MaterialTheme.colorScheme.errorContainer){Text("Retraits : - ${moneyText(withdrawalsTotal)}",Modifier.padding(horizontal=8.dp,vertical=4.dp),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onErrorContainer)}
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("Disponible",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(moneyText(available),style=MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.Bold),color=MaterialTheme.colorScheme.primary)
                            }
                            Column(Modifier.weight(1f),horizontalAlignment=Alignment.End) {
                                Text("Dettes fournisseurs",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("- ${moneyText(supplierDue)}",style=MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.Bold),color=MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                // Actions rapides en pilules.
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(enabled=!busy&&canApprove,onClick={capitalSheet=CapitalSheetState(null)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(50.dp),contentPadding=PaddingValues(horizontal=4.dp,vertical=10.dp)){Text("+ Apport capital",style=MaterialTheme.typography.labelMedium,maxLines=1)}
                    Button(enabled=!busy&&canApprove,onClick={retraitSheet=RetraitSheetState(null)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(50.dp),contentPadding=PaddingValues(horizontal=4.dp,vertical=10.dp),colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.errorContainer,contentColor=MaterialTheme.colorScheme.onErrorContainer)){Text("− Retrait",style=MaterialTheme.typography.labelMedium,maxLines=1)}
                    OutlinedButton(enabled=!busy,onClick={tab=3},modifier=Modifier.weight(1f),shape=RoundedCornerShape(50.dp),contentPadding=PaddingValues(horizontal=4.dp,vertical=10.dp)){Text("Gérer dettes (${debts.size})",style=MaterialTheme.typography.labelMedium,maxLines=1)}
                }
                // Grille 2×2 des comptes ; toucher une carte filtre les mouvements par ce canal.
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                        Text("Comptes & Canaux",style=MaterialTheme.typography.titleSmall)
                        if(filterChannel!=null)TextButton(onClick={filterChannel=null}){Text("Tout afficher")}
                        else Text("Toucher pour filtrer",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    fundingMethods.chunked(2).forEach {pair ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            pair.forEach {(code,label) ->
                                val selected=filterChannel==code
                                Surface(Modifier.weight(1f).clickable {filterChannel=if(selected)null else code;tab=0},shape=RoundedCornerShape(16.dp),color=if(selected)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,border=if(selected)BorderStroke(1.dp,MaterialTheme.colorScheme.primary) else null) {
                                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                            Image(painterResource(fundingChannelIcons.getValue(code)),null,Modifier.size(28.dp))
                                            Text(if(selected)"Filtré" else "Solde",style=MaterialTheme.typography.labelSmall,color=if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(label,style=MaterialTheme.typography.bodyMedium)
                                        Text(moneyText(balances?.optLong(code) ?: 0L),style=MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.Bold))
                                    }
                                }
                            }
                            if(pair.size==1)Spacer(Modifier.weight(1f))
                        }
                    }
                }
                // Onglets à 5 positions (Historique = journal des modifications, v29).
                JourneySteps(listOf("Mouvements","Capital","Retraits","Dettes (${debts.size})","Historique"),tab){tab=it}
                when(tab) {
                    0 -> Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value=search,onValueChange={search=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Rechercher")},placeholder={Text("Rechercher un motif, retrait, apport…")},trailingIcon={Icon(Icons.Default.Search,contentDescription="Rechercher")},shape=RoundedCornerShape(12.dp))
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            listOf("ALL" to "Tout","ENTRIES" to "Entrées-Capital","WITHDRAWALS" to "Retraits","PAYMENTS" to "Règlements").forEach {(code,label) ->
                                FilterChip(selected=category==code,onClick={category=code},label={Text(label,style=MaterialTheme.typography.labelMedium)})
                            }
                        }
                        if(shownEntries.isEmpty())Text("Aucun mouvement ne correspond à vos filtres actuels.",style=MaterialTheme.typography.bodySmall)
                        shownEntries.forEach {row -> FundingMovementRow(row,motifs,::methodLabel,editFor(row),removeFor(row)) }
                    }
                    1 -> Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
                            Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Total Capital Investi",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(moneyText(capitalTotal),style=MaterialTheme.typography.titleLarge.copy(fontWeight=FontWeight.Bold),color=MaterialTheme.colorScheme.primary)
                                    Text("Initial : ${moneyText(capitalInitial)} • Apports : ${moneyText(capitalApports)}",style=MaterialTheme.typography.bodySmall)
                                }
                                Button(enabled=!busy&&canApprove,onClick={capitalSheet=CapitalSheetState(null)}){Text("+ Ajouter")}
                            }
                        }
                        if(shownCapital.isEmpty())Text("Aucun capital ni apport enregistré.",style=MaterialTheme.typography.bodySmall)
                        shownCapital.forEach {row -> FundingMovementRow(row,motifs,::methodLabel,editFor(row),removeFor(row)) }
                    }
                    2 -> Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
                            Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Total des retraits",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("- ${moneyText(withdrawalsTotal)}",style=MaterialTheme.typography.titleLarge.copy(fontWeight=FontWeight.Bold),color=MaterialTheme.colorScheme.error)
                                    Text("${shownWithdrawals.size} retrait(s) enregistré(s)",style=MaterialTheme.typography.bodySmall)
                                }
                                Button(enabled=!busy&&canApprove,onClick={retraitSheet=RetraitSheetState(null)},colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.errorContainer,contentColor=MaterialTheme.colorScheme.onErrorContainer)){Text("− Retrait")}
                            }
                        }
                        if(shownWithdrawals.isEmpty())Text("Aucun retrait enregistré pour cette sélection.",style=MaterialTheme.typography.bodySmall)
                        shownWithdrawals.forEach {row -> FundingMovementRow(row,motifs,::methodLabel,editFor(row),removeFor(row)) }
                    }
                    3 -> Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        if(debts.isEmpty())Text("Aucune dette fournisseur.",style=MaterialTheme.typography.bodySmall)
                        debts.forEach {debt ->
                            val id=debt.getString("id")
                            Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
                                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            Text(debt.getString("name"),style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                                            val ref=debt.optString("reference")
                                            if(ref.isNotBlank())Text("Réf : $ref",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(moneyText(debt.getLong("due")),style=MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.Bold),color=MaterialTheme.colorScheme.error)
                                        }
                                        JourneyInfo(onClick={expandedDebt=if(expandedDebt==id)null else id})
                                        Button(enabled=!busy&&canApprove,onClick={paySheet=debt}){Text("Régler")}
                                    }
                                    if(expandedDebt==id) {
                                        val detail=debt.optJSONObject("detail")
                                        val purchases=detail?.optJSONArray("purchases")
                                        val debtEntries=detail?.optJSONArray("entries")
                                        Column(Modifier.padding(start=8.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                                            if((purchases==null || purchases.length()==0) && (debtEntries==null || debtEntries.length()==0))Text("Détail indisponible.",style=MaterialTheme.typography.bodySmall)
                                            if(purchases!=null)(0 until purchases.length()).forEach {i ->
                                                val line=purchases.getJSONObject(i)
                                                Text("Achat · ${line.getString("product")} · facture ${line.getString("invoice")} · ${moneyText(line.getLong("amount"))}",style=MaterialTheme.typography.bodySmall)
                                            }
                                            if(debtEntries!=null)(0 until debtEntries.length()).forEach {i ->
                                                val line=debtEntries.getJSONObject(i)
                                                Text("${supplierEntryNames[line.getString("kind")] ?: line.getString("kind")} · ${line.getString("at").take(10)} · ${moneyText(line.getLong("amount"))} — ${line.getString("reason")}",style=MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        OpalineHelp(text="Les échéances ne sont pas enregistrées dans les achats : aucun statut Urgent ou À venir n'est affiché. La référence vient de la première facture à l'origine de la dette, quand elle existe.")
                    }
                    4 -> FundingHistoryList(history,repo.actor.id,::methodLabel)
                }
            }
            OpalineError(error)
        }
    },confirmButton={TextButton(enabled=!busy,onClick=onClose){Text("Fermer")}},dismissButton=null)
    // Bottom sheet capital / apport (création ou correction tracée).
    capitalSheet?.let {state ->
        FundingBottomSheet(onClose={if(!busy)capitalSheet=null}) {
            CapitalSheetContent(commerce,initialized,balances,state.editRow,
                onClose={capitalSheet=null},
                onSaved={message -> toast(message);capitalSheet=null;refresh()})
        }
    }
    // Bottom sheet retrait (création ou correction tracée).
    retraitSheet?.let {state ->
        FundingBottomSheet(onClose={if(!busy)retraitSheet=null}) {
            RetraitSheetContent(commerce,balances,motifs,state.editRow,
                onClose={retraitSheet=null},
                onToast={toast(it)},
                onMotifsChanged={refresh()},
                onSaved={message -> toast(message);retraitSheet=null;refresh()})
        }
    }
    // Bottom sheet règlement d'une dette fournisseur (circuit existant supplierAccountMove).
    paySheet?.let {debt ->
        FundingBottomSheet(onClose={if(!busy)paySheet=null}) {
            PaySheetContent(commerce,debt,balances,
                onClose={paySheet=null},
                onSaved={message -> toast(message);paySheet=null;refresh()})
        }
    }
    // Suppression d'un mouvement : dialogue d'avertissement obligatoire (exigence 04/12/2026),
    // puis écriture inverse liée à l'original (jamais d'effacement) + entrée au journal.
    voiding?.let {row ->
        val isInitial=row.optString("kind")=="INITIAL"
        OpalineDialog(onDismissRequest={if(!busy)voiding=null},title={Text("Supprimer le mouvement")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("${fundingRowTitle(row,motifs)} · ${moneyText(row.optLong("amount"))} · ${methodLabel(row.optString("method"))} · ${row.optString("day").ifBlank{row.optString("at").take(10)}}")
                Text("Attention : cette suppression aura des implications sur l'ensemble du tableau de bord du commerce. L'argent disponible, la trésorerie nette et toutes les valeurs qui en dépendent seront recalculées en prenant en compte la nouvelle valeur.")
                if(isInitial)Text("C'est le capital initial : il est la base de tout le calcul. Après sa suppression, la trésorerie n'aura plus de capital de départ — il faudra enregistrer un nouveau capital initial.")
                Text("La suppression n'efface rien : elle ajoute un mouvement inverse lié à l'original. La ligne disparaît des listes, mais reste consultable dans l'onglet Historique. Si l'argent a déjà été utilisé, la suppression est refusée.")
                OpalineField(voidReason,{voidReason=it},"Motif de la suppression *",enabled=!busy)
                OpalineError(error)
            }
        },confirmButton={Button(enabled=!busy && voidReason.isNotBlank(),onClick={
            val op=newId();val note=voidReason;val originalOp=row.getString("op")
            commerce.execute({repo.voidFunding(op,originalOp,note);Unit}){result ->
                if(result.commandSucceeded){voiding=null;error="";toast("Mouvement supprimé et soldes recalculés");refresh()}
                else error=fundingError(result.commandError ?: IllegalStateException("Suppression impossible"))
            }
        }){Text("Oui, continuer")}},dismissButton={TextButton(enabled=!busy,onClick={voiding=null}){Text("Non, annuler")}})
    }
}

/** Ligne de mouvement : icône (canal ou motif), titre, badge canal + date, note, montant +/−, catégorie, menu ⋮ (Modifier / Supprimer). */
@Composable private fun FundingMovementRow(row:JSONObject,motifs:List<JSONObject>,methodLabel:(String)->String,onEdit:(()->Unit)?,onRemove:(()->Unit)?) {
    val corrected=row.optString("corrected")=="1"
    val voided=row.optString("voided")=="1"
    val originalAmount=row.optLong("amount")
    val effective=row.optLong("effectiveAmount")
    val kind=row.optString("kind")
    val method=row.optString("method")
    val marker=when {voided->" · Annulé (était ${moneyText(originalAmount)})";corrected->" · Corrigé (était ${moneyText(originalAmount)})";else->""}
    val icon=when(kind){
        "WITHDRAWAL"->fundingMotifIcon(row.optString("motif"))
        "INITIAL","CONTRIBUTION"->R.drawable.ic_wallet
        "SUPPLIER_PAYMENT","SUPPLIER_REFUND","EXTERNAL_PAYMENT"->R.drawable.ic_invoice
        "CASH_OPENING"->R.drawable.ic_cash
        else->fundingChannelIcons[method] ?: R.drawable.ic_cash
    }
    val reason=row.optString("reason")
    val motifLabel=fundingMotifLabel(row.optString("motif"),motifs)
    val showReason=reason.isNotBlank() && !(kind=="WITHDRAWAL" && motifLabel.isNotBlank() && reason==motifLabel)
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Image(painterResource(icon),null,Modifier.size(36.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Text(fundingRowTitle(row,motifs),style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text("${methodLabel(method)} · ${row.optString("day").ifBlank{row.optString("at").take(10)}}$marker",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
                if(showReason)Text(reason,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Text(if(effective>=0)"+ ${moneyText(effective)}" else moneyText(effective),style=MaterialTheme.typography.titleSmall.copy(fontWeight=FontWeight.Bold),color=if(effective>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,maxLines=1)
                Text(fundingCategoryLabel(kind),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            JourneyActions(onEdit=onEdit,onRemove=onRemove,removeLabel="Supprimer")
        }
    }
}

/** Dialogue d'avertissement avant toute modification ou suppression d'une ligne de capital,
 * d'apport ou de retrait (exigence 04/12/2026) : l'action n'est exécutée que si l'utilisateur
 * choisit « Oui, continuer ». Pour le capital initial, l'avertissement est plus explicite :
 * c'est la base de tout le calcul. */
@Composable private fun FundingImpactWarningDialog(isInitial:Boolean,actionLabel:String,onConfirm:()->Unit,onCancel:()->Unit) {
    OpalineDialog(onDismissRequest=onCancel,title={Text("Attention — impact sur tout le commerce")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Cette $actionLabel aura des implications sur l'ensemble du tableau de bord du commerce. L'argent disponible, la trésorerie nette et toutes les valeurs qui en dépendent seront recalculées en prenant en compte la nouvelle valeur.")
            if(isInitial)Text("C'est le capital initial : il est la base de tout le calcul. Le modifier change toutes les valeurs qui en dépendent.")
            Text("L'action est enregistrée dans l'onglet Historique, avec la valeur initiale et la nouvelle valeur.")
        }
    },confirmButton={Button(onClick=onConfirm){Text("Oui, continuer")}},dismissButton={TextButton(onClick=onCancel){Text("Non, annuler")}})
}

private fun fundingHistoryActionLabel(action:String)=when(action){
    "CREATE"->"Création"
    "UPDATE"->"Modification"
    "DELETE"->"Suppression"
    else->action
}
private fun fundingHistoryDayLabel(day:String):String =
    runCatching { LocalDate.parse(day).dayOfWeek.getDisplayName(TextStyle.FULL,Locale.FRENCH).replaceFirstChar {it.uppercaseChar()} }.getOrNull() ?: day

/** Onglet Historique — journal des modifications de trésorerie (v29, table funding_history).
 * Consultable, il ne bloque rien : chaque entrée montre quand (date + heure), quel jour,
 * par qui (vous = profil connecté, sinon identifiant + rôle), la valeur initiale et la
 * nouvelle valeur, le type d'action, le compte concerné et le motif/note. Les créations y
 * figurent aussi, pas seulement les modifications et suppressions. */
@Composable private fun FundingHistoryList(entries:List<JSONObject>,currentActorId:String,methodLabel:(String)->String) {
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        OpalineHelp(text="Journal de tout ce qui est fait sur la trésorerie : créations, modifications et suppressions. Il ne bloque rien, mais il garde la trace de tout — y compris des lignes supprimées, qui n'apparaissent plus dans les autres onglets.")
        if(entries.isEmpty())Text("Aucune modification enregistrée pour le moment.",style=MaterialTheme.typography.bodySmall)
        entries.forEach {row ->
            val action=row.optString("action")
            val kind=row.optString("kind")
            val oldAmount=row.optLong("old_amount",Long.MIN_VALUE)
            val hasOld=oldAmount!=Long.MIN_VALUE
            val newAmount=row.optLong("new_amount")
            val amountText=when(action){
                "CREATE"->"Nouvelle valeur : ${moneyText(newAmount)}"
                "DELETE"->"${moneyText(oldAmount)} → 0 (supprimé)"
                else->if(hasOld)"${moneyText(oldAmount)} → ${moneyText(newAmount)}" else moneyText(newAmount)
            }
            val actorId=row.optString("actor")
            val actorText=if(actorId==currentActorId)"Vous" else "$actorId (${row.optString("role")})"
            val at=row.optString("at")
            Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text("${fundingHistoryActionLabel(action)} · ${fundingNames[kind] ?: kind}",style=MaterialTheme.typography.titleSmall)
                    Text(amountText,style=MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.Bold),color=when(action){"DELETE"->MaterialTheme.colorScheme.error;"UPDATE"->MaterialTheme.colorScheme.primary;else->MaterialTheme.colorScheme.onSurface})
                    Text("${methodLabel(row.optString("method"))} · ${fundingHistoryDayLabel(row.optString("day"))} ${row.optString("day")} · ${at.take(16).replace('T',' ')}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Par : $actorText",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    val reason=row.optString("reason")
                    if(reason.isNotBlank())Text("Motif : $reason",style=MaterialTheme.typography.bodySmall,maxLines=3,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Tiroir inférieur (ModalBottomSheet Material3) : contenu défilant, poignée native. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun FundingBottomSheet(onClose:()->Unit,content:@Composable ColumnScope.()->Unit) {
    ModalBottomSheet(onDismissRequest=onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal=16.dp).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            content()
        }
    }
}

@Composable private fun FundingChoiceCard(label:String,selected:Boolean,onClick:()->Unit,modifier:Modifier=Modifier) {
    Surface(modifier.clickable(onClick=onClick),shape=RoundedCornerShape(12.dp),color=if(selected)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,border=if(selected)BorderStroke(1.dp,MaterialTheme.colorScheme.primary) else null) {
        Text(label,Modifier.padding(horizontal=12.dp,vertical=12.dp),style=MaterialTheme.typography.labelLarge,color=if(selected)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2)
    }
}

@Composable private fun FundingQuickAmounts(values:List<Long>,enabled:Boolean,onAdd:(Long)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        values.forEach {value ->
            OutlinedButton(enabled=enabled,onClick={onAdd(value)},contentPadding=PaddingValues(horizontal=8.dp,vertical=4.dp)){Text("+ ${moneyText(value).substringBeforeLast(" ")}",style=MaterialTheme.typography.labelSmall,maxLines=1)}
        }
    }
}

/** Sélecteur de compte 2×2 avec soldes (crédité, débité ou payé selon le sheet). */
@Composable private fun FundingChannelPicker(label:String,selected:String,balances:JSONObject?,onSelect:(String)->Unit,enabled:Boolean) {
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(label,style=MaterialTheme.typography.labelLarge)
        fundingMethods.chunked(2).forEach {pair ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                pair.forEach {(code,name) ->
                    val isSelected=selected==code
                    Surface(Modifier.weight(1f).clickable(enabled=enabled){onSelect(code)},shape=RoundedCornerShape(12.dp),color=if(isSelected)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,border=if(isSelected)BorderStroke(1.dp,MaterialTheme.colorScheme.primary) else null) {
                        Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Image(painterResource(fundingChannelIcons.getValue(code)),null,Modifier.size(28.dp))
                            Column {
                                Text(name,style=MaterialTheme.typography.titleSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                                Text(moneyText(balances?.optLong(code) ?: 0L),style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if(pair.size==1)Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Bottom sheet « Ajouter / Modifier Capital ou Apport » : type, montant + raccourcis, compte crédité, date, note. */
@Composable private fun CapitalSheetContent(commerce:CommerceViewModel,initialized:Boolean,balances:JSONObject?,editRow:JSONObject?,onClose:()->Unit,onSaved:(String)->Unit) {
    val busy=commerce.state.busy; val repo=commerce.repository
    val original=editRow
    var kind by remember {mutableStateOf(original?.optString("kind") ?: "CONTRIBUTION")}
    var method by remember {mutableStateOf(original?.optString("method") ?: "CASH")}
    var amount by remember {mutableStateOf(original?.let {Math.abs(it.optLong("amount")).toString()} ?: "")}
    var day by remember {mutableStateOf(original?.optString("day")?.takeIf {it.isNotBlank()} ?: LocalDate.now().toString())}
    var note by remember {mutableStateOf(original?.optString("reason") ?: "")}
    var sheetError by remember {mutableStateOf("")}
    var showImpactWarning by remember {mutableStateOf(false)}
    val parsedAmount=runCatching {parseMoney(amount)}.getOrNull()
    val dayValid=runCatching {LocalDate.parse(day)}.getOrNull()?.let {!it.isAfter(LocalDate.now())} ?: false
    val isEdit=original!=null
    val title=when{isEdit->"Modifier l'entrée de capital";kind=="INITIAL"->"Définir le capital initial";else->"Nouvel apport en capital"}
    fun save() {
        val op=newId();val n=parsedAmount ?: return;val label=if(kind=="INITIAL")"Capital initial" else "Apport en capital";val reason=note.ifBlank{label};val channel=method;val entryDay=day;val originalOp=original?.getString("op")
        commerce.execute({
            if(isEdit)repo.correctFunding(op,originalOp ?: error("FUNDING_UNKNOWN"),n,reason,day=entryDay)
            else repo.recordFunding(op,kind,channel,n,reason,day=entryDay)
            Unit
        }){result ->
            if(result.commandSucceeded)onSaved(if(isEdit)"Entrée modifiée (${moneyText(n)})" else "+${moneyText(n)} ajoutés sur ${fundingMethods.firstOrNull{it.first==channel}?.second ?: channel}")
            else sheetError=fundingError(result.commandError ?: IllegalStateException("Enregistrement impossible"))
        }
    }
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(title,style=MaterialTheme.typography.titleLarge)
        Text("Crédite immédiatement le compte sélectionné.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(!isEdit) {
            Text("Type d'entrée",style=MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                if(!initialized)FundingChoiceCard("Capital initial",kind=="INITIAL",{kind="INITIAL"},Modifier.weight(1f))
                FundingChoiceCard("Apport en capital",kind=="CONTRIBUTION",{kind="CONTRIBUTION"},Modifier.weight(1f))
            }
        } else {
            Text("${fundingNames[kind] ?: kind} · le type ne change pas après enregistrement.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OpalineMoneyField(amount,{amount=it},"Montant *",enabled=!busy)
        FundingQuickAmounts(listOf(100000L,250000L,500000L,1000000L),!busy){delta -> amount=((parsedAmount ?: 0L)+delta).toString()}
        FundingChannelPicker("Compte crédité",method,balances,{method=it},!busy)
        OpalineDateField(day,{day=it},"Date de l'opération",enabled=!busy)
        OpalineField(note,{note=it},"Note ou motif (optionnel)",enabled=!busy)
        OpalineError(sheetError)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(enabled=!busy,onClick=onClose,modifier=Modifier.weight(1f)){Text("Annuler")}
            // Une modification de capital ou d'apport passe d'abord par le dialogue
            // d'avertissement (impact sur tout le tableau de bord) ; une création non.
            Button(enabled=!busy&&parsedAmount!=null&&parsedAmount>0&&dayValid,onClick={if(isEdit)showImpactWarning=true else save()},modifier=Modifier.weight(2f)){Text(if(isEdit)"Mettre à jour" else "Enregistrer l'opération")}
        }
        if(showImpactWarning)FundingImpactWarningDialog(isInitial=kind=="INITIAL",actionLabel="modification",onConfirm={showImpactWarning=false;save()},onCancel={showImpactWarning=false})
    }
}

/** Bottom sheet « Enregistrer un retrait » : montant + raccourcis + alerte solde, compte débité, motif (pilules + création inline), date, détail / bénéficiaire. */
@Composable private fun RetraitSheetContent(commerce:CommerceViewModel,balances:JSONObject?,motifs:List<JSONObject>,editRow:JSONObject?,onClose:()->Unit,onToast:(String)->Unit,onMotifsChanged:()->Unit,onSaved:(String)->Unit) {
    val busy=commerce.state.busy; val repo=commerce.repository
    val original=editRow
    var method by remember {mutableStateOf(original?.optString("method") ?: "CASH")}
    var amount by remember {mutableStateOf(original?.let {Math.abs(it.optLong("amount")).toString()} ?: "")}
    var motifId by remember {mutableStateOf(original?.optString("motif")?.takeIf {it.isNotBlank()} ?: motifs.firstOrNull()?.optString("id").orEmpty())}
    var day by remember {mutableStateOf(original?.optString("day")?.takeIf {it.isNotBlank()} ?: LocalDate.now().toString())}
    var detail by remember {mutableStateOf(original?.let {row -> val reason=row.optString("reason");val label=fundingMotifLabel(row.optString("motif"),motifs);if(label.isNotBlank()&&reason==label)"" else reason} ?: "")}
    var showNewMotif by remember {mutableStateOf(false)}
    var newMotifLabel by remember {mutableStateOf("")}
    var newMotifIcon by remember {mutableStateOf("home")}
    var sheetError by remember {mutableStateOf("")}
    var showImpactWarning by remember {mutableStateOf(false)}
    val parsedAmount=runCatching {parseMoney(amount)}.getOrNull()
    val dayValid=runCatching {LocalDate.parse(day)}.getOrNull()?.let {!it.isAfter(LocalDate.now())} ?: false
    val isEdit=original!=null
    fun save() {
        val op=newId();val n=parsedAmount ?: return;val label=fundingMotifLabel(motifId,motifs).ifBlank{"Retrait"};val reason=detail.ifBlank{label};val channel=method;val entryDay=day;val originalOp=original?.getString("op")
        commerce.execute({
            if(isEdit)repo.correctFunding(op,originalOp ?: error("FUNDING_UNKNOWN"),n,reason,motif=motifId,day=entryDay)
            else repo.recordFunding(op,"WITHDRAWAL",channel,n,reason,motif=motifId,day=entryDay)
            Unit
        }){result ->
            if(result.commandSucceeded)onSaved(if(isEdit)"Retrait modifié (-${moneyText(n)})" else "Retrait de ${moneyText(n)} sur ${fundingMethods.firstOrNull{it.first==channel}?.second ?: channel}")
            else sheetError=fundingError(result.commandError ?: IllegalStateException("Enregistrement impossible"))
        }
    }
    val selectedMotif=motifs.firstOrNull {it.optString("id")==motifId}
    val balance=balances?.optLong(method) ?: 0L
    // En correction sur le même compte, l'ancien montant est réintégré dans le disponible (comme dans la démo).
    val effectiveAvailable=balance+if(original!=null&&original.optString("method")==method)Math.abs(original.optLong("amount")) else 0L
    val overAmount=parsedAmount!=null&&parsedAmount>effectiveAvailable
    val methodLabel=fundingMethods.firstOrNull {it.first==method}?.second ?: method
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(if(isEdit)"Modifier le retrait" else "Enregistrer un retrait",style=MaterialTheme.typography.titleLarge)
        Text("Sortie d'argent de la boutique avec motif.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Text("1. Montant retiré (FCFA)",style=MaterialTheme.typography.labelLarge)
                Text("Solde $methodLabel : ${moneyText(effectiveAvailable)}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OpalineMoneyField(amount,{amount=it},"Montant *",enabled=!busy)
            FundingQuickAmounts(listOf(2000L,5000L,10000L,25000L,50000L),!busy){delta -> amount=((parsedAmount ?: 0L)+delta).toString()}
            // Avertissement en direct, pas de blocage dur dans l'UI ; la base refuse un découvert (trigger funding_no_overdraft).
            if(overAmount)Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.errorContainer){Text("Attention : ce montant dépasse le solde actuel du compte choisi.",Modifier.padding(12.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onErrorContainer)}
        }
        FundingChannelPicker("2. Compte débité",method,balances,{method=it},!busy)
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("3. Motif du retrait",style=MaterialTheme.typography.labelLarge)
            FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                motifs.forEach {motif ->
                    val id=motif.optString("id")
                    FilterChip(selected=motifId==id,onClick={motifId=id},label={Text(motif.optString("label"))},leadingIcon={Image(painterResource(fundingMotifIcon(motif.optString("icon"))),null,Modifier.size(18.dp))})
                }
                FilterChip(selected=false,onClick={showNewMotif=true},label={Text("+ Nouveau motif")})
            }
            if(showNewMotif) {
                Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            Text("Nouveau motif personnalisé",style=MaterialTheme.typography.labelLarge)
                            TextButton(onClick={showNewMotif=false}){Text("Fermer")}
                        }
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            fundingMotifIconOrder.forEach {key ->
                                val selected=newMotifIcon==key
                                Surface(Modifier.size(40.dp).clickable {newMotifIcon=key},shape=RoundedCornerShape(10.dp),color=if(selected)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,border=if(selected)BorderStroke(1.dp,MaterialTheme.colorScheme.primary) else null) {
                                    Box(contentAlignment=Alignment.Center){Image(painterResource(fundingMotifIcons.getValue(key)),null,Modifier.size(24.dp))}
                                }
                            }
                        }
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                            OpalineField(newMotifLabel,{newMotifLabel=it},"Ex : Carburant groupe",enabled=!busy,modifier=Modifier.weight(1f))
                            Button(enabled=!busy&&newMotifLabel.isNotBlank(),onClick={
                                val op=newId();val id=newId();val label=newMotifLabel.trim();val icon=newMotifIcon
                                commerce.execute({repo.saveWithdrawalMotif(op,id,label,icon);Unit}){result ->
                                    if(result.commandSucceeded){motifId=id;showNewMotif=false;newMotifLabel="";onMotifsChanged();onToast("Motif « $label » ajouté et sélectionné")}
                                    else sheetError=fundingError(result.commandError ?: IllegalStateException("Création du motif impossible"))
                                }
                            }){Text("Ajouter")}
                        }
                    }
                }
            }
        }
        OpalineDateField(day,{day=it},"4. Date du retrait",enabled=!busy)
        OpalineField(detail,{detail=it},"5. Détail / Bénéficiaire",enabled=!busy)
        if(isEdit)Text("La correction exige un nouveau montant : le motif, la date et le détail suivent le montant corrigé.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        OpalineError(sheetError)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(enabled=!busy,onClick=onClose,modifier=Modifier.weight(1f)){Text("Annuler")}
            // Une modification de retrait passe d'abord par le dialogue d'avertissement
            // (impact sur tout le tableau de bord) ; une création non.
            Button(enabled=!busy&&parsedAmount!=null&&parsedAmount>0&&selectedMotif!=null&&dayValid,onClick={if(isEdit)showImpactWarning=true else save()},modifier=Modifier.weight(2f)){Text(if(isEdit)"Mettre à jour le retrait" else "Valider le retrait")}
        }
        if(showImpactWarning)FundingImpactWarningDialog(isInitial=false,actionLabel="modification",onConfirm={showImpactWarning=false;save()},onCancel={showImpactWarning=false})
    }
}

/** Bottom sheet « Régler la dette fournisseur » : récap + compte de paiement + circuit existant supplierAccountMove (PAYMENT, jamais un débit bricolé). */
@Composable private fun PaySheetContent(commerce:CommerceViewModel,debt:JSONObject,balances:JSONObject?,onClose:()->Unit,onSaved:(String)->Unit) {
    val busy=commerce.state.busy; val repo=commerce.repository
    val due=debt.getLong("due")
    val supplierId=debt.getString("id")
    val supplierName=debt.getString("name")
    var method by remember {mutableStateOf(if((balances?.optLong("BANK") ?: 0L)>=due)"BANK" else "CASH")}
    var fundingSource by remember {mutableStateOf("CAPITAL")}
    var sheetError by remember {mutableStateOf("")}
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Régler la dette fournisseur",style=MaterialTheme.typography.titleLarge)
        Text("Choisissez le compte utilisé pour payer.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
            Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(supplierName,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                    val ref=debt.optString("reference")
                    Text(if(ref.isNotBlank())"Réf : $ref" else "Aucune référence de facture enregistrée",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(moneyText(due),style=MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.Bold),color=MaterialTheme.colorScheme.error)
            }
        }
        FundingChannelPicker("Payer depuis quel compte ?",method,balances,{method=it},!busy)
        FundingSourceChoice(fundingSource,{fundingSource=it},busy)
        OpalineError(sheetError)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(enabled=!busy,onClick=onClose,modifier=Modifier.weight(1f)){Text("Annuler")}
            Button(enabled=!busy,onClick={
                val op=newId();val receipt=newId();val channel=method;val source=fundingSource
                commerce.execute({repo.supplierAccountMove(op,receipt,supplierId,"PAYMENT",due,receipt,channel,"Règlement de la dette fournisseur — $supplierName",fundingSource=source);Unit}){result ->
                    if(result.commandSucceeded)onSaved("Dette réglée (${moneyText(due)}) via ${fundingMethods.firstOrNull{it.first==channel}?.second ?: channel}")
                    else sheetError=fundingError(result.commandError ?: IllegalStateException("Paiement impossible"))
                }
            },modifier=Modifier.weight(2f)){Text("Confirmer le paiement")}
        }
    }
}

@Composable internal fun FundingCashOpeningDialog(commerce:CommerceViewModel,onClose:()->Unit,onOpened:()->Unit) {
    val busy=commerce.state.busy
    var amount by remember {mutableStateOf("0")};var source by remember {mutableStateOf("DECLARED")};var error by remember {mutableStateOf("")}
    val op=remember {newId()}
    var cashAvailable by remember {mutableStateOf<Long?>(null)}
    fun refreshCash(){commerce.read(CommerceQuery.OpeningCashAvailable,{cashAvailable=it},{error=fundingError(it)})}
    LaunchedEffect(source){if(source=="CAPITAL")refreshCash()}
    val opening=runCatching {parseMoney(amount)}.getOrNull()
    OpalineDialog(onDismissRequest={if(!busy)onClose()},title={Text("Ouvrir la caisse")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        OpalineMoneyField(amount,{amount=it},"Fonds initial en espèces",enabled=!busy)
        val origin=listOf("DECLARED" to "Espèces apportées au tiroir (hors trésorerie)")+if("credit.approve" in commerce.repository.actor.permissions)listOf("CAPITAL" to "Transfert de la trésorerie du magasin") else emptyList()
        if(opening!=0L) {
            SearchCreateChoice("Origine du fonds",origin,source,{source=it;error=""},!busy)
            if(source=="CAPITAL")cashAvailable?.let { available ->
                Text("Espèces disponibles dans la boutique : ${moneyText(available)}")
                if(opening!=null && opening>available)TextButton(onClick={amount=available.toString();error=""}){Text("Utiliser le montant disponible")}
            }
            OpalineHelp(text="Un transfert déplace de l’argent de la trésorerie vers la caisse. Un fonds apporté au tiroir est compté en caisse sans débiter la trésorerie. Aucun des deux ne constitue une vente.")
            TextButton(onClick={amount="0";error=""}){Text("Ouvrir sans fonds")}
        }
        OpalineError(error)
    }},confirmButton={Button(enabled=!busy && opening!=null && (opening==0L || source!="CAPITAL" || cashAvailable?.let {opening<=it}==true),onClick={
        val n=parseMoney(amount);val capital=n>0L && source=="CAPITAL"
        commerce.execute({commerce.repository.openCash(op,n,capital);Unit}){result ->
            if(result.commandSucceeded){onClose();onOpened()}
            else if(result.commandError?.message=="CAPITAL_INSUFFICIENT") {
                error="Le solde en espèces a changé. Ajustez le fonds ou ouvrez la caisse à zéro."
                refreshCash()
            } else error=fundingError(result.commandError ?: IllegalStateException("Ouverture impossible"))
        }
    }){Text("Ouvrir")}},dismissButton={TextButton(enabled=!busy,onClick=onClose){Text("Annuler")}})
}
