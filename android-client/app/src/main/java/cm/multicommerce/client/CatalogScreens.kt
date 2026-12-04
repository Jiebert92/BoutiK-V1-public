package cm.multicommerce.client

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.saveable.rememberSaveable
import org.json.JSONObject
import java.time.LocalDate

fun JSONObject.catalogText(key: String): String=if(isNull(key))"" else optString(key,"")
fun JSONObject.catalogRows(key: String): List<JSONObject> = optJSONArray(key)?.let {a -> (0 until a.length()).map {a.getJSONObject(it)}} ?: emptyList()
fun catalogItemName(item: JSONObject): String {
    val attrs=JSONObject(item.catalogText("attributes").ifBlank {"{}"})
    val suffix=attrs.keys().asSequence().sorted().joinToString(" · ") {attrs.getString(it)}
    return item.catalogText("family_name")+if(suffix.isBlank())"" else " · $suffix"
}
/** VF-2 : nature de saisie d'un champ libre — DATE = calendrier + JJ-MM-AAAA (valeur ISO), MONEY = milliers groupés + devise (valeur en chiffres). PHONE (modification n° 2) = indicatif du pays en préfixe fixe, valeur = numéro complet. */
enum class FieldKind { TEXT, DATE, MONEY, PHONE }
/** VF-4 : calculateur de choix dépendants d'un champ — reçoit les valeurs courantes de l'éditeur et rend les choix à proposer, ou null quand le champ garde sa forme déclarée (texte libre ou choix fixes). */
typealias CatalogChoicesFrom=(List<String>)->List<Pair<String,String>>?
data class CatalogField(val label: String,val initial: String="",val choices: List<Pair<String,String>>?=null,val required: Boolean=false,
    /** Entrée « + Créer… » en fin de liste : onCreate reçoit le nom tapé et rend la valeur à sélectionner (R2, spec §1.1). */
    val createLabel: String?=null,val onCreate: ((String)->String)?=null,
    val kind: FieldKind=FieldKind.TEXT,val allowNegative: Boolean=false,
    /** VF-4 : choix dérivés des valeurs courantes de l'éditeur (champ dépendant, ex. valeur de variante selon l'attribut choisi). Quand le calcul rend une liste, elle remplace choices et le champ devient un sélecteur ; quand il rend null, le champ garde sa forme déclarée. */
    val choicesFrom: CatalogChoicesFrom?=null,
    /** VF-4 : indices des champs dépendants à vider quand ce champ change (ex. changer l'attribut efface la valeur déjà choisie). */
    val clearsOnChange: List<Int> = emptyList(),
    /** Modification n° 12 : bouton « + » à côté du sélecteur — il ouvre directement la création sur place (createLabel/onCreate), sans passer par la liste, partout où un choix peut manquer (unité, catégorie…). */
    val quickCreate: Boolean=false,
    /** Modification n° 13 : l'entrée de création (« + Autre frais… ») s'affiche en TÊTE de la liste au lieu de tout en bas — même comportement, seule la position change (demandé pour les types de frais). */
    val createFirst: Boolean=false,
    /** Refonte, Chantier 2 ter : le champ est le sélecteur VISUEL de miniature d'une catégorie (grille de la bibliothèque ProductThumbs) ; sa valeur est un slug, "" = automatique. */
    val thumbPicker: Boolean=false)
/** Champ d'argent partagé (VF-2) : la valeur reste la suite de chiffres, l'affichage groupe les milliers et montre la devise. */
fun moneyField(label: String,value: String="",required: Boolean=true,allowNegative: Boolean=false)=
    CatalogField(label,value,required=required,kind=FieldKind.MONEY,allowNegative=allowNegative)
/** Champ de date partagé (VF-2) : calendrier au toucher, frappe JJ-MM-AAAA, valeur ISO pour le moteur. */
fun dateField(label: String,value: String="",required: Boolean=true)=
    CatalogField(label,value,required=required,kind=FieldKind.DATE)
/** Champ téléphone partagé (modification n° 2) : indicatif du pays choisi en préfixe fixe, valeur = numéro complet. */
fun phoneField(label: String,value: String="",required: Boolean=false)=
    CatalogField(label,value,required=required,kind=FieldKind.PHONE)
class CatalogEditor(val title: String,val fields: List<CatalogField>,val help: String="",val next: ((List<String>)->Unit)?=null,val build: (List<String>)->()->Unit) {
    val values=mutableStateListOf<String>().apply {addAll(fields.map {it.initial})}
    var page by mutableIntStateOf(0)
    var error by mutableStateOf("")
    fun clear() {values.indices.forEach {values[it]=""};error=""}
}
class CatalogWorkspace {
    var directJourney by mutableStateOf<SupplyJourneyState?>(null)
    var orderJourney by mutableStateOf<SupplyJourneyState?>(null)
    var supplyKind by mutableStateOf<Boolean?>(null)
    var view by mutableStateOf<JSONObject?>(null)
    var tab by mutableIntStateOf(0)
    var query by mutableStateOf("")
    var selected by mutableStateOf<String?>(null)
    var section by mutableIntStateOf(0)
    var lotFilter by mutableStateOf("")
    var archived by mutableStateOf(false)
    /** Modification n° 11 (dessin de Steve) : catégorie choisie dans la
     * zone compacte de l'onglet Catégories — son nom s'affiche dans
     * l'entrée « Choisir une catégorie » — et ouverture des deux menus
     * (choix / gestion) de cette zone. */
    var categoryChosen by mutableStateOf<String?>(null)
    var categoryPick by mutableStateOf(false)
    var categoryManage by mutableStateOf(false)
    var form by mutableStateOf<CatalogEditor?>(null)
    var purchase by mutableStateOf<PurchaseWizard?>(null)
    /** VF-3 : assistant de commande multi-produits et commande ouverte dans l'onglet « Commandes ». */
    var orderSelected by mutableStateOf<String?>(null)
    var purchaseSelected by mutableStateOf<String?>(null)
    var purchaseQuery by mutableStateOf("")
    var message by mutableStateOf("")
    var attempted by mutableStateOf(false)
    /** Unités ajoutées par l'utilisateur (session) : les listes de base sont des constantes de l'app (spec §1.1). */
    val extraUnits=mutableStateListOf<Pair<String,String>>()
    var seedAttempted by mutableStateOf(false)
    /** Écran « Votre prix de vente » (P3) ouvert pour ce produit, et produit à repricer après un achat direct. */
    var priceTarget by mutableStateOf<PriceTarget?>(null)
    var pendingPriceSku by mutableStateOf<String?>(null)
    /** VF-5 : produit créé dans un flux (fiche, assistant, commande) dont la
     * photo sera proposée après l'enregistrement réussi, et produit dont la
     * fenêtre « ajouter une photo » est ouverte. */
    var pendingPhotoSku by mutableStateOf<String?>(null)
    var photoPromptSku by mutableStateOf<String?>(null)
    /** À appeler dans la branche « succès » des enregistrements : la photo
     * n'est proposée que si la création a vraiment eu lieu. */
    fun promotePhotoPrompt(wizard: PurchaseWizard?=null,orderCreated: String?=null) {
        val created=pendingPhotoSku ?: orderCreated ?: wizard?.createdProduct ?: wizard?.variant?.sku
        if(created!=null)photoPromptSku=created
        pendingPhotoSku=null
    }
    /** Échanges de référentiels (EXP-001) : choix du fichier, aperçu, confirmation. */
    var chooseImportKind by mutableStateOf(false)
    var importKind by mutableStateOf<ImportKind?>(null)
    var importPlan by mutableStateOf<ImportPlan?>(null)
    var importView by mutableStateOf<JSONObject?>(null)
    var importFileName by mutableStateOf("")
    var importOutcome: ImportOutcome?=null
    fun clear() {directJourney=null;orderJourney=null;supplyKind=null;form?.clear();purchase?.clear();form=null;purchase=null;orderSelected=null;view=null;selected=null;query="";purchaseSelected=null;purchaseQuery="";message="";tab=0;section=0;lotFilter="";archived=false;categoryChosen=null;categoryPick=false;categoryManage=false;attempted=false;extraUnits.clear();seedAttempted=false;priceTarget=null;pendingPriceSku=null;pendingPhotoSku=null;photoPromptSku=null;chooseImportKind=false;importKind=null;importPlan=null;importView=null;importFileName="";importOutcome=null}
}

@Composable fun CatalogChoice(field: CatalogField,value: String,onValue: (String)->Unit,enabled: Boolean=true) {
    var expanded by remember {mutableStateOf(false)}
    var search by remember {mutableStateOf("")}
    var creating by remember {mutableStateOf(false)}
    var newName by remember {mutableStateOf("")}
    var createError by remember {mutableStateOf("")}
    var createdLabel by remember {mutableStateOf<Pair<String,String>?>(null)}
    val options=field.choices ?: emptyList()
    val shown=if(field.createLabel!=null && field.onCreate!=null)
        (if(field.createFirst)listOf("__create__" to field.createLabel)+options else options+("__create__" to field.createLabel)) else options
    val canCreate=field.createLabel!=null && field.onCreate!=null
    Column {
        Text(field.label,fontSize=12.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(enabled=enabled,onClick={expanded=true;search="";creating=false;newName="";createError=""},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(horizontal=14.dp,vertical=10.dp)) {
                    val selectedLabel=options.firstOrNull {it.first==value}?.second ?: createdLabel?.takeIf {it.first==value}?.second
                    Text(selectedLabel?.takeIf {it.isNotBlank()} ?: "Choisir",modifier=Modifier.weight(1f),textAlign=TextAlign.Start)
                    Icon(Icons.Default.Search,contentDescription="Rechercher",modifier=Modifier.size(20.dp))
                }
            }
            // Modification n° 12 : le « + » à côté du champ ouvre
            // directement la création sur place (unité, catégorie,
            // fournisseur…) — le choix peut manquer, on le crée sans
            // quitter l'écran ni fouiller la liste.
            if(canCreate)OutlinedButton(enabled=enabled,onClick={expanded=true;search="";creating=true;newName="";createError=""}) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_a318c24216de),fontSize=20.sp,fontWeight=FontWeight.Bold)
            }
        }
        // La valeur choisie vit dans la pilule elle-même : aucune répétition sous le sélecteur.
        if(value.isNotBlank() && options.none {it.first==value} && createdLabel?.first!=value)
            Text("Choix à confirmer",style=MaterialTheme.typography.bodySmall)
        if(expanded)OpalineDialog(onDismissRequest={expanded=false},title={Text(field.label)},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                if(creating) {
                    OpalineField(newName,{newName=it},"Nom")
                    if(field.label.startsWith("Unité"))OpalineHelp(text="Un sac de 50 kg n'est pas une unité de base : c'est un conditionnement. Créez-le plutôt dans les conditionnements du produit.")
                    OpalineError(createError)
                } else {
                    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            OutlinedTextField(value=search,onValueChange={search=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Rechercher")},trailingIcon={Icon(Icons.Default.Search,contentDescription="Rechercher")})
                        }
                        if(canCreate)TextButton(onClick={creating=true;newName=search.trim();createError=""}) {Text("+")}
                    }
                    // Modification n° 12 : la liste des choix DÉFILE
                    // dans une zone bornée — toutes les entrées sont
                    // atteignables (avant, le bas de la liste sortait
                    // de la fenêtre : des unités ne se voyaient pas).
                    Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        val matches=shown.filter {it.second.contains(search.trim(),true)}
                        if(matches.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_6a9976705d88))
                        matches.take(150).forEach {picked ->
                            OutlinedButton(modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),onClick={
                                if(picked.first=="__create__") {creating=true;newName=""}
                                else {onValue(picked.first);expanded=false}
                            }) {Text(picked.second,modifier=Modifier.fillMaxWidth())}
                        }
                        if(matches.size>150)Text(androidx.compose.ui.res.stringResource(R.string.ui_b0726593c410))
                    }
                }
            }
        },confirmButton={
            // Modification n° 12 (point 7) : pas de création sans nom —
            // le bouton reste éteint tant que le nom tapé n'est pas un
            // libellé valable, comme la validation au clic l'exigeait.
            if(creating)Button(enabled=runCatching {CatalogPolicy.label(newName)}.isSuccess,onClick={
                runCatching {CatalogPolicy.label(newName);val created=field.onCreate!!(newName.trim());createdLabel=created to newName.trim();onValue(created);expanded=false}.onFailure {createError=catalogError(it)}
            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_9bb40e058cfa))}
            else TextButton(onClick={expanded=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}
        },dismissButton={if(creating)TextButton(onClick={creating=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_40b78d0dd318))}})
    }
}
/**
 * Refonte, Chantier 2 ter — champ « Miniature » des formulaires de
 * catégorie : la valeur est le slug choisi dans la bibliothèque
 * pré-chargée (ProductThumbs), "" = « Automatique » (la miniature suit
 * le type du niveau, ou celui de sa parente). Le choix est persisté
 * avec la catégorie par saveCategory (colonne « thumb », base v16).
 */
@Composable private fun CategoryThumbField(value: String,onValue: (String)->Unit,enabled: Boolean) {
    var pickerOpen by remember {mutableStateOf(false)}
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_e0c4e1ccf7eb),fontSize=12.sp)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            val res=ProductThumbs.resId(value)
            if(res!=null)Image(painterResource(res),null,Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
            else Image(painterResource(R.drawable.boutik_logo),null,Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
            Text(if(value.isBlank())"Automatique — celle du type de la catégorie" else ProductThumbs.label(value) ?: value,Modifier.weight(1f),fontSize=13.sp)
            OutlinedButton(enabled=enabled,onClick={pickerOpen=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3f2aaae20144))}
        }
    }
    if(pickerOpen)CategoryThumbPickerDialog(value,{picked -> onValue(picked);pickerOpen=false},{pickerOpen=false})
}

/** Grille visuelle de la bibliothèque de miniatures : on voit les
 * images, on touche celle du type — plus « Automatique » en tête. */
@Composable private fun CategoryThumbPickerDialog(current: String,onPick: (String)->Unit,onDismiss: ()->Unit) {
    OpalineDialog(onDismissRequest=onDismiss,title={Text(androidx.compose.ui.res.stringResource(R.string.ui_2f0b7227c11c))},text={
        Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_55ae56e571a9),fontSize=12.sp)
            (listOf("" to "Automatique")+ProductThumbs.entries.map {it.slug to it.label}).chunked(3).forEach {rowEntries ->
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    rowEntries.forEach {(slug,label) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(if(slug==current)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {onPick(slug)}.padding(8.dp),
                            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            val res=ProductThumbs.resId(slug)
                            if(res!=null)Image(painterResource(res),label,Modifier.size(52.dp))
                            else Image(painterResource(R.drawable.boutik_logo),label,Modifier.size(52.dp))
                            Text(label,fontSize=10.sp,maxLines=2,textAlign=TextAlign.Center)
                        }
                    }
                    repeat(3-rowEntries.size){Spacer(Modifier.weight(1f))}
                }
            }
        }
    },confirmButton={TextButton(onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})
}
@Composable private fun <T> CatalogPaged(items: List<T>,keyOf: (T)->String,label: (T)->String,thumbPath: ((T)->String?)?=null,thumbSlug: ((T)->String?)?=null,onSelect: (T)->Unit) {
    // VF-4: continuous scrolling replaces the 5-by-5 pagination — every host
    // screen already owns a scrolling column (page scroll or screen pane), so
    // rendering the whole list in the flow gives one continuous scroll with
    // no nested container. The element count stays visible, as the pager
    // counter did.
    // VF-5: [thumbPath] affiche la vignette photo de l'élément quand elle
    // existe (catalogue d'articles) ; absent ou fichier manquant = ligne
    // texte habituelle.
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        if(items.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_1cbea4fa8ba9),fontSize=13.sp)
        else {
            // Charte M5 : le pluriel s'accorde au nombre réel, jamais « (s) ».
            Text(if(items.size==1)"1 élément" else "${items.size} éléments",fontSize=12.sp)
            items.forEach {item -> key(keyOf(item)) {
                val copy=label(item)
                val thumb=thumbPath?.invoke(item)?.let {rememberPhotoBitmap(it)}
                val thumbRes=if(thumb==null)ProductThumbs.resId(thumbSlug?.invoke(item)) else null
                JourneyCompactRow(copy.substringBefore('\n'),copy.substringAfter('\n',""),onOpen={onSelect(item)},thumbnail={
                    if(thumb!=null)Image(thumb.asImageBitmap(),null,Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                    else if(thumbRes!=null)Image(painterResource(thumbRes),null,Modifier.size(32.dp))
                }) {JourneyInfo {onSelect(item)}}
            }}
        }
    }
}
/**
 * Modification n° 12 (point 5) — nom d'affichage d'un lot : la
 * référence générée par le système (LOT-…, VF-8) d'abord, puis
 * l'ancien nom tapé quand il existe — un lot qui a déjà un nom le
 * garde à l'affichage ; pour les nouveaux lots, personne ne tape de
 * nom et la référence suffit. « Lot sans nom » seulement si le lot
 * n'a ni l'un ni l'autre (très anciens lots).
 */
fun lotDisplayName(lot: JSONObject): String {
    val parts=listOf(lot.catalogText("reference"),lot.catalogText("label")).filter {it.isNotBlank()}.distinct()
    return parts.joinToString(" · ").ifBlank {"Lot sans nom"}
}

/**
 * Modification n° 11 : ordre d'arbre des catégories pour les menus de
 * l'onglet Catégories — chaque parente suivie de ses sous-catégories,
 * avec la profondeur, qui se lit en indentation dans le menu. Une
 * catégorie dont la parente est absente de la liste fournie (filtrée
 * par la recherche ou masquée avec les archives) devient une racine :
 * aucune catégorie visible ne se perd. Le garde `visited` rend la
 * fonction totale même face à un cycle résiduel (le dépôt les refuse,
 * CATEGORY_CYCLE, mais le menu ne doit jamais boucler).
 */
private fun orderedCategoryRows(list: List<JSONObject>): List<Pair<JSONObject,Int>> {
    val byId=list.associateBy {it.getString("id")}
    val children=list.groupBy {it.catalogText("parent")}
    val out=mutableListOf<Pair<JSONObject,Int>>()
    val visited=mutableSetOf<String>()
    fun walk(cat: JSONObject,depth: Int) {
        if(!visited.add(cat.getString("id")))return
        out+=cat to depth
        if(depth<6)children[cat.getString("id")].orEmpty().forEach {walk(it,depth+1)}
    }
    list.filter {val p=it.catalogText("parent");p.isBlank() || p !in byId}.forEach {walk(it,0)}
    // Toute catégorie non atteinte depuis une racine (cycle détaché)
    // reste visible, présentée en racine.
    list.forEach {walk(it,0)}
    return out
}

@Composable private fun CatalogEditorField(editor: CatalogEditor,index: Int,busy: Boolean) {
    val field=editor.fields[index]
    fun setValue(value: String) {
        editor.values[index]=value
        if(editor.fields[index].label=="Pays du client") {
            val next=CountryPresets.countries.firstOrNull {it.name==value || it.iso==value}
            val currencyIndex=editor.fields.indexOfFirst {it.label=="Monnaie de travail"}
            if(next!=null && currencyIndex>=0)editor.values[currencyIndex]=next.currencyCode
        }
        field.clearsOnChange.forEach {other -> if(other!=index && other in editor.values.indices)editor.values[other]=""}
    }
    // VF-4: a dependent field derives its choices from the editor's current
    // values (e.g. the variant value follows the chosen attribute). With a
    // derived list the field becomes a selector; without one it keeps its
    // declared shape.
    val effective=field.choicesFrom?.invoke(editor.values.toList())?.let {derived -> field.copy(choices=derived)} ?: field
    when {
        field.thumbPicker -> CategoryThumbField(editor.values[index],{setValue(it)},!busy)
        effective.choices!=null -> CatalogChoice(effective,editor.values[index],{setValue(it)},!busy)
        field.kind==FieldKind.DATE -> OpalineDateField(editor.values[index],{if(!busy)setValue(it)},field.label)
        field.kind==FieldKind.MONEY -> OpalineMoneyField(editor.values[index],{if(!busy)setValue(it)},field.label,allowNegative=field.allowNegative)
        field.kind==FieldKind.PHONE -> OpalinePhoneField(editor.values[index],{if(!busy)setValue(it)},field.label)
        else -> OpalineField(editor.values[index],{if(!busy)setValue(it)},field.label)
    }
}

@Composable internal fun CatalogEditorDialog(editor: CatalogEditor,busy: Boolean,onDismiss: ()->Unit,onSave: (()->Unit)->Unit) {
    // T11: on phone the editor keeps its guided pages of three fields;
    // on tablet every field is deployed at once in the wide window —
    // two columns when the window is wide — with a single save that
    // validates the whole form (same required-field rule, applied to
    // all fields instead of the visible page only).
    val deployed=opalineFormLayout(LocalOpalineWindowWidth.current.value.toInt())==OpalineFormLayout.DEPLOYED
    val pages=((editor.fields.size+2)/3).coerceAtLeast(1)
    // Modification n° 12 (point 7) : « Continuer » / « Enregistrer »
    // reste éteint tant qu'un champ obligatoire de l'étape affichée
    // (ou du formulaire entier en présentation déployée) n'est pas
    // rempli — avec exactement la règle que la validation au clic
    // appliquait (CatalogPolicy.label), donc le bouton s'allume au
    // moment précis où le clic aurait été accepté.
    val requiredOk=(if(deployed)editor.fields.indices else editor.fields.indices.drop(editor.page*3).take(3))
        .all {i -> !editor.fields[i].required || runCatching {CatalogPolicy.label(editor.values[i])}.isSuccess}
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(editor.title)},text={
        Column(Modifier.heightIn(max=if(deployed)560.dp else 420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(!deployed && pages>1)Text("Étape ${editor.page+1} sur $pages",style=MaterialTheme.typography.labelLarge)
            val visible=if(deployed)editor.fields.indices.toList() else editor.fields.indices.drop(editor.page*3).take(3)
            StructuredFields(editor.title,editor.fields.map {it.label},visible) {i ->CatalogEditorField(editor,i,busy)}
            if(editor.help.isNotBlank())OpalineHelp(text=editor.help)
            OpalineError(editor.error)
        }
    },confirmButton={Button(enabled=!busy && requiredOk,onClick={
        runCatching {
            if(deployed) {
                editor.fields.indices.forEach {i ->if(editor.fields[i].required)CatalogPolicy.label(editor.values[i])}
                val values=editor.values.toList()
                if(editor.next!=null) {editor.next.invoke(values);onDismiss()} else onSave(editor.build(values))
            } else {
                editor.fields.indices.drop(editor.page*3).take(3).forEach {i ->if(editor.fields[i].required)CatalogPolicy.label(editor.values[i])}
                if(editor.page+1<pages)editor.page++ else {
                    val values=editor.values.toList()
                    if(editor.next!=null) {editor.next.invoke(values);onDismiss()} else onSave(editor.build(values))
                }
            }
        }.onFailure {editor.error=catalogError(it)}
    }){Text(if(!deployed && editor.page+1<pages)"Continuer" else "Enregistrer")}},dismissButton={
        Row {
            if(!deployed && editor.page>0)TextButton(enabled=!busy,onClick={editor.page--}){Text(androidx.compose.ui.res.stringResource(R.string.ui_ef23a5940244))}
            TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}
        }
    },wide=true)
}
fun catalogError(error: Throwable): String=when {
    error.message=="CAPITAL_INSUFFICIENT" -> fundingError(error)
    error.message=="ORDER_PREVIEW_STALE" -> "La commande a changé. Actualisez-la avant de confirmer l’annulation."
    error.message=="CATALOG_VARIANT_EXISTS" -> "Une de ces variantes existe déjà. Retirez le doublon, puis réessayez."
    error.message=="CATALOG_PRODUCT_EXISTS" -> "Ce produit existe déjà. Recherchez-le et enrichissez sa fiche au lieu de le recréer."
    error.message?.contains("UNIQUE")==true -> "Cet élément existe déjà. Ouvrez-le pour l’enrichir."
    error.message=="CONVERSION_VERIFICATION_REQUIRED" -> "Cette équivalence est estimée. Enregistrez d’abord le rendement réellement observé dans le conditionnement."
    error.message=="CONVERSION_PRECISION_REQUIRED" -> "Cette conversion dépasse la précision du stock. Choisissez une unité de base plus petite. Aucun arrondi n’a été appliqué."
    error.message=="CATEGORY_CYCLE" -> "Une catégorie ne peut pas être son propre parent, même indirectement."
    error.message=="LOT_MODE_CONFLICT" -> "Ce lot utilise un autre parcours. Choisissez un lot du même type ou créez-en un nouveau."
    error.message=="RECEIPT_PARTITION_INVALID" -> "Le reçu doit être égal à accepté + refusé + à décider."
    error.message=="RECEIPT_REASON_REQUIRED" -> "Indiquez pourquoi une partie est refusée ou mise de côté."
    error.message=="OVER_RECEIPT" || error.message=="RECEIPT_EXCEEDS_ORDER" -> "La réception dépasse la quantité commandée restante."
    error.message=="EXPIRED_NOT_SELLABLE" -> "Un article expiré ne peut pas rejoindre le stock vendable. Placez-le à décider ou refusez-le."
    error.message=="CATALOG_ARCHIVED" -> "Cet élément est archivé. Réactivez-le avant un nouvel achat."
    error.message=="SUPPLIER_LEAD_DAYS_INVALID" -> "Le délai habituel doit être un nombre de jours entre 0 et 3650."
    error.message=="SUPPLIER_KIND_INVALID" || error.message=="SUPPLIER_CURRENCY_INVALID" -> "Choisissez le type de fournisseur et sa devise dans les listes proposées."
    error.message=="ORDER_UNKNOWN" -> "Commande introuvable. Actualisez l'affichage."
    error.message=="ORDER_TRANSITION_INVALID" -> "Ce changement d'état n'est pas possible depuis l'état actuel de la commande."
    error.message=="ORDER_HAS_RECEIPTS" -> "Une réception a déjà eu lieu : annulez plutôt le reste non reçu."
    error.message=="ORDER_NOT_FULLY_RECEIVED" -> "La commande ne se clôture que lorsque tout est reçu — ou annulez le reste non reçu."
    error.message=="ORDER_PENDING_DECISION" -> "Des quantités sont encore « à décider » : décidez-les avant de clôturer la commande."
    error.message=="ORDER_NOTHING_RECEIVED" -> "Rien n'a encore été reçu : utilisez plutôt « Annuler la commande »."
    error.message=="ORDER_NOTHING_REMAINS" -> "Tout est déjà reçu : il ne reste rien à annuler."
    error.message=="ORDER_NOT_ACTIVE" -> "Cette commande est terminée : elle ne change plus."
    error.message=="ORDER_SUPPLIER_MISMATCH" -> "Cette commande appartient à un autre fournisseur."
    error.message=="ORDER_ADVANCE_KIND_INVALID" -> "Un acompte rattaché à une commande est un paiement sortant."
    error.message=="ORDER_DISPUTE_UNCHANGED" -> "Le signalement de litige est déjà dans cet état."
    error.message=="ORDER_LINES_INVALID" || error.message=="ORDER_LINE_DUPLICATE" || error.message=="ORDER_LOT_DUPLICATE" -> "La commande doit contenir entre 1 et 50 produits différents."
    error.message=="PERMISSION_DENIED" -> "Votre profil n’autorise pas cette action."
    error.message?.startsWith("SESSION_")==true -> "Session verrouillée. Reconnectez-vous."
    else -> "Vérifiez les champs et les équivalences. Rien n’a été enregistré si l’opération a échoué."
}

/**
 * Refonte, Chantier 2 bis (Charte §4 ter) — LA fiche produit en lecture,
 * partagée par ses deux portes : l'onglet Articles du Catalogue et la
 * vente (toucher le corps d'une tuile). Un seul composant, jamais forké :
 * les portes préparent les mêmes données d'affichage et la fiche les
 * rend dans les trois zones du Chantier 5 (« Ce que c'est », « Comment
 * ça se vend », « Où ça se range »), plus les variantes, les
 * conditionnements et — seulement sous le droit qui les porte — les
 * coûts du dernier achat. L'ÉDITION (photos, prix, identité, archivages)
 * reste la porte du Catalogue ; depuis la vente, la fiche est en lecture
 * seule, avec la quantité et l'ajout au panier autour d'elle.
 *
 * Discipline des droits, champ par champ : nom, identité (marque,
 * modèle, segment), photos, autres noms, prix de vente, stock
 * disponible, variantes (couleurs, tailles…), conditionnements et
 * catégorie sont les informations du produit — visibles par tout profil
 * qui peut vendre ou lire le stock. Les COÛTS (prix d'achat, montant et
 * frais du dernier achat) n'entrent dans la fiche que si [canSeeCosts]
 * est vrai (droit `cost.read`) ET que la porte les a préparés — voir
 * [productSheetCostLines]. Le texte du bouton « Partager » est construit
 * par [productSheetShareText], qui ne reçoit AUCUNE donnée de coût :
 * le partage ne peut donc jamais emporter un prix d'achat, quel que
 * soit le rôle connecté.
 */
data class ProductSheetVariant(val name: String,val price: Long,val available: Long?,val current: Boolean)

/** Texte partagé de la fiche : nom, marque, segment, prix de vente,
 * disponibilité, variantes, catégorie — les informations publiques du
 * produit, et rien d'autre (aucun paramètre de coût n'existe ici). */
fun productSheetShareText(name: String,price: Long,unit: String,available: Long?,variants: List<ProductSheetVariant>,categoryName: String?,brand: String="",segment: String=""): String = buildList {
    add(name)
    if(brand.isNotBlank())add("Marque : $brand")
    if(segment.isNotBlank())add("Segment : $segment")
    add(if(price==0L)"Prix de vente : à fixer" else "Prix de vente : ${moneyText(price)} / $unit")
    if(available!=null)add("Stock disponible : ${qtyText(available)} $unit")
    if(variants.size>1)add("Variantes : "+variants.joinToString(" · ") {it.name})
    if(!categoryName.isNullOrBlank())add("Catégorie : $categoryName")
}.joinToString("\n")

/**
 * Refonte, Chantier 2 ter — les données d'affichage de LA fiche,
 * préparées UNE fois, de la même façon pour toutes ses portes
 * (Catalogue, vente, stock) : la fiche ne peut pas dériver d'une porte
 * à l'autre. Tout ce qui a été SAISI sur le produit y figure : nom et
 * attributs de la variante touchée, marque, modèle, segment (la cible :
 * Homme, Femme, Enfant…), photos, autres noms, prix de vente, stock
 * disponible, variantes (tailles, couleurs…) avec leur prix et leur
 * stock, conditionnements avec leur équivalence et sa nature, chemin
 * complet de la catégorie, unité de base, état archivé — et la
 * miniature du niveau le plus fin pour la chaîne de repli des images.
 * Les COÛTS restent préparés à part, sous cost.read seulement
 * ([productSheetCostLines]).
 */
data class ProductSheetData(val name: String,val brand: String,val model: String,val segment: String,
    val photoPaths: List<String>,val price: Long,val unit: String,val categoryName: String?,
    val thumbSlug: String?,val aliases: List<String>,val variants: List<ProductSheetVariant>,
    val available: Long?,val packagingLines: List<String>,val archived: Boolean)

fun prepareProductSheet(view: JSONObject,item: JSONObject,availableByProduct: Map<String,Long>,
    unitLabel: (String)->String,priceOverride: Long?=null): ProductSheetData {
    val sku=item.getString("product")
    val families=view.catalogRows("families");val categories=view.catalogRows("categories")
    val family=families.firstOrNull {it.getString("id")==item.getString("family")}
    val categoryId=family?.catalogText("category")?.ifBlank {null}
    val packagingLines=view.catalogRows("packaging").filter {it.getString("product")==sku && it.optInt("archived")==0}.map {p ->
        val n=p.getLong("numerator");val d=p.getLong("denominator")
        val kindSuffix=when(p.catalogText("kind")) {"ESTIMATED" -> " · équivalence à vérifier";"OBSERVED" -> " · équivalence mesurée sur place";else -> ""}
        "${p.getString("label")} · $n ${p.getString("base_unit")}"+(if(d>1)" pour $d" else "")+kindSuffix
    }
    return ProductSheetData(
        name=catalogItemName(item),
        brand=family?.catalogText("brand").orEmpty(),
        model=family?.catalogText("model").orEmpty(),
        segment=family?.catalogText("segment").orEmpty(),
        photoPaths=view.catalogRows("attachments").filter {it.getString("entity")=="PRODUCT" && it.getString("entity_id")==sku}.map {it.getString("path")},
        price=priceOverride ?: item.getLong("effective_price"),
        unit=unitLabel(item.getString("base_unit")),
        categoryName=CategoryThumbs.path(categories,categoryId),
        thumbSlug=CategoryThumbs.resolve(categories,categoryId),
        aliases=view.catalogRows("aliases").filter {it.getString("product")==sku}.map {it.getString("label")},
        variants=view.catalogRows("items").filter {it.getString("family")==item.getString("family") && it.optInt("archived")==0 && it.optInt("family_archived")==0}
            .map {row -> ProductSheetVariant(catalogItemName(row),row.getLong("effective_price"),availableByProduct[row.getString("product")],row.getString("product")==sku)},
        available=availableByProduct[sku],
        packagingLines=packagingLines,
        archived=item.optInt("archived")==1 || item.optInt("family_archived")==1 || family?.optInt("archived")==1)
}

/**
 * Lignes de coût du dernier achat d'un produit (mêmes sélection et
 * champs que l'écran « Votre prix de vente » : le dernier
 * approvisionnement dont le montant d'achat est connu, valeurs
 * enregistrées telles quelles — aucun calcul refait ici).
 * À n'appeler QUE si le droit `cost.read` est présent dans la session :
 * la vue catalogue ne contient d'ailleurs les approvisionnements que
 * pour les profils d'achat/réception (garde du moteur), et cette
 * fonction n'est invoquée par les deux portes que sous `cost.read`.
 */
fun productSheetCostLines(view: JSONObject,sku: String): List<Pair<String,String>> {
    val last=view.catalogRows("supplies").firstOrNull {it.getString("product")==sku && it.catalogText("purchase_amount").isNotBlank()} ?: return emptyList()
    val out=mutableListOf<Pair<String,String>>()
    last.catalogText("unit_purchase_price").toLongOrNull()?.let {out+="Prix d'achat (par unité de base)" to moneyText(it)}
    last.catalogText("purchase_amount").toLongOrNull()?.let {out+="Montant du dernier achat" to moneyText(it)}
    last.optLong("fees",0L).takeIf {it>0}?.let {out+="Frais du dernier achat" to moneyText(it)}
    return out
}

@Composable fun ProductSheetContent(name: String,brand: String,model: String,segment: String,photoPaths: List<String>,price: Long,unit: String,
    categoryName: String?,thumbSlug: String?,aliases: List<String>,variants: List<ProductSheetVariant>,available: Long?,
    packagingLines: List<String>,archived: Boolean,costLines: List<Pair<String,String>>,canSeeCosts: Boolean) {
    val context=LocalContext.current
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        // Zone 1 — « Ce que c'est » : identité et photos du produit.
        // Chantier 2 ter : marque, modèle et segment (la cible) sont des
        // faits NOMMÉS, plus une ligne d'identité fondue ; et l'image
        // suit la chaîne de repli — vraie photo, sinon miniature du
        // type (niveau le plus fin), jamais un emplacement blanc.
        OpalineCard(Modifier.fillMaxWidth()) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_fccd9b2676b7),fontSize=15.sp,fontWeight=FontWeight.SemiBold)
            val mainPhoto=rememberPhotoBitmap(photoPaths.firstOrNull())
            val thumbRes=if(mainPhoto==null)ProductThumbs.resId(thumbSlug) else null
            if(mainPhoto!=null)Image(mainPhoto.asImageBitmap(),name,Modifier.fillMaxWidth().heightIn(max=220.dp).clip(RoundedCornerShape(14.dp)),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
            else if(thumbRes!=null)Image(painterResource(thumbRes),name,Modifier.fillMaxWidth().heightIn(max=220.dp).clip(RoundedCornerShape(14.dp)),contentScale=androidx.compose.ui.layout.ContentScale.Fit)
            if(photoPaths.size>1)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                photoPaths.drop(1).take(4).forEach {path -> key(path) {
                    val thumb=rememberPhotoBitmap(path)
                    if(thumb!=null)Image(thumb.asImageBitmap(),name,Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                }}
            }
            if(brand.isNotBlank())OpalineFact("Marque",brand)
            if(model.isNotBlank())OpalineFact("Modèle",model)
            if(segment.isNotBlank())OpalineFact("Segment",segment)
            if(aliases.isNotEmpty())OpalineFact("Autres noms",aliases.joinToString(", "))
            if(archived)Text(androidx.compose.ui.res.stringResource(R.string.ui_456ba4aaaad6),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Zone 2 — « Comment ça se vend » : prix, stock vendable,
        // variantes (couleurs, tailles…) et conditionnements.
        OpalineCard(Modifier.fillMaxWidth()) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_2eb4490f83d4),fontSize=15.sp,fontWeight=FontWeight.SemiBold)
            OpalineFact("Prix de vente",if(price==0L)"À fixer" else "${moneyText(price)} / $unit")
            if(available!=null)OpalineFact("Stock disponible","${qtyText(available)} $unit")
            if(variants.size>1) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_64774cce5542),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                variants.forEach {variant ->
                    Column {
                        Text(variant.name+if(variant.current)" · cette variante" else "",fontSize=13.sp,fontWeight=if(variant.current)FontWeight.SemiBold else FontWeight.Normal)
                        Text(listOf(if(variant.price==0L)"prix à fixer" else "${moneyText(variant.price)} / $unit",
                            variant.available?.let {"${qtyText(it)} $unit en stock"} ?: "").filter {it.isNotBlank()}.joinToString(" · "),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if(packagingLines.isNotEmpty()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_8731c83c9adf),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                packagingLines.forEach {line -> Text(line,fontSize=13.sp)}
            }
        }
        // Zone 3 — « Où ça se range » : classement et unité de comptage.
        OpalineCard(Modifier.fillMaxWidth()) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_077a884497e5),fontSize=15.sp,fontWeight=FontWeight.SemiBold)
            if(categoryName!=null)OpalineFact("Catégorie",categoryName)
            OpalineFact("Unité de base",unit)
        }
        // Coûts : rendus seulement si la porte les a préparés ET que le
        // droit cost.read est présent — les deux conditions, toujours.
        if(canSeeCosts && costLines.isNotEmpty()) {
            OpalineCard(Modifier.fillMaxWidth()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_fef5dd6733bf),fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                costLines.forEach {(label,value) -> OpalineFact(label,value)}
            }
        }
        // Partage direct de la fiche (Charte §4 ter) : le texte ne
        // contient que les informations publiques ci-dessus.
        OutlinedButton(onClick={
            val intent=Intent(Intent.ACTION_SEND).apply {type="text/plain";putExtra(Intent.EXTRA_SUBJECT,name);putExtra(Intent.EXTRA_TEXT,productSheetShareText(name,price,unit,available,variants,categoryName,brand,segment))}
            context.startActivity(Intent.createChooser(intent,"Partager la fiche"))
        },modifier=Modifier.fillMaxWidth()){Text(androidx.compose.ui.res.stringResource(R.string.ui_4c396d6eb94f))}
    }
}

@Composable fun CatalogScreen(commerce: CommerceViewModel,sector: Int=0) {
    val ui=commerce.workspace.catalog
    var productCreationOpen by remember {mutableStateOf(false)}
    var packEditor by remember {mutableStateOf<Pair<JSONObject,JSONObject?>?>(null)}
    var packError by remember {mutableStateOf("")}
    val repository=commerce.repository
    val busy=commerce.state.busy
    val exportContext=LocalContext.current
    val canWrite="catalog.write" in repository.actor.permissions
    val canBuy="buy.write" in repository.actor.permissions
    val canReceive="receive.validate" in repository.actor.permissions
    fun checkPendingPrice() {
        val sku=ui.pendingPriceSku ?: return
        val item=(ui.view ?: JSONObject()).catalogRows("items").firstOrNull {it.getString("product")==sku}
        ui.pendingPriceSku=null
        if(item!=null && item.getLong("effective_price")==0L)ui.priceTarget=PriceTarget(sku,item.getString("family"),item.getString("family_name"))
    }
    fun refresh(then: (()->Unit)?=null) {
        ui.attempted=true
        if(!commerce.state.busy)commerce.read(CommerceQuery.Catalog,{v ->
            ui.view=v
            // Amorçage des catégories du métier (spec §1.4) : un établissement
            // sans aucune catégorie reçoit le jeu de son métier, une seule fois.
            if(canWrite && !ui.seedAttempted && v.catalogRows("categories").isEmpty()) {
                ui.seedAttempted=true
                commerce.execute(seedCategoryWork(repository,sector)) {seeded -> if(seeded.commandSucceeded)refresh(then) else then?.invoke()}
            } else then?.invoke()
        },{ui.message=catalogError(it)})
    }
    /** Commande d'arrière-plan (création depuis un sélecteur ou l'assistant) : le formulaire en cours reste ouvert. */
    fun background(work: ()->Unit) {
        if(commerce.state.busy)return
        commerce.execute(work) {result ->
            if(result.commandSucceeded)refresh() else ui.message=catalogError(result.commandError ?: IllegalStateException("CATALOG_FAILED"))
        }
    }
    fun submit(work: ()->Unit) {
        if(commerce.state.busy)return
        ui.message=""
        commerce.execute(work) {result ->
            if(result.commandSucceeded) {
                val wizard=ui.purchase
                if(wizard?.mode=="DIRECT")ui.pendingPriceSku=wizard.product.ifBlank {null}
                val savedFees=wizard?.fees?.filter {it.type.isNotBlank() && it.amount.isNotBlank()}?.map {it.type to it.amount}.orEmpty()
                val savedSupply=wizard?.supply
                // Modification n° 12 : la facture fournisseur filmée ou
                // importée pendant l'assistant est capturée AVANT la
                // remise à zéro du brouillon ; elle sera jointe à la
                // ligne d'achat fraîchement créée, juste après.
                val savedInvoicePhoto=wizard?.pendingInvoicePath
                val savedInvoiceId=wizard?.pendingInvoiceId
                ui.form?.clear();ui.form=null;ui.purchase?.clear();ui.purchase=null
                ui.promotePhotoPrompt(wizard)
                ui.message=if(result.refreshError==null)"Enregistré." else "Enregistré. L’affichage doit être actualisé ; ne répétez pas l’opération."
                refresh {
                  val feesThenPrice: ()->Unit = {
                    // Frais saisis pendant l'achat (spec §4.1 porte 1) : créés puis
                    // rattachés à la ligne, après l'achat, sans masquer son succès.
                    if(savedFees.isNotEmpty() && savedSupply!=null && "cost.write" in repository.actor.permissions && !commerce.state.busy) {
                        commerce.execute({
                            savedFees.forEachIndexed {i,(type,amountText) ->
                                val sid=newId()
                                repository.addCostSource(newId(),sid,"ACHAT-$savedSupply-$i","DIRECT",type,parseMoney(amountText),todayIso(),todayIso(),null,"Frais saisi pendant l'achat")
                                repository.allocateDirectCost(newId(),newId(),sid,"DIRECT","XAF",mapOf(savedSupply to "1"),"Frais de la ligne d'achat")
                            }
                        }) {feeOutcome ->
                            if(!feeOutcome.commandSucceeded)ui.message="Achat enregistré. Un frais n'a pas été compté : saisissez-le dans « Coûts & prix »."
                            checkPendingPrice()
                        }
                    } else checkPendingPrice()
                  }
                  // La facture en attente est jointe d'abord (son propre
                  // geste), puis les frais et le prix enchaînent comme
                  // avant. Un échec de la photo ne masque jamais le
                  // succès de l'achat : un message dit où la rajouter.
                  if(savedInvoicePhoto!=null && savedSupply!=null && !commerce.state.busy) {
                    commerce.execute({attachPendingDocument(exportContext,repository,savedInvoicePhoto,savedInvoiceId ?: newId(),"SUPPLY",savedSupply,"Facture fournisseur")}) {attachOutcome ->
                        if(!attachOutcome.commandSucceeded)ui.message="Enregistré. La photo de la facture n'a pas été jointe : ajoutez-la depuis la fiche de l'achat, section « Documents de cet achat »."
                        feesThenPrice()
                    }
                  } else feesThenPrice()
                }
            } else {
                val error=catalogError(result.commandError ?: IllegalStateException("CATALOG_FAILED"))
                ui.message=error;ui.form?.error=error;ui.purchase?.error=error
            }
        }
    }
    LaunchedEffect(busy) {if(ui.view==null && !ui.attempted && !busy)refresh()}
    val view=ui.view ?: JSONObject()
    val categories=view.catalogRows("categories");val families=view.catalogRows("families")
    if(productCreationOpen)ProductQuickJourney(commerce,categories,sector,{productCreationOpen=false},existingUnits=view.catalogRows("customUnits").map {it.getString("code") to it.getString("label")}) {skus ->
        productCreationOpen=false;refresh {ui.selected=skus.first();ui.photoPromptSku=skus.first()}
    }
    val items=view.catalogRows("items");val packaging=view.catalogRows("packaging")
    val categoryOptions=listOf("" to "Sans catégorie")+categories.filter {it.optInt("archived")==0}.map {it.getString("id") to it.getString("name")}
    // Modification n° 12 : les unités proposées = préréglages de l'app
    // + unités créées et PERSISTÉES pour cette boutique (vue
    // « customUnits ») + unités de la session en cours (ajout optimiste,
    // en attendant le rafraîchissement qui les lira en base).
    val customUnits=view.catalogRows("customUnits").map {it.getString("code") to it.getString("label")}
    val unitOptions=(CatalogPresets.units+customUnits+ui.extraUnits).distinctBy {it.first}
    /** Ajout d'une unité sur place : visible tout de suite (session) et
     * enregistrée pour les sessions suivantes quand le profil a le
     * droit d'écriture au catalogue — même patron que les catégories. */
    fun addUnit(pair: Pair<String,String>) {
        if(unitOptions.none {it.first==pair.first})ui.extraUnits.add(pair)
        if(canWrite && customUnits.none {it.first==pair.first} && CatalogPresets.units.none {it.first==pair.first})
            background {repository.saveCustomUnit(newId(),pair.first,pair.second)}
    }
    fun archive(kind: String,id: String,old: Boolean) {
        val op=newId()
        ui.form=CatalogEditor(if(old)"Restaurer" else "Supprimer / archiver",listOf(CatalogField("Motif",required=true)),"BOUTIK conserve l’historique. Un élément déjà utilisé est archivé plutôt qu’effacé définitivement, puis reste traçable dans Paramètres > Éléments supprimés.") {v -> {repository.archiveCatalog(op,kind,id,!old,v[0]);Unit}}
    }
    fun familyForm(f: JSONObject?=null) {
        val op=newId();val id=f?.getString("id") ?: newId();val sku=newId()
        ui.form=CatalogEditor(if(f==null)"Nouveau produit" else "Modifier le produit",listOf(
            CatalogField("Nom",f?.catalogText("name").orEmpty(),required=true),
            CatalogField("Catégorie",f?.catalogText("category").orEmpty(),categoryOptions,createLabel="+ Créer une catégorie…",quickCreate=true,onCreate={name ->
                val cid=newId();background {repository.saveCategory(newId(),cid,name,null,"Création depuis la fiche produit")};cid}),
            CatalogField("Marque · facultatif",f?.catalogText("brand").orEmpty()),
            CatalogField("Modèle · facultatif",f?.catalogText("model").orEmpty()),
            CatalogField("Segment · facultatif",f?.catalogText("segment").orEmpty(),listOf("" to "Sans segment")+CatalogPresets.segments.map {it to it})
        ),"Le produit décrit l'article commercial. Les variantes et conditionnements se règlent ensuite. L'unité technique de stock est déduite du moteur de conditionnement ; elle n'est plus demandée dans ce formulaire.") {v ->
            val category=v[1].ifBlank {null}
            // La base technique reste « pièce » à la création jusqu'au moteur de conversion du bloc 3 ; elle n'est plus exposée comme choix métier prématuré.
            val baseUnit=f?.catalogText("base_unit") ?: "pièce"
            if(f==null)ui.pendingPhotoSku=sku
            if(f==null)({repository.createFamily(op,id,sku,v[0],baseUnit,0,category,v[2].ifBlank {null},v[3].ifBlank {null},v[4].ifBlank {null});Unit})
            else ({repository.editFamily(op,id,v[0],f.getLong("default_price"),category,v[2].ifBlank {null},v[3].ifBlank {null},"Modification de la fiche produit",v[4].ifBlank {null});Unit})
        }
    }
    fun packagingForm(item:JSONObject,p:JSONObject?=null) {packError="";packEditor=item to p}
    fun packagingPresetPicker(item:JSONObject) = packagingForm(item)
    packEditor?.let {(item,pack) ->
        val sku=item.getString("product")
        val id=pack?.getString("id") ?: remember(sku) {newId()}
        val operation=remember(id) {newId()}
        NewPackagingDialog(busy,{packEditor=null},baseUnit=item.catalogText("base_unit"),
            extraFormats=view.catalogRows("referenceChoices").filter {it.getString("kind")=="FORMAT"}.map {it.getString("value")},
            initial=pack,errorMessage=packError,onCreate={label,num,den,kind ->
                commerce.execute({repository.savePackaging(operation,id,sku,label,pack?.catalogText("format_label")?.ifBlank {null},num,den,kind,
                    if(pack==null)"Création depuis Catalogue" else "Équivalence modifiée depuis Catalogue");Unit}) {result ->
                    if(result.commandSucceeded){packEditor=null;refresh()} else packError=catalogError(result.commandError ?: IllegalStateException("Enregistrement impossible"))
                }
            })
    }
    /** Modification n° 11 : les deux éditeurs de catégorie existants,
     * repris à l'identique — création (c == null) et modification avec
     * archivage/réactivation. Ils sont ouverts par la zone compacte de
     * l'onglet Catégories (entrée « Nouvelle catégorie », menu de choix
     * et menu de gestion). */
    fun categoryForm(c: JSONObject?=null) {
        if(c==null) {
            val op=newId();val id=newId()
            // Chantier 2 ter : le champ « Miniature » (sélecteur visuel,
            // en dernier pour ne pas déplacer les indices existants)
            // choisit l'image du type pour ce niveau de rangement ;
            // "" = Automatique. Le choix part dans saveCategory et
            // persiste avec la catégorie.
            ui.form=CatalogEditor("Nouvelle catégorie",listOf(CatalogField("Nom",required=true),CatalogField("Catégorie parente","",listOf("" to "Aucune")+categories.filter {it.optInt("archived")==0}.map {it.getString("id") to it.getString("name")},createLabel="+ Créer une catégorie parente…",quickCreate=true,onCreate={name ->
                val pid=newId();background {repository.saveCategory(newId(),pid,name,null,"Création depuis la fiche catégorie")};pid}),CatalogField("Miniature",thumbPicker=true))) {v -> {repository.saveCategory(op,id,v[0],v[1].ifBlank {null},"Création de catégorie",v[2]);Unit}}
        } else {
            val op=newId();val id=c.getString("id")
            ui.form=CatalogEditor("Modifier la catégorie",listOf(CatalogField("Nom",c.getString("name"),required=true),CatalogField("Catégorie parente",c.catalogText("parent"),listOf("" to "Aucune")+categories.filter {it.getString("id")!=id && it.optInt("archived")==0}.map {it.getString("id") to it.getString("name")},createLabel="+ Créer une catégorie parente…",quickCreate=true,onCreate={name ->
                val pid=newId();background {repository.saveCategory(newId(),pid,name,null,"Création depuis la fiche catégorie")};pid}),CatalogField("Action","EDIT",listOf("EDIT" to "Enregistrer","ARCHIVE" to if(c.optInt("archived")==1)"Réactiver" else "Archiver")),CatalogField("Motif",required=true),CatalogField("Miniature",c.catalogText("thumb"),thumbPicker=true))) {v -> if(v[2]=="ARCHIVE")({repository.archiveCatalog(op,"CATEGORY",id,c.optInt("archived")==0,v[3]);Unit}) else ({repository.saveCategory(op,id,v[0],v[1].ifBlank {null},v[3],v[4]);Unit})}
        }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        ReferenceCatalogPanel(commerce)
        // Refonte, Chantier 5 (Charte E4) : le sous-titre d'en-tête
        // expliquait où vivent les achats et les fournisseurs — texte
        // d'explication permanent dans un écran de travail. Le titre
        // seul dit l'écran ; les explications vivent en Réglages.
        OpalinePageHeader("Produits & catalogue")
        OpalineTabs(listOf("Articles","Catégories"),ui.tab.coerceIn(0,1),{ui.tab=it;ui.selected=null;ui.query="";ui.section=0})
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(ui.message.isNotBlank())Text(ui.message,fontSize=12.sp)
        // Modification n° 11 : les actions fréquentes d'abord — la
        // recherche est ici, juste sous les onglets, et « Nouveau
        // produit » ouvre la liste des articles. Les utilitaires rares
        // (Actualiser, archives, Importer/Exporter CSV), qui occupaient
        // la tête de l'écran, sont relégués dans la zone « Outils »
        // tout en bas (voir la fin de cette colonne).
        if(ui.selected==null)OpalineField(ui.query,{ui.query=it},"Rechercher un nom ou un autre nom")
        when(ui.tab.coerceIn(0,1)) {
            0 -> {
                val selected=items.firstOrNull {it.getString("product")==ui.selected}
                if(selected==null) {
                    // Refonte, Chantier 5 (Charte N1) : le bouton
                    // principal crée LA FICHE — « Nouveau produit » fait
                    // ce que son libellé dit (avant : il ouvrait
                    // l'assistant d'achat, et la fiche seule était
                    // reléguée en lien texte). La création avec premier
                    // achat reste là, en secondaire, nommée par son
                    // geste réel ; l'achat vit aussi dans « Achats &
                    // réceptions ».
                    if(canWrite)Button(enabled=!busy,onClick={productCreationOpen=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_aa42c3027789))}
                    if(canWrite && canBuy)TextButton(enabled=!busy,onClick={commerce.workspace.openSupply(false)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_b62a2953ee56))}
                    val needle=ui.query.takeIf {it.isNotBlank()}?.let {runCatching {CatalogPolicy.searchKey(it)}.getOrDefault(it.lowercase())}.orEmpty()
                    val aliases=view.catalogRows("aliases")
                    val filtered=items.filter {item ->
                        (ui.archived || (item.optInt("archived")==0 && item.optInt("family_archived")==0)) &&
                        (needle.isBlank() || CatalogPolicy.searchKey(item.catalogText("family_name")).contains(needle) || aliases.any {it.getString("product")==item.getString("product") && it.getString("search_key").contains(needle)})
                    }
                    val photoByProduct=view.catalogRows("attachments").filter {it.getString("entity")=="PRODUCT"}.groupBy({it.getString("entity_id")},{it.getString("path")})
                    // Chantier 2 ter : miniature de type de chaque
                    // produit (résolue au plus fin) pour la chaîne de
                    // repli des lignes de la liste — photo, sinon type.
                    val thumbByProduct=filtered.associate {row -> row.getString("product") to CategoryThumbs.resolve(categories,families.firstOrNull {f -> f.getString("id")==row.getString("family")}?.catalogText("category"))}
                    val productRows=filtered.groupBy {it.getString("family")}.values.map {group -> group.first() to group.count {it.catalogText("attributes").let {attrs -> attrs.isNotBlank() && attrs!="{}"}}}
                    CatalogPaged(productRows,{it.first.getString("family")},{pair ->
                        val row=pair.first;row.catalogText("family_name")+(if(pair.second==0)" · Produit simple" else " · ${pair.second} variante${if(pair.second>1)"s" else ""}")+
                            (if(row.getLong("effective_price")==0L)" · prix à fixer" else " · "+moneyText(row.getLong("effective_price")))+
                            if(row.optInt("family_archived")==1)" · archivé" else ""
                    },thumbPath={photoByProduct[it.first.getString("product")]?.firstOrNull()},thumbSlug={thumbByProduct[it.first.getString("product")]}) {pair ->
                        val first=pair.first;ui.selected=first.getString("product");ui.section=0
                    }
                } else {
                    val sku=selected.getString("product");val family=families.first {it.getString("id")==selected.getString("family")}
                    TextButton(onClick={ui.selected=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_e5fe1d073964))}
                    Text(family.getString("name"),fontSize=20.sp,fontWeight=FontWeight.Bold)
                    // MOD-001: fine packaging equivalence editing is an Expert
                    // capability — its tab leaves the Standard view unless carved.
                    val packagingExpert=ModePolicy.isExpertVisible(ModePolicy.CATALOG_PACKAGING,LocalOpalineModeConfig.current)
                    val detailTabs=listOf("Fiche","Variantes","Conditionnements","Autres noms")
                    JourneyTiles(detailTabs,ui.section.coerceIn(detailTabs.indices),{ui.section=it})
                    when(detailTabs.getOrNull(ui.section) ?: "Fiche") {
                        // Refonte, Chantier 5 : la fiche se lit en TROIS
                        // ZONES NOMMÉES, dans l'ordre des questions du
                        // commerçant — avant, un seul flux plat où le
                        // prix, la photo, l'identité et quatre boutons de
                        // même poids (dont deux archivages) se
                        // ressemblaient. Les archivages sortent des zones
                        // du quotidien : rares et réversibles, ils vivent
                        // séparés, en bas (Charte H1/H2).
                        "Fiche" -> Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            val productAttachments=view.catalogRows("attachments")
                            // Refonte, Chantier 2 bis (Charte §4 ter) : la
                            // LECTURE de la fiche est le composant partagé
                            // ProductSheetContent — le même que la fiche
                            // ouverte depuis la vente (une seule fiche,
                            // deux portes). Le stock vient du snapshot de
                            // session quand le profil peut le lire ; les
                            // coûts du dernier achat ne sont préparés que
                            // sous le droit cost.read. La GESTION reste la
                            // porte du Catalogue : photos, prix, identité
                            // et archivages, ci-dessous.
                            val sheetSnapshot=commerce.state.snapshot
                            val sheetAvailableByProduct=if("stock.read" in repository.actor.permissions && sheetSnapshot!=null)
                                filterStock(sheetSnapshot.stock,"",StockFilter.AVAILABLE).groupBy {it.product}.mapValues {(_,ls) -> ls.fold(0L) {a,l -> a+l.available}}
                                else emptyMap<String,Long>()
                            // Chantier 2 ter : préparation partagée
                            // (prepareProductSheet) — la même pour les
                            // trois portes de la fiche, pour qu'elle ne
                            // puisse pas dériver d'une porte à l'autre.
                            val sheetData=prepareProductSheet(view,selected,sheetAvailableByProduct,{code -> unitOptions.firstOrNull {it.first==code}?.second ?: code})
                            ProductSheetContent(
                                name=sheetData.name,
                                brand=sheetData.brand,model=sheetData.model,segment=sheetData.segment,
                                photoPaths=sheetData.photoPaths,
                                price=sheetData.price,
                                unit=sheetData.unit,
                                categoryName=sheetData.categoryName ?: "Sans catégorie",
                                thumbSlug=sheetData.thumbSlug,
                                aliases=sheetData.aliases,
                                variants=sheetData.variants,
                                available=sheetData.available,
                                packagingLines=sheetData.packagingLines,
                                archived=sheetData.archived,
                                costLines=if("cost.read" in repository.actor.permissions)productSheetCostLines(view,sku) else emptyList(),
                                canSeeCosts="cost.read" in repository.actor.permissions)
                            if(canBuy && selected.optInt("archived")==0)OutlinedButton(enabled=!busy,onClick={commerce.workspace.openSupply(false,product=sku)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c3a72b2822d1))}
                            // Gestion des photos (édition) : la section
                            // VF-5 complète, inchangée — ajouter, retirer,
                            // voir et partager les photos du produit.
                            OpalineCard(Modifier.fillMaxWidth()) {
                                AttachmentsSection(commerce,productAttachments,"PRODUCT",sku,null,
                                    "Photos du produit","Photo du produit",canWrite,busy,1600,true) {refresh()}
                            }
                            // Gestion du prix (édition) : le geste pour
                            // fixer le prix reste en bouton principal
                            // plein (acquis du Chantier 5) — la lecture
                            // du prix vit dans la fiche partagée ci-dessus.
                            if(canWrite) {
                                Button(enabled=!busy,modifier=Modifier.fillMaxWidth(),onClick={ui.priceTarget=PriceTarget(sku,family.getString("id"),family.getString("name"))}){Text(if(selected.getLong("effective_price")==0L)"Fixer le prix de vente" else "Changer le prix de vente")}
                                // « variante » partout pour cet objet
                                // (le bouton disait « variante », le
                                // dialogue « article ») — Charte M1.
                                TextButton(enabled=!busy,onClick={
                                    val op=newId()
                                    ui.form=CatalogEditor("Prix de cette variante",listOf(moneyField("Prix propre à cette variante · vide = prix du produit",selected.catalogText("price_override"),required=false),CatalogField("Motif",required=true))) {v ->
                                        val price=v[0].takeIf {it.isNotBlank()}?.let(::parseMoney)
                                        val work: ()->Unit = {repository.setVariantPrice(op,sku,price,v[1]);Unit};work
                                    }
                                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_51ff22e001dc))}
                                TextButton(enabled=!busy,onClick={familyForm(family)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d0f3048bb0fb))}
                            }
                            // Archivages : rares et réversibles, ils
                            // vivent séparés, en bas (Charte H1/H2) —
                            // inchangés. (La zone 3 « Où ça se range » est
                            // lue dans la fiche partagée ci-dessus.)
                            if(canWrite)Column {
                                TextButton(enabled=!busy,onClick={archive("ITEM",sku,selected.optInt("archived")==1)}){Text(if(selected.optInt("archived")==1)"Réactiver cette variante" else "Archiver cette variante")}
                                TextButton(enabled=!busy,onClick={archive("FAMILY",family.getString("id"),family.optInt("archived")==1)}){Text(if(family.optInt("archived")==1)"Réactiver le produit" else "Archiver le produit et ses variantes")}
                            }
                        }
                        "Variantes" -> {
                            var visualBuilderOpen by remember(family.getString("id")) {mutableStateOf(false)}
                            if(canWrite)JourneyAdd("Créer des variantes",!busy){visualBuilderOpen=true}
                            if(visualBuilderOpen)VariantQuickDialog(commerce,selected,{visualBuilderOpen=false}) {skus ->
                                visualBuilderOpen=false;refresh {ui.selected=skus.first()}
                            }
                            CatalogPaged(items.filter {it.getString("family")==family.getString("id")},{it.getString("product")},{catalogItemName(it)}){ui.selected=it.getString("product")}
                        }
                        "Conditionnements" -> {
                            val refs=view.catalogRows("referenceChoices")
                            val packs=packaging.filter {it.getString("product")==sku && (ui.archived || it.optInt("archived")==0)}
                            if(canWrite && packagingExpert)JourneyAdd("Ajouter un conditionnement",!busy){packagingPresetPicker(selected)}
                            if(packs.isEmpty())OpalineHelp(text="Aucun conditionnement configuré. L’unité de stock reste disponible.")
                            packs.forEach {pack ->
                                val id=pack.getString("id");val archived=pack.optInt("archived")==1
                                key(id) {SaleFormatCard(pack,refs,busy,canWrite,
                                    onToggle={active ->background {repository.setSalePackaging(newId(),id,active);Unit}},
                                    onTariff={amount ->background {repository.setSalePackageTariff(newId(),id,sku,amount);Unit}},
                                    onEditConversion=if(canWrite && packagingExpert && !archived)({packagingForm(selected,pack)}) else null,
                                    onArchive=if(canWrite)({
                                        val op=newId()
                                        ui.form=CatalogEditor(if(archived)"Réactiver le conditionnement" else "Archiver le conditionnement",listOf(CatalogField("Motif",required=true)),
                                            "${pack.getString("label")} · Les ventes et les factures existantes sont conservées."){v ->
                                            {repository.archiveCatalog(op,"PACKAGING",id,!archived,v[0]);Unit}
                                        }
                                    }) else null)}
                            }
                        }
                        "Autres noms" -> {
                            if(canWrite)Button(enabled=!busy,onClick={
                                val op=newId();ui.form=CatalogEditor("Autre nom du produit",listOf(CatalogField("Autre nom utilisé par vos clients",required=true))) {v -> {repository.saveAlias(op,sku,v[0]);Unit}}
                            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_d412ed265eea))}
                            CatalogPaged(view.catalogRows("aliases").filter {it.getString("product")==sku},{it.getString("search_key")},{it.getString("label")}) {alias ->
                                if(canWrite) {val op=newId();ui.form=CatalogEditor("Retirer cet autre nom ?",listOf(CatalogField("Confirmation","KEEP",listOf("KEEP" to "Conserver","REMOVE" to "Retirer")))) {v -> if(v[0]=="REMOVE")({repository.saveAlias(op,sku,alias.getString("label"),true);Unit}) else ({})}}
                            }
                        }
                    }
                }
            }
            1 -> {
                // Modification n° 11 — dessin de Steve (il remplace la
                // liste plate écrite en entier sur la page, et la piste
                // « cartes de catégories parentes » initialement prévue) :
                // une zone compacte, trois entrées construites en vraies
                // lignes d'action. Les catégories vivent dans deux menus
                // défilants en dialogue (le patron maison des sélecteurs),
                // où l'arbre parentes/sous-catégories se lit en
                // indentation. Le filtre de visibilité est celui
                // d'aujourd'hui : archives selon ui.archived, recherche
                // par le champ du haut.
                val visibleCategories=categories.filter {(ui.archived || it.optInt("archived")==0) && it.getString("name").contains(ui.query,true)}
                val chosenCategory=categories.firstOrNull {it.getString("id")==ui.categoryChosen}
                OpalineCard(Modifier.fillMaxWidth()) {
                    OpalineActionRow(R.drawable.ic_tag,"Choisir une catégorie",chosenCategory?.getString("name") ?: "Aucune catégorie choisie") {ui.categoryPick=true}
                    if(canWrite) {
                        HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                        OpalineActionRow(R.drawable.ic_add,"Nouvelle catégorie") {categoryForm(null)}
                    }
                    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                    OpalineActionRow(R.drawable.ic_menu,"Catégories disponibles",if(visibleCategories.size==1)"1 catégorie" else "${visibleCategories.size} catégories") {ui.categoryManage=true}
                }
                if(ui.categoryPick)OpalineDialog(onDismissRequest={ui.categoryPick=false},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_a4ff921cdc78))},text={
                    Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        if(visibleCategories.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_b68cf25132c6),fontSize=13.sp)
                        orderedCategoryRows(visibleCategories).forEach {(cat,depth) ->
                            OutlinedButton(onClick={
                                // Refonte, Chantier 5 (Charte N5) : le
                                // piège est corrigé — CHOISIR ne modifie
                                // plus. Avant, toucher une catégorie
                                // ouvrait aussitôt son éditeur pour les
                                // profils avec droit d'écriture : un geste
                                // de choix déclenchait un geste d'édition
                                // sans que le libellé l'annonce. Choisir
                                // mémorise, point ; l'édition passe par
                                // le « Modifier » explicite du menu
                                // « Catégories disponibles ».
                                ui.categoryChosen=cat.getString("id");ui.categoryPick=false
                            },modifier=Modifier.fillMaxWidth().padding(start=(depth*14).dp),contentPadding=PaddingValues(12.dp)) {
                                // Chantier 2 ter : la miniature résolue
                                // du niveau se voit dans le menu.
                                val catThumb=ProductThumbs.resId(CategoryThumbs.resolve(categories,cat.getString("id")))
                                if(catThumb!=null)Image(painterResource(catThumb),null,Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)))
                                Text(cat.getString("name")+if(cat.optInt("archived")==1)" · archivée" else "",modifier=Modifier.weight(1f))
                            }
                        }
                    }
                },confirmButton={TextButton(onClick={ui.categoryPick=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})
                if(ui.categoryManage)OpalineDialog(onDismissRequest={ui.categoryManage=false},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_afec23922fe9))},text={
                    Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        if(visibleCategories.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_b68cf25132c6),fontSize=13.sp)
                        orderedCategoryRows(visibleCategories).forEach {(cat,depth) ->
                            Row(Modifier.fillMaxWidth().padding(start=(depth*14).dp),
                                verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,
                                horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                // Chantier 2 ter : la miniature résolue
                                // du niveau, visible avant son nom.
                                val catThumb=ProductThumbs.resId(CategoryThumbs.resolve(categories,cat.getString("id")))
                                if(catThumb!=null)Image(painterResource(catThumb),null,Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
                                OutlinedButton(onClick={ui.categoryChosen=cat.getString("id");ui.categoryManage=false},
                                    modifier=Modifier.weight(1f),contentPadding=PaddingValues(12.dp)) {
                                    Text(cat.getString("name")+if(cat.optInt("archived")==1)" · archivée" else "")
                                }
                                if(canWrite)TextButton(onClick={ui.categoryManage=false;categoryForm(cat)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_42e37604b638))}
                            }
                        }
                    }
                },confirmButton={TextButton(onClick={ui.categoryManage=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})
            }
        }
        // Modification n° 11 : la zone « Outils », tout en bas — les
        // utilitaires rares regroupés dans une carte discrète. Mêmes
        // libellés, mêmes conditions d'affichage liées aux droits,
        // mêmes câblages que lorsqu'ils occupaient la tête de l'écran.
        OpalineCard(Modifier.fillMaxWidth()) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_8c54187d131c),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton(enabled=!busy,onClick={refresh()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d7d646faaecb))}
                TextButton(onClick={ui.archived=!ui.archived}){Text(if(ui.archived)"Masquer les archives" else "Voir les archives")}
            }
            // Refonte, Chantier 5 (Charte N5) : l'import est une capacité
            // Expert (EXCHANGE_IMPORT) — son hôte n'est composé que si le
            // mode le rend visible. Le bouton suit la même condition :
            // avant, il s'affichait en Standard sans aucun effet au toucher.
            val importVisible=ModePolicy.isExpertVisible(ModePolicy.EXCHANGE_IMPORT,LocalOpalineModeConfig.current)
            if((importVisible && (canWrite || canBuy)) || canWrite)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                if(importVisible && (canWrite || canBuy))OutlinedButton(enabled=!busy,onClick={ui.chooseImportKind=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3bf502e3d281))}
                if(canWrite)OutlinedButton(enabled=!busy,onClick={
                    val rows=catalogExportRows(view)
                    commerce.execute({repository.recordExport(newId(),"CATALOG","CSV","","",rows.size)}) {result ->
                        if(result.commandSucceeded) {
                            val file=ExportFiles.writeText(exportContext,"catalogue.csv",ReferenceImport.catalogCsv(rows))
                            ExportFiles.share(exportContext,file,"text/csv","Catalogue — modèle à remplir")
                        } else ui.message=catalogError(result.commandError ?: IllegalStateException("EXPORT_FAILED"))
                    }
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_64aa6ea4a86a))}
            }
        }
    }
    ui.form?.let {form -> CatalogEditorDialog(form,busy,{if(ui.form===form) {form.clear();ui.form=null}},{submit(it)})}
    ui.purchase?.let {wizard -> PurchaseWizardDialog(wizard,view,busy,canReceive,sector,(customUnits+ui.extraUnits).distinctBy {it.first},
        {pair -> addUnit(pair)},"cost.write" in repository.actor.permissions,
        {build -> background(build(repository))},{ui.message=it},{wizard.clear();ui.purchase=null}) {work ->submit(work(repository))}}
    ui.priceTarget?.let {target -> PriceDecisionDialog(commerce,target,view,{ui.priceTarget=null},{ui.priceTarget=null;refresh()})}
    ProductPhotoPrompt(commerce) {refresh()}
    // MOD-001: reference-data imports (EXP-001) are an Expert capability.
    if(ModePolicy.isExpertVisible(ModePolicy.EXCHANGE_IMPORT,LocalOpalineModeConfig.current))
        CatalogExchangeHost(commerce,{refresh()})
}

/**
 * VF-5 — proposition de photo juste après la création d'un produit, quel
 * que soit le flux (fiche sans acheter, assistant d'achat, variante et
 * premier achat, commande multi-produits). Toujours facultative : fermer
 * la fenêtre ne bloque rien, la fiche produit garde la même possibilité.
 */
@Composable fun ProductPhotoPrompt(commerce: CommerceViewModel,onRefresh: ()->Unit) {
    val ui=commerce.workspace.catalog
    val sku=ui.photoPromptSku ?: return
    val view=ui.view ?: JSONObject()
    val item=view.catalogRows("items").firstOrNull {it.getString("product")==sku}
    val name=item?.let(::catalogItemName) ?: "Nouveau produit"
    OpalineDialog(onDismissRequest={ui.photoPromptSku=null},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_1051fbfd2d7a))},text={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("« $name » est créé. Une photo aide votre équipe et vos clients à le reconnaître — dans le catalogue et à la vente.")
            AttachmentsSection(commerce,view.catalogRows("attachments"),"PRODUCT",sku,null,
                "Ajouter la photo maintenant","Photo du produit",
                "catalog.write" in commerce.repository.actor.permissions,commerce.state.busy,1600,true,onRefresh)
        }
    },confirmButton={TextButton(onClick={ui.photoPromptSku=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_f28acc85bfcb))}})
}

/**
 * One purchase line's sheet (R1): reception, pending decision and legacy
 * supplier link. Shared by the "À recevoir" and "Réceptions" tabs of
 * Achats & réceptions; it works on the catalog workspace like CatalogScreen.
 */
@Composable fun SupplyDetail(commerce: CommerceViewModel,selected: JSONObject,onBack: ()->Unit) {
    val ui=commerce.workspace.catalog
    val repository=commerce.repository
    val busy=commerce.state.busy
    val canBuy="buy.write" in repository.actor.permissions
    val canReceive="receive.validate" in repository.actor.permissions
    val canWrite="catalog.write" in repository.actor.permissions
    val view=ui.view ?: JSONObject()
    val suppliers=view.catalogRows("suppliers")
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TextButton(onClick=onBack){Text(androidx.compose.ui.res.stringResource(R.string.ui_2304b0b167e3))}
        OpalineCard(Modifier.fillMaxWidth()) {
            Text(selected.getString("name"),fontWeight=FontWeight.Bold)
            Text("${selected.getString("supplier")} · ${selected.getString("supplier_invoice")}",fontSize=13.sp)
            Text("Commandé ${qtyText(selected.getLong("ordered"))} · Déjà reçu ${qtyText(selected.getLong("received"))} · Reste à recevoir ${qtyText(selected.getLong("ordered")-selected.getLong("received"))} ${selected.getString("unit")}")
            Text("En stock vendable ${qtyText(selected.getLong("accepted"))} · Refusé ${qtyText(selected.getLong("refused"))} · À décider ${qtyText(selected.getLong("pending"))} ${selected.getString("unit")}",fontSize=12.sp)
            // VF-8 (Master §6) : référence du lot et historique des
            // réceptions de cet achat, chacune avec sa référence REC.
            if(selected.catalogText("lot_reference").isNotBlank())Text("Lot ${selected.catalogText("lot_reference")}",fontSize=12.sp,fontWeight=FontWeight.SemiBold)
            val supplyReceipts=view.catalogRows("receipts").filter {it.getString("supply")==selected.getString("id")}
            if(supplyReceipts.isNotEmpty()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_60a592529cc6),fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                supplyReceipts.forEach {r ->
                    Text("${r.catalogText("reference").ifBlank {"Réception"}} · ${r.catalogText("at").take(10).let {d -> runCatching {DateEntry.formatFr(LocalDate.parse(d))}.getOrDefault(d)}} · reçu ${qtyText(r.getLong("received"))} · accepté ${qtyText(r.getLong("accepted"))} · refusé ${qtyText(r.getLong("refused"))} · à décider ${qtyText(r.getLong("pending"))}",fontSize=12.sp)
                }
            }
            val native=view.catalogRows("nativeParts").filter {it.getString("supply")==selected.getString("id")}
            native.singleOrNull()?.let {pack ->
                val q=stockAsPack(selected.getLong("ordered"),pack);val received=stockAsPack(selected.getLong("received"),pack)
                val left=stockAsPack(selected.getLong("ordered")-selected.getLong("received"),pack)
                if(q!=null && received!=null && left!=null) {
                    Text(pack.catalogText("entered_packaging"),style=MaterialTheme.typography.titleSmall)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        listOf("Commandé" to q,"Déjà reçu" to received,"Restant" to left).forEachIndexed {index,(label,value) ->
                            Surface(Modifier.weight(1f),color=if(index==2)MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,shape=androidx.compose.foundation.shape.RoundedCornerShape(8.dp)) {
                                Column(Modifier.padding(6.dp)) {Text(label,style=MaterialTheme.typography.labelSmall);Text(value,style=MaterialTheme.typography.titleMedium)}
                            }
                        }
                    }
                }
            }
            OpalineHelp(label="Quantités telles que saisies et prix d’achat",text=(if(native.isEmpty())"${selected.getString("native_qty")} ${selected.getString("native_pack")}" else native.joinToString(" + ") {"${it.getString("entered_quantity")} ${it.getString("entered_packaging")}"})+"\nMontant d’achat : "+selected.catalogText("purchase_amount").takeIf {it.isNotBlank()}?.let {moneyText(it.toLong())}.orEmpty().ifBlank {"non renseigné"})
            if(canBuy && selected.catalogText("supplier_id").isBlank())TextButton(enabled=!busy,onClick={
                val op=newId();val id=selected.getString("id")
                ui.form=CatalogEditor("Rattacher cet achat historique",listOf(CatalogField("Fournisseur",choices=suppliers.filter {it.optInt("archived")==0}.map {it.getString("id") to it.getString("name")},required=true,createLabel="+ Nouveau fournisseur…",quickCreate=true,onCreate={name ->
                    val sid=newId();commerce.execute({repository.saveSupplier(newId(),sid,name,null,null,null,"Création depuis le rattachement d'un achat")}) {};sid}),moneyField("Montant d’achat connu · facultatif",required=false),CatalogField("Motif du rattachement",required=true)),"Le nom et la quantité saisis à l’origine restent inchangés. Aucun fournisseur n’est fusionné automatiquement.") {v ->
                    val amount=v[1].takeIf {it.isNotBlank()}?.let(::parseMoney)
                    val work: ()->Unit={repository.linkLegacySupply(op,id,v[0],amount,v[2]);Unit};work
                }
            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_a2c955d66291))}
            // VF-3 : produit reçu mais sans prix de vente — l'écran de
            // réception propose d'enchaîner directement sur le prix, dont le
            // conseil tient compte de l'achat ET des frais de la ligne.
            val priceItem=view.catalogRows("items").firstOrNull {it.getString("product")==selected.getString("product")}
            if(canWrite && priceItem!=null && priceItem.getLong("effective_price")==0L && selected.getLong("accepted")>0) {
                Button(enabled=!busy,onClick={ui.priceTarget=PriceTarget(selected.getString("product"),priceItem.getString("family"),priceItem.getString("family_name"))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3f21e36b8ccd))}
                OpalineHelp(text="Cet article est en stock mais n'a pas encore de prix : il ne peut pas être vendu. Le prix conseillé se calcule sur le montant d'achat et les frais de cette ligne.")
            }
            if(canReceive) {
                Button(enabled=!busy && selected.getLong("received")<selected.getLong("ordered"),onClick={
                    val op=newId();val id=selected.getString("id")
                    // Pré-remplissage : le cas normal est « tout est arrivé,
                    // tout est accepté » — reçu et accepté partent du reste
                    // à recevoir, la remarque n'est exigée qu'en cas d'écart.
                    val reste=(selected.getLong("ordered")-selected.getLong("received")).coerceAtLeast(0)
                    val pack=native.singleOrNull()?.takeIf {it.catalogText("kind")=="DETERMINISTIC" && stockAsPack(reste,it)!=null}
                    val unit=pack?.catalogText("entered_packaging") ?: selected.getString("unit")
                    val remaining=pack?.let {stockAsPack(reste,it)} ?: qtyText(reste)
                    ui.form=CatalogEditor("Réception · $unit",listOf(CatalogField("Reçu cette fois",remaining,required=true),CatalogField("Accepté",remaining,required=true),CatalogField("Refusé","0",required=true),CatalogField("À décider","0",required=true),CatalogField("Type d’écart · si refusé ou à décider","",listOf("" to "Aucun")+CatalogPresets.receiptGapTypes.map {it to it}),CatalogField("Remarque · demandée seulement en cas d'écart")),"Reçu = Accepté + Refusé + À décider. Tout est pré-rempli « accepté » : validez en un geste si la livraison est conforme. Chaque réception est une ligne datée ; les écarts ne sont jamais écrasés.") {v ->
                        fun quantity(value: String,allowZero: Boolean): Long = if(pack!=null)receiptPackQuantity(value,pack,selected.getString("product"),allowZero)
                            else if(allowZero)parseQtyZero(value) else parseQty(value)
                        val received=quantity(v[0],false);val accepted=quantity(v[1],true);val refused=quantity(v[2],true);val pending=quantity(v[3],true);CatalogPolicy.receipt(selected.getLong("ordered"),selected.getLong("received"),received,accepted,refused,pending)
                        val hasGap=refused>0 || pending>0 || v[4].isNotBlank()
                        if(hasGap)checkRule(v[5].isNotBlank(),"RECEIPT_REASON_REQUIRED")
                        val reason=when {
                            v[4].isNotBlank() && (refused>0 || pending>0) -> "${v[4]} — ${v[5]}"
                            v[5].isNotBlank() -> v[5]
                            else -> "Réception sans écart"
                        }
                        val work: ()->Unit = {repository.receive(op,id,received,accepted,refused,pending,reason);Unit};work
                    }
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_cef409d2600b))}
                TextButton(enabled=!busy,onClick={
                    val op=newId();val id=selected.getString("id")
                    ui.form=CatalogEditor("Décider pour le stock en attente",listOf(CatalogField("Accepté","0",required=true),CatalogField("Refusé","0",required=true),CatalogField("Motif",required=true))) {v ->
                        val accepted=parseQtyZero(v[0]);val refused=parseQtyZero(v[1])
                        val work: ()->Unit = {repository.resolvePending(op,id,accepted,refused,v[2]);Unit};work
                    }
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_732204b86338))}
            }
        }
        // VF-5 (d): documents de l'achat — facture fournisseur scannée, bon
        // de livraison — rattachés à cette ligne, en photo ou en import.
        AttachmentsSection(commerce,view.catalogRows("attachments"),"SUPPLY",selected.getString("id"),null,
            "Documents de cet achat","Document d'achat · facture fournisseur, bon de livraison…",canBuy,busy,1200,false) {
            commerce.read(CommerceQuery.Catalog,{ui.view=it},{})
        }
    }
    // The form dialog is hosted by PurchasesScreen (single host per page).
}

/** Lignes d'approvisionnement d'une commande (VF-3), dans l'ordre de création. */
fun orderSupplies(view: JSONObject,orderId: String): List<JSONObject> {
    val ids=view.catalogRows("orderLines").filter {it.getString("order_id")==orderId}.map {it.getString("supply")}
    val byId=view.catalogRows("supplies").associateBy {it.getString("id")}
    return ids.mapNotNull {byId[it]}
}

/** État de réception dérivé d'une commande : jamais saisi, toujours calculé depuis ses lignes. */
fun orderReception(view: JSONObject,orderId: String): String =
    OrderPolicy.receptionState(orderSupplies(view,orderId).map {it.getLong("ordered") to it.getLong("received")})

fun orderExpected(order: JSONObject): LocalDate? =
    order.catalogText("expected_at").takeIf {it.isNotBlank()}?.let {runCatching {LocalDate.parse(it)}.getOrNull()}

fun orderIsLate(view: JSONObject,order: JSONObject): Boolean =
    OrderPolicy.isLate(orderExpected(order),LocalDate.now(),order.catalogText("status"),orderReception(view,order.getString("id")))

/**
 * Fiche d'une commande suivie (VF-3, Master §20.1) : état du cycle de vie,
 * arrivée attendue et retard, acomptes rattachés, et les gestes du cycle —
 * confirmer, expédier, mettre en transit, clôturer, annuler, annuler le
 * reste, signaler un litige. Les lignes mènent à leur fiche de réception.
 * Les formulaires sont hébergés par PurchasesScreen, comme SupplyDetail.
 */
@Composable fun OrderDetail(commerce: CommerceViewModel,order: JSONObject,onBack: ()->Unit,onOpenLine: (String)->Unit) {
    val ui=commerce.workspace.catalog
    val repository=commerce.repository
    val busy=commerce.state.busy
    val canBuy="buy.write" in repository.actor.permissions
    val canAccounts="supplier.accounts" in repository.actor.permissions
    val view=ui.view ?: JSONObject()
    val orderId=order.getString("id")
    val status=order.catalogText("status")
    val lines=orderSupplies(view,orderId)
    val reception=orderReception(view,orderId)
    val expected=orderExpected(order)
    val late=orderIsLate(view,order)
    val advances=view.catalogRows("orderAdvances").filter {it.getString("order_id")==orderId}
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TextButton(onClick=onBack){Text(androidx.compose.ui.res.stringResource(R.string.ui_8a0280b604a4))}
        OpalineCard(Modifier.fillMaxWidth()) {
            Text(order.catalogText("supplier_name").ifBlank {"Fournisseur"},fontWeight=FontWeight.Bold)
            if(order.catalogText("reference").isNotBlank())Text("Référence ${order.catalogText("reference")}",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            Text("Commande du ${order.catalogText("ordered_at").take(10).let {runCatching {DateEntry.formatFr(LocalDate.parse(it))}.getOrDefault(it)}} · ${OrderPolicy.label(status)}",fontSize=13.sp)
            Text(OrderPolicy.receptionLabel(reception),fontSize=13.sp)
            if(order.getLong("rest_cancelled")==1L)Text(androidx.compose.ui.res.stringResource(R.string.ui_7ca4c5da6b3d),fontSize=13.sp)
            if(order.getLong("disputed")==1L)Text(androidx.compose.ui.res.stringResource(R.string.ui_fcba64594f55),fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.error)
            if(expected!=null)Text("Arrivée attendue : ${DateEntry.formatFr(expected)}",fontSize=13.sp)
            else Text(androidx.compose.ui.res.stringResource(R.string.ui_f706f5541495),fontSize=13.sp)
            if(late)Text(androidx.compose.ui.res.stringResource(R.string.ui_b4856ea10bdb),fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.error)
            if(order.catalogText("invoice").isNotBlank())Text("Facture fournisseur : ${order.catalogText("invoice")}",fontSize=13.sp)
            if(order.getLong("advance_total")>0)Text("Acomptes versés pour cette commande : ${moneyText(order.getLong("advance_total"))}",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            advances.forEach {a -> Text("Acompte du ${a.catalogText("at").take(10)} : ${moneyText(-a.getLong("amount"))} · réf. ${a.catalogText("reference")}",fontSize=12.sp)}
            if(canBuy && status in OrderPolicy.ACTIVE) {
                OrderPolicy.nextTransitions(status).filterNot {it==OrderPolicy.CANCELLED}.forEach {target ->
                    val label=when(target) {
                        OrderPolicy.CLOSED -> "Clôturer la commande"
                        OrderPolicy.CANCELLED -> "Annuler la commande"
                        else -> "Marquer : ${OrderPolicy.label(target)}"
                    }
                    if(target!=OrderPolicy.CANCELLED)TextButton(enabled=!busy,onClick={
                        val op=newId()
                        ui.form=CatalogEditor(label,listOf(CatalogField("Motif",required=true))) {v -> {repository.setPurchaseOrderStatus(op,orderId,target,v[0]);Unit}}
                    }){Text(label)}
                }
                val partial=reception==OrderPolicy.RECEPTION_PARTIAL && status !in setOf(OrderPolicy.CLOSED,OrderPolicy.CANCELLED)
                val canCancel=reception==OrderPolicy.RECEPTION_NONE && OrderPolicy.canTransition(status,OrderPolicy.CANCELLED)
                if(partial || canCancel) {
                    val action=if(partial) "Annuler le reste non reçu" else "Annuler la commande"
                    JourneyActions(enabled=!busy,removeLabel=action,onRemove={
                        val op=newId()
                        val advance=moneyText(order.optLong("advance_total"))
                        val reference=order.catalogText("reference").ifBlank {orderId}
                        val impact=if(partial) "Le reçu reste en stock. Seul le reliquat est annulé." else "La commande reste dans l’historique et ne pourra plus être réceptionnée."
                        val quantities=lines.joinToString("\n") {line ->
                            val ordered=line.optLong("ordered");val received=line.optLong("received")
                            "${line.catalogText("product_name").ifBlank {line.catalogText("name").ifBlank {line.catalogText("id")}}} : ${qtyText(ordered)} commandé, ${qtyText(received)} reçu, ${qtyText((ordered-received).coerceAtLeast(0))} à annuler"
                        }
                        val purchase=lines.mapNotNull {it.catalogText("purchase_amount").toLongOrNull()}
                        val value=if(purchase.size==lines.size)moneyText(purchase.sum()) else "montant partiellement renseigné"
                        ui.form=CatalogEditor(action,listOf(CatalogField("Motif",required=true)),
                            "Commande $reference · ${lines.size} ligne(s). Valeur d’achat : $value. Acomptes : $advance. $impact Aucun remboursement ni avoir automatique.\n$quantities") {v -> {
                            if(partial)repository.cancelPurchaseOrderRemainder(op,orderId,v[0],order.optLong("revision"))
                            else repository.setPurchaseOrderStatus(op,orderId,OrderPolicy.CANCELLED,v[0])
                            Unit
                        }}
                    })
                }
                TextButton(enabled=!busy,onClick={
                    val op=newId();val disputed=order.getLong("disputed")==1L
                    ui.form=CatalogEditor(if(disputed)"Lever le litige" else "Signaler un litige",listOf(CatalogField("Motif",required=true))) {v -> {repository.setPurchaseOrderDispute(op,orderId,!disputed,v[0]);Unit}}
                }){Text(if(order.getLong("disputed")==1L)"Lever le litige" else "Signaler un litige")}
                TextButton(enabled=!busy,onClick={
                    val op=newId()
                    ui.form=CatalogEditor("Attente et facture de la commande",listOf(dateField("Date d'arrivée attendue · vide = aucune",order.catalogText("expected_at"),required=false),CatalogField("N° de facture fournisseur",order.catalogText("invoice")),CatalogField("Motif",required=true))) {v -> {repository.updatePurchaseOrder(op,orderId,v[0],v[1],v[2]);Unit}}
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_241bf8d1700a))}
            }
            if(canAccounts && order.catalogText("supplier_id").isNotBlank() && status in OrderPolicy.ACTIVE) {
                TextButton(enabled=!busy,onClick={
                    val op=newId();val receipt=newId();val supplierId=order.catalogText("supplier_id")
                    ui.form=CatalogEditor("Verser un acompte pour cette commande",listOf(moneyField("Montant"),CatalogField("Référence unique du document",required=true),CatalogField("Moyen","CASH",listOf("CASH" to "Espèces","MOBILE_MONEY" to "Mobile Money · constat manuel","CARD" to "Carte · constat manuel")),CatalogField("Motif / référence du constat",required=true),CatalogField("Origine du paiement","CAPITAL",fundingSourceOptions,required=true)),"L'acompte est un paiement versé avant la livraison, rattaché à cette commande : il apparaît ici et dans le compte du fournisseur. Le solde du fournisseur se résorbe par le calcul au fil des achats.") {v ->
                        val amount=parseMoney(v[0])
                        val work: ()->Unit={repository.supplierAccountMove(op,receipt,supplierId,"PAYMENT",amount,v[1],v[2],v[3],orderId,v[4]);Unit};work
                    }
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_8b08c4b441f5))}
            }
        }
        Text("Produits de la commande · ${lines.size}",fontWeight=FontWeight.SemiBold)
        CatalogPaged(lines,{it.getString("id")},{"${it.getString("name")} · ${it.getString("supplier")}\n${qtyText(it.getLong("received"))} / ${qtyText(it.getLong("ordered"))} ${it.getString("unit")} reçus"}){onOpenLine(it.getString("id"))}
        // VF-5 (d): documents de la commande — pro forma, facture
        // fournisseur scannée — en photo ou en import, jamais obligatoires.
        DocumentAttachmentsPanel(commerce,"ORDER",orderId,null,canBuy)
        AttachmentsSection(commerce,view.catalogRows("attachments"),"ORDER",orderId,null,
            "Documents de la commande","Document de la commande · pro forma, facture fournisseur…",canBuy,busy,1200,false) {
            commerce.read(CommerceQuery.Catalog,{ui.view=it},{})
        }
    }
    // The form dialog is hosted by PurchasesScreen (single host per page).
}

/**
 * Achats & réceptions (R1, page 16): the purchase lines and receptions that
 * used to hide inside the Catalogue. Merchant tabs: what is still expected,
 * the followed orders (VF-3), the reception history, and the received lots.
 */
@Composable fun PurchasesScreen(commerce: CommerceViewModel,sector: Int=0) {
    val ui=commerce.workspace.catalog
    val repository=commerce.repository
    val busy=commerce.state.busy
    val canBuy="buy.write" in repository.actor.permissions
    val canReceive="receive.validate" in repository.actor.permissions
    val canWrite="catalog.write" in repository.actor.permissions
    val exportContext=LocalContext.current
    var tab by commerce.workspace.purchaseTab
    fun checkPendingPrice() {
        val sku=ui.pendingPriceSku ?: return
        val item=(ui.view ?: JSONObject()).catalogRows("items").firstOrNull {it.getString("product")==sku}
        ui.pendingPriceSku=null
        if(item!=null && item.getLong("effective_price")==0L)ui.priceTarget=PriceTarget(sku,item.getString("family"),item.getString("family_name"))
    }
    fun refresh(then: (()->Unit)?=null) {
        ui.attempted=true
        if(!commerce.state.busy)commerce.read(CommerceQuery.Catalog,{v ->
            ui.view=v
            if(canWrite && !ui.seedAttempted && v.catalogRows("categories").isEmpty()) {
                ui.seedAttempted=true
                commerce.execute(seedCategoryWork(repository,sector)) {seeded -> if(seeded.commandSucceeded)refresh(then) else then?.invoke()}
            } else then?.invoke()
        },{ui.message=catalogError(it)})
    }
    fun background(work: ()->Unit) {
        if(commerce.state.busy)return
        commerce.execute(work) {result ->
            if(result.commandSucceeded)refresh() else ui.message=catalogError(result.commandError ?: IllegalStateException("CATALOG_FAILED"))
        }
    }
    fun submit(work: ()->Unit) {
        if(commerce.state.busy)return
        ui.message=""
        commerce.execute(work) {result ->
            if(result.commandSucceeded) {
                val wizard=ui.purchase
                if(wizard?.mode=="DIRECT")ui.pendingPriceSku=wizard.product.ifBlank {null}
                val savedFees=wizard?.fees?.filter {it.type.isNotBlank() && it.amount.isNotBlank()}?.map {it.type to it.amount}.orEmpty()
                val savedSupply=wizard?.supply
                // Modification n° 12 : facture fournisseur en attente,
                // capturée avant la remise à zéro du brouillon.
                val savedInvoicePhoto=wizard?.pendingInvoicePath
                val savedInvoiceId=wizard?.pendingInvoiceId
                ui.form?.clear();ui.form=null;ui.purchase?.clear();ui.purchase=null
                ui.promotePhotoPrompt(wizard)
                ui.message=if(result.refreshError==null)"Enregistré." else "Enregistré. L’affichage doit être actualisé ; ne répétez pas l’opération."
                refresh {
                  val feesThenPrice: ()->Unit = {
                    // Frais saisis pendant l'achat (spec §4.1 porte 1) : créés puis
                    // rattachés à la ligne, après l'achat, sans masquer son succès.
                    if(savedFees.isNotEmpty() && savedSupply!=null && "cost.write" in repository.actor.permissions && !commerce.state.busy) {
                        commerce.execute({
                            savedFees.forEachIndexed {i,(type,amountText) ->
                                val sid=newId()
                                repository.addCostSource(newId(),sid,"ACHAT-$savedSupply-$i","DIRECT",type,parseMoney(amountText),todayIso(),todayIso(),null,"Frais saisi pendant l'achat")
                                repository.allocateDirectCost(newId(),newId(),sid,"DIRECT","XAF",mapOf(savedSupply to "1"),"Frais de la ligne d'achat")
                            }
                        }) {feeOutcome ->
                            if(!feeOutcome.commandSucceeded)ui.message="Achat enregistré. Un frais n'a pas été compté : saisissez-le dans « Coûts & prix »."
                            checkPendingPrice()
                        }
                    } else checkPendingPrice()
                  }
                  if(savedInvoicePhoto!=null && savedSupply!=null && !commerce.state.busy) {
                    commerce.execute({attachPendingDocument(exportContext,repository,savedInvoicePhoto,savedInvoiceId ?: newId(),"SUPPLY",savedSupply,"Facture fournisseur")}) {attachOutcome ->
                        if(!attachOutcome.commandSucceeded)ui.message="Enregistré. La photo de la facture n'a pas été jointe : ajoutez-la depuis la fiche de l'achat, section « Documents de cet achat »."
                        feesThenPrice()
                    }
                  } else feesThenPrice()
                }
            } else {
                val error=catalogError(result.commandError ?: IllegalStateException("CATALOG_FAILED"))
                ui.message=error;ui.form?.error=error;ui.purchase?.error=error
            }
        }
    }
    // Modification n° 12 : unités créées et persistées de la boutique,
    // et ajout d'unité sur place (session + persistance) — même patron
    // que dans l'écran Catalogue. (Déclaré après background() : les
    // fonctions locales doivent précéder leur usage dans ce corps.)
    val customUnits=(ui.view ?: JSONObject()).catalogRows("customUnits").map {it.getString("code") to it.getString("label")}
    fun addUnit(pair: Pair<String,String>) {
        if(ui.extraUnits.none {it.first==pair.first})ui.extraUnits.add(pair)
        if(canWrite && customUnits.none {it.first==pair.first} && CatalogPresets.units.none {it.first==pair.first})
            background {repository.saveCustomUnit(newId(),pair.first,pair.second)}
    }
    LaunchedEffect(busy) {if(ui.view==null && !ui.attempted && !busy)refresh()}
    val view=ui.view ?: JSONObject()
    val lines=view.catalogRows("supplies")
    val selected=lines.firstOrNull {it.getString("id")==ui.purchaseSelected}
    val orders=view.catalogRows("orders")
    val selectedOrder=orders.firstOrNull {it.getString("id")==ui.orderSelected}
    var draftConflict by remember {mutableStateOf<SupplyContext?>(null)}
    var pendingDraftDelete by remember {mutableStateOf<SupplyJourneyState?>(null)}
    fun beginContext(context: SupplyContext) {
        val draft=SupplyJourneyState(context.direct).apply {
            supplier=context.supplier;selectedLot=context.lot;returnPage=context.returnPage
            if(context.product.isNotBlank()){this.lines[0].product=context.product;this.lines[0].parts[0].packaging="unit:${context.product}"}
        }
        if(context.direct)ui.directJourney=draft else ui.orderJourney=draft
        ui.supplyKind=context.direct
    }
    LaunchedEffect(ui.view,commerce.workspace.supplyContext) {
        if(ui.view!=null) {
            view.catalogRows("supplyDrafts").forEach {saved ->
                runCatching {SupplyJourneyState.restore(saved.getString("payload"))}.onSuccess {draft ->
                    if(draft.direct && ui.directJourney==null)ui.directJourney=draft
                    if(!draft.direct && ui.orderJourney==null)ui.orderJourney=draft
                }.onFailure {ui.message="Un brouillon n’a pas pu être lu. Il est conservé sans modifier vos achats."}
            }
            commerce.workspace.supplyContext?.let {context ->
                val existing=if(context.direct)ui.directJourney else ui.orderJourney
                if(existing!=null)draftConflict=context else beginContext(context)
                commerce.workspace.supplyContext=null
            }
        }
    }

    val journey=if(ui.supplyKind==true)ui.directJourney else if(ui.supplyKind==false)ui.orderJourney else null
    journey?.let {draft -> SupplyJourney(commerce,draft,view,sector,onClose={ui.supplyKind=null;commerce.workspace.returnFromSupply(draft.returnPage)},onSaved={
        if(draft.direct)ui.directJourney=null else ui.orderJourney=null
        ui.supplyKind=null;ui.message="Approvisionnement enregistré.";refresh();commerce.workspace.returnFromSupply(draft.returnPage)
    });return}
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        OpalinePageHeader("Approvisionnement","Commandez, recevez et décidez : commandé, reçu, accepté et refusé restent distincts.")
        if(canBuy)Button(enabled=!busy,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=JourneyGreen,contentColor=androidx.compose.ui.graphics.Color.White),onClick={if(ui.orderJourney==null)ui.orderJourney=SupplyJourneyState(false);ui.supplyKind=false}){Text(if(ui.orderJourney==null)"+ Créer une commande" else "Reprendre la commande")}
        val labels=listOf("À recevoir","Commandes","Réception","Lots reçus")
        val counts=listOf(lines.count {it.getLong("received")<it.getLong("ordered")},orders.size,lines.count {it.getLong("received")>0},
            lines.groupBy {it.catalogText("lot")}.count {entry -> entry.key.isNotBlank() && entry.value.all {it.getLong("received")==it.getLong("ordered")}})
        labels.indices.chunked(2).forEach {pair ->
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                pair.forEach {index ->
                    val active=tab==index
                    OutlinedButton(modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=6.dp,vertical=6.dp),
                        colors=ButtonDefaults.outlinedButtonColors(containerColor=if(active)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
                        onClick={tab=index;ui.purchaseSelected=null;ui.orderSelected=null}) {
                        Text(labels[index],modifier=Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
                        Surface(color=MaterialTheme.colorScheme.tertiaryContainer,shape=androidx.compose.foundation.shape.CircleShape) {
                            Text(counts[index].toString(),Modifier.padding(horizontal=7.dp,vertical=2.dp),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(enabled=!busy,onClick={refresh()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d7d646faaecb))}
            if(canBuy && canReceive)OutlinedButton(enabled=!busy,onClick={if(ui.directJourney==null)ui.directJourney=SupplyJourneyState(true);ui.supplyKind=true}){Text(if(ui.directJourney==null)"+ Achat direct" else "Reprendre l’achat direct")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(ui.message.isNotBlank())Text(ui.message,fontSize=12.sp)
        val workbench=tabletWorkbenchMode()
        when(tab.coerceIn(0,3)) {
            0,2 -> {
                TabletListDetail(workbench,selected!=null,"Sélectionnez une ligne pour voir la réception et son reliquat.",list={
                    if(tab==2)OpalineField(ui.purchaseQuery,{ui.purchaseQuery=it},"Rechercher un achat, un fournisseur, un lot")
                    val shown=lines.filter {line ->
                        (if(tab==2)line.getLong("received")>0L else line.getLong("received")<line.getLong("ordered")) &&
                        (tab==0 || ("${line.getString("name")} ${line.getString("supplier")} ${line.getString("lot")} ${line.getString("supplier_invoice")}").contains(ui.purchaseQuery,true))
                    }
                    if(tab==0 && shown.isEmpty())OpalineHelp(text="Rien n’est en attente de réception. Lancez un nouvel achat ou retrouvez l’historique dans « Réceptions ».")
                    CatalogPaged(shown,{it.getString("id")},{"${it.getString("name")} · ${it.getString("supplier")}\n${qtyText(it.getLong("received"))} / ${qtyText(it.getLong("ordered"))} ${it.getString("unit")} reçus"}){ui.purchaseSelected=it.getString("id")}
                },detail={selected?.let {SupplyDetail(commerce,it) {ui.purchaseSelected=null}}})
            }
            1 -> {
                var filter by rememberSaveable {mutableStateOf("")}
                var receptionFilter by rememberSaveable {mutableStateOf("")}
                var filtersOpen by rememberSaveable {mutableStateOf(false)}
                var supplierFilter by rememberSaveable {mutableStateOf("")}
                var lotFilter by rememberSaveable {mutableStateOf("")}
                var articleFilter by rememberSaveable {mutableStateOf("")}
                var dateFilter by rememberSaveable {mutableStateOf("")}
                TabletListDetail(workbench,selectedOrder!=null,"Sélectionnez une commande pour ouvrir son suivi.",list={
                    OpalineField(filter,{filter=it},"Rechercher : référence, date, fournisseur, lot, produit ou variante")
                    val groupsByOrder=orders.associate { order -> order.getString("id") to orderSupplies(view,order.getString("id")) }
                    fun lotKey(line: JSONObject)=line.catalogText("lot_reference").ifBlank {line.catalogText("lot")}
                    fun options(values: List<String>)=listOf("" to "Tous") + values.filter {it.isNotBlank()}.distinct().sorted().map {it to it}
                    val activeCount=listOf(supplierFilter,lotFilter,articleFilter,dateFilter,receptionFilter).count {it.isNotBlank()}
                    TextButton(onClick={filtersOpen=!filtersOpen}) {
                        Text((if(filtersOpen) "Masquer les filtres" else "Filtres") + (if(activeCount>0) " ($activeCount)" else ""))
                    }
                    if(filter.isNotBlank() || activeCount>0)TextButton(onClick={
                        filter=""; supplierFilter=""; lotFilter=""; articleFilter=""; dateFilter=""; receptionFilter=""
                    }) {Text("Effacer la recherche et les filtres")}
                    val selectedDay=DateEntry.toIso(dateFilter)
                    val invalidDay=dateFilter.isNotBlank() && selectedDay==null
                    if(filtersOpen) {
                        OpalineDateField(dateFilter,{dateFilter=it},"Date de commande",example="JJ/MM/AAAA")
                        SearchCreateChoice("Article ou variante",options(groupsByOrder.values.flatten().map {it.catalogText("name")}),articleFilter,{articleFilter=it})
                        SearchCreateChoice("Fournisseur",options(orders.map {it.catalogText("supplier_name")}),supplierFilter,{supplierFilter=it})
                        SearchCreateChoice("Lot",options(groupsByOrder.values.flatten().map {lotKey(it)}),lotFilter,{lotFilter=it})
                        SearchCreateChoice("Statut de réception",listOf("" to "Tous","NONE" to "Pas reçue","PARTIAL" to "Partielle","FULL" to "Complète"),receptionFilter,{receptionFilter=it})
                    }
                    if(invalidDay && !filtersOpen)OpalineHelp(text="Ouvrez les filtres pour corriger la date de commande.")
                    val visibleOrders=if(invalidDay) emptyList() else orders.filter {order ->
                        val groups=groupsByOrder[order.getString("id")].orEmpty()
                        val tag=when {
                            groups.isNotEmpty() && groups.all {it.getLong("received")==it.getLong("ordered")} -> "FULL"
                            groups.any {it.getLong("received")>0} -> "PARTIAL"
                            else -> "NONE"
                        }
                        val query=(listOf("reference","ordered_at","supplier_name","invoice").map {order.catalogText(it)}+groups.flatMap {group ->
                            listOf("name","lot","lot_reference","native_pack").map {group.catalogText(it)}
                        }).joinToString(" ")
                        (receptionFilter.isBlank() || receptionFilter==tag) && query.contains(filter.trim(),ignoreCase=true) &&
                        (supplierFilter.isBlank() || supplierFilter==order.catalogText("supplier_name")) &&
                        OrderBrowseFilter.matchesDay(selectedDay,order.catalogText("ordered_at")) &&
                        ((lotFilter.isBlank() && articleFilter.isBlank()) || groups.any { line ->
                            OrderBrowseFilter.matchesLine(lotFilter,articleFilter,lotKey(line),line.catalogText("name"))
                        })
                    }
                    if(visibleOrders.isEmpty())OpalineHelp(text="Aucune commande ne correspond à cet affichage.")
                    CatalogPaged(visibleOrders,{it.getString("id")},{order ->
                        val reception=orderReception(view,order.getString("id"))
                        val expected=orderExpected(order)
                        (order.catalogText("reference").takeIf {ref -> ref.isNotBlank()}?.let {"$it · "} ?: "") +
                        "${order.catalogText("supplier_name").ifBlank {"Fournisseur"}} · ${OrderPolicy.label(order.catalogText("status"))}\n" +
                        "${orderSupplies(view,order.getString("id")).size} produit(s) · ${OrderPolicy.receptionLabel(reception)}" +
                        (expected?.let {" · attendue le ${DateEntry.formatFr(it)}"} ?: "") +
                        (if(orderIsLate(view,order))" · EN RETARD" else "") +
                        (if(order.getLong("disputed")==1L)" · LITIGE" else "") +
                        (if(order.getLong("advance_total")>0)" · acompte ${moneyText(order.getLong("advance_total"))}" else "")
                    }){ui.orderSelected=it.getString("id")}
                },detail={selectedOrder?.let {OrderDetail(commerce,it,{ui.orderSelected=null}) {lineId -> tab=2;ui.purchaseSelected=lineId}}})
            }
            3 -> {
                val byLot=lines.groupBy {it.getString("lot")}
                val lots=view.catalogRows("lots").filter {lot ->
                    byLot[lot.getString("id")]?.let {groups ->groups.isNotEmpty() && groups.all {it.getLong("received")==it.getLong("ordered")}}==true
                }
                val lot=lots.firstOrNull {it.getString("id")==ui.lotFilter}
                TabletListDetail(workbench,lot!=null,"Sélectionnez un lot pour voir ses achats.",list={
                    CatalogPaged(lots,{it.getString("id")},{lotDisplayName(it)+" · "+lines.count {l->l.getString("lot")==it.getString("id")}+" achat(s)"}){ui.lotFilter=it.getString("id")}
                },detail={
                    val activeLot=requireNotNull(lot)
                    TextButton(onClick={ui.lotFilter=""}){Text(androidx.compose.ui.res.stringResource(R.string.ui_658fcebc52fd))}
                    OpalineCard(Modifier.fillMaxWidth()) {
                        // Modification n° 12 (point 5) : le lot se
                        // présente par sa référence générée ; un ancien
                        // nom tapé reste affiché en dessous, jamais
                        // perdu. Le nom ne se saisit plus nulle part.
                        Text(activeLot.catalogText("reference").ifBlank {activeLot.catalogText("label")}.ifBlank {"Lot"},fontWeight=FontWeight.Bold)
                        if(activeLot.catalogText("reference").isNotBlank() && activeLot.catalogText("label").isNotBlank() && activeLot.catalogText("label")!=activeLot.catalogText("reference"))
                            Text(activeLot.catalogText("label"),fontSize=12.sp)
                        if(activeLot.catalogText("notes").isNotBlank())Text(activeLot.catalogText("notes"),fontSize=12.sp)
                        if(canBuy)TextButton(enabled=!busy,onClick={commerce.workspace.openSupply(false,lot=activeLot.getString("id"))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_841811c5640b))}
                        if(canBuy && canReceive)TextButton(enabled=!busy,onClick={commerce.workspace.openSupply(true,lot=activeLot.getString("id"))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_dc4e94c595c8))}
                        if(canBuy)TextButton(enabled=!busy,onClick={
                            val op=newId();val id=activeLot.getString("id")
                            val keptLabel=activeLot.catalogText("label").ifBlank {activeLot.catalogText("reference")}.ifBlank {"Lot"}
                            ui.form=CatalogEditor("Note du lot",listOf(CatalogField("Note",activeLot.catalogText("notes")),CatalogField("Motif",required=true))) {v -> {repository.editPurchaseLot(op,id,keptLabel,v[0].ifBlank {null},v[1]);Unit}}
                        }){Text(androidx.compose.ui.res.stringResource(R.string.ui_fc3774e41191))}
                    }
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_19d8edea155a),fontWeight=FontWeight.SemiBold)
                    CatalogPaged(lines.filter {it.getString("lot")==activeLot.getString("id")},{it.getString("id")},{"${it.getString("name")} · ${it.getString("supplier")}\n${qtyText(it.getLong("received"))} / ${qtyText(it.getLong("ordered"))} ${it.getString("unit")} reçus"}){tab=2;ui.purchaseSelected=it.getString("id")}
                })
            }
        }
    }
    ui.form?.let {form -> CatalogEditorDialog(form,busy,{if(ui.form===form) {form.clear();ui.form=null}},{submit(it)})}
    if(canBuy && ui.supplyKind==null) {
        ui.directJourney?.let {draft -> TextButton(enabled=!busy,onClick={pendingDraftDelete=draft}){Text(androidx.compose.ui.res.stringResource(R.string.ui_b6dfb6cd1c4f))}}
        ui.orderJourney?.let {draft -> TextButton(enabled=!busy,onClick={pendingDraftDelete=draft}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3b7cc04e6129))}}
    }
    pendingDraftDelete?.let {draft -> AlertDialog(onDismissRequest={if(!busy)pendingDraftDelete=null},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_02cbecd57096))},text={Text(androidx.compose.ui.res.stringResource(R.string.ui_0b8215d60833))},confirmButton={TextButton(enabled=!busy,onClick={
        commerce.execute({repository.discardSupplyDraft(if(draft.direct)"DIRECT" else "ORDER",draft.operation)}) {result ->
            if(result.commandSucceeded){if(draft.direct)ui.directJourney=null else ui.orderJourney=null;pendingDraftDelete=null;refresh()}
            else ui.message=catalogError(result.commandError ?: IllegalStateException("DRAFT_DELETE_FAILED"))
        }
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_23fca70a939b))}},dismissButton={TextButton(enabled=!busy,onClick={pendingDraftDelete=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_869e92a490d9))}})}
    draftConflict?.let {context -> AlertDialog(onDismissRequest={draftConflict=null},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_c53d54a3497b))},text={Text(androidx.compose.ui.res.stringResource(R.string.ui_a1fd1e2fab90))},confirmButton={TextButton(onClick={ui.supplyKind=context.direct;draftConflict=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_b39a0e79a0df))}},dismissButton={TextButton(onClick={draftConflict=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_461a09d11952))}})}
    ui.purchase?.let {wizard -> PurchaseWizardDialog(wizard,view,busy,canReceive,sector,(customUnits+ui.extraUnits).distinctBy {it.first},
        {pair -> addUnit(pair)},"cost.write" in repository.actor.permissions,
        {build -> background(build(repository))},{ui.message=it},{wizard.clear();ui.purchase=null}) {work ->submit(work(repository))}}
    ui.priceTarget?.let {target -> PriceDecisionDialog(commerce,target,view,{ui.priceTarget=null},{ui.priceTarget=null;refresh()})}
    ProductPhotoPrompt(commerce) {refresh()}
}
