package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

class TransferLineDraft {
    var source by mutableStateOf("")
    var target by mutableStateOf("")
    var quantity by mutableStateOf("")
    var weight by mutableStateOf("1")
    fun clear(){source="";target="";quantity="";weight="1"}
}
class TransferDraft(val destination: String,val targets: JSONObject,val destinationLabel: String=destination) {
    val operation=newId();val id=newId()
    val lines=mutableStateListOf<TransferLineDraft>().apply {add(TransferLineDraft())}
    var index by mutableIntStateOf(0)
    var page by mutableIntStateOf(0)
    var fees by mutableStateOf("0")
    var reason by mutableStateOf("")
    var error by mutableStateOf("")
    fun clear(){lines.forEach {it.clear()};lines.clear();fees="0";reason="";error=""}
}
@Composable fun TransferDraftDialog(draft: TransferDraft,items: List<JSONObject>,busy: Boolean,onDismiss: ()->Unit,onSave: (List<StockTransferInput>,Long,String)->Unit) {
    val targets=draft.targets.catalogRows("products")
    fun entries()=draft.lines.map {line->
        val source=items.firstOrNull {it.getString("id")==line.source} ?: error("STOCK_SCOPE_INVALID")
        val target=targets.firstOrNull {it.getString("product")==line.target} ?: error("STOCK_TARGET_PRODUCT_UNKNOWN")
        checkRule(source.getString("unit")==target.getString("base_unit"),"STOCK_TRANSFER_UNIT_MISMATCH")
        val qty=parseQty(line.quantity);checkRule(qty<=source.getJSONObject("buckets").getLong("AVAILABLE"),"INSUFFICIENT_SOURCE_STOCK")
        StockTransferInput(line.source,line.target,qty,StockPolicy.quantity(line.weight.trim().toLong(),true))
    }.also {checkRule(it.map {line->line.supply}.distinct().size==it.size,"STOCK_SCOPE_INVALID")}
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text("Transfert · ${draft.page+1}/3")},text={
        Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            when(draft.page) {
                0 -> {
                    val index=draft.index.coerceIn(0,draft.lines.lastIndex);val line=draft.lines[index]
                    JourneyCompactRow(draft.destinationLabel,"Destination · Ligne ${index+1}/${draft.lines.size}") {
                        if(draft.lines.size>1)JourneyActions(enabled=!busy,onRemove={draft.lines.removeAt(index).clear();draft.index=(index-1).coerceAtLeast(0)})
                    }
                    FormSubsection("Transfert de stock","Articles et correspondance",1)
                    CatalogChoice(CatalogField("Lot source",choices=items.filter {it.getJSONObject("buckets").getLong("AVAILABLE")>0 && !it.optBoolean("expired")}.map {it.getString("id") to "${it.getString("name")} · ${it.getString("lot")}"}),line.source,{line.source=it;line.target=""},!busy)
                    val unit=items.firstOrNull {it.getString("id")==line.source}?.getString("unit")
                    CatalogChoice(CatalogField("Article destination correspondant",choices=targets.filter {unit==null || it.getString("base_unit")==unit}.map {it.getString("product") to it.getString("name")+" · "+it.getString("attributes")}),line.target,{line.target=it},!busy)
                    FormSubsection("Transfert de stock","Quantité et ventilation",2)
                    OpalineField(line.quantity,{if(!busy)line.quantity=it},"Quantité · ${unit.orEmpty()}")
                    OpalineField(line.weight,{if(!busy)line.weight=it},"Poids de répartition des frais · entier positif")
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        TextButton(enabled=!busy && index>0,onClick={draft.index=index-1}){Text(androidx.compose.ui.res.stringResource(R.string.ui_9aff6c5679b2))}
                        if(index<draft.lines.lastIndex)TextButton(enabled=!busy,onClick={draft.index=index+1}){Text(androidx.compose.ui.res.stringResource(R.string.ui_faf9a798db90))}
                        else TextButton(enabled=!busy && draft.lines.size<100,onClick={draft.lines.add(TransferLineDraft());draft.index=draft.lines.lastIndex}){Text(androidx.compose.ui.res.stringResource(R.string.ui_164b99277886))}
                    }

                    OpalineHelp(text="Choisissez explicitement l’article correspondant dans le catalogue destination. L’unité doit être identique ; aucun produit ni prix n’est créé ou remplacé automatiquement. Les poids peuvent refléter valeur, masse ou une clé justifiée.")
                }
                1 -> {
                    FormSubsection("Transfert de stock","Frais du transfert",3)
                    OpalineMoneyField(draft.fees,{if(!busy)draft.fees=it},"Frais totaux du déplacement")
                    FormSubsection("Transfert de stock","Justification",4)
                    OpalineField(draft.reason,{if(!busy)draft.reason=it},"Motif et justification de la clé de frais")
                    OpalineHelp(text="Les quantités sont réservées dès la demande. Le destinataire doit accepter avant expédition. Une annulation avant départ libère la réservation, sauf stock devenu expiré, qui passe à statuer.")
                }
                2 -> {
                    JourneyCompactRow(draft.destinationLabel,"Destination · ${draft.lines.size} ligne(s) · Frais ${MoneyEntry.format(draft.fees)} ${LocaleSettingsHolder.currencySymbol}")
                    OpalineHelp(label="Vérifier les quantités et l’origine",text=draft.lines.joinToString("\n") {line->"${items.firstOrNull {it.getString("id")==line.source}?.getString("name").orEmpty()} : ${line.quantity} → ${targets.firstOrNull {it.getString("product")==line.target}?.getString("name").orEmpty()}"})
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_6fd1f2ec19a2))
                }
            }
            OpalineError(draft.error)
        }
    },confirmButton={Button(enabled=!busy,onClick={runCatching {
        when(draft.page){0->{entries();draft.page=1};1->{parseMoney(draft.fees);CatalogPolicy.label(draft.reason);draft.page=2};else->onSave(entries(),parseMoney(draft.fees),draft.reason)}
    }.onFailure {draft.error=stockError(it)}}){Text(if(draft.page<2)"Continuer" else "Confirmer la demande")}},dismissButton={Row {
        if(draft.page>0)TextButton(enabled=!busy,onClick={draft.page--}){Text(androidx.compose.ui.res.stringResource(R.string.ui_ef23a5940244))}
        TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}
    }})
}
