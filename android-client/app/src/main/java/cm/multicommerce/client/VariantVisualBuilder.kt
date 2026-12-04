package cm.multicommerce.client

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal data class VisualVariantDraft(val attributes: Map<String,String>)

private val visualAttributes=listOf("Couleur","Taille","Pointure","Matière","Capacité","Stockage","Parfum","Saveur","Modèle","Segment")
private val colorSwatches=mapOf(
    "Noir" to Color(0xff171717), "Blanc" to Color(0xfffafafa), "Rouge" to Color(0xffd32f2f),
    "Bleu" to Color(0xff1976d2), "Vert" to Color(0xff388e3c), "Jaune" to Color(0xffffd600),
    "Bordeaux" to Color(0xff800020), "Turquoise" to Color(0xff008b8b), "Orange" to Color(0xffef6c00), "Rose" to Color(0xffec407a), "Violet" to Color(0xff7b1fa2),
    "Gris" to Color(0xff757575), "Beige" to Color(0xffd7c7a3), "Marron" to Color(0xff795548)
)

private fun visualSwatch(label:String):Color? = colorSwatches[label] ?: Regex("#[0-9A-Fa-f]{6}$").find(label)?.value?.drop(1)?.toLongOrNull(16)?.let {Color((0xff000000L or it).toInt())}

@Composable private fun ChoiceTile(label:String,selected:Boolean,onClick:()->Unit,color:Color?=null,modifier:Modifier=Modifier) {
    val c=MaterialTheme.colorScheme
    Surface(
        modifier=modifier.widthIn(min=82.dp).heightIn(min=52.dp).clickable(onClick=onClick),
        shape=RoundedCornerShape(13.dp),
        color=if(selected)c.primaryContainer else c.surface,
        border=androidx.compose.foundation.BorderStroke(if(selected)2.dp else 1.dp,if(selected)c.primary else c.outlineVariant)
    ) {
        Row(Modifier.padding(horizontal=12.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            if(color!=null)Box(Modifier.size(24.dp).clip(CircleShape).background(color).border(1.dp,c.outline,CircleShape))
            Text(label,fontWeight=if(selected)FontWeight.Bold else FontWeight.Normal)
            if(selected)Text("✓",color=c.primary,fontWeight=FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun ValuesGrid(attribute:String,values:List<String>,selected:Set<String>,onToggle:(String)->Unit,onAdd:((String)->Unit)?) {
    var addOpen by remember(attribute) {mutableStateOf(false)}
    var custom by remember(attribute) {mutableStateOf("")}
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        if(onAdd!=null)Text(when(attribute){"Couleur"->"Quelles couleurs avez-vous achetées ?";"Taille"->"Quelles tailles avez-vous achetées ?";"Pointure"->"Quelles pointures avez-vous achetées ?";"Matière"->"Quelles matières avez-vous achetées ?";else->"Quelles valeurs avez-vous achetées ?"},style=MaterialTheme.typography.titleMedium)
        if(tabletWorkbenchMode()>0) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns=ViewportPolicy.metricColumns(maxWidth.value.toDouble(),androidx.compose.ui.platform.LocalDensity.current.fontScale.toDouble(),4)
                Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    values.chunked(columns).forEach { group ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            group.forEach {value -> ChoiceTile(value,value in selected,{onToggle(value)},
                                if(attribute=="Couleur")visualSwatch(value) else null,Modifier.weight(1f).fillMaxHeight())}
                            repeat(columns-group.size){Spacer(Modifier.weight(1f))}
                        }
                    }
                }
            }
            if(onAdd!=null)OutlinedButton(onClick={addOpen=true}) {Text("+ Autre valeur")}
        } else {
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            values.forEach {value -> ChoiceTile(value,value in selected,{onToggle(value)},if(attribute=="Couleur")visualSwatch(value) else null)}
            if(onAdd!=null)OutlinedButton(onClick={addOpen=true},modifier=Modifier.heightIn(min=52.dp)){Text("+ Ajouter")}
        }
        }
    }
    if(addOpen && onAdd!=null)OpalineDialog(onDismissRequest={addOpen=false},title={Text("Ajouter · $attribute")},text={
        OpalineField(custom,{custom=it},"Nouvelle valeur")
    },confirmButton={Button(enabled=runCatching {GovernancePolicy.label(custom)}.isSuccess,onClick={onAdd(GovernancePolicy.label(custom));custom="";addOpen=false}){Text("Ajouter")}},dismissButton={TextButton(onClick={addOpen=false}){Text("Annuler")}})
}

/** Constructeur visuel : les valeurs de caractéristiques restent distinctes du produit ; seules les combinaisons validées deviennent des variantes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun VisualVariantBuilder(
    existingReferenceValues: Map<String,List<String>>,
    onDismiss:()->Unit,
    busy:Boolean=false,
    error:String="",
    initial:List<Map<String,String>> = emptyList(),
    onVariants:(List<VisualVariantDraft>)->Unit
) {
    var step by remember {mutableIntStateOf(if(initial.isEmpty())0 else 2)} // 0 caractéristiques, 1 valeurs, 2 combinaisons
    val attributes=remember {mutableStateListOf<String>().apply {addAll(initial.flatMap {it.keys}.distinct())}}
    val extraValues=remember {mutableStateMapOf<String,List<String>>()}
    val picked=remember {mutableStateMapOf<String,Set<String>>().apply {attributes.forEach {attr ->put(attr,initial.mapNotNull {it[attr]}.toSet())}}}
    val combinations=remember {mutableStateListOf<Map<String,String>>().apply {addAll(initial)}}
    var activeAttribute by remember {mutableStateOf(attributes.firstOrNull())}
    var customAttributeOpen by remember {mutableStateOf(false)}
    var customAttribute by remember {mutableStateOf("")}

    fun available(attr:String):List<String> =(CatalogPresets.variantValueChoices(attr).orEmpty()+existingReferenceValues[attr].orEmpty()+extraValues[attr].orEmpty()+picked[attr].orEmpty()).distinct()
    val composition=remember {mutableStateMapOf<String,String>()}
    var editing by remember {mutableIntStateOf(-1)}
    val candidate=attributes.mapNotNull {key -> composition[key]?.takeIf {it in picked[key].orEmpty()}?.let {key to it}}.toMap()
    val key=runCatching {CatalogPolicy.variantKey(candidate)}.getOrNull()
    val duplicate=key!=null && combinations.withIndex().any {it.index!=editing && CatalogPolicy.variantKey(it.value)==key}
    val complete=attributes.isNotEmpty() && candidate.size==attributes.size && key!=null
    val valid=combinations.all {combo -> combo.keys==attributes.toSet() && combo.all {(attr,value) -> value in picked[attr].orEmpty()}}
    val combinationRows: @Composable ()->Unit = {
                    combinations.toList().forEachIndexed {index,combo ->
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            TextButton(modifier=Modifier.weight(1f),onClick={editing=index;composition.clear();composition.putAll(combo)}) {
                                Text(combo.values.joinToString(" · "))
                            }
                            TextButton(onClick={combinations.removeAt(index);editing=-1;composition.clear()}){Text("Retirer")}
                        }
                    }
    }
    val fields: @Composable (Boolean)->Unit = {split ->
            Text(when(step){0->"1 · Caractéristiques";1->"2 · Valeurs achetées";else->"3 · Combinaisons"},style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
            when(step) {
                0 -> {
                    Text("Choisissez les caractéristiques qui différencient réellement ce produit.",style=MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        (visualAttributes+existingReferenceValues.keys+attributes).distinct().forEach {attr -> ChoiceTile(attr,attr in attributes,{if(attr in attributes){attributes.remove(attr);picked.remove(attr)}else attributes.add(attr)})}
                        OutlinedButton(onClick={customAttributeOpen=true},modifier=Modifier.heightIn(min=52.dp)){Text("+ Autre")}
                    }
                }
                1 -> {
                    if(attributes.isEmpty())Text("Ajoutez au moins une caractéristique.")
                    else {
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                            attributes.forEach {attr -> FilterChip(selected=activeAttribute==attr,onClick={activeAttribute=attr},label={Text(attr)})}
                        }
                        val attr=activeAttribute?.takeIf {it in attributes} ?: attributes.first()
                        ValuesGrid(attr,available(attr),picked[attr].orEmpty(),{value ->
                            val next=picked[attr].orEmpty().toMutableSet();if(!next.add(value))next.remove(value);picked[attr]=next
                        },{value -> extraValues[attr]=extraValues[attr].orEmpty()+value;picked[attr]=picked[attr].orEmpty()+value})
                        attributes.forEach {name -> if(picked[name].orEmpty().isNotEmpty()) Text("$name · ${picked[name].orEmpty().joinToString(" · ")}",style=MaterialTheme.typography.bodySmall) }
                    }
                }
                else -> {
                    Text("Composez uniquement les variantes que vous utilisez.")
                    if(!split) combinationRows()
                    attributes.forEach {attr ->
                        Text(attr,style=MaterialTheme.typography.titleSmall)
                        ValuesGrid(attr,picked[attr].orEmpty().toList(),setOfNotNull(composition[attr]),{composition[attr]=it},null)
                    }
                    if(duplicate)OpalineError("Cette combinaison existe déjà.")
                    if(!valid)OpalineError("Modifiez ou retirez les variantes dont les valeurs ne sont plus sélectionnées.")
                    OutlinedButton(enabled=complete && !duplicate && (editing>=0 || combinations.size<100),onClick={
                        if(editing>=0)combinations[editing]=candidate else combinations.add(candidate)
                        composition.clear();editing=-1
                    }){Text(if(editing>=0)"Mettre à jour la variante" else "Ajouter la variante")}

                }
            }
            OpalineError(error)
    }
    val confirm: @Composable ()->Unit = {
        when(step) {
            0 -> Button(enabled=attributes.isNotEmpty(),onClick={step=1;activeAttribute=attributes.firstOrNull()}){Text("Continuer")}
            1 -> Button(enabled=attributes.isNotEmpty() && attributes.all {picked[it].orEmpty().isNotEmpty()},onClick={step=2}){Text("Composer")}
            else -> Button(enabled=!busy && combinations.isNotEmpty() && valid && editing<0,onClick={onVariants(combinations.map(::VisualVariantDraft))}){Text("Valider (${combinations.size})")}
        }
    }
    val dismiss: @Composable ()->Unit = {TextButton(enabled=!busy,onClick={if(step==0)onDismiss() else {step-=1}}){Text(if(step==0)"Fermer" else "Retour")}}
    if(tabletWorkbenchMode()>0) {
        TabletEditorWindow(onDismiss={if(!busy)onDismiss()},title={Text("Créer des variantes",style=MaterialTheme.typography.headlineSmall)},body={split ->
            if(split && step==2) {
                Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1.2f).fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {fields(true)}
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        Text("Combinaisons réelles (${combinations.size})",style=MaterialTheme.typography.titleLarge)
                        if(combinations.isEmpty())OpalineHelp(text="Composez une variante à gauche, puis ajoutez-la ici.")
                        combinationRows()
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {fields(false)}
            }
        },actions={dismiss();confirm()})
    } else {
        OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text("Créer des variantes")},text={
            Column(Modifier.heightIn(max=620.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {fields(false)}
        },confirmButton=confirm,dismissButton=dismiss)
    }

    if(customAttributeOpen)OpalineDialog(onDismissRequest={customAttributeOpen=false},title={Text("Nouvelle caractéristique")},text={OpalineField(customAttribute,{customAttribute=it},"Nom")},confirmButton={Button(enabled=runCatching {GovernancePolicy.label(customAttribute)}.isSuccess && !customAttribute.trim().startsWith("@"),onClick={val name=GovernancePolicy.label(customAttribute);if(name !in attributes)attributes.add(name);customAttribute="";customAttributeOpen=false}){Text("Ajouter")}},dismissButton={TextButton(onClick={customAttributeOpen=false}){Text("Annuler")}})
}
