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
import kotlin.math.ceil

/** Le produit dont on fixe le prix de vente (écran P3, spec §2.2). */
data class PriceTarget(val sku: String,val family: String,val name: String)

private fun JSONObject.exactValue(key: String): Double? =
    optJSONObject(key)?.let {o -> val n=o.optString("numerator").toDoubleOrNull();val d=o.optString("denominator").toDoubleOrNull()
        if(n!=null && d!=null && d!=0.0)n/d else o.optString("display").replace(" ","").replace(",",".").toDoubleOrNull()}

/**
 * Écran « Votre prix de vente » (P3) : le moteur conseille, le propriétaire
 * décide (CST-005). Trois situations, aucun prix inventé :
 * - coût total de l'achat publié + part des charges publiée : calcul exact du moteur
 *   (costQuote), prix posé par decideCostPrice ;
 * - sinon, si un achat réel existe : prix conseillé provisoire calculé sur
 *   le prix d'achat de la ligne (et le K publié s'il existe), prix posé sur
 *   la fiche par editFamily ;
 * - aucun achat connu : aucun conseil, le propriétaire peut poser un prix
 *   à la main ou attendre le premier achat.
 */
@Composable fun PriceDecisionDialog(commerce: CommerceViewModel,target: PriceTarget,catalogView: JSONObject,onDismiss: ()->Unit,onApplied: ()->Unit) {
    val repo=commerce.repository
    val busy=commerce.state.busy
    val canDecide="cost.publish" in repo.actor.permissions && "catalog.write" in repo.actor.permissions
    val canEdit="catalog.write" in repo.actor.permissions
    var costView by remember {mutableStateOf<JSONObject?>(null)}
    var loadError by remember {mutableStateOf("")}
    var marginKind by remember {mutableStateOf("MARKUP_PERCENT")}
    var marginValue by remember {mutableStateOf("30")}
    var step by remember {mutableStateOf(50L)}
    var ownerPrice by remember {mutableStateOf("")}
    var ownerTouched by remember {mutableStateOf(false)}
    var quote by remember {mutableStateOf<JSONObject?>(null)}
    var actionError by remember {mutableStateOf("")}
    LaunchedEffect(Unit) {commerce.read(CommerceQuery.Costs,{costView=it},{loadError=costError(it)})}
    val costs=costView
    val landed=costs?.catalogRows("landed")?.firstOrNull {it.catalogText("product")==target.sku}
    val reference=costs?.catalogRows("references")?.firstOrNull {it.catalogText("effective")<=todayIso()} ?: costs?.catalogRows("references")?.firstOrNull()
    val engineMode=landed!=null && reference!=null
    // Prix conseillé provisoire : dernier achat réel de l'article. VF-3 :
    // les frais directs rattachés à la ligne (colonne « fees » de la vue
    // catalogue) comptent dans la base — (achat + frais) ÷ quantité.
    val lastSupply=catalogView.catalogRows("supplies").firstOrNull {it.catalogText("product")==target.sku && it.catalogText("purchase_amount").isNotBlank()}
    val lineFees: Long=lastSupply?.optLong("fees",0L) ?: 0L
    val provisionalUnit: Double?=lastSupply?.let {s ->
        val amount=s.catalogText("purchase_amount").toLongOrNull() ?: return@let null
        val qtyMilli=if(s.getLong("accepted")>0)s.getLong("accepted") else s.getLong("ordered")
        if(qtyMilli<=0)null else (amount+lineFees)*1000.0/qtyMilli
    }
    val kValue: Double?=reference?.let {r ->
        val n=r.catalogText("k_numerator").toDoubleOrNull();val d=r.catalogText("k_denominator").toDoubleOrNull()
        if(n!=null && d!=null && d!=0.0)n/d else null
    }
    fun advisedProvisional(): Long? {
        val unit=provisionalUnit ?: return null
        val full=if(kValue!=null)unit*(1+kValue) else unit
        val raw=if(marginKind=="FIXED")full+(marginValue.toDoubleOrNull() ?: return null)
            else full*(1+((marginValue.toDoubleOrNull() ?: return null)/100.0))
        return (ceil(raw/step)*step).toLong()
    }
    LaunchedEffect(costs,marginKind,marginValue,step) {
        if(engineMode && costs!=null) {
            val margin=marginValue.trim()
            if(margin.isNotBlank())commerce.read(
                CommerceQuery.CostQuote(landed!!.getString("id"),reference!!.getString("id"),todayIso(),marginKind,margin,step,"CEILING",ownerPrice.toLongOrNull() ?: 0),
                {q -> quote=q;if(!ownerTouched)ownerPrice=q.getLong("suggestedRounded").toString()},
                {actionError=costError(it)})
        }
    }
    LaunchedEffect(engineMode,provisionalUnit) {
        if(!engineMode && !ownerTouched)advisedProvisional()?.let {ownerPrice=it.toString()}
    }
    val family=catalogView.catalogRows("families").firstOrNull {it.getString("id")==target.family}
    fun apply() {
        actionError=""
        runCatching {
            val price=parseMoney(ownerPrice)
            if(engineMode && canDecide) {
                val op=newId();val id=newId()
                commerce.execute({repo.decideCostPrice(op,id,landed!!.getString("id"),reference!!.getString("id"),todayIso(),marginKind,marginValue.trim(),step,"CEILING",price,"Prix décidé depuis l’écran de prix")}) {outcome ->
                    if(outcome.commandSucceeded)onApplied() else actionError=costError(outcome.commandError ?: IllegalStateException("COST_FAILED"))
                }
            } else if(canEdit && family!=null) {
                val op=newId()
                val reason=if(family.catalogText("default_price")=="0")"Prix fixé à la création" else "Prix décidé depuis la fiche produit"
                commerce.execute({repo.editFamily(op,target.family,family.getString("name"),price,family.catalogText("category").ifBlank {null},family.catalogText("brand").ifBlank {null},family.catalogText("model").ifBlank {null},reason,family.catalogText("segment").ifBlank {null})}) {outcome ->
                    if(outcome.commandSucceeded)onApplied() else actionError=catalogError(outcome.commandError ?: IllegalStateException("CATALOG_FAILED"))
                }
            } else actionError="Votre profil ne permet pas de fixer les prix."
        }.onFailure {actionError=catalogError(it)}
    }
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_ca177d6be965))},text={
        Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(target.name,fontWeight=FontWeight.SemiBold)
            if(costs==null && loadError.isBlank())Text(androidx.compose.ui.res.stringResource(R.string.ui_cf3976dd7645),fontSize=13.sp)
            if(loadError.isNotBlank())OpalineError(loadError)
            if(costs!=null) {
                if(engineMode) {
                    val q=quote
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_53f3a3a42188),fontWeight=FontWeight.SemiBold)
                    if(q!=null) {
                        // Refonte, Chantier 5 (étiquetage, Charte M1/E5) :
                        // « coût rendu » et le code « CD1 » sortent ; le
                        // coût dit « estimé », le prix dit « suggestion »
                        // — c'est le propriétaire qui décide, dans le
                        // champ « Votre prix de vente » ci-dessous.
                        Text("Coût total de l'achat (achat + frais) : ${q.optJSONObject("cd1")?.catalogText("display")} ${LocaleSettingsHolder.currencySymbol}")
                        Text("+ Part des charges de la boutique (estimée) : ${q.optJSONObject("operatingEstimated")?.catalogText("display")} ${LocaleSettingsHolder.currencySymbol}")
                        Text("= Coût complet estimé : ${q.optJSONObject("cc2Estimated")?.catalogText("display")} ${LocaleSettingsHolder.currencySymbol}",fontWeight=FontWeight.SemiBold)
                        Text("Prix conseillé (suggestion) : ${moneyText(q.getLong("suggestedRounded"))}")
                    } else Text(androidx.compose.ui.res.stringResource(R.string.ui_15b6b4a1510a),fontSize=13.sp)
                } else if(provisionalUnit!=null) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_53f3a3a42188),fontWeight=FontWeight.SemiBold)
                    Text("Prix d'achat (par unité de base) : ${moneyText(provisionalUnit.toLong())}")
                    if(lineFees>0)Text("Dont les frais rattachés à la ligne : ${moneyText(lineFees)} au total — ils sont déjà comptés dans ce prix d'achat par pièce.")
                    if(kValue!=null) {
                        Text("+ Part des charges de la boutique : ${"%.1f".format(kValue*100)} %")
                        Text("= Coût complet estimé : ${moneyText((provisionalUnit*(1+kValue)).toLong())}",fontWeight=FontWeight.SemiBold)
                    } else {
                        OpalineHelp(text="Les charges d'exploitation ne sont pas encore réglées : le prix conseillé couvre l'achat et les frais directs, sans la part d'exploitation. C'est un prix conseillé provisoire.")
                        Text("= Coût estimé provisoire : ${moneyText(provisionalUnit.toLong())}",fontWeight=FontWeight.SemiBold)
                    }
                    advisedProvisional()?.let {Text("Prix conseillé (suggestion)${if(kValue==null)" provisoire" else ""} : ${moneyText(it)}")}
                } else {
                    OpalineHelp(text="Aucun achat connu pour cet article : aucun prix conseillé ne peut être calculé. Il apparaîtra après le premier achat. Vous pouvez poser un prix à la main ou fixer le prix plus tard.")
                }
                CatalogChoice(CatalogField("Marge souhaitée",choices=listOf("MARKUP_PERCENT" to "Pourcentage du coût complet estimé","FIXED" to "Montant fixe · ${LocaleSettingsHolder.currencySymbol}")),marginKind,{marginKind=it},!busy)
                if(marginKind=="MARKUP_PERCENT") {
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        CatalogPresets.marginPercents.forEach {p -> TextButton(enabled=!busy,onClick={marginValue=p.toString()}){Text("$p %")}}
                    }
                }
                if(marginKind=="FIXED")OpalineMoneyField(marginValue,{if(!busy)marginValue=it},"Montant de marge")
                else OpalineField(marginValue,{if(!busy)marginValue=it},"Marge · %")
                CatalogChoice(CatalogField("Arrondi commercial",choices=CatalogPresets.roundingSteps.map {it.toString() to "Pas de $it ${LocaleSettingsHolder.currencySymbol}"}),step.toString(),{step=it.toLong()},!busy)
                OpalineMoneyField(ownerPrice,{if(!busy){ownerPrice=it;ownerTouched=true}},"Votre prix de vente")
                val fullEstimated=if(engineMode)quote?.exactValue("cc2Estimated") else provisionalUnit?.let {if(kValue!=null)it*(1+kValue) else it}
                val decided=ownerPrice.toLongOrNull()
                if(fullEstimated!=null && decided!=null && decided<fullEstimated)Text(androidx.compose.ui.res.stringResource(R.string.ui_27e727b80438),color=MaterialTheme.colorScheme.error,fontSize=13.sp)
                OpalineError(actionError)
            }
        }
    },confirmButton={Button(enabled=!busy && costs!=null && ownerPrice.isNotBlank(),onClick={apply()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_0b671825ee26))}},
    dismissButton={Row {
        TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_fbf213606783))}
    }})
}
