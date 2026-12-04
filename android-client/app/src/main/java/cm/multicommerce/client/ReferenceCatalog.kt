package cm.multicommerce.client
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/** Per-store extensions. No product identity or conversion is changed by a suggestion. */
@Composable fun ReferenceCatalogPanel(commerce: CommerceViewModel) {
 val ui=commerce.workspace.governance;val repo=commerce.repository;val busy=commerce.state.busy
 var expanded by remember {mutableStateOf(false)};var selected by remember {mutableStateOf<JSONObject?>(null)}
 var form by remember {mutableStateOf<CatalogEditor?>(null)};var message by remember {mutableStateOf("")}
 var query by remember {mutableStateOf("")};var archived by remember {mutableStateOf(false)};var page by remember {mutableIntStateOf(0)}
 val rights=repo.actor.permissions
 val typeOptions=buildList {
  if("catalog.write" in rights)addAll(listOf("FORMAT" to "Nom de conditionnement","ATTRIBUTE" to "Caractéristique de variante","VALUE" to "Valeur de caractéristique"))
  if("buy.write" in rights)add("SUPPLIER" to "Type de fournisseur")
  if("cost.write" in rights)add("CHARGE" to "Type de charge")
 }
 fun refresh(){commerce.read(CommerceQuery.References,{ui.references=it},{message=governanceError(it)})}
 fun add() {
  val op=newId()
  form=CatalogEditor("Ajouter un choix partagé",listOf(
   CatalogField("Type",typeOptions.first().first,typeOptions,required=true),
   CatalogField("Caractéristique parente · seulement pour une valeur"),
   CatalogField("Libellé",required=true),CatalogField("Motif",required=true)
  ),"Le choix devient réutilisable sans créer de produit ni de stock."){v ->
   val type=if(v[0] in setOf("SUPPLIER","CHARGE"))"VALUE" else v[0]
   val parent=when(v[0]){"SUPPLIER" -> "@SUPPLIER_TYPE";"CHARGE" -> "@LOT_CHARGE";"VALUE" -> v[1].trim();else -> ""}
   val work: ()->Unit={repo.saveReferenceChoice(op,type,parent,v[2],-1,true,v[3]);Unit};work
  }
 }
 fun status(row: JSONObject) {
  val op=newId();val restore=row.getInt("active")==0
  val kind=row.getString("kind");val parent=row.getString("parent");val value=row.getString("value");val rev=row.getLong("revision")
  form=CatalogEditor(if(restore)"Réactiver le choix" else "Archiver le choix",listOf(CatalogField("Motif",required=true)),
   "$value · Les produits et documents existants ne sont pas modifiés."){v ->
   val work: ()->Unit={
    if(restore)repo.ownerSetReferenceStatus(op,kind,parent,value,rev,true,v[0])
    else repo.ownerRemoveReferenceChoice(op,kind,parent,value,rev,v[0]);Unit
   };work
  }
 }
 fun label(row: JSONObject): String = when(row.catalogText("parent")) {
  "@SUPPLIER_TYPE" -> "Type de fournisseur";"@LOT_CHARGE" -> "Type de charge"
  else -> when(row.getString("kind")){"FORMAT" -> "Nom de conditionnement";"ATTRIBUTE" -> "Caractéristique de variante";else -> "Valeur · ${row.catalogText("parent")}"}
 }
 Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
  TextButton(onClick={expanded=!expanded;if(expanded)refresh()}){Text(if(expanded)"Fermer les choix du catalogue" else "Gérer les choix du catalogue")}
  if(expanded) {
   Text(androidx.compose.ui.res.stringResource(R.string.ui_d8b8c6b51051),style=MaterialTheme.typography.titleMedium)
   Text(androidx.compose.ui.res.stringResource(R.string.ui_7cdde82aa37e))
   if(typeOptions.isNotEmpty())JourneyAdd("Ajouter un choix",!busy){add()}
   OpalineField(query,{query=it;page=0},"Rechercher un choix")
   Row {Text("Afficher les archives",Modifier.weight(1f));Switch(archived,{archived=it;page=0})}
   val rows=ui.references?.catalogRows("choices").orEmpty().filter {row ->
    val parent=row.catalogText("parent")
    (!parent.startsWith("@") || parent in setOf("@SUPPLIER_TYPE","@LOT_CHARGE")) &&
      (archived || row.getInt("active")==1) && (row.getString("value")+" "+label(row)).contains(query.trim(),ignoreCase=true)
   }
   val current=page.coerceIn(0,((rows.size-1)/20).coerceAtLeast(0))
   if(rows.isEmpty())Text("Aucun choix correspondant.")
   rows.drop(current*20).take(20).forEach {row ->
    val permission=when(row.catalogText("parent")){"@SUPPLIER_TYPE" -> "buy.write";"@LOT_CHARGE" -> "cost.write";else -> "catalog.write"}
    JourneyCompactRow(row.getString("value"),label(row)+if(row.getInt("active")==0)" · Archivé" else "") {
     JourneyInfo {selected=row}
     if(repo.actor.role=="OWNER" && permission in rights)JourneyActions(enabled=!busy,onRemove={status(row)},removeLabel=if(row.getInt("active")==0)"Réactiver" else "Archiver")
    }
   }
   if(rows.size>20)Row {
    TextButton(enabled=current>0,onClick={page=current-1}){Text("Précédent")}
    TextButton(enabled=(current+1)*20<rows.size,onClick={page=current+1}){Text("Suivant")}
   }
   OpalineError(message)
  }
 }
 selected?.let {row ->OpalineDialog(onDismissRequest={selected=null},title={Text(row.getString("value"))},text={
  Column {Text(label(row));Text(if(row.getInt("active")==0)"Archivé" else "Actif");Text("Dernière mise à jour : ${row.catalogText("at").take(10)}")}
 },confirmButton={TextButton(onClick={selected=null}){Text("Fermer")}})}
 form?.let {draft ->CatalogEditorDialog(draft,busy,{if(!busy){draft.clear();form=null}},{work ->commerce.execute(work){result ->
  if(result.commandSucceeded){draft.clear();form=null;refresh()}else {message=governanceError(result.commandError ?: IllegalStateException("SAVE_FAILED"));draft.error=message}
 }})}
}

@Composable fun rememberReferenceChoices(commerce: CommerceViewModel): List<JSONObject> {
 var rows by remember(commerce.repository.actor.store){mutableStateOf<List<JSONObject>>(emptyList())}
 LaunchedEffect(commerce.repository.actor.store){commerce.read(CommerceQuery.References,{rows=it.catalogRows("choices").filter {r ->r.getInt("active")==1}},{})}
 return rows
}
