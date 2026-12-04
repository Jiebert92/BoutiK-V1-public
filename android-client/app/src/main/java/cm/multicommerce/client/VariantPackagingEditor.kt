package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject

class SalePackagingDraft {
    var packaging by mutableStateOf("")
}
class VariantPackagingDraft {
    val purchaseParts=mutableStateListOf<PurchasePartDraft>().apply { add(PurchasePartDraft()) }
    val salePacks=mutableStateListOf<SalePackagingDraft>()
}

private fun PurchasePartDraft.validPack(existing:Set<String>) = packaging in existing || (packaging.startsWith("new:") && label.isNotBlank() && (numerator.toLongOrNull()?:0)>0 && (denominator.toLongOrNull()?:0)>0)

@Composable internal fun VariantPackagingCard(title:String,draft:VariantPackagingDraft,packs:List<JSONObject>,enabled:Boolean,onCreatePackaging:(()->Unit)?=null) {
    val existing=packs.associate {it.getString("id") to it.getString("label")}
    val local=draft.purchaseParts.filter {it.packaging.startsWith("new:") && it.label.isNotBlank()}.associate {it.packaging to it.label}
    val options=(existing+local).toList()
    fun addNew(part:PurchasePartDraft) {part.localId=newId();part.packaging="new:${part.localId}";part.label="";part.numerator="1";part.denominator="1"}
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
      Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(11.dp)) {
        Text(title,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
        Text("J’achète en",fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
        draft.purchaseParts.forEachIndexed {index,part ->
          Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
              SearchCreateChoice("Conditionnement",options,part.packaging,{part.packaging=it},enabled,{addNew(part)})
              if(part.packaging.startsWith("new:")) {
                OpalineField(part.label,{part.label=it},"Nom · ex. Ballot, Carton, Casier")
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                  Box(Modifier.weight(1f)){OpalineField(part.numerator,{part.numerator=it},"Unités de référence")}
                  Box(Modifier.weight(1f)){OpalineField(part.denominator,{part.denominator=it},"Pour conditionnements")}
                }
                Text("Exemple : 1 carton = 24 pièces → 24 / 1.",style=MaterialTheme.typography.bodySmall)
              } else existing[part.packaging]?.let { label ->
                val pack=packs.firstOrNull {it.getString("id")==part.packaging}
                if(pack!=null)Text("${pack.getLong("denominator")} $label = ${pack.getLong("numerator")} ${pack.getString("base_unit")}",style=MaterialTheme.typography.bodySmall)
              }
              OpalineField(part.quantity,{part.quantity=it},"Quantité achetée")
              if(draft.purchaseParts.size>1)TextButton(enabled=enabled,onClick={draft.purchaseParts.removeAt(index);draft.salePacks.removeAll {it.packaging==part.packaging}}){Text("Retirer ce conditionnement")}
            }
          }
        }
        OutlinedButton(enabled=enabled && draft.purchaseParts.size<20,onClick={draft.purchaseParts.add(PurchasePartDraft())},modifier=Modifier.fillMaxWidth()){Text("+ Ajouter un conditionnement d’achat")}
        HorizontalDivider()
        Text("Relations de conversion",fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
        Text("Tous les conditionnements déterministes pointent vers la même unité de référence. BOUTIK peut donc convertir Ballot → Carton → Pièce sans un second moteur.",style=MaterialTheme.typography.bodySmall)
        draft.purchaseParts.filter {it.packaging.isNotBlank()}.forEach {part ->
          val label=if(part.packaging.startsWith("new:"))part.label else existing[part.packaging].orEmpty()
          if(label.isNotBlank()) {
              val denominator=part.denominator.ifBlank { "1" }
              val numerator=part.numerator.ifBlank { "?" }
              val display=if(part.packaging.startsWith("new:")) "$denominator $label = $numerator unités de référence" else label
              Text(display,style=MaterialTheme.typography.bodySmall)
          }
        }
        HorizontalDivider()
        Text("Je vends en",fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
        Text("Sélectionnez les conditionnements disponibles à la caisse. Un format de vente doit avoir une conversion déterministe.",style=MaterialTheme.typography.bodySmall)
        val all=(existing+local).toList().distinctBy {it.first}
        if(all.isEmpty())Text("Créez d’abord un conditionnement d’achat ou de vente.",style=MaterialTheme.typography.bodySmall)
        all.forEach {opt ->
          val selected=draft.salePacks.any {it.packaging==opt.first}
          FilterChip(selected=selected,enabled=enabled,onClick={if(selected)draft.salePacks.removeAll {it.packaging==opt.first} else draft.salePacks.add(SalePackagingDraft().also {it.packaging=opt.first})},label={Text(opt.second)})
        }
        OutlinedButton(enabled=enabled,onClick={val p=PurchasePartDraft();addNew(p);p.quantity="0";draft.purchaseParts.add(p)},modifier=Modifier.fillMaxWidth()){Text("+ Créer un conditionnement")}
        val invalid=draft.purchaseParts.any {!it.validPack(existing.keys)}
        if(invalid)Text("Complétez le nom et la conversion de chaque nouveau conditionnement.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
      }
    }
}
