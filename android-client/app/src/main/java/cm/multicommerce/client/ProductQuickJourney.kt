package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable fun ProductQuickJourney(commerce: CommerceViewModel,categories: List<JSONObject>,sector: Int,
    onDismiss: ()->Unit,existingUnits:List<Pair<String,String>> = emptyList(),onCreated: (List<String>)->Unit) {
    val repo=commerce.repository;val busy=commerce.state.busy
    var page by remember {mutableIntStateOf(0)}
    var name by remember {mutableStateOf("")};var category by remember {mutableStateOf("")}
    var unit by remember {mutableStateOf(if(sector==0)"portion" else "pièce")}
    var brand by remember {mutableStateOf("")};var model by remember {mutableStateOf("")}
    var segment by remember {mutableStateOf("")};var error by remember {mutableStateOf("")}
    var categoryName by remember {mutableStateOf("")};var addCategory by remember {mutableStateOf(false)}
    val localCategories=remember {mutableStateListOf<Pair<String,String>>()}
    val localUnits=remember {mutableStateListOf<Pair<String,String>>()}
    var unitDialog by remember {mutableStateOf(false)}
    var unitName by remember {mutableStateOf("")}
    var unitError by remember {mutableStateOf("")}
    val refs=rememberReferenceChoices(commerce)
    var variants by remember {mutableStateOf<List<Pair<String,Map<String,String>>>>(emptyList())}
    var variantBuilder by remember {mutableStateOf(false)}
    val operation=remember {newId()};val family=remember {newId()};val sku=remember {newId()}
    JourneyFrame("Créer un produit",listOf("Identité et unité","Détails facultatifs"),page,busy,error=error,preserveTopBar=true,
        onBack={page=0},onClose=onDismiss,onNext={
            if(name.isBlank() || unit.isBlank())error="Donnez un nom au produit et choisissez son unité de stock."
            else if(page==0){page=1;error=""}
            else commerce.execute({repo.createFamily(operation,family,sku,name,unit,0,category.ifBlank {null},brand.ifBlank {null},model.ifBlank {null},segment.ifBlank {null},variants);Unit}) {result ->
                if(result.commandSucceeded)onCreated(variants.map {it.first}.ifEmpty {listOf(sku)}) else error=catalogError(result.commandError ?: IllegalStateException("Création impossible"))
            }
        },nextLabel=if(page==0)"Continuer" else "Créer le produit",summary={Text(name.ifBlank {"Nouveau produit"});Text("Unité de stock : $unit");Text(androidx.compose.ui.res.stringResource(R.string.ui_823e4310e246))}) {
        if(page==0) {
            OpalineField(name,{name=it},"Nom du produit")
            SearchCreateChoice("Catégorie · facultative",(listOf("" to "Sans catégorie")+categories.filter {it.optInt("archived")==0}.map {it.getString("id") to it.getString("name")}+localCategories).distinctBy {it.first},category,{category=it},!busy,{addCategory=true})
            SearchCreateChoice("Unité de stock *",(CatalogPresets.units+existingUnits+localUnits).distinctBy {it.first},unit,{unit=it},!busy,{unitDialog=true;unitError=""})
            OpalineHelp(text="L’unité de stock est la plus petite unité suivie : pièce, kilogramme, mètre ou litre. Un carton de 24 pièces est un conditionnement, pas une unité de stock.")
        } else {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_a22c922f069c))
            OpalineField(brand,{brand=it},"Marque · facultative")
            OpalineField(model,{model=it},"Modèle · facultatif")
            if(sector==2)CatalogChoice(CatalogField("Public",choices=listOf("" to "Non précisé")+CatalogPresets.segments.map {it to it},createLabel="+ Autre public",onCreate={it}),segment,{segment=it})
            OutlinedButton(enabled=!busy,onClick={variantBuilder=true}){Text(if(variants.isEmpty())"Composer des variantes · facultatif" else "Modifier les ${variants.size} variantes")}
            if(variants.isNotEmpty()) {
                variants.forEach {(_,attrs) ->Text(attrs.values.joinToString(" · "))}
                TextButton(enabled=!busy,onClick={variants=emptyList()}){Text("Créer sans variante")}
            }
        }
    }
    if(addCategory)OpalineDialog(onDismissRequest={if(!busy)addCategory=false},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_dcecb6425e9e))},text={OpalineField(categoryName,{categoryName=it},"Nom de la catégorie")},confirmButton={Button(enabled=!busy && categoryName.isNotBlank(),onClick={
        val id=newId();commerce.execute({repo.saveCategory(newId(),id,categoryName,null,"Création pendant un produit");Unit}) {result ->
            if(result.commandSucceeded){localCategories.add(id to categoryName);category=id;addCategory=false;categoryName=""}
            else error=catalogError(result.commandError ?: IllegalStateException("Création impossible"))
        }
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_969418f4d5ae))}},dismissButton={TextButton(enabled=!busy,onClick={addCategory=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
    if(unitDialog)OpalineDialog(onDismissRequest={if(!busy)unitDialog=false},title={Text("Nouvelle unité de stock")},text={
        Column {OpalineField(unitName,{unitName=it},"Nom de l’unité *");OpalineError(unitError)}
    },confirmButton={Button(enabled=!busy && runCatching {CatalogPolicy.label(unitName)}.isSuccess,onClick={
        val clean=CatalogPolicy.label(unitName);val code=clean.lowercase(java.util.Locale.ROOT)
        if((CatalogPresets.units+existingUnits+localUnits).any {it.first==code}){unit=code;unitName="";unitDialog=false}
        else commerce.execute({repo.saveCustomUnit(newId(),code,clean);Unit}) {result ->
            if(result.commandSucceeded){localUnits.add(code to clean);unit=code;unitName="";unitDialog=false}
            else unitError=catalogError(result.commandError ?: IllegalStateException("Création impossible"))
        }
    }){Text("Créer et sélectionner")}},dismissButton={TextButton(enabled=!busy,onClick={unitDialog=false}){Text("Annuler")}})
    if(variantBuilder)VisualVariantBuilder(variantReferences(refs),{variantBuilder=false},initial=variants.map {it.second}) {drafts ->
        variants=drafts.map {newId() to it.attributes};variantBuilder=false
    }

}


internal fun variantReferences(refs:List<JSONObject>):Map<String,List<String>> = refs.filter {it.catalogText("kind")=="VALUE" && !it.catalogText("parent").startsWith("@")}
    .groupBy({it.catalogText("parent")},{it.catalogText("value")})

@Composable internal fun VariantQuickDialog(commerce:CommerceViewModel,product:JSONObject,onDismiss:()->Unit,onCreated:(List<String>)->Unit) {
    val refs=rememberReferenceChoices(commerce)
    var error by remember {mutableStateOf("")}
    VisualVariantBuilder(variantReferences(refs),onDismiss,busy=commerce.state.busy,error=error) {drafts ->
        val rows=drafts.map {newId() to it.attributes};val op=newId()
        commerce.execute({commerce.repository.createCatalogVariants(op,product.getString("family"),rows);Unit}) {result ->
            if(result.commandSucceeded)onCreated(rows.map {it.first})
            else error=catalogError(result.commandError ?: IllegalStateException("Création impossible"))
        }
    }
}
