package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/**
 * Refonte, Chantier 3 (Charte H6, arbitrage n° 1 de Steve : fusionner) —
 * UN SEUL parcours d'encaissement, qui remplace l'ancien dialogue simple
 * (« Encaisser » à 3 champs) et l'ancien dialogue avancé en 3 phases.
 *
 * Le parcours, dans l'ordre où l'écran le présente :
 * 1. LE PANIER d'abord (exigence de Steve) : les produits achetés, leurs
 *    quantités et leurs prix — on ne paie jamais sans voir ce qu'on paie.
 *    La négociation (droit `sale.negotiate`) vit ici, derrière le toucher
 *    d'une ligne, le bouton « Négocier un groupe / le panier » ou les
 *    paliers — jamais imposée au cas simple (arbitrage n° 5).
 * 2. LE PAIEMENT, cas simple d'abord : « Espèces reçues » pré-rempli du
 *    reste à payer ; la monnaie à rendre et le reste à payer sont calculés
 *    PENDANT la saisie. Mobile Money et carte se déplient à la demande
 *    (« Ajouter Mobile Money ou carte ») — c'est le paiement mixte.
 * 3. LES AUTRES CAS, derrière leurs entrées nommées : « Utiliser l'avance
 *    du client », « Autorisation exceptionnelle (crédit) » ; le reste non
 *    couvert devient le crédit du client identifié, dit en toutes lettres.
 *
 * Le moteur ne change pas : la validation appelle la même commande
 * `sale()` de l'hôte, avec les mêmes contrôles clients qu'avant la fusion
 * (repris un par un des deux anciens parcours, voir le bouton Valider).
 * Une vente validée enchaîne automatiquement sur sa facture (hôte,
 * MainActivity) : affichée, partageable en PDF — aucun geste de plus.
 */
@Composable fun CommercialCheckoutDialog(draft: CommercialCheckout,view: JSONObject,busy: Boolean,rights: Set<String>,onDismiss: ()->Unit,onSave: (List<CartLine>,Map<String,Long>,List<Pair<String,Long>>,Long,String?,String)->Unit) {
    var edit by draft::editor
    val totals=draft.lines.associate {it.supply to (draft.totals[it.supply] ?: it.billAmount())}
    val total=totals.values.fold(0L){sum,n->Math.addExact(sum,n)}
    // Owner-only levers (repository still enforces them): without the right,
    // the entry simply does not exist — no dead button, no prohibition text.
    val canNegotiate="sale.negotiate" in rights
    val canAdvance="customer.advance" in rights
    val canCredit="credit.allow" in rights
    val customerName=draft.customer?.let {id->view.catalogRows("customers").firstOrNull {it.getString("id")==id}?.getString("name")}
    // A line total that differs from the cart amount = a price was decided
    // here (line, group or tiers): the « Pourquoi ce prix ? » motif field
    // appears (Charte §4 quater : la négociation touche à l'argent, le
    // motif reste — mais seulement quand elle a réellement lieu).
    val negotiated=draft.lines.any {totals.getValue(it.supply)!=it.billAmount()}
    fun moneyOf(s: String)=s.trim().toLongOrNull() ?: 0
    fun advanceAmount()=parseMoney(draft.advance)
    // The cash field holds what the customer hands over; what is RECORDED
    // is capped at what remains due after the other means and the advance —
    // the difference is the change to give back, shown live below. Mobile
    // Money and card are recorded as typed: any excess there still trips
    // the OVERPAYMENT control, exactly as before the fusion.
    fun cashApplied(): Long {
        val room=(total-parseMoney(draft.mobile)-parseMoney(draft.card)-parseMoney(draft.bank)-advanceAmount()).coerceAtLeast(0)
        return parseMoney(draft.cash).coerceIn(0,room)
    }
    fun appliedPayments()=listOf("CASH" to cashApplied(),"MOBILE_MONEY" to parseMoney(draft.mobile),"CARD" to parseMoney(draft.card),"BANK" to parseMoney(draft.bank)).filter {it.second>0}
    fun remaining()=total-appliedPayments().sumOf {it.second}-advanceAmount()
    fun changeDue()=(parseMoney(draft.cash)-cashApplied()).coerceAtLeast(0)
    // Live mirrors for display: while a money field is mid-edit (blank),
    // the strict parse throws — the computed lines simply wait for a
    // parseable amount instead of failing the composition. The submit
    // gesture keeps the strict parse (and its error), as before.
    val liveRemaining=runCatching {remaining()}.getOrNull()
    val liveChange=runCatching {changeDue()}.getOrNull()
    // Exceptions stay folded until their named entry is touched; an
    // exception already in use (typed amount, reservation deposit) starts
    // unfolded so nothing engaged is ever hidden.
    var moreMeans by remember {mutableStateOf(moneyOf(draft.mobile)>0 || moneyOf(draft.card)>0 || moneyOf(draft.bank)>0)}
    var useAdvance by remember {mutableStateOf(moneyOf(draft.advance)>0)}
    // Simple case first: cash prefilled with what remains to pay (total,
    // minus the reservation deposit when there is one), so the frequent
    // sale validates in ONE gesture from here. Until the seller types in
    // the cash field themselves, the prefill follows the decided total —
    // a negotiation above must not leave a stale amount behind.
    var cashTouched by remember {mutableStateOf(false)}
    LaunchedEffect(total,draft.advance) {
        if(!cashTouched && draft.mobile=="0" && draft.card=="0" && draft.bank=="0")draft.cash=(total-moneyOf(draft.advance)).coerceAtLeast(0).toString()
    }
    val tiers=view.catalogRows("tiers").filter {it.getInt("active")==1}
    val approvalChoices=if(draft.customer!=null && canCredit)listOf("" to "Sans exception")+view.catalogRows("requests").filter {it.getString("customer")==draft.customer && it.getString("status")=="APPROVED"}.map {it.getString("id") to "+${moneyText(it.getLong("extra_limit"))} · jusqu’au ${instantLabel(it.getString("expires"))}"} else emptyList()
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text("Encaisser · ${moneyText(total)}")},text={
        Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            FormSubsection("Encaissement","Client et panier",1)
            Text(customerName?.let {"Client : $it"} ?: if(draft.customer==null)"Client anonyme · paiement intégral" else "Client identifié")
            val commercialSelections=salePackLabels(draft.lines)
            if(commercialSelections.isNotBlank())JourneyCompactRow("Conditionnements vendus",commercialSelections)
            // — Le panier : ce qu'on paie, en premier et toujours visible.
            draft.lines.forEach {line->
                val amount=totals.getValue(line.supply)
                val label: @Composable ()->Unit={
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                            Text(line.name,fontWeight=FontWeight.SemiBold)
                            Text("${qtyText(line.qty)} ${line.unit} × ${moneyText(line.price)}",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(moneyText(amount),fontWeight=FontWeight.Bold)
                    }
                }
                // With the negotiation right, touching a line IS the explicit
                // gesture that opens its price (arbitrage n° 5); without the
                // right the line is plain display — never a fake button (N5).
                if(canNegotiate)OutlinedButton(enabled=!busy,onClick={
                    edit=CatalogEditor("Prix de cette ligne",listOf(CatalogField("Mode","TOTAL",listOf("TOTAL" to "Total de ligne","UNIT" to "Prix unitaire")),moneyField("Montant")),"La négociation ne change jamais le catalogue.",next={v->val amount=parseMoney(v[1]);draft.totals[line.supply]=if(v[0]=="UNIT")lineAmount(line.qty,amount) else amount;if(draft.reason=="Vente validée")draft.reason=""},build={ { } })
                },modifier=Modifier.fillMaxWidth()){label()}
                else label()
            }
            if(canNegotiate) {
                TextButton(enabled=!busy,onClick={
                    edit=CatalogEditor("Total d’un groupe ou du panier",draft.lines.map {CatalogField(it.name,"YES",listOf("YES" to "Inclure","NO" to "Exclure"))}+moneyField("Total décidé pour ce groupe"),"Le total est réparti entre les lignes choisies selon leur montant, sans modifier les quantités ni le catalogue.",next={v->val selected=draft.lines.mapIndexedNotNull {i,line->if(v[i]=="YES")line.supply to totals.getValue(line.supply) else null}.toMap();draft.totals.putAll(CommercialPolicy.negotiate(selected,parseMoney(v.last())));if(draft.reason=="Vente validée")draft.reason=""},build={ { } })
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_1742d127d346))}
                if(tiers.isNotEmpty())TextButton(enabled=!busy,onClick={
                    // Product identity is supplied by the read model, not inferred from the display name.
                    val products=view.catalogRows("supplyProducts").associate {it.getString("id") to it.getString("product")}
                    draft.lines.forEach {line->val tier=tiers.filter {it.getString("product")==products[line.supply] && it.getLong("minimum_milli")<=line.qty}.maxByOrNull {it.getLong("minimum_milli")};if(tier!=null)draft.totals[line.supply]=line.billAmount(tier.getLong("price"))}
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_430ce68b0f66))}
            }
            if(negotiated)OpalineField(draft.reason,{if(!busy)draft.reason=it},"Pourquoi ce prix ?",example="Ce que vous écrivez reste dans l’historique.")
            Text("Total : ${moneyText(total)}",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
            // — Le paiement : le cas simple d'abord, un seul champ.
            FormSubsection("Encaissement","Moyens de paiement",2)
            OpalineMoneyField(draft.cash,{if(!busy){cashTouched=true;draft.cash=it}},"Espèces reçues")
            if(!moreMeans)TextButton(enabled=!busy,onClick={moreMeans=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_00b760da2a17))}
            else {
                OpalineMoneyField(draft.mobile,{if(!busy)draft.mobile=it},"Mobile Money reçu")
                OpalineMoneyField(draft.card,{if(!busy)draft.card=it},"Carte reçue")
                OpalineMoneyField(draft.bank,{if(!busy)draft.bank=it},"Virement reçu · constat manuel")
            }
            // — Les autres cas, derrière leurs entrées nommées.
            FormSubsection("Encaissement","Avances et crédit",3)
            if(draft.customer!=null) {
                if(canAdvance) {
                    if(!useAdvance)TextButton(enabled=!busy,onClick={useAdvance=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_5d3ea15dd215))}
                    else OpalineMoneyField(draft.advance,{if(!busy)draft.advance=it},"Avance du client à utiliser")
                } else if(moneyOf(draft.advance)>0)Text("Acompte de la réservation utilisé : ${moneyText(moneyOf(draft.advance))}")
                if(approvalChoices.size>1)CatalogChoice(CatalogField("Autorisation exceptionnelle (crédit)",choices=approvalChoices),draft.approval,{draft.approval=it},!busy)
            }
            // — Le calcul, pendant la saisie : monnaie à rendre, reste à payer.
            FormSubsection("Encaissement","Solde et monnaie à rendre",4)
            if(liveChange!=null && liveChange>0)Text("Monnaie à rendre : ${moneyText(liveChange)}",fontWeight=FontWeight.SemiBold)
            if(liveRemaining!=null && liveRemaining>0)Text("Reste à payer : ${moneyText(liveRemaining)}"+if(draft.customer!=null)" · crédit client" else " · un client identifié est nécessaire pour un crédit")
            if(canNegotiate)OpalineHelp(text="Un ajustement nécessite le droit de négociation. Le prix unitaire exact issu d’un total de ligne est conservé dans la facture. Les quantités sont exprimées dans l’unité de base du panier.")
            OpalineHelp(text="Mobile Money et carte : enregistrement manuel uniquement, aucune transaction opérateur n’est déclenchée. Une avance utilisée ne crée pas de deuxième encaissement.")
            OpalineError(draft.error)
        }
    },confirmButton={Button(enabled=!busy,onClick={
    // The one new refusal this fusion can produce up front gets its own
    // sentence (Charte M6): a price was negotiated and its motif is blank.
    if(negotiated && draft.reason.isBlank())draft.error="Écrivez pourquoi ce prix a été décidé : ce motif reste dans l’historique."
    else runCatching {
        // Every client-side control of BOTH former paths, kept at the same
        // place (the single validation gesture): total validity and the
        // non-blank motif from the advanced path; overpayment, identified
        // customer and owner-only credit from both paths; the reservation
        // deposit from the advanced path. The repository re-checks all of
        // them inside sale() — nothing here replaces the engine.
        CommercialPolicy.amount(total,true)
        val paid=appliedPayments().sumOf {it.second};val advance=advanceAmount()
        checkRule(paid+advance<=total,"OVERPAYMENT")
        checkRule(draft.customer!=null || paid+advance==total,"CREDIT_REQUIRES_IDENTIFIED_CUSTOMER")
        if(paid+advance<total)checkRule("credit.allow" in rights,"SALE_CREDIT_OWNER_ONLY")
        checkRule(advance>=draft.minimumAdvance,"COMMERCIAL_RESERVATION_DEPOSIT_REQUIRED")
        nonblank(draft.reason)
        onSave(draft.lines.map {it.copy()},draft.totals.toMap(),appliedPayments(),advance,draft.approval.ifBlank {null},draft.reason)
    }.onFailure {draft.error=commercialError(it)}}){Text(liveRemaining?.takeIf {it>0}?.let {"Valider la vente · reste ${moneyText(it)}"} ?: "Encaisser ${moneyText(total)}")}},dismissButton={
        TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}
    })
    edit?.let {form->CatalogEditorDialog(form,busy,{if(edit===form){form.clear();edit=null}},{})}
}
