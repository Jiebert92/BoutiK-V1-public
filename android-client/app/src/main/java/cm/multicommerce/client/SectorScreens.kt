package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import org.json.JSONArray
import java.time.LocalDate

class SectorWorkspace {
 var view by mutableStateOf<JSONObject?>(null)
 var attempted by mutableStateOf(false)
 var tab by mutableIntStateOf(0)
 var selected by mutableStateOf<String?>(null)
 var query by mutableStateOf("")
 var message by mutableStateOf("")
 var form by mutableStateOf<CatalogEditor?>(null)
 var composition by mutableStateOf<SectorComposition?>(null)
 var result by mutableStateOf<JSONObject?>(null)
 var photo by mutableStateOf<android.graphics.Bitmap?>(null)
 var photoTarget by mutableStateOf<Pair<String,String?>?>(null)
 val chosen=mutableStateListOf<String>()
 // Graphical floor plan (sector 0): current zone, organise mode, focused
 // table/seat, group selection in progress and open group detail.
 var floorZone by mutableStateOf<String?>(null)
 var floorOrganize by mutableStateOf(false)
 var floorTable by mutableStateOf<String?>(null)
 // Défaut n° 6 : le panneau d'actions de la table touchée s'ouvre en
 // dialogue sur les présentations étroites (le panneau sous le plan y
 // était hors écran, donc invisible au toucher).
 var floorTableOpen by mutableStateOf(false)
 var floorSeat by mutableStateOf<Pair<String,Int>?>(null)
 var floorMove by mutableStateOf<Pair<String,Int>?>(null)
 var floorGenerator by mutableStateOf(false)
 var floorSelecting by mutableStateOf(false)
 val floorSelection=mutableStateListOf<String>()
 var floorGroup by mutableStateOf<String?>(null)
 fun clear(){form?.clear();form=null;composition?.clear();composition=null;view=null;attempted=false;selected=null;query="";message="";tab=0;chosen.clear();result=null;photo=null;photoTarget=null;floorZone=null;floorOrganize=false;floorTable=null;floorTableOpen=false;floorSeat=null;floorMove=null;floorGenerator=false;floorSelecting=false;floorSelection.clear();floorGroup=null}
}
class SectorComposition(val kind: String,val id: String=newId()) {
 var label by mutableStateOf("")
 var output by mutableStateOf("")
 var quantity by mutableStateOf("1")
 var price by mutableStateOf("0")
 var selected by mutableStateOf("")
 var componentQuantity by mutableStateOf("1")
 var error by mutableStateOf("")
 val lines=mutableStateListOf<Pair<String,Long>>()
 fun clear(){label="";output="";quantity="";price="";selected="";componentQuantity="";lines.clear();error=""}
}
fun sectorError(t: Throwable): String=when(t.message){
 "PREPARATION_NOT_READY"->"Une préparation n’est pas encore prête. Terminez ses étapes dans la file de préparation avant de servir la place."
 "PREPARATION_RULE_REQUIRED"->"Configurez d’abord le service de ce produit dans les réglages de préparation."
 "PREPARATION_STATION_INVALID"->"La station doit être active et compatible avec la préparation du produit."
 "PREPARATION_RULE_CHANGED"->"La règle ou la station a changé. Actualisez puis vérifiez la destination."
 "PREPARATION_MANUAL_ROUTE_FORBIDDEN"->"Le circuit ne peut pas remplacer la règle du produit. Actualisez la commande."
 "PREPARATION_STATION_DUPLICATE"->"Ce nom de station existe déjà dans cet établissement."
 "PREPARATION_STATION_LIMIT"->"La limite de 32 stations par établissement est atteinte."
 "PREPARATION_STATION_IN_USE"->"Réaffectez les produits et terminez les commandes de cette station avant de changer son type ou de la désactiver."

 "FLOOR_ACTIVE_CHAIR_TRANSFER"->"Terminez les séances des deux tables avant de transférer une chaise. Pour déplacer un client et ses consommations, utilisez le mode Service."
 "FLOOR_CAPACITY_INVALID"->"La table de destination peut recevoir au maximum 24 chaises."
 "FLOOR_NO_CHAIR_SPACE"->"Aucun emplacement libre autour de cette table. Réorganisez ses chaises."
 "FLOOR_SAME_TABLE"->"Choisissez une autre table pour transférer la chaise."
 "FLOOR_ACTIVE_TABLE_STRUCTURE"->"Une séance est ouverte : terminez-la avant de renommer la table, changer sa zone ou sa capacité. Le déplacement graphique reste possible."
 "FLOOR_DUPLICATE_TABLE_LABEL"->"Ce nom de table existe déjà dans cet établissement. Choisissez un nom unique."
 "FLOOR_NO_TABLES_TO_ADD"->"La zone contient déjà ce nombre de tables. Augmentez le total souhaité."
 "FLOOR_ZONE_EXISTS"->"Cette zone existe déjà. Sélectionnez-la dans la liste."

 "SECTOR_FEFO_PRIORITY"->"Un lot à date plus proche est disponible. Sélectionnez-le d’abord."
 "SECTOR_REVISION","SECTOR_SESSION_CHANGED","SECTOR_ORDER_CHANGED"->"Le dossier a changé. Actualisez avant de recommencer."
 "SECTOR_UNSETTLED_ORDERS"->"Des commandes restent à servir, régler ou annuler."
 "SECTOR_ORDER_NOT_SERVED"->"Seules les lignes servies peuvent être réglées."
 "SECTOR_EXPIRY_EXTENSION_FORBIDDEN"->"La nouvelle date ne peut pas prolonger la date déjà connue."
 "SECTOR_OUTPUT_UNIT"->"Choisissez un produit dont l’unité de base est la portion ou la pièce."
 "SECTOR_CONFIG_LOCKED"->"La granularité de cet établissement est déjà verrouillée."
 "SECTOR_RECIPE_PRECISION"->"Cette recette exige une unité de base plus petite. Aucun arrondi de stock n’a été effectué."
 "SECTOR_SEAT_OCCUPIED"->"Cette place est déjà occupée."
 "SECTOR_SEAT_HAS_ORDERS"->"Cette place a des commandes non réglées : réglez-la ou déplacez-la avant de la libérer."
 "SECTOR_SEAT_UNKNOWN"->"Cette place n’a pas de service en cours."
 "SECTOR_SEAT_NO_ORDERS"->"Aucune commande à servir pour cette place."
 "SECTOR_SEAT_RANGE"->"Numéro de place hors de la capacité de la table."
 "SECTOR_SEAT_CHANGED"->"La place a été modifiée entre-temps ; actualisez le plan."
 "SECTOR_TABLE_POSITION"->"Position de table invalide sur le plan."
 "FLOOR_MOVE_MODE"->"Choisissez le type de déplacement."
 "FLOOR_MOVE_NO_PERSON"->"Aucune personne n’est installée à cette place. Vous pouvez transférer ses lignes uniquement."
 "FLOOR_MOVE_SELECTION"->"Vérifiez les lignes à transférer pour le mode choisi."
 "FLOOR_MOVE_CHANGED"->"La place ou ses commandes ont changé. Rouvrez le déplacement et vérifiez à nouveau."
 "FLOOR_MOVE_GROUP_BOUNDARY"->"Les places relèvent d’additions de groupe différentes. Dissolvez le groupe avant de transférer entre payeurs."
 "FLOOR_MOVE_MERGE_CONFIRM"->"Confirmez l’ajout de lignes à une place déjà en cours."
 "FLOOR_MOVE_SAME_PLACE"->"Choisissez une autre place d’arrivée."
 "FLOOR_MOVE_USE_PLAN"->"Pour une séance de table, utilisez le déplacement depuis une place sur le plan de salle."
 "FLOOR_SESSION_OCCUPIED"->"Des personnes sont encore installées. Libérez les places avant de clôturer la séance."
 "FLOOR_TEMP_SEAT_IN_USE"->"Une place à retirer est occupée, liée à un groupe ou porte des commandes. Libérez-la ou déplacez la personne avant de réduire la capacité."
 "FLOOR_TABLE_GROUP_INVALID"->"Choisissez de deux à douze tables distinctes."
 "FLOOR_TABLE_GROUP_ACTIVE"->"Ces tables ont une addition commune. Ouvrez leur groupe pour facturer ou dissoudre le regroupement."
 "FLOOR_GROUP_BILL_CHANGED"->"L’addition a changé. Fermez le paiement, actualisez puis vérifiez le nouveau total."
 "FLOOR_CAPACITY_INVALID"->"La capacité de séance doit être comprise entre 0 et 24 places."
 "SECTOR_GROUP_MEMBERS"->"Un groupe réunit au moins deux places en cours de service."
 "SECTOR_GROUP_ALREADY"->"Une des places appartient déjà à un groupe."
 "SECTOR_GROUP_UNKNOWN"->"Ce groupe n’existe plus."
 "SECTOR_GROUP_COLOR"->"Couleur de groupe invalide."
 "SALE_PACK_TARIFF_CHANGED"->"Le tarif a changé. Actualisez la commande avant de la confirmer."
 "SECTOR_GROUP_PAYMENT_INCOMPLETE"->"Les paiements saisis ne couvrent pas le total du groupe."
 "FLOOR_TABLE_OVERLAP"->"Pas assez d’espace : cette table chevauche une autre. Le plan précédent est conservé."
 "FLOOR_PLAN_FULL"->"Pas assez de place dans cette zone. Ajoutez moins de tables ou créez une autre zone."
 else->if(t.message?.startsWith("SECTOR_")==true)"Opération refusée : vérifiez la sélection, les quantités et l’état du dossier." else commercialError(t)
}
@Composable fun SectorScreen(commerce: CommerceViewModel,sector: Int,onPage: (Int)->Unit) {
 val ui=commerce.workspace.sectors;val repo=commerce.repository;val rights=repo.actor.permissions;val busy=commerce.state.busy
 fun refresh(){ui.attempted=true;if(!commerce.state.busy)commerce.read(CommerceQuery.Sectors,{ui.view=it},{ui.message=sectorError(it)})}
 fun submit(work: ()->Unit){if(commerce.state.busy)return;commerce.execute(work){outcome->if(outcome.commandSucceeded){ui.form?.clear();ui.form=null;ui.composition?.clear();ui.composition=null;ui.chosen.clear();ui.message="Opération enregistrée et tracée.";refresh()}else{val text=sectorError(outcome.commandError ?: IllegalStateException("SECTOR_FAILED"));ui.message=text;ui.form?.error=text;ui.composition?.error=text}}}
 val context=LocalContext.current
 // VF-5: l'ancien sélecteur de fichier sectoriel est remplacé par le
 // mécanisme unique (AttachmentsSection : appareil photo + import) ;
 // attachSectorPhoto reste l'entrée moteur historique, raccordée à la
 // table générique des attaches.
 LaunchedEffect(busy){if(ui.view==null && !ui.attempted && !busy)refresh()}
 val view=ui.view ?: JSONObject();val supplies=view.catalogRows("supplies");val products=view.catalogRows("products")
 val docs=view.catalogRows("documents");val sessions=view.catalogRows("sessions");val orders=view.catalogRows("orders")
 var automaticOrder by remember {mutableStateOf<Triple<String,String,Boolean>?>(null)}
 var preparationProduct by remember {mutableStateOf<String?>(null)}
 var preparationError by remember {mutableStateOf("")}
 fun preparationWork(work: ()->Unit,done: ()->Unit) {
     if(commerce.state.busy)return
     ui.message="";preparationError=""
     commerce.execute(work) {result ->
         if(result.commandSucceeded){done();ui.message="Opération de service enregistrée.";refresh()}
         else {preparationError=sectorError(result.commandError ?: IllegalStateException("PREPARATION_SAVE_FAILED"));ui.message=preparationError}
     }
 }
 val today=LocalDate.now().toString()
 fun field(label: String,value: String="",required: Boolean=true)=CatalogField(label,value,required=required)
 fun choices(label: String,items: List<Pair<String,String>>,initial: String="",required: Boolean=true)=CatalogField(label,initial,items,required)
 fun supplyField()=choices("Article et approvisionnement",supplies.filter {it.getLong("available")>0}.map {it.getString("id") to "${it.getString("name")} · ${qtyText(it.getLong("available"))} ${it.getString("unit")} · ${it.getString("id").take(8)}"})
 fun productField()=choices("Produit / variante",products.map {it.getString("product") to it.getString("name")})
 fun reason()=field("Motif","Opération métier")
 fun edit(title: String,action: String,fields: List<CatalogField>,help: String="",build: (List<String>)->JSONObject){val op=newId();ui.form=CatalogEditor(title,fields,help){values->val payload=build(values).toString();val work: ()->Unit={repo.sectorCommand(op,action,payload);Unit};work}}
 val names=listOf("Bar & Restaurant","Quincaillerie","Mode & Shopping","Téléphonie & High-Tech","Alimentation & Supérette")
 val tabs=when(sector){0->listOf("Salle","Préparation","Emballages","Réglages");1->listOf("Découpes","Catalogue","Rendements");2->listOf("Variantes","Détails");3->listOf("Appareils","Packs");else->listOf("Lots fabricant","Contrôles")}
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  OpalinePageHeader(names[sector.coerceIn(0,4)],"Des parcours adaptés, avec le même stock et le même historique.")
  JourneyTiles(tabs,ui.tab.coerceIn(tabs.indices),{ui.tab=it;ui.selected=null;ui.chosen.clear()})
  if(sector==0 && ui.tab==0) {
      var shortcuts by remember {mutableStateOf(false)}
      Box {
          TextButton(onClick={shortcuts=true}){Text("⋮ Outils du commerce")}
          DropdownMenu(expanded=shortcuts,onDismissRequest={shortcuts=false}) {
              DropdownMenuItem(text={Text("Actualiser les données")},enabled=!busy,onClick={shortcuts=false;refresh()})
              DropdownMenuItem(text={Text("Stock")},onClick={shortcuts=false;onPage(2)})
              DropdownMenuItem(text={Text("Catalogue")},onClick={shortcuts=false;onPage(8)})
          }
      }
  } else Row {TextButton(enabled=!busy,onClick={refresh()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d7d646faaecb))};TextButton(onClick={onPage(2)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d5cade7ef319))};TextButton(onClick={onPage(8)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_103451395067))}}
  if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
  if(ui.message.isNotBlank())Text(ui.message,style=MaterialTheme.typography.bodySmall)
  if(sector==0)when(ui.tab){
   0->{
    val tables=docs.filter {it.getString("kind")=="TABLE"};val active=sessions.filter {it.getString("status")=="OPEN"}
    val floorGranularity=docs.firstOrNull {it.getString("kind")=="CONFIG"}?.let {runCatching {JSONObject(it.getString("data")).optString("granularity")}.getOrNull()}?.ifBlank {null} ?: "HYBRID"
    FloorPlanSection(
     ui=ui,permanentTables=tables,layouts=view?.catalogRows("floorLayouts") ?: emptyList(),sessions=sessions,orders=orders,
     seats=view?.optJSONArray("seats")?.objects() ?: emptyList(),
     groups=view?.optJSONArray("groups")?.objects() ?: emptyList(),
     granularity=floorGranularity,actorId=repo.actor.id,
     canServe="sale.validate" in rights,canEdit="catalog.write" in rights,busy=busy,
     supplyName={id->supplies.firstOrNull {it.getString("id")==id}?.getString("name") ?: "Article"},
     onSelectSession={ui.selected=it;ui.chosen.clear()},
     runSector={action,payload->if(!payload.has("reason"))payload.put("reason","Service en salle");submit {repo.sectorCommand(newId(),action,payload.toString());Unit}},
     openOrder={sessionId,seatLabel->ui.message="";preparationError="";automaticOrder=Triple(sessionId,seatLabel,false)},
     openPay={session,servedLines,payer->val total=serviceBill(servedLines);val ids=servedLines.map {it.getString("id")};edit("Régler · $payer","PAY",listOf(field("Payeur",payer),moneyField("Espèces",total.toString()),moneyField("Mobile Money","0"),moneyField("Carte","0"),reason()),"Les lignes servies de la sélection sont réglées et la facture est créée. Le reste de la séance reste ouvert."){v->json("session" to session.getString("id"),"orders" to JSONArray(ids),"payer" to v[0],"payments" to JSONArray(listOf("CASH" to parseMoney(v[1]),"MOBILE_MONEY" to parseMoney(v[2]),"CARD" to parseMoney(v[3])).filter {it.second>0}.map {json("method" to it.first,"amount" to it.second)}),"reason" to v[4])}},
     openGroupPay={group,servedLines->val total=serviceBill(servedLines);edit("Facturer le groupe ${group.getString("label")}","GROUP_PAY",listOf(field("Payeur",group.getString("label")),moneyField("Espèces",total.toString()),moneyField("Mobile Money","0"),moneyField("Carte","0"),reason()),"Un seul règlement pour toutes les places du groupe : les lignes servies de chaque table sont facturées ensemble, une seule facture commune. Les commandes non servies restent en attente."){v->json("group" to group.getString("id"),"lines" to JSONArray(servedLines.map {json("id" to it.getString("id"))}),"payer" to v[0],"payments" to JSONArray(listOf("CASH" to parseMoney(v[1]),"MOBILE_MONEY" to parseMoney(v[2]),"CARD" to parseMoney(v[3])).filter {it.second>0}.map {json("method" to it.first,"amount" to it.second)}),"reason" to v[4])}},
     openSessionFor={table->val id=newId();edit("Ouvrir une séance","OPEN",listOf(choices("Table",listOf("" to "Sans plan de salle")+tables.map {it.getString("id") to it.getString("label")},table.getString("id"),required=false),field("Nombre de personnes","1"),field("Serveur",repo.actor.id),reason())){v->json("id" to id,"table" to v[0],"people" to v[1].toInt(),"server" to v[2],"reason" to v[3])}},
     openTableEdit={table->val data=runCatching {JSONObject(table.getString("data"))}.getOrDefault(JSONObject());edit("Table ${table.getString("label")}","DOCUMENT",listOf(field("Nom de la table",table.getString("label")),field("Zone",data.optString("zone").ifBlank {"Salle"}),field("Places",data.optInt("capacity",4).toString()),reason())){v->json("id" to table.getString("id"),"kind" to "TABLE","label" to v[0],"revision" to table.getLong("revision"),"data" to data.put("zone",v[1]).put("capacity",v[2].toInt()),"reason" to v[3])}},
     saveTablePosition={table,fx,fy->val data=runCatching {JSONObject(table.getString("data"))}.getOrDefault(JSONObject()).put("fx",fx).put("fy",fy);submit {repo.sectorCommand(newId(),"DOCUMENT",json("id" to table.getString("id"),"kind" to "TABLE","label" to table.getString("label"),"revision" to table.getLong("revision"),"data" to data,"reason" to "Plan de salle réorganisé").toString());Unit}},
     saveSeatArrangement={table,params->val data=runCatching {JSONObject(table.getString("data"))}.getOrDefault(JSONObject());val pos=FloorPlanLogic.positionOf(if(data.has("fx"))data.optDouble("fx") else null,if(data.has("fy"))data.optDouble("fy") else null,data.optInt("x",0),data.optInt("y",0));data.put("fx",pos.first).put("fy",pos.second).put("seatPos",JSONArray(params.map {(Math.round(it*100.0)/100.0)}));submit {repo.sectorCommand(newId(),"DOCUMENT",json("id" to table.getString("id"),"kind" to "TABLE","label" to table.getString("label"),"revision" to table.getLong("revision"),"data" to data,"reason" to "Assises réorganisées").toString());Unit}},
     addSeat={table->val data=runCatching {JSONObject(table.getString("data"))}.getOrDefault(JSONObject());val capacity=data.optInt("capacity",0).coerceIn(0,24);if(capacity<24){data.put("capacity",capacity+1);submit {repo.sectorCommand(newId(),"DOCUMENT",json("id" to table.getString("id"),"kind" to "TABLE","label" to table.getString("label"),"revision" to table.getLong("revision"),"data" to data,"reason" to "Chaise ajoutée").toString());Unit}}},
     removeSeat={table,seatNo->val data=runCatching {JSONObject(table.getString("data"))}.getOrDefault(JSONObject());val capacity=data.optInt("capacity",0).coerceIn(0,24);if(capacity>1 && seatNo in 1..capacity){val arr=data.optJSONArray("seatPos");val stored=if(arr==null)null else List(arr.length()){arr.optDouble(it,Double.NaN)};val params=FloorPlanLogic.resolveSeatParams(stored,capacity).toMutableList();params.removeAt(seatNo-1);val pos=FloorPlanLogic.positionOf(if(data.has("fx"))data.optDouble("fx") else null,if(data.has("fy"))data.optDouble("fy") else null,data.optInt("x",0),data.optInt("y",0));data.put("fx",pos.first).put("fy",pos.second).put("capacity",capacity-1).put("seatPos",JSONArray(params.map {(Math.round(it*100.0)/100.0)}));submit {repo.sectorCommand(newId(),"DOCUMENT",json("id" to table.getString("id"),"kind" to "TABLE","label" to table.getString("label"),"revision" to table.getLong("revision"),"data" to data,"reason" to "Chaise retirée").toString());Unit}}},
     rotateTable={table,degrees ->submit {repo.rotateFloorTable(newId(),table.getString("id"),table.getLong("revision"),degrees);Unit}},
     transferChair={source,seatNo,target,anchor ->submit {repo.transferFloorChair(newId(),source.getString("id"),source.getLong("revision"),seatNo,target.getString("id"),target.getLong("revision"),anchor);Unit}},
     createTableGroup={tables,label,color ->
         val selected=tables.map {floorSelection(it,sessions)}
         val op=newId();val id=newId();submit {repo.createFloorTableGroup(op,id,label,color,selected,"Regroupement de tables");Unit}
     },
     setTemporaryCapacity={table,next ->
         val selection=floorSelection(table,sessions)
         val op=newId();submit {repo.setFloorSessionCapacity(op,selection,next,"Places pour cette séance");Unit}
     },
     transferTemporaryPlace={source,target ->
         val ss=floorSelection(source,sessions);val ts=floorSelection(target,sessions)
         val op=newId();submit {repo.transferFloorTemporaryPlace(op,ss,ts,"Prêt de place pour la séance");Unit}
     },
     zoneNames=view?.catalogRows("floorZones")?.map {it.getString("name")} ?: emptyList(),
     createZone={name ->submit {repo.createFloorZone(newId(),name);Unit}},
     generateTables={zone,total,letters,capacity,individual ->submit {repo.generateFloorTables(newId(),zone,total,letters,capacity,individual);Unit}},
     saveTableDesign={table,capacity,shape ->
         val data=JSONObject(table.getString("data"))
         val previous=data.optInt("capacity",capacity)
         if(previous!=capacity) {
             val old=data.optJSONArray("seatPos")?.let {arr ->DoubleArray(arr.length()){arr.optDouble(it,Double.NaN)}}
             data.put("seatPos",JSONArray(FloorLayoutPolicy.resolve(old,capacity).toList()))
         }
         data.put("capacity",capacity).put("shape",shape.name)
         submit {repo.sectorCommand(newId(),"DOCUMENT",json("id" to table.getString("id"),"kind" to "TABLE","label" to table.getString("label"),"revision" to table.getLong("revision"),"data" to data,"reason" to "Configuration graphique de la table").toString());Unit}
     }

    )
    if("sale.validate" in rights)Button(enabled=!busy,onClick={val id=newId();edit("Ouvrir une séance","OPEN",listOf(choices("Table",listOf("" to "Sans plan de salle")+tables.map {it.getString("id") to it.getString("label")},required=false),field("Nombre de personnes","1"),field("Serveur",repo.actor.id),reason())){v->json("id" to id,"table" to v[0],"people" to v[1].toInt(),"server" to v[2],"reason" to v[3])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_8e9c007bb3dc))}
    StockRows(sessions,{it.getString("id")},{"${tables.firstOrNull {t->t.getString("id")==it.catalogText("table_id")}?.getString("label") ?: "Sans table"} · ${it.getInt("people")} pers. · ${if(it.getString("status")=="OPEN")"En cours" else "Clôturée"}"}){ui.selected=it.getString("id");ui.chosen.clear()}
    sessions.firstOrNull {it.getString("id")==ui.selected}?.let {session->
     val sid=session.getString("id");val lines=orders.filter {it.getString("session")==sid}
     OpalineCard(Modifier.fillMaxWidth()) {
      Text("Séance · ${session.getString("opened")}")
      if(session.getString("status")=="OPEN" && "sale.validate" in rights){
       Button(enabled=!busy,onClick={ui.message="";preparationError="";automaticOrder=Triple(sid,"",true)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_174d0d30c309))}
       if(session.catalogText("table_id").isNotBlank())Text(androidx.compose.ui.res.stringResource(R.string.ui_6d8f0e68e3a5),style=MaterialTheme.typography.bodySmall)
       TextButton(enabled=!busy && session.catalogText("table_id").isBlank(),onClick={edit("Déplacer une personne / des lignes","MOVE",listOf(choices("Séance destination",active.filter {it.getString("id")!=sid}.map {it.getString("id") to it.catalogText("table_id").ifBlank {it.getString("id").take(8)}}),field("Personnes déplacées","0"),field("Place à destination","",false),reason()),"Cochez les lignes à déplacer. Zéro ligne permet de déplacer seulement une personne."){v->json("session" to sid,"target" to v[0],"people" to v[1].toInt(),"seat" to v[2],"orders" to JSONArray(ui.chosen.toList()),"reason" to v[3])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_74b4bcfee157))}
       TextButton(enabled=!busy,onClick={val selected=lines.filter {it.getString("id") in ui.chosen && it.getString("status")=="SERVED"};val total=serviceBill(selected);val ids=selected.map {it.getString("id")};edit("Régler la sélection","PAY",listOf(field("Payeur","Groupe"),moneyField("Espèces",total.toString()),moneyField("Mobile Money","0"),moneyField("Carte","0"),reason()),"Cochez les lignes servies : toutes, une place ou une sélection. Plusieurs règlements créent des factures liées à la séance."){v->json("session" to sid,"orders" to JSONArray(ids),"payer" to v[0],"payments" to JSONArray(listOf("CASH" to parseMoney(v[1]),"MOBILE_MONEY" to parseMoney(v[2]),"CARD" to parseMoney(v[3])).filter {it.second>0}.map {json("method" to it.first,"amount" to it.second)}),"reason" to v[4])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d63fc959d6ba))}
       TextButton(enabled=!busy,onClick={edit("Clôturer la séance","CLOSE",listOf(reason())){v->json("session" to sid,"reason" to v[0])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_2d3b7d16b5aa))}
      }
      OpalinePaged(lines){line->
       val id=line.getString("id");val source=supplies.firstOrNull {it.getString("id")==line.getString("supply")};val status=line.getString("status")
       Row {if(status !in setOf("PAID","CANCELLED"))Checkbox(id in ui.chosen,{checked->if(checked){if(id !in ui.chosen)ui.chosen.add(id)}else ui.chosen.remove(id)});Text("${source?.getString("name") ?: "Article"} · ${qtyText(line.getLong("quantity"))} · ${line.catalogText("seat").ifBlank {"Groupe"}} · ${sectorStatus(status)}")}
       Text(androidx.compose.ui.res.stringResource(R.string.ui_4646d09210a2)+preparationSnapshot(line).optString("stationLabel"),style=MaterialTheme.typography.bodySmall)
       if("sale.validate" in rights && status !in setOf("PAID","CANCELLED"))Row {
        val next=PreparationPolicy.next(preparationSnapshot(line).optBoolean("requiresPreparation"),status)
        if(next!=null)TextButton(enabled=!busy,onClick={edit("Changer l’état","ORDER_STATE",listOf(reason())){v->json("id" to id,"revision" to line.getLong("revision"),"status" to next,"reason" to v[0])}}){Text(sectorStatus(next))}
        if(status=="ORDERED")TextButton(enabled=!busy,onClick={edit("Annuler la ligne","ORDER_STATE",listOf(reason())){v->json("id" to id,"revision" to line.getLong("revision"),"status" to "CANCELLED","reason" to v[0])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}
       }
      }
     }
    }
   }
   1->{
    PreparationQueue(view,busy,"sale.validate" in rights) {line,next ->
        edit("Changer l’état de service","ORDER_STATE",listOf(reason())) {v ->json("id" to line.getString("id"),"revision" to line.getLong("revision"),"status" to next,"reason" to v[0])}
    }
    HorizontalDivider()
    Text(androidx.compose.ui.res.stringResource(R.string.ui_2344aa4aa7f3),style=MaterialTheme.typography.titleMedium)
    Text(androidx.compose.ui.res.stringResource(R.string.ui_1c1bf1aaf724),style=MaterialTheme.typography.bodySmall)
    if("stock.hold" in rights)Button(enabled=!busy,onClick={val id=newId();edit("Déclarer une préparation","PRODUCE",listOf(productField(),field("Portions préparées","1"),choices("Recette",listOf("" to "Mode standard · sans détail ingrédients")+docs.filter {it.getString("kind")=="RECIPE"}.map {it.getString("id") to it.getString("label")},required=false),field("Date limite · facultative","",false),reason()),"Avec recette, les ingrédients disponibles sont consommés en FEFO. Sans recette, aucun coût n’est inventé."){v->json("supply" to id,"product" to v[0],"quantity" to parseQty(v[1]),"recipe" to v[2],"expiry" to v[3],"reason" to v[4])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_93202b9177c4))}
    if("catalog.write" in rights)TextButton(enabled=!busy,onClick={ui.composition=SectorComposition("RECIPE")}){Text(androidx.compose.ui.res.stringResource(R.string.ui_60abd4c8b73e))}
    if("stock.hold" in rights && "sale.negotiate" in rights)TextButton(enabled=!busy,onClick={edit("Offrir des portions","OFFER",listOf(choices("Préparation",view.catalogRows("productions").map {it.getString("supply") to (supplies.firstOrNull {s->s.getString("id")==it.getString("supply")}?.getString("name") ?: "Préparation")}),field("Quantité offerte","1"),reason()),"Une portion offerte sort du stock sans encaissement ni vente fictive."){v->json("supply" to v[0],"quantity" to parseQty(v[1]),"reason" to v[2])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_9ef12b0e3b83))}
    OpalinePaged(view.catalogRows("portionSummary")){summary->OpalineCard(Modifier.fillMaxWidth()){
     Text(supplies.firstOrNull {it.getString("id")==summary.getString("supply")}?.getString("name") ?: "Préparation")
     OpalineFact("Préparées / restantes",qtyText(summary.getLong("prepared"))+" / "+qtyText(summary.getLong("remaining")))
     OpalineFact("Vendues / servies à régler",qtyText(summary.getLong("sold"))+" / "+qtyText(summary.getLong("servedUnpaid")))
     OpalineFact("Offertes / retournées",qtyText(summary.getLong("offered"))+" / "+qtyText(summary.getLong("returned")))
     OpalineFact("Pertes confirmées / à statuer",qtyText(summary.getLong("lost"))+" / "+qtyText(summary.getLong("isolated")))
    }}


    OpalineHelp(text="Les portions vendues passent par la vente. Les retours passent par la facture d’origine. Les restes et pertes sont contrôlés dans Stock, sans destruction automatique.")
   }
   2->{
    if("stock.hold" in rights)Button(enabled=!busy,onClick={val compartments=listOf("" to "Entrée / sortie extérieure","FULL" to "Pleins","EMPTY" to "Vides","CRATE" to "Casiers","CUSTOMER" to "Chez le client");edit("Mouvement d’emballages","CONTAINER",listOf(field("Type d’emballage"),choices("Origine",compartments,required=false),choices("Destination",compartments,required=false),field("Quantité","1"),field("Référence client / document"),moneyField("Consigne reçue (+) ou rendue (-)","0",allowNegative=true),reason()),"L’initialisation et la casse exigent des droits distincts. La consigne est un mouvement de caisse séparé."){v->json("container" to v[0],"from" to v[1],"to" to v[2],"quantity" to parseQty(v[3]),"reference" to v[4],"deposit" to v[5].toLong(),"method" to "CASH","reason" to v[6])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_cf68d7c46a24))}
    StockRows(view.catalogRows("containers"),{it.getString("container")+it.getString("compartment")},{"${it.getString("container")} · ${it.getString("compartment")} : ${qtyText(it.getLong("quantity"))}"}){ui.result=it}
   }
   3->{
    if("catalog.write" in rights){
     TextButton(enabled=!busy,onClick={val id=newId();edit("Ajouter une table","DOCUMENT",listOf(field("Nom de table"),field("Zone","Salle"),field("Capacité habituelle","4"),field("Colonne · 0 à 3","0"),field("Rangée · 0 à 2","0"),reason())){v->json("id" to id,"kind" to "TABLE","label" to v[0],"revision" to -1,"data" to json("zone" to v[1],"capacity" to v[2].toInt(),"x" to v[3].toInt(),"y" to v[4].toInt()),"reason" to v[5])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_5d7ea785d1dd))}
     // MOD-001: choosing and locking the trade's tracking granularity is an
     // Expert capability — decided once, hidden from the Standard daily view.
     PreparationSettings(commerce,view,preparationError,::preparationWork)
     if(docs.none {it.getString("kind")=="CONFIG"} && ModePolicy.isExpertVisible(ModePolicy.SECTOR_CONFIG,LocalOpalineModeConfig.current))TextButton(enabled=!busy,onClick={edit("Verrouiller le fonctionnement","DOCUMENT",listOf(choices("Activité",listOf("BAR" to "Bar","RESTAURANT" to "Restaurant","MIXED" to "Bar-Restaurant","SNACK" to "Snack"),"MIXED"),choices("Détail fiable",listOf("TABLE" to "Table / groupe","SEAT" to "Par place","HYBRID" to "Hybride"),"TABLE"),reason())){v->json("id" to "restaurant","kind" to "CONFIG","label" to "Fonctionnement","revision" to -1,"data" to json("mode" to v[0],"granularity" to v[1]),"reason" to v[2])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3de5132a218a))}
    }
    StockRows(docs.filter {it.getString("kind") in setOf("TABLE","CONFIG")},{it.getString("id")},{it.getString("label")}){ui.result=it}
   }
  } else {
   OpalineField(ui.query,{ui.query=it},"Rechercher un article")
   val filtered=supplies.filter {it.getString("name").contains(ui.query,true)}
   if(sector==1 && ui.tab==0){
    if("stock.hold" in rights)Button(enabled=!busy,onClick={val child=newId();edit("Découper / isoler une chute","SPLIT",listOf(supplyField(),field("Quantité de la découpe","1"),field("Chute à vérifier","0"),reason()),"La découpe conserve l’origine et le coût unitaire connu. La chute est isolée à statuer, pas détruite."){v->json("parent" to v[0],"child" to child,"kind" to "CUT","quantity" to parseQty(v[1]),"data" to json("isolated" to parseQtyZero(v[2])),"reason" to v[3])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_6bb349136cb0))}
    StockRows(view.catalogRows("splits").filter {it.getString("kind")=="CUT"},{it.getString("id")},{"Découpe ${qtyText(it.getLong("quantity"))} · origine ${it.getString("parent").take(8)}"}){ui.result=it}
   }
   if(sector==1 && ui.tab==2){
    if("catalog.write" in rights)Button(enabled=!busy,onClick={val id=newId();val candidates=view.catalogRows("yieldCandidates");edit("Observer un rendement","YIELD_OBSERVE",listOf(choices("Comptage validé",candidates.map {it.getString("session")+"|"+it.getString("supply") to "${it.getString("name")} · ${qtyText(it.getLong("expected"))} → ${qtyText(it.getLong("counted"))}"}),choices("Conditionnement à étalonner",view.catalogRows("packaging").map {it.getString("id") to it.getString("label")}),choices("Cause vérifiée",listOf("NO" to "Non déterminée","YES" to "Écart attribué à la conversion"),"NO"),reason()),"Une différence d’inventaire n’est pas automatiquement un problème de conversion. La proposition reste inactive jusqu’à validation explicite."){v->val parts=v[0].split("|");json("id" to id,"session" to parts[0],"supply" to parts[1],"packaging" to v[1],"conversionConfirmed" to (v[2]=="YES"),"reason" to v[3])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c9e34cd5f3bb))}
    OpalinePaged(view.catalogRows("yields")){observation->OpalineCard(Modifier.fillMaxWidth()){
     Text("Comptage : ${qtyText(observation.getLong("expected"))} → ${qtyText(observation.getLong("observed"))}")
     val data=JSONObject(observation.getString("data"));Text("Coefficient proposé : ${data.getString("numerator")} / ${data.getString("denominator")}")
     if(observation.getInt("applied")==0 && "catalog.write" in rights)TextButton(enabled=!busy,onClick={edit("Appliquer le coefficient observé","YIELD_APPLY",listOf(reason()),"Les saisies d’achat historiques ne sont pas recalculées."){v->json("id" to observation.getString("id"),"reason" to v[0])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_8eb277dfebdb))}
     else Text(androidx.compose.ui.res.stringResource(R.string.ui_7866e82f831e))
    }}
   }
   if(sector==3 && ui.tab==0 && "stock.hold" in rights)Button(enabled=!busy,onClick={val child=newId();edit("Identifier une unité physique","SPLIT",listOf(supplyField(),choices("Identification",listOf("IMEI" to "IMEI","SERIAL" to "Numéro de série","BOTH" to "Les deux","NA" to "Non applicable"),"IMEI"),field("IMEI · 15 chiffres","",false),field("Numéro de série","",false),field("Motif N/A","",false),choices("État commercial",listOf("NEW" to "Neuf","REFURBISHED" to "Reconditionné","USED" to "Occasion","OPEN_BOX" to "Boîte ouverte","DEMO" to "Démonstration","OTHER" to "Autre"),"NEW"),choices("État physique",listOf("EXCELLENT" to "Excellent","VERY_GOOD" to "Très bon","GOOD" to "Bon","FAIR" to "Acceptable","DAMAGED" to "Endommagé"),"EXCELLENT"),moneyField("Prix propre · vide = héritage",required=false),choices("Garantie",listOf("STORE" to "Magasin","SUPPLIER" to "Fournisseur","MANUFACTURER" to "Constructeur","NONE" to "Aucune","OTHER" to "Autre"),"NONE"),field("Durée · jours","0"),field("Détails de l’état","",false),reason()),"Une unité est détachée du stock existant, sans achat fictif. L’IMEI et le numéro de série ne peuvent pas être dupliqués."){v->val data=json("mode" to v[1],"imei" to v[2],"serial" to v[3],"identityReason" to v[4],"condition" to v[5],"physical" to v[6],"warranty" to v[8],"days" to v[9].toInt(),"notes" to v[10]);if(v[7].isNotBlank())data.put("price",parseMoney(v[7]));json("parent" to v[0],"child" to child,"kind" to "UNIT","quantity" to 1000,"data" to data,"reason" to v[11])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_98f3b7258c00))}
   if(sector==3 && ui.tab==1){
    if("catalog.write" in rights)Button(enabled=!busy,onClick={ui.composition=SectorComposition("PACK")}){Text(androidx.compose.ui.res.stringResource(R.string.ui_f849ac9bf7f6))}
    StockRows(view.catalogRows("packs"),{it.getString("id")},{"${it.getString("label")} · ${it.getLong("available")} disponibles · ${moneyText(it.getLong("price"))}"}){pack->if("sale.validate" in rights)edit("Vendre le pack","PACK_SALE",listOf(field("Nombre de packs","1"),moneyField("Espèces",pack.getLong("price").toString()),moneyField("Mobile Money","0"),reason()),"Les composants sortent individuellement. Aucun stock artificiel de pack n’est créé."){v->json("pack" to pack.getString("id"),"count" to v[0].toLong(),"payments" to JSONArray(listOf("CASH" to parseMoney(v[1]),"MOBILE_MONEY" to parseMoney(v[2])).filter {it.second>0}.map {json("method" to it.first,"amount" to it.second)}),"reason" to v[3])}}
   }
   if(sector==4 && ui.tab==0 && "stock.hold" in rights)Button(enabled=!busy,onClick={val child=newId();edit("Distinguer un batch fabricant","SPLIT",listOf(supplyField(),field("Quantité de ce batch","1"),field("Batch fabricant / mention N/A"),choices("Conservation",listOf("DATE" to "Date connue","PHYSICAL" to "Contrôle physique","NA" to "Aucun suivi · N/A"),"DATE"),dateField("Date limite","",required=false),dateField("Prochain contrôle","",required=false),reason()),"Un même approvisionnement peut être réparti entre plusieurs batches. Aucune date n’est inventée."){v->json("parent" to v[0],"child" to child,"kind" to "BATCH","quantity" to parseQty(v[1]),"data" to json("batch" to v[2],"mode" to v[3],"date" to v[4],"nextCheck" to v[5]),"reason" to v[6])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_930838a0b263))}
   if(sector==4 && "stock.hold" in rights){
    val food=view.catalogRows("food");val physical=food.filter {it.getString("mode")=="PHYSICAL"}
    val selection=if(ui.tab==1)physical.mapNotNull {f->supplies.firstOrNull {it.getString("id")==f.getString("supply")}} else supplies.filter {s->food.none {it.getString("supply")==s.getString("id")} && s.isNull("expiry")}
    OpalineHelp(text=if(ui.tab==1)"Cochez les produits physiquement vérifiés pour un contrôle conforme groupé. Un doute se traite séparément par isolement." else "Cochez les produits sans date pour appliquer un suivi physique ou N/A, sans inventer de batch fabricant.")
    OpalinePaged(selection){item->Row {val id=item.getString("id");Checkbox(id in ui.chosen,{checked->if(checked){if(id !in ui.chosen)ui.chosen.add(id)}else ui.chosen.remove(id)});Text(item.getString("name"))}}
    TextButton(enabled=!busy && ui.chosen.isNotEmpty(),onClick={val ids=ui.chosen.toList();if(ui.tab==1)edit("Contrôle conforme groupé","BULK_CHECK",listOf(dateField("Prochain contrôle"),reason())){v->json("supplies" to JSONArray(ids),"nextCheck" to v[0],"reason" to v[1])}else edit("Appliquer le suivi à la sélection","TRACK_MANY",listOf(choices("Suivi",listOf("PHYSICAL" to "Contrôle physique","NA" to "Aucun suivi · N/A"),"PHYSICAL"),dateField("Prochain contrôle · vide pour N/A","",required=false),reason())){v->json("supplies" to JSONArray(ids),"mode" to v[0],"nextCheck" to v[1],"reason" to v[2])}}){Text(if(ui.tab==1)"Valider le contrôle groupé" else "Appliquer à la sélection")}
   }
   if(sector==4 && ui.tab==1 && "stock.hold" in rights)Button(enabled=!busy,onClick={edit("Contrôle physique","CHECK",listOf(supplyField(),choices("Constat",listOf("OK" to "Conforme","ISOLATE" to "À isoler"),"OK"),field("Quantité à isoler","0"),dateField("Prochain contrôle","",required=false),reason()),"Un constat douteux isole le stock. La destruction exige une décision distincte."){v->json("supply" to v[0],"outcome" to v[1],"quantity" to parseQtyZero(v[2]),"nextCheck" to v[3],"reason" to v[4])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_233000b448f0))}
   if(sector==2 && ui.tab==0) {
    val real=products.filter {p->p.getString("name").contains(ui.query,true) && supplies.any {it.getString("product")==p.getString("product")}}
    OpalinePaged(real){variant->OpalineCard(Modifier.fillMaxWidth()){
     val rows=supplies.filter {it.getString("product")==variant.getString("product")};val total=rows.sumOf {it.getLong("available")}
     Text(variant.getString("name"),style=MaterialTheme.typography.titleMedium)
     val attributes=runCatching {JSONObject(variant.getString("attributes"))}.getOrDefault(JSONObject())
     Text(attributes.keys().asSequence().joinToString(" · "){key->"$key : ${attributes.opt(key)}"})
     OpalineFact(if(total==0L)"Épuisé · variante conservée" else "Disponible",qtyText(total))
     TextButton(enabled=!busy,onClick={ui.selected=rows.firstOrNull()?.getString("id")}){Text(androidx.compose.ui.res.stringResource(R.string.ui_bac10aa5e819))}
    }}
   }
   if(!(sector==3 && ui.tab==1) && !(sector==2 && ui.tab==0) && !(sector==1 && ui.tab==2))StockRows(filtered,{it.getString("id")},{"${it.getString("name")} · ${qtyText(it.getLong("available"))} ${it.getString("unit")} · ${it.catalogText("expiry").ifBlank {"Sans date"}}"}){ui.selected=it.getString("id")}
   supplies.firstOrNull {it.getString("id")==ui.selected}?.let {source->
    OpalineCard(Modifier.fillMaxWidth()) {
     Text(source.getString("name"));Text("Disponible : ${qtyText(source.getLong("available"))} ${source.getString("unit")}")
     if(sector in setOf(2,3)) {
      // VF-5: photos de l'article par le mécanisme unique — « Prendre une
      // photo » ou « Importer une photo », référence dans la table
      // attachments (entité PRODUCT ; sous-cible = l'approvisionnement en
      // High-Tech, comme avant). Les photos historiques (en base) restent
      // listées en dessous, en lecture seule.
      AttachmentsSection(commerce,view.catalogRows("attachments"),"PRODUCT",source.getString("product"),if(sector==3)source.getString("id") else null,
       "Photos de l'article","Photo article","catalog.write" in rights,busy,1600,true) {refresh()}
      val legacyPhotos=view.catalogRows("photos").filter {it.getString("product")==source.getString("product") && (it.isNull("supply") || it.getString("supply")==source.getString("id")) && it.isNull("path")}
      if(legacyPhotos.isNotEmpty()) {
       Text(androidx.compose.ui.res.stringResource(R.string.ui_79e5572cb4be),fontSize=12.sp,fontWeight=FontWeight.SemiBold)
       OpalinePaged(legacyPhotos){photo->TextButton(enabled=!busy,onClick={commerce.read(CommerceQuery.SectorPhoto(photo.getString("id")),{bytes->ui.photo=BitmapFactory.decodeByteArray(bytes,0,bytes.size);bytes.fill(0)},{ui.message=sectorError(it)})}){Text("Voir la photo · ${photo.getString("at").take(10)}")}}
      }
     }

     view.catalogRows("units").firstOrNull {it.getString("supply")==source.getString("id")}?.let {unit->Text("${unit.catalogText("imei")} ${unit.catalogText("serial")} · ${unit.getString("condition")}");OpalineHelp(text="Garantie ${unit.getString("warranty")} · ${unit.getInt("days")} jours. Les informations sont figées dans la facture de chaque vente.")}
     view.catalogRows("food").firstOrNull {it.getString("supply")==source.getString("id")}?.let {food->Text("Batch ${food.getString("batch")} · ${food.getString("mode")}")}
     if("catalog.write" in rights && (sector==1 || sector==2))TextButton(enabled=!busy,onClick={val old=view.catalogRows("details").firstOrNull {it.getString("product")==source.getString("product")};val data=old?.let {JSONObject(it.getString("data"))} ?: JSONObject();edit("Ajouter des détails","DETAILS",listOf(field("Collection",data.optString("collection"),false),field("Matière",data.optString("material"),false),field("Coupe",data.optString("cut"),false),field("Appellation locale",data.optString("localName"),false),field("Fiche technique",data.optString("technical"),false),field("Référence propre",data.optString("reference"),false),field("Code-barres",data.optString("barcode"),false),reason())){v->json("product" to source.getString("product"),"revision" to (old?.getLong("revision") ?: -1),"data" to JSONObject(data.toString()).put("collection",v[0]).put("material",v[1]).put("cut",v[2]).put("localName",v[3]).put("technical",v[4]).put("reference",v[5]).put("barcode",v[6]),"reason" to v[7])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_7d7646d40937))}
     if(sector==1 && "catalog.write" in rights)TextButton(enabled=!busy,onClick={val old=view.catalogRows("details").firstOrNull {it.getString("product")==source.getString("product")};val data=old?.let {JSONObject(it.getString("data"))} ?: JSONObject();edit("Définir le pas de vente","DETAILS",listOf(field("Plus petite quantité habituellement vendue","1"),reason()),"Un reliquat inférieur à ce pas est signalé, sans être détruit ni rendu invendable automatiquement."){v->json("product" to source.getString("product"),"revision" to (old?.getLong("revision") ?: -1),"data" to JSONObject(data.toString()).put("sellingStepMilli",parseQty(v[0])),"reason" to v[1])}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_78e443df6c04))}
     if(sector==1){val details=view.catalogRows("details").firstOrNull {it.getString("product")==source.getString("product")};val step=details?.let {JSONObject(it.getString("data")).optLong("sellingStepMilli",0)} ?: 0L;val qty=source.getLong("available");if(step>0 && qty>0 && qty%step>0)Text("Reliquat à vérifier : ${qtyText(qty%step)} ${source.getString("unit")}")}
     if(sector==4)TextButton(enabled=!busy,onClick={if(!commerce.state.busy)commerce.read(CommerceQuery.Fefo(source.getString("product"),1000),{ui.result=it},{ui.message=sectorError(it)})}){Text(androidx.compose.ui.res.stringResource(R.string.ui_f38e68770d4a))}
    }
   }
   if(sector==2)OpalineHelp(text="Les variantes réelles sont créées au premier approvisionnement dans Catalogue. Une variante épuisée reste présente ; aucune combinaison taille/couleur n’est inventée.")
  }
 }
 automaticOrder?.let {draft ->
     AutomaticServiceOrderDialog(draft.first,draft.second,draft.third,view,busy,preparationError,"catalog.write" in rights,
         onDismiss={automaticOrder=null},onConfigure={product ->ui.message="";preparationError="";preparationProduct=product},
         onInitialize={preparationWork({repo.initializePreparationStations(newId());Unit},{})},
         onReload={preparationError="";refresh()},onOrder={payload ->
             val operation=payload.getString("id")
             preparationWork({repo.sectorCommand(operation,"ORDER",payload.toString());Unit},{automaticOrder=null})
         })
 }
 preparationProduct?.let {product ->
     PreparationProductDialog(products,view.catalogRows("preparationRules"),view.catalogRows("preparationStations"),product,busy,preparationError,{preparationProduct=null}) {sku,prep,station,rev,srev ->
         preparationWork({repo.saveProductPreparation(newId(),sku,prep,station,rev,srev,"Configuration depuis la commande");Unit},{preparationProduct=null})
     }
 }
 ui.form?.let {form->SectorFormDialog(form,busy,{form.clear();if(ui.form===form)ui.form=null},{submit(it)})}
 ui.composition?.let {draft->SectorCompositionDialog(draft,products,busy,{draft.clear();ui.composition=null}){data,label->val op=newId();val payload=json("id" to draft.id,"kind" to draft.kind,"label" to label,"revision" to -1,"data" to data,"reason" to "Création de composition métier").toString();submit {repo.sectorCommand(op,"DOCUMENT",payload);Unit}}}
 ui.photo?.let {bitmap->OpalineDialog(onDismissRequest={ui.photo=null},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_4f4b1975df8a))},text={Image(bitmap.asImageBitmap(),contentDescription="Photo de l’article sélectionné",modifier=Modifier.fillMaxWidth().heightIn(max=400.dp))},confirmButton={TextButton(onClick={ui.photo=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})}
 ui.result?.let {result->OpalineDialog(onDismissRequest={ui.result=null},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_d44da19bea84))},text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())){SectorReadableDetails(result)}},confirmButton={TextButton(onClick={ui.result=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})}
}
fun sectorStatus(status: String)=when(status){"ORDERED"->"Commandé";"PREPARING"->"En préparation";"READY"->"Prêt";"SERVED"->"Servi";"PAID"->"Réglé";"CANCELLED"->"Annulé";else->status}

@Composable private fun SectorCompositionDialog(draft: SectorComposition,products: List<JSONObject>,busy: Boolean,onDismiss: ()->Unit,onSave: (JSONObject,String)->Unit) {
 OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(if(draft.kind=="PACK")"Composer un pack" else "Composer une recette")},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
  OpalineField(draft.label,{draft.label=it},"Nom")
  if(draft.kind=="RECIPE"){CatalogChoice(CatalogField("Produit préparé",choices=products.map {it.getString("product") to it.getString("name")}),draft.output,{draft.output=it},!busy);OpalineField(draft.quantity,{draft.quantity=it},"Portions de référence")}
  else OpalineMoneyField(draft.price,{draft.price=it},"Prix du pack")
  CatalogChoice(CatalogField("Composant",choices=products.map {it.getString("product") to it.getString("name")}),draft.selected,{draft.selected=it},!busy)
  OpalineField(draft.componentQuantity,{draft.componentQuantity=it},"Quantité dans l’unité de base du composant")
  TextButton(enabled=!busy,onClick={runCatching {nonblank(draft.selected);val q=parseQty(draft.componentQuantity);checkRule(draft.lines.none {it.first==draft.selected},"SECTOR_DUPLICATE_COMPONENT");draft.lines.add(draft.selected to q)}.onFailure {draft.error=sectorError(it)}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_09c70c7c9bdd))}
  OpalinePaged(draft.lines.toList()){line->Row {Text("${products.firstOrNull {it.getString("product")==line.first}?.getString("name")} · ${qtyText(line.second)}",Modifier.weight(1f));TextButton(enabled=!busy,onClick={draft.lines.remove(line)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_41e22ed93372))}}}
  OpalineError(draft.error)
 }},confirmButton={Button(enabled=!busy,onClick={runCatching {nonblank(draft.label);checkRule(draft.lines.isNotEmpty(),"SECTOR_LINES");val data=json("lines" to JSONArray(draft.lines.map {json("product" to it.first,"quantity" to it.second)}));if(draft.kind=="RECIPE")data.put("output",nonblank(draft.output)).put("yield",parseQty(draft.quantity))else data.put("price",parseMoney(draft.price));onSave(data,draft.label)}.onFailure {draft.error=sectorError(it)}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_71dc74873e23))}},dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
}

@Composable private fun SectorReadableDetails(data: JSONObject) {
 val labels=mapOf("id" to "Référence","store" to "Établissement","supply" to "Approvisionnement","parent" to "Origine","child" to "Sous-lot","kind" to "Type","quantity" to "Quantité","recipe" to "Recette","product" to "Produit","revision" to "Révision","data" to "Informations","op" to "Opération","label" to "Libellé","suggested" to "Répartition proposée","physicalRecommendation" to "Recommandation physique","valuationMethodChanged" to "Valorisation modifiée")
 data.keys().asSequence().toList().forEach {key->
  val value=data.opt(key)
  if(value!=null && value!=JSONObject.NULL) {
   val text=when(value){is JSONObject->value.keys().asSequence().joinToString("\n"){sub->"$sub : ${value.opt(sub)}"};is Boolean->if(value)"Oui" else "Non";else->value.toString()}
   Text(labels[key] ?: key,style=MaterialTheme.typography.labelLarge)
   Text(if(key=="quantity")runCatching {qtyText(data.getLong(key))}.getOrDefault(text) else text,style=MaterialTheme.typography.bodyMedium)
  }
 }
}

@Composable private fun SectorFormDialog(form: CatalogEditor,busy: Boolean,onDismiss: ()->Unit,onSubmit: (()->Unit)->Unit) {
 var page by remember(form){mutableIntStateOf(0)}
 val last=(form.fields.size-1).coerceAtLeast(0)/4
 // T11: same deployment rule as the catalogue editors — on tablet the
 // whole form stands on one page of the wide window (two columns when
 // wide), validated in full by the single confirm button; the phone
 // keeps its pages of four fields and its "Suivant".
 val deployed=opalineFormLayout(LocalOpalineWindowWidth.current.value.toInt())==OpalineFormLayout.DEPLOYED
 fun validate(range: IntRange){range.filter {it<form.fields.size}.forEach {i->val f=form.fields[i];if(f.required)nonblank(form.values[i]);if(!f.choices.isNullOrEmpty() && form.values[i].isNotBlank())checkRule(f.choices.orEmpty().any {it.first==form.values[i]},"CHOICE_REQUIRED")}}
 @Composable fun sectorField(i: Int){val field=form.fields[i];when {
  !field.choices.isNullOrEmpty() -> CatalogChoice(field,form.values[i],{form.values[i]=it},!busy)
  field.kind==FieldKind.DATE -> OpalineDateField(form.values[i],{form.values[i]=it},field.label)
  field.kind==FieldKind.MONEY -> OpalineMoneyField(form.values[i],{form.values[i]=it},field.label,allowNegative=field.allowNegative)
  field.kind==FieldKind.PHONE -> OpalinePhoneField(form.values[i],{form.values[i]=it},field.label)
  else -> OpalineField(form.values[i],{form.values[i]=it},field.label)
 }}
 OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(form.title+if(!deployed && last>0)" · ${page+1}/${last+1}" else "")},text={Column(Modifier.heightIn(max=if(deployed)560.dp else 400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  if(deployed) {
   if(LocalOpalineWindowWidth.current>=900.dp) {
    form.fields.indices.chunked(2).forEach {pair->
     Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
      pair.forEach {i->Box(Modifier.weight(1f)){sectorField(i)}}
      if(pair.size<2)Spacer(Modifier.weight(1f))
     }
    }
   } else form.fields.indices.forEach {i->sectorField(i)}
  } else {
   (page*4 until minOf((page+1)*4,form.fields.size)).forEach {i->sectorField(i)}
  }
  if(form.help.isNotBlank())OpalineHelp(text=form.help)
  OpalineError(form.error)
 }},confirmButton={Button(enabled=!busy,onClick={runCatching {if(!deployed && page<last){validate(page*4 until (page+1)*4);page++;form.error=""}else{validate(form.fields.indices);onSubmit(form.build(form.values.toList()))}}.onFailure {form.error=sectorError(it)}}){Text(if(!deployed && page<last)"Suivant" else "Confirmer")}},dismissButton={Row {if(!deployed && page>0)TextButton(enabled=!busy,onClick={page--}){Text(androidx.compose.ui.res.stringResource(R.string.ui_30b0e9a45aba))};TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}}},wide=true)
}
