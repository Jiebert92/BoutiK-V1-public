package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/** Shared presentation; the repository remains the authority for conversion, tariff and permissions. */
@Composable internal fun SaleFormatCard(pack: JSONObject,refs: List<JSONObject>,busy: Boolean,canWrite: Boolean,
    onToggle: (Boolean)->Unit,onTariff: (Long?)->Unit,onEditConversion: (()->Unit)?=null,onArchive: (()->Unit)?=null) {
    val id=pack.getString("id")
    val label=pack.getString("label")
    val archived=pack.optInt("archived")==1
    val deterministic=pack.catalogText("kind")=="DETERMINISTIC"
    val active=!archived && deterministic && refs.any {it.catalogText("parent")=="@SALE_PACK" && it.catalogText("value")==id}
    val tariff=packageTariff(refs,id)
    var info by remember(id){mutableStateOf(false)}
    var editing by remember(id){mutableStateOf(false)}
    var price by remember(id){mutableStateOf("")}
    val conversion="${pack.getLong("denominator")} $label = ${pack.getLong("numerator")} ${pack.getString("base_unit")}"
    JourneyCompactRow(label,when {
        archived -> "Archivé"
        active -> tariff?.let {"Vente · ${moneyText(it)}"} ?: "Vente · Prix selon l’unité de stock"
        else -> "Non proposé à la vente"
    }) {
        JourneyInfo {info=true}
        if(canWrite && !archived && deterministic)Switch(active,onToggle,enabled=!busy,modifier=Modifier.padding(horizontal=2.dp))
        JourneyActions(enabled=!busy,onEdit=if(canWrite && active)({price=tariff?.toString().orEmpty();editing=true}) else onEditConversion,
            onRemove=onArchive,removeLabel=if(archived)"Réactiver" else "Archiver")
    }
    if(info)OpalineDialog(onDismissRequest={info=false},title={Text(label)},text={
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(conversion)
            if(!deterministic)Text("Ce format n’a pas d’équivalence fixe pour la vente.")
            if(active)Text(tariff?.let {"Tarif : ${moneyText(it)}"} ?: "Tarif calculé selon l’unité de stock")
            if(onEditConversion!=null)TextButton(enabled=!busy,onClick={info=false;onEditConversion()}) {Text("Modifier l’équivalence")}
        }
    },confirmButton={TextButton(onClick={info=false}){Text("Fermer")}})
    if(editing && canWrite && active) {
        val parsed=runCatching {parseMoney(price)}.getOrNull()
        OpalineDialog(onDismissRequest={editing=false},title={Text("Tarif · $label")},text={
            Column {
                OpalineMoneyField(price,{price=it},"Prix par conditionnement · ${LocaleSettingsHolder.currencyCode}")
                OpalineHelp(text="Laissez vide pour calculer le prix selon l’unité de stock.")
            }
        },confirmButton={Button(enabled=!busy && (price.isBlank() || (parsed ?: 0L)>0L),onClick={
            onTariff(if(price.isBlank())null else checkNotNull(parsed));editing=false
        }){Text("Enregistrer")}},dismissButton={TextButton(onClick={editing=false}){Text("Annuler")}})
    }
}
