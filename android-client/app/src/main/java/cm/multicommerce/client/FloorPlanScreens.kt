package cm.multicommerce.client

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import kotlin.math.roundToInt

// Graphical restaurant floor plan (VF-7): a room you look at like a room —
// drawn tables (round, square or rectangular by capacity, gradient top and
// rim) with drawn chairs around them, one per seat, each
// chair showing its seat's state and opening its seat panel on tap. In
// Organiser mode tables AND chairs move by long-press drag; a chair's
// place around its table is stored in the table document ("seatPos"
// perimeter parameters, next to fx/fy — no schema change). Per-seat
// service (seated with a running clock, order into the seat's own bill,
// served, settled and released) and billing groups that link seats —
// including seats of different tables — for one joint settlement. All
// state lives in the sector engine (sessions, orders, seats, groups);
// this file only renders it and fires the engine's commands.

private val floorGroupPalette = listOf(
    Color(0xFFE57373), Color(0xFF64B5F6), Color(0xFF81C784), Color(0xFFFFB74D),
    Color(0xFFBA68C8), Color(0xFF4DB6AC), Color(0xFFF06292), Color(0xFF9575CD),
    Color(0xFFFFD54F), Color(0xFF90A4AE), Color(0xFFA1887F), Color(0xFF7986CB)
)

private fun floorGroupColor(index: Int): Color = floorGroupPalette[((index % floorGroupPalette.size) + floorGroupPalette.size) % floorGroupPalette.size]

private fun JSONObject.floorData(): JSONObject = runCatching { JSONObject(optString("data").ifBlank { "{}" }) }.getOrDefault(JSONObject())

private fun List<JSONObject>.floorOrders(): List<FloorOrder> = map { FloorOrder(it.optString("seat"), it.optLong("quantity"), it.optLong("price"), it.optString("status"),serviceTariffSlice(it)?.billed) }

private fun seatStateWord(state: FloorSeatState): String = when (state) {
    FloorSeatState.FREE -> "Libre"
    FloorSeatState.SEATED -> "Occupée"
    FloorSeatState.ORDERED -> "Commande en cours"
    FloorSeatState.SERVED -> "Servie · à régler"
}

@Composable
fun FloorPlanSection(
    ui: SectorWorkspace,
    permanentTables: List<JSONObject>,
    layouts: List<JSONObject>,
    sessions: List<JSONObject>,
    orders: List<JSONObject>,
    seats: List<JSONObject>,
    groups: List<JSONObject>,
    granularity: String,
    actorId: String,
    canServe: Boolean,
    canEdit: Boolean,
    busy: Boolean,
    supplyName: (String) -> String,
    onSelectSession: (String?) -> Unit,
    runSector: (String, JSONObject) -> Unit,
    openOrder: (sessionId: String, seatLabel: String) -> Unit,
    openPay: (session: JSONObject, lines: List<JSONObject>, payer: String) -> Unit,
    openGroupPay: (group: JSONObject, servedLines: List<JSONObject>) -> Unit,
    openSessionFor: (table: JSONObject) -> Unit,
    openTableEdit: (table: JSONObject) -> Unit,
    saveTablePosition: (table: JSONObject, fx: Double, fy: Double) -> Unit,
    generateTables: (zone: String, total: Int, letters: Boolean, capacity: Int, individual: List<Int>) -> Unit,
    saveTableDesign: (JSONObject,Int,FloorTableShape)->Unit,
    saveSeatArrangement: (table: JSONObject, params: List<Double>) -> Unit,
    addSeat: (table: JSONObject) -> Unit,
    removeSeat: (table: JSONObject, seatNo: Int) -> Unit,
    zoneNames: List<String> = emptyList(),
    createZone: (String)->Unit = {},
    rotateTable: (JSONObject,Double)->Unit = {_,_->},
    transferChair: (JSONObject,Int,JSONObject,Double)->Unit = {_,_,_,_->},
    createTableGroup: (List<JSONObject>,String,Int)->Unit = {_,_,_->},
    setTemporaryCapacity: (JSONObject,Int)->Unit = {_,_->},
    transferTemporaryPlace: (JSONObject,JSONObject)->Unit = {_,_->}
) {
    val tables=remember(permanentTables,layouts,sessions,ui.floorOrganize) {
        permanentTables.map {table ->
            if(ui.floorOrganize)table else {
                val session=sessions.firstOrNull {it.optString("table_id")==table.optString("id") && it.optString("status")=="OPEN"}
                val layout=layouts.firstOrNull {it.optString("session")==session?.optString("id")}
                if(layout==null)table else JSONObject(table.toString()).also {copy ->
                    val data=JSONObject(table.optString("data","{}"));val base=data.optInt("capacity",0);val next=layout.optInt("capacity",base)
                    val old=data.optJSONArray("seatPos");val positions=if(old==null)null else DoubleArray(old.length()){old.optDouble(it)}
                    data.put("baseCapacity",base).put("capacity",next).put("temporary",true)
                        .put("shape",data.optString("shape").ifBlank {FloorPlanLogic.tableShape(base).name})
                        .put("seatPos",JSONArray(FloorLayoutPolicy.resolve(positions,next).toList()))
                    copy.put("data",data.toString())
                }
            }
        }
    }
    var selectingTables by remember {mutableStateOf(false)}
    val selectedTables=remember {mutableStateListOf<String>()}
    var tableGroupName by remember {mutableStateOf("")}
    var temporaryTable by remember {mutableStateOf<String?>(null)}
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(20_000); now = Instant.now() } }

    val zones = remember(tables,zoneNames) { (zoneNames + tables.map { it.floorData().optString("zone").ifBlank { "Salle" } }).distinct().sorted().ifEmpty { listOf("Salle") } }
    val zone = ui.floorZone?.takeIf { it in zones } ?: zones.first()
    val zoneTables = remember(tables, zone) { tables.filter { it.floorData().optString("zone").ifBlank { "Salle" } == zone } }
    val sessionByTable = remember(sessions) { sessions.filter { it.optString("status") == "OPEN" }.associateBy { it.optString("table_id") } }
    val focused = zoneTables.firstOrNull { it.optString("id") == ui.floorTable }
    val seatByKey = remember(seats) { seats.associateBy { it.optString("session") + "|" + it.optString("seat") } }
    val groupByKey = remember(groups) {
        val map = mutableMapOf<String, JSONObject>()
        groups.forEach { group ->
            val members = group.optJSONArray("members") ?: JSONArray()
            for (i in 0 until members.length()) {
                val member = members.getJSONObject(i)
                map[member.optString("session") + "|" + member.optString("seat")] = group
            }
        }
        map
    }
    val allFloorOrders = remember(orders) { orders.floorOrders() }

    // Header: zone picker (a button opening a vertical list — zones never
    // scroll sideways on a phone), service/organise switch, group creation.
    var zonePicker by remember { mutableStateOf(false) }
    var zoneCreate by remember {mutableStateOf(false)}
    var zoneName by remember {mutableStateOf("")}
    var groupName by remember {mutableStateOf("")}
    var pendingChairTransfer by remember {mutableStateOf<FloorChairDrop?>(null)}
    var manualChair by remember {mutableStateOf<Pair<JSONObject,Int>?>(null)}
    var manualTarget by remember {mutableStateOf("")}
    SalleSummary(zone,zoneTables.size,zoneTables.sumOf {it.floorData().optInt("capacity",0)},ui.floorOrganize)
    Text("Salle · révision 04 intégrée",style=MaterialTheme.typography.labelSmall)
    var roomMenu by remember {mutableStateOf(false)}
    var chronoOpen by remember {mutableStateOf(false)}
    var chronoLimit by rememberSaveable {mutableIntStateOf(30)}
    var chronoDraft by remember {mutableIntStateOf(30)}
    val inSelection=selectingTables || ui.floorSelecting
    val chronoSessions=zoneTables.mapNotNull {table -> sessionByTable[table.optString("id")]?.let {table to it}}
    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        OutlinedButton(enabled=!busy,onClick={zonePicker=true}){Text("$zone ▾")}
        if(!ui.floorOrganize && !inSelection) {
            OutlinedButton(onClick={chronoDraft=chronoLimit;chronoOpen=true}){Text("⏱ Chrono")}
            Box {
                TextButton(enabled=!busy,onClick={roomMenu=true}){Text("⋮ Actions")}
                DropdownMenu(expanded=roomMenu,onDismissRequest={roomMenu=false}) {
                    if(canServe)DropdownMenuItem(text={Text("Réunir des tables")},onClick={roomMenu=false;selectingTables=true;selectedTables.clear();tableGroupName="Groupe de tables ${groups.size+1}";ui.floorTableOpen=false})
                    if(canServe)DropdownMenuItem(text={Text("Grouper des places")},onClick={roomMenu=false;ui.floorSelecting=true;groupName="Groupe ${groups.size+1}";ui.floorSelection.clear();ui.floorTableOpen=false})
                    groups.forEach {group -> DropdownMenuItem(text={Text(group.optString("label"))},onClick={roomMenu=false;ui.floorGroup=group.optString("id")})}
                    if(canEdit)DropdownMenuItem(text={Text("Configurer la salle")},onClick={roomMenu=false;ui.floorOrganize=true;ui.floorTable=null;ui.floorTableOpen=false})
                }
            }
        } else if(ui.floorOrganize) {
            TextButton(enabled=!busy,onClick={ui.floorOrganize=false;ui.floorTable=null}){Text("Retour au service")}
            TextButton(enabled=!busy,onClick={ui.floorGenerator=true}){Text("＋ Tables")}
            TextButton(enabled=!busy,onClick={zoneName="";zoneCreate=true}){Text("＋ Zone")}
        } else TextButton(enabled=!busy,onClick={selectingTables=false;selectedTables.clear();ui.floorSelecting=false;ui.floorSelection.clear()}){Text("Annuler la sélection")}
    }
    if(chronoOpen)OpalineDialog(onDismissRequest={chronoOpen=false},title={Text("Chrono de service · $zone")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Temps écoulé depuis l’ouverture de la table. Le seuil sert de repère visuel dans cette vue.")
            SalleCounter("Repère en minutes",chronoDraft,1,180){chronoDraft=it}
            if(chronoSessions.isEmpty())Text("Aucune table ouverte dans cette zone.")
            chronoSessions.forEach {(table,session) ->
                val opened=session.optString("opened")
                val minutes=runCatching {java.time.Duration.between(Instant.parse(opened),now).toMinutes().coerceAtLeast(0L)}.getOrNull()
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick={chronoOpen=false;ui.floorTable=table.optString("id");ui.floorTableOpen=true;onSelectSession(session.optString("id"))},modifier=Modifier.weight(1f)){Text("Table ${table.optString("label")}")}
                    Text(if(minutes==null)"Non disponible" else FloorPlanLogic.elapsedText(opened,now),color=if(minutes!=null && minutes>=chronoDraft)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    },confirmButton={TextButton(onClick={chronoLimit=chronoDraft;chronoOpen=false}){Text("Appliquer le repère")}},dismissButton={TextButton(onClick={chronoOpen=false}){Text("Fermer")}})
    if(zoneCreate)OpalineDialog(onDismissRequest={if(!busy)zoneCreate=false},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_48811e4defc2))},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            CatalogChoice(CatalogField("Zone",choices=listOf("Salle","Terrasse","Comptoir","Jardin","Étage","Salon privé").map {it to it},createLabel="+ Autre nom",onCreate={it}),zoneName,{zoneName=it})
            Text(androidx.compose.ui.res.stringResource(R.string.ui_1129d333692f))
        }
    },confirmButton={Button(enabled=!busy && zoneName.trim().length in 1..100 && zones.none {it.equals(zoneName.trim(),true)},onClick={createZone(zoneName.trim());zoneCreate=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_49b71c07524e))}},dismissButton={TextButton(enabled=!busy,onClick={zoneCreate=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
    if (zonePicker) FloorZoneDialog(
        zones = zones,
        counts = zones.associateWith { name -> tables.count { it.floorData().optString("zone").ifBlank { "Salle" } == name } },
        current = zone,
        onDismiss = { zonePicker = false },
        onPick = { ui.floorZone=it;zonePicker=false;ui.floorTable=null;ui.floorTableOpen=false;selectingTables=false;selectedTables.clear();ui.floorSelecting=false;ui.floorSelection.clear() }
    )
    if(selectingTables && !ui.floorOrganize)OpalineCard(Modifier.fillMaxWidth()) {
        OpalineField(tableGroupName,{tableGroupName=it},"Nom de l’addition commune")
        Text(androidx.compose.ui.res.stringResource(R.string.ui_8a9412458d42))
        Text(selectedTables.mapNotNull {id ->tables.firstOrNull {it.optString("id")==id}?.optString("label")}.joinToString(" + ").ifBlank {"Aucune table sélectionnée"})
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(enabled=!busy,onClick={selectingTables=false;selectedTables.clear()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}
            Button(enabled=!busy && selectedTables.size in 2..12 && tableGroupName.isNotBlank(),onClick={
                val selected=tables.filter {it.optString("id") in selectedTables}
                val color=floorGroupPalette.indices.firstOrNull {n ->groups.none {it.optInt("color")==n}} ?: 0
                createTableGroup(selected,tableGroupName.trim(),color);selectingTables=false;selectedTables.clear()
            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_69f1b649ffea))}
        }
    }
    if(canServe && !ui.floorOrganize && focused!=null && !selectingTables)OutlinedButton(enabled=!busy,onClick={temporaryTable=focused.optString("id")}){Text(androidx.compose.ui.res.stringResource(R.string.ui_72f1625455b0))}
    temporaryTable?.let {id ->
        val table=tables.firstOrNull {it.optString("id")==id}
        if(table!=null)FloorTemporaryCapacityDialog(table,tables,sessions,busy,{temporaryTable=null},
            {next ->setTemporaryCapacity(table,next);temporaryTable=null},
            {target ->transferTemporaryPlace(table,target);temporaryTable=null},
            {session ->runSector("CLOSE",JSONObject().put("session",session));temporaryTable=null})
    }
    if (ui.floorSelecting) {
        Spacer(Modifier.height(6.dp))
        OpalineCard(Modifier.fillMaxWidth()) {
            OpalineField(groupName,{groupName=it},"Nom du groupe")
            Text(ui.floorSelection.joinToString(" · "){it.substringAfter("|")}.ifBlank {"Touchez les places à réunir."},style=MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${ui.floorSelection.size} place(s) choisie(s)", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(enabled = !busy, onClick = { ui.floorSelecting = false; ui.floorSelection.clear() }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0)) }
                Button(enabled = !busy && ui.floorSelection.size >= 2 && groupName.isNotBlank(), onClick = {
                    val usedColors = groups.map { it.optInt("color") }.toSet()
                    val color = floorGroupPalette.indices.firstOrNull { it !in usedColors } ?: groups.size % floorGroupPalette.size
                    val members = JSONArray(ui.floorSelection.map { key ->
                        val parts = key.split("|", limit = 2)
                        JSONObject().put("session", parts[0]).put("seat", parts.getOrNull(1) ?: "")
                    })
                    runSector("GROUP_CREATE", JSONObject().put("id", newId()).put("label", groupName.trim()).put("color", color).put("members", members))
                    ui.floorSelecting = false; ui.floorSelection.clear()
                }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_cd048dfdbdae)) }
            }
        }
    }
    if(ui.floorOrganize && focused!=null) {
        val d=focused.floorData()
        val rotation=FloorLayoutPolicy.snapRotation(d.optDouble("rotation",0.0))
        Text("${focused.optString("label")} · ${rotation.toInt()}°",style=MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            OutlinedButton(enabled=!busy,onClick={rotateTable(focused,rotation-45)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_f39792e4008c))}
            OutlinedButton(enabled=!busy,onClick={rotateTable(focused,rotation+45)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_37007de09374))}
            TextButton(enabled=!busy,onClick={openTableEdit(focused)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_34e5620932ad))}
        }
        val position=FloorPlanLogic.positionOf(if(d.has("fx"))d.optDouble("fx") else null,if(d.has("fy"))d.optDouble("fy") else null,d.optInt("x"),d.optInt("y"))
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("Gauche" to (-0.05 to 0.0),"Droite" to (0.05 to 0.0),"Haut" to (0.0 to -0.05),"Bas" to (0.0 to 0.05)).forEach {(label,delta)->
                OutlinedButton(enabled=!busy,onClick={saveTablePosition(focused,FloorPlanLogic.clampSnap(position.first+delta.first),FloorPlanLogic.clampSnap(position.second+delta.second))}){Text(label)}
            }
        }
    }
    if (ui.floorOrganize) {
        Spacer(Modifier.height(6.dp))
        Text(androidx.compose.ui.res.stringResource(R.string.ui_cd3fe4162293), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    // The room canvas and the focused table's panel: side by side on a
    // wide screen (tablet landscape), stacked on a phone or a portrait
    // tablet, where the plan keeps the full width.
    val showPanel = focused != null && !ui.floorOrganize && !ui.floorSelecting && !selectingTables && ui.floorTableOpen
    Spacer(Modifier.height(8.dp))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth>=760.dp && LocalDensity.current.fontScale<=1.35f
        val room: @Composable () -> Unit = {
            FloorRoomCanvas(
                roomKey=zone,
                tables = zoneTables,
                sessionByTable = sessionByTable,
                orders = orders,
                seatByKey = seatByKey,
                groupByKey = groupByKey,
                organize = ui.floorOrganize && !busy,
                selecting = ui.floorSelecting,
                selection = ui.floorSelection,
                focusedTable = ui.floorTable,
                selectedTables = if(selectingTables)selectedTables.toSet() else emptySet(),
                now = now,
                planHeight = ViewportPolicy.viewportHeight(LocalOpalineWindowHeight.current.value.toDouble()).toFloat().dp,
                onTableClick = { table ->
                    if(selectingTables && !ui.floorOrganize) {
                        val id=table.optString("id");if(id in selectedTables)selectedTables.remove(id) else if(selectedTables.size<12)selectedTables.add(id)
                    } else if (ui.floorOrganize) { if (canEdit) ui.floorTable=table.optString("id") }
                    else if (!ui.floorSelecting) { ui.floorTable = table.optString("id"); ui.floorTableOpen = true; onSelectSession(sessionByTable[table.optString("id")]?.optString("id")) }
                },
                onSeatClick = { table, seatNo ->
                    val tableId = table.optString("id")
                    val session = sessionByTable[tableId]
                    if(selectingTables && !ui.floorOrganize) {
                        if(tableId in selectedTables)selectedTables.remove(tableId) else if(selectedTables.size<12)selectedTables.add(tableId)
                    } else if (ui.floorSelecting) {
                        if (session != null) {
                            val label = FloorPlanLogic.seatLabel(table.optString("label"), seatNo)
                            val key = session.optString("id") + "|" + label
                            val record = seatByKey[key]
                            val selectable = (record != null && record.optString("status") != "DONE") || orders.any { it.optString("session") == session.optString("id") && it.optString("seat") == label && it.optString("status") != "CANCELLED" && it.optString("status") != "PAID" }
                            if (selectable) { if (key in ui.floorSelection) ui.floorSelection.remove(key) else ui.floorSelection.add(key) }
                        }
                    } else if (!ui.floorOrganize) {
                        ui.floorTable = tableId; ui.floorSeat = tableId to seatNo
                    } else if(canEdit && !busy) {manualChair=table to seatNo;manualTarget=""}

                },
                onSavePosition = { table, fx, fy -> saveTablePosition(table, fx, fy) },
                onSaveSeatArrangement = { table, params -> saveSeatArrangement(table, params) },
                onTransferChair = {drop ->pendingChairTransfer=drop}
            )
        }
        // The table's action panel (défaut n° 6): beside the plan on a
        // wide screen, as before; on a narrow screen the SAME panel
        // opens in a dialog when the table is tapped — stacked under
        // the plan it sat below the fold, so the tap looked dead.
        val panel: @Composable (Boolean) -> Unit = { bare ->
            if (showPanel && focused != null) {
                val focusedSession = sessionByTable[focused.optString("id")]
                FloorTablePanel(
                    ui = ui, table = focused, session = focusedSession,
                    orders = if (focusedSession == null) emptyList() else orders.filter { it.optString("session") == focusedSession.optString("id") }.floorOrders(), seatByKey = seatByKey, groupByKey = groupByKey, now = now,
                    granularity = granularity, canServe = canServe, canEdit = canEdit, busy = busy, bare = bare,
                    onAddSeat = {if(ui.floorOrganize)addSeat(focused) else {ui.floorTableOpen=false;temporaryTable=focused.optString("id")}},
                    onOpenSession = { openSessionFor(focused) },
                    onOrderTable = { session -> openOrder(session.optString("id"), "") },
                    onPayTable = { session ->
                        val served = orders.filter { it.optString("session") == session.optString("id") && it.optString("status") == "SERVED" }
                        val group=groupByKey[session.optString("id")+"|"]
                        if(group!=null)ui.floorGroup=group.optString("id") else openPay(session, served, "Table " + focused.optString("label"))
                    },
                    onSelectSession = if (bare) { id -> ui.floorTableOpen = false; onSelectSession(id) } else onSelectSession
                )
            }
        }
        val inspector: @Composable ()->Unit = {
            if(ui.floorOrganize) {
                val table=focused?.takeIf {candidate -> zoneTables.any {it.optString("id")==candidate.optString("id")} }
                if(table==null)OpalineCard(Modifier.fillMaxWidth()) {
                    Text("Configuration",style=MaterialTheme.typography.titleMedium)
                    Text("Sélectionnez une table pour régler sa forme et ses places. Les déplacements sont enregistrés au relâchement.")
                    Button(enabled=!busy,onClick={ui.floorGenerator=true}){Text("Ajouter des tables")}
                } else SalleInspector(table.optString("id"),table.optString("label"),table.floorData().optInt("capacity",1).coerceIn(1,24),floorDimensions(table).shape,sessionByTable.containsKey(table.optString("id")),busy,{n,shape->saveTableDesign(table,n,shape)},{openTableEdit(table)})
            }
        }
        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) { room() }
                if(ui.floorOrganize)Box(Modifier.width(286.dp)){inspector()}
                else if (showPanel) Box(Modifier.width(310.dp)) { panel(false) }
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                room()
                if(ui.floorOrganize) {Spacer(Modifier.height(8.dp));inspector()}
            }
            if (showPanel && focused != null && ui.floorTableOpen) {
                OpalineDialog(
                    onDismissRequest = { ui.floorTableOpen = false },
                    title = { Text(androidx.compose.ui.res.stringResource(R.string.ui_4757c4a31593) + focused.optString("label")) },
                    text = { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { panel(true) } },
                    confirmButton = { TextButton(onClick = { ui.floorTableOpen = false }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d)) } }
                )
            }
        }
    }

    // Dialogs.
    val seatTarget = ui.floorSeat
    if (seatTarget != null) {
        val table = tables.firstOrNull { it.optString("id") == seatTarget.first }
        if (table != null) FloorSeatDialog(
            ui = ui, table = table, seatNo = seatTarget.second,
            session = sessionByTable[table.optString("id")],
            orders = orders, seatByKey = seatByKey, groupByKey = groupByKey, now = now,
            actorId = actorId, canServe = canServe, canEdit = canEdit, busy = busy, supplyName = supplyName,
            runSector = runSector, openOrder = openOrder, openPay = openPay, openGroupPay = openGroupPay,
            onRemoveSeat = { ui.floorSeat=null;temporaryTable=table.optString("id") }
        ) else ui.floorSeat = null
    }
    val moveTarget = ui.floorMove
    if (moveTarget != null) {
        val table = tables.firstOrNull { it.optString("id") == moveTarget.first }
        if (table != null) FloorServiceMoveDialog(
            sourceTable=table,seatNo=moveTarget.second,tables=tables,sessionByTable=sessionByTable,
            seatByKey=seatByKey,orders=orders,groups=groups,busy=busy,supplyName=supplyName,
            onDismiss={ui.floorMove=null},onMove={payload ->runSector("FLOOR_MOVE",payload)}
        ) else ui.floorMove = null
    }
    manualChair?.let {source ->
        val targets=zoneTables.filter {it.optString("id")!=source.first.optString("id")}
        OpalineDialog(onDismissRequest={if(!busy)manualChair=null},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_d43338f17387))},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Chaise ${source.second} de la table ${source.first.optString("label")}")
                CatalogChoice(CatalogField("Table de destination",choices=targets.map {it.optString("id") to it.optString("label")}),manualTarget,{manualTarget=it},!busy)
                Text(androidx.compose.ui.res.stringResource(R.string.ui_e8684512f395))
            }
        },confirmButton={Button(enabled=!busy && targets.any {it.optString("id")==manualTarget},onClick={
            val target=targets.first {it.optString("id")==manualTarget};pendingChairTransfer=FloorChairDrop(source.first,source.second,target,0.5);manualChair=null
        }){Text(androidx.compose.ui.res.stringResource(R.string.ui_3bc3807f225b))}},dismissButton={TextButton(enabled=!busy,onClick={manualChair=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
    }
    pendingChairTransfer?.let {drop ->
        val source=tables.firstOrNull {it.optString("id")==drop.source.optString("id")}
        val target=tables.firstOrNull {it.optString("id")==drop.target.optString("id")}
        val sourceActive=source!=null && sessionByTable.containsKey(source.optString("id"))
        val targetActive=target!=null && sessionByTable.containsKey(target.optString("id"))
        val canTransfer=source!=null && target!=null && !sourceActive && !targetActive &&
            target.floorData().optInt("capacity",0)<24 && source.optLong("revision")==drop.source.optLong("revision") && target.optLong("revision")==drop.target.optLong("revision")
        OpalineDialog(onDismissRequest={if(!busy)pendingChairTransfer=null},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_6011ddbd4e91))},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Chaise ${drop.seatNo} : ${drop.source.optString("label")} → ${drop.target.optString("label")}")
                Text(androidx.compose.ui.res.stringResource(R.string.ui_5975a68bed48))
                if(sourceActive || targetActive)Text(androidx.compose.ui.res.stringResource(R.string.ui_81a6bf242044),color=MaterialTheme.colorScheme.error)
                else if(!canTransfer)Text(androidx.compose.ui.res.stringResource(R.string.ui_b49cea608d4a),color=MaterialTheme.colorScheme.error)
            }
        },confirmButton={Button(enabled=!busy && canTransfer,onClick={transferChair(source!!,drop.seatNo,target!!,drop.anchor);pendingChairTransfer=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d4b0abf9940d))}},dismissButton={TextButton(enabled=!busy,onClick={pendingChairTransfer=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
    }
    if (ui.floorGenerator) FloorGeneratorDialog(initialZone = zone, existing = zoneTables.size, busy = busy, onDismiss = { ui.floorGenerator = false }, onGenerate = { z, total, letters, capacity, individual ->
        generateTables(z, total, letters, capacity, individual); ui.floorGenerator = false; ui.floorZone = z
    })
    val groupTarget = ui.floorGroup
    if (groupTarget != null) {
        val group = groups.firstOrNull { it.optString("id") == groupTarget }
        if (group != null) FloorGroupDialog(
            ui = ui, group = group, tables = tables, sessions = sessions, orders = orders,
            busy = busy, canServe = canServe, supplyName = supplyName, runSector = runSector, openGroupPay = openGroupPay
        ) else ui.floorGroup = null
    }
}

/** Zone picker: a vertical list in a dialog — zones never scroll sideways. */
@Composable
private fun FloorZoneDialog(
    zones: List<String>,
    counts: Map<String, Int>,
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    OpalineDialog(
        onDismissRequest = onDismiss,
        title = { Text(androidx.compose.ui.res.stringResource(R.string.ui_3d0bc7f7afa8)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                zones.forEach { name ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (name == current) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { onPick(name) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, fontWeight = if (name == current) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                        Text("${counts[name] ?: 0} table(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (name == current) Text(androidx.compose.ui.res.stringResource(R.string.ui_1dabba21cdad), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d)) } }
    )
}

private data class FloorChairDrop(val source: JSONObject,val seatNo: Int,val target: JSONObject,val anchor: Double)
private fun floorDimensions(table:JSONObject)=floorDimensionsForData(table.floorData())

/** The room itself: a warm floor panel on which the drawn tables sit. */
@Composable
private fun FloorRoomCanvas(
    roomKey: String,
    tables: List<JSONObject>,
    sessionByTable: Map<String, JSONObject>,
    orders: List<JSONObject>,
    seatByKey: Map<String, JSONObject>,
    groupByKey: Map<String, JSONObject>,
    organize: Boolean,
    selecting: Boolean,
    selection: List<String>,
    focusedTable: String?,
    selectedTables: Set<String>,
    now: Instant,
    planHeight: androidx.compose.ui.unit.Dp,
    onTableClick: (JSONObject) -> Unit,
    onSeatClick: (JSONObject, Int) -> Unit,
    onSavePosition: (JSONObject, Double, Double) -> Unit,
    onSaveSeatArrangement: (JSONObject, List<Double>) -> Unit,
    onTransferChair: (FloorChairDrop)->Unit
) {
    var listMode by rememberSaveable(roomKey){mutableStateOf(false)}
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(selected=!listMode,onClick={listMode=false},label={Text(androidx.compose.ui.res.stringResource(R.string.b56_plan))},modifier=Modifier.heightIn(min=48.dp))
            FilterChip(selected=listMode,onClick={listMode=true},label={Text(androidx.compose.ui.res.stringResource(R.string.b56_list))},modifier=Modifier.heightIn(min=48.dp).testTag("floor-list-mode"))
        }
        if(listMode)FloorAccessibleList(tables,sessionByTable,orders,seatByKey,groupByKey,focusedTable,selection,organize,onTableClick,onSeatClick,onSavePosition)
        else {
        val focused=tables.firstOrNull {it.optString("id")==focusedTable}?.floorData()
        val position=focused?.let {d ->FloorPlanLogic.positionOf(if(d.has("fx"))d.optDouble("fx") else null,if(d.has("fy"))d.optDouble("fy") else null,d.optInt("x"),d.optInt("y"))}
        FloorViewport(roomKey,planHeight,position?.first,position?.second) {planWidth,planHeight ->
        Box(Modifier.requiredSize(planWidth,planHeight)) {
            SalleArchitecture()
            Canvas(Modifier.fillMaxSize()) {
            val linked=tables.mapNotNull {table ->
                val session=sessionByTable[table.optString("id")] ?: return@mapNotNull null
                val group=groupByKey[session.optString("id")+"|"] ?: return@mapNotNull null
                Triple(table,group.optString("id"),group.optInt("color"))
            }.groupBy {it.second}
            linked.values.forEach {members ->
                val points=members.map {member ->
                    val d=member.first.floorData();val dimensions=floorDimensions(member.first)
                    val pos=FloorPlanLogic.positionOf(if(d.has("fx"))d.optDouble("fx") else null,if(d.has("fy"))d.optDouble("fy") else null,d.optInt("x"),d.optInt("y"))
                    val x=(planWidth.value-dimensions.footprint).coerceAtLeast(0.0)*pos.first+dimensions.footprint/2
                    val y=(planHeight.value-dimensions.footprint).coerceAtLeast(0.0)*pos.second+dimensions.footprint/2
                    Offset(x.toFloat()*density,y.toFloat()*density)
                }
                points.zipWithNext().forEach {(a,b)->drawLine(floorGroupColor(members.first().third).copy(alpha=0.65f),a,b,strokeWidth=3.dp.toPx())}
            }
        }
        tables.forEach { table ->
                val tableSession = sessionByTable[table.optString("id")]
                FloorTableView(
                    table = table,
                    session = tableSession,
                    orders = if (tableSession == null) emptyList() else orders.filter { it.optString("session") == tableSession.optString("id") }.floorOrders(),
                    seatByKey = seatByKey,
                    groupByKey = groupByKey,
                    organize = organize,
                    selecting = selecting,
                    selection = selection,
                    focused = table.optString("id") == focusedTable,
                    now = now,
                    planWidth = planWidth,
                    planHeight = planHeight,
                    onTableClick = { onTableClick(table) },
                    onSeatClick = { seatNo -> onSeatClick(table, seatNo) },
                    onSavePosition = { fx, fy -> onSavePosition(table, fx, fy) },
                    onSaveSeatArrangement = { params -> onSaveSeatArrangement(table, params) },
                    onChairDrop = {seatNo,x,y ->
                        val candidates=tables.filter {it.optString("id")!=table.optString("id")}.mapNotNull {target ->
                            val dimensions=floorDimensions(target);val d=target.floorData()
                            val pos=FloorPlanLogic.positionOf(if(d.has("fx"))d.optDouble("fx") else null,if(d.has("fy"))d.optDouble("fy") else null,d.optInt("x"),d.optInt("y"))
                            val cx=(planWidth.value-dimensions.footprint).coerceAtLeast(0.0)*pos.first+dimensions.footprint/2
                            val cy=(planHeight.value-dimensions.footprint).coerceAtLeast(0.0)*pos.second+dimensions.footprint/2
                            val local=FloorLayoutPolicy.rotate(x-cx,y-cy,-FloorLayoutPolicy.snapRotation(d.optDouble("rotation",0.0)))
                            val anchor=FloorLayoutPolicy.dropParam(local[0],local[1],dimensions.width,dimensions.height,dimensions.shape==FloorTableShape.ROUND,32.0)
                            if(anchor.isFinite())Triple(target,anchor,kotlin.math.hypot(x-cx,y-cy)) else null
                        }
                        val hit=candidates.minByOrNull {it.third}
                        if(hit!=null){onTransferChair(FloorChairDrop(table,seatNo,hit.first,hit.second));true}else false
                    }
                )
            }
            if (tables.isEmpty()) Text(androidx.compose.ui.res.stringResource(R.string.ui_5adca8035e4e), Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    }
    }
}

/**
 * One drawn table and its chairs. The top is a real table seen from
 * above — round, square or rectangular by capacity — filled with a soft
 * gradient in the table's state colour, ringed by a darker rim. Chairs
 * are drawn around it (backrest outward), one
 * per seat, coloured by the seat's state, ringed with their group's
 * colour when they belong to one. In Organiser mode both the table and
 * each chair move by long-press drag (the table's tap and drag run as
 * two dedicated detectors, never a `clickable` stacked with the drag).
 * The focused table — the one whose action panel is open — carries the
 * primary rim, so a tap on the body visibly selects the table.
 */
@Composable
private fun FloorTableView(
    table: JSONObject,
    session: JSONObject?,
    orders: List<FloorOrder>,
    seatByKey: Map<String, JSONObject>,
    groupByKey: Map<String, JSONObject>,
    organize: Boolean,
    selecting: Boolean,
    selection: List<String>,
    focused: Boolean,
    now: Instant,
    planWidth: androidx.compose.ui.unit.Dp,
    planHeight: androidx.compose.ui.unit.Dp,
    onTableClick: () -> Unit,
    onSeatClick: (Int) -> Unit,
    onSavePosition: (Double, Double) -> Unit,
    onSaveSeatArrangement: (List<Double>) -> Unit,
    onChairDrop: (Int,Double,Double)->Boolean
) {
    val currentChairDrop by rememberUpdatedState(onChairDrop)
    val data = table.floorData()
    val capacity = data.optInt("capacity", 0).coerceIn(0, 24)
    val label = table.optString("label")
    val sessionId = session?.optString("id")
    fun stateOf(seatNo: Int): FloorSeatState {
        if (sessionId == null) return FloorSeatState.FREE
        val seat = FloorPlanLogic.seatLabel(label, seatNo)
        return FloorPlanLogic.seatState(seatByKey[sessionId + "|" + seat]?.optString("status"), orders, seat)
    }
    val states = (1..capacity).map { stateOf(it) }
    val tableState = when {
        states.any { it == FloorSeatState.SERVED } -> FloorSeatState.SERVED
        states.any { it == FloorSeatState.ORDERED } -> FloorSeatState.ORDERED
        states.any { it == FloorSeatState.SEATED } || session != null -> FloorSeatState.SEATED
        else -> FloorSeatState.FREE
    }
    val occupied = states.count { it != FloorSeatState.FREE }

    // Drawn geometry: shape from capacity, chairs orbiting the top.
    val dimensions=floorDimensions(table)
    val shape=dimensions.shape
    val tableW=dimensions.width.dp
    val tableH=dimensions.height.dp
    val tableShape=when(shape){FloorTableShape.ROUND->CircleShape;FloorTableShape.SQUARE->RoundedCornerShape(18.dp);else->RoundedCornerShape(20.dp)}
    val angle=FloorLayoutPolicy.snapRotation(data.optDouble("rotation",0.0))
    val orbit=14.dp
    val chairBox=30.dp
    val containerW=dimensions.footprint.dp
    val containerH=containerW
    val padX=(containerW-tableW)/2
    val padY=(containerH-tableH)/2

    // Seat arrangement: stored perimeter parameters, defaults otherwise.
    // A local copy keeps a freshly dragged chair in place until the
    // refreshed table document comes back.
    val storedParams = remember(table.optString("data")) {
        val arr = data.optJSONArray("seatPos")
        if (arr == null) null else List(arr.length()) { arr.optDouble(it, Double.NaN) }
    }
    val resolvedParams = FloorPlanLogic.resolveSeatParams(storedParams, capacity)
    var localParams by remember(table.optString("id")) { mutableStateOf<List<Double>?>(null) }
    LaunchedEffect(table.optString("data")) { localParams = null }
    val seatParams = localParams ?: resolvedParams

    val density = LocalDensity.current
    val travelW = (planWidth - containerW).coerceAtLeast(0.dp)
    val travelH = (planHeight - containerH).coerceAtLeast(0.dp)
    val position = FloorPlanLogic.positionOf(if (data.has("fx")) data.optDouble("fx") else null, if (data.has("fy")) data.optDouble("fy") else null, data.optInt("x", 0), data.optInt("y", 0))
    val baseX = with(density) { (travelW * position.first.toFloat()).toPx() }
    val baseY = with(density) { (travelH * position.second.toFloat()).toPx() }
    var dragX by remember(table.optString("id")) { mutableFloatStateOf(0f) }
    var dragY by remember(table.optString("id")) { mutableFloatStateOf(0f) }
    var dragging by remember(table.optString("id")) { mutableStateOf(false) }

    val cardColor = when (tableState) {
        FloorSeatState.FREE -> salleWood
        FloorSeatState.SEATED -> MaterialTheme.colorScheme.primaryContainer
        FloorSeatState.ORDERED -> MaterialTheme.colorScheme.secondaryContainer
        FloorSeatState.SERVED -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val onCardColor = when (tableState) {
        FloorSeatState.FREE -> salleNavy
        FloorSeatState.SEATED -> MaterialTheme.colorScheme.onPrimaryContainer
        FloorSeatState.ORDERED -> MaterialTheme.colorScheme.onSecondaryContainer
        FloorSeatState.SERVED -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    val tableGroup=if(sessionId==null)null else groupByKey[sessionId+"|"]
    val rimColor = if (tableState == FloorSeatState.FREE) Color(0xFF9A5E30) else lerp(cardColor, Color.Black, 0.22f)

    Box(
        Modifier.offset { IntOffset((baseX + dragX).roundToInt(), (baseY + dragY).roundToInt()) }.size(containerW, containerH).rotate(angle.toFloat())
    ) {
        // The table top: gradient fill (part of the table drawing) and a
        // darker rim that reads as the top's edge.
        Box(
            Modifier.align(Alignment.Center).size(tableW, tableH)
                .clip(tableShape)
                .background(Brush.verticalGradient(listOf(lerp(cardColor, Color.White, 0.20f), cardColor, lerp(cardColor, Color.Black, 0.10f))))
                .border(if (dragging || focused) 2.5.dp else 2.dp, if (dragging || focused) MaterialTheme.colorScheme.primary else tableGroup?.let {floorGroupColor(it.optInt("color"))} ?: rimColor, tableShape)
                .then(
                    // Défaut n° 5: in Organiser mode the tap and the
                    // long-press drag get their own dedicated detectors
                    // in parallel — no `clickable` stacked on the same
                    // node, whose press consumption competed with the
                    // long-press watcher on the same chain.
                    if (organize) Modifier
                        .pointerInput(table.optString("id"),table.optString("data"),planWidth,planHeight) {
                            detectTapGestures(onTap = { onTableClick() })
                        }
                        .pointerInput(table.optString("id"),table.optString("data"),planWidth,planHeight) {
                            detectDragGestures(
                                onDragStart = { dragging = true },
                                onDragEnd = {
                                    val travelPxW = with(density) { travelW.toPx() }.coerceAtLeast(1f)
                                    val travelPxH = with(density) { travelH.toPx() }.coerceAtLeast(1f)
                                    onSavePosition(FloorPlanLogic.clampSnap(((baseX + dragX) / travelPxW).toDouble()), FloorPlanLogic.clampSnap(((baseY + dragY) / travelPxH).toDouble()))
                                    dragX = 0f; dragY = 0f; dragging = false
                                },
                                onDragCancel = { dragX = 0f; dragY = 0f; dragging = false },
                                onDrag = { change, amount -> change.consume(); val delta=FloorLayoutPolicy.rotate(amount.x.toDouble(),amount.y.toDouble(),angle);dragX = (dragX + delta[0].toFloat()).coerceIn(-baseX, with(density) { travelW.toPx() } - baseX); dragY = (dragY + delta[1].toFloat()).coerceIn(-baseY, with(density) { travelH.toPx() } - baseY) }
                            )
                        }
                    else Modifier.clickable { onTableClick() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.fillMaxSize().padding(5.dp).clip(tableShape).border(1.dp, Color.White.copy(alpha = 0.28f), tableShape))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label,Modifier.clip(RoundedCornerShape(14.dp)).background(salleNavy).padding(horizontal=10.dp,vertical=3.dp),fontWeight=FontWeight.Bold,fontSize=17.sp,color=Color.White,maxLines=1)
                if(tableGroup!=null)Text(tableGroup.optString("label"),fontSize=9.sp,maxLines=1,color=floorGroupColor(tableGroup.optInt("color")))
                Text(if (session == null) "$capacity places" else "$occupied/$capacity", fontSize = 10.sp, color = onCardColor.copy(alpha = 0.75f))
                session?.optString("opened")?.takeIf {it.isNotBlank()}?.let {Text("⏱ ${FloorPlanLogic.elapsedText(it,now)}",fontSize=10.sp,color=onCardColor)}
            }
            // Group dots present at this table.
            if (sessionId != null) {
                val present = (1..capacity).mapNotNull { seatNo -> groupByKey[sessionId + "|" + FloorPlanLogic.seatLabel(label, seatNo)] }.distinctBy { it.optString("id") }
                if (present.isNotEmpty()) Row(Modifier.align(Alignment.TopCenter).padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    present.forEach { group -> Box(Modifier.size(8.dp).clip(CircleShape).background(floorGroupColor(group.optInt("color")))) }
                }
            }
        }
        // The chairs around the table — always drawn, clickable in
        // service, draggable in Organiser mode.
        (1..capacity).forEach { seatNo ->
            val param = seatParams.getOrElse(seatNo - 1) { 0.0 }
            val state = states[seatNo - 1]
            val seat = FloorPlanLogic.seatLabel(label, seatNo)
            val group = if (sessionId == null) null else (groupByKey[sessionId + "|" + seat] ?: groupByKey[sessionId+"|"])
            val isSelected = sessionId != null && (sessionId + "|" + seat) in selection
            // Chair centre: on the circle for a round table, on the
            // inflated rectangle's perimeter otherwise.
            val centerX: androidx.compose.ui.unit.Dp
            val centerY: androidx.compose.ui.unit.Dp
            val rotation: Float
            if (shape == FloorTableShape.ROUND) {
                val angle = Math.toRadians(param * 90.0)
                val radius = tableW / 2 + orbit
                centerX = containerW / 2 + radius * kotlin.math.sin(angle).toFloat()
                centerY = containerH / 2 - radius * kotlin.math.cos(angle).toFloat()
                rotation = FloorPlanLogic.roundSeatRotationDegrees(param)
            } else {
                val point = FloorPlanLogic.perimeterPoint(param)
                centerX = (padX - orbit) + (tableW + orbit * 2) * point.first.toFloat()
                centerY = (padY - orbit) + (tableH + orbit * 2) * point.second.toFloat()
                rotation = FloorPlanLogic.seatRotationDegrees(param)
            }
            var chairDrag by remember(table.optString("id"), seatNo) { mutableStateOf(Offset.Zero) }
            var chairDragging by remember(table.optString("id"), seatNo) { mutableStateOf(false) }
            Box(
                Modifier.offset {
                    IntOffset(
                        with(density) { (centerX - chairBox / 2).toPx() }.roundToInt() + chairDrag.x.roundToInt(),
                        with(density) { (centerY - chairBox / 2).toPx() }.roundToInt() + chairDrag.y.roundToInt()
                    )
                }.size(chairBox)
                    .semantics {
                        contentDescription="${table.optString("label")} · place $seatNo · ${state.name}"
                        role=androidx.compose.ui.semantics.Role.Button
                                                onClick {onSeatClick(seatNo);true}
                    }
                    .then(
                        if (organize) Modifier.pointerInput(table.optString("id"),table.optString("data"),seatNo,"tap") {detectTapGestures(onTap={onSeatClick(seatNo)})}.pointerInput(table.optString("id"),table.optString("data"),planWidth,planHeight, seatNo) {
                            detectDragGestures(
                                onDragStart = { chairDragging = true },
                                onDragEnd = {
                                    val droppedX = centerX + with(density) { chairDrag.x.toDp() }
                                    val droppedY = centerY + with(density) { chairDrag.y.toDp() }
                                    val localX=(droppedX-containerW/2).value.toDouble()
                                    val localY=(droppedY-containerH/2).value.toDouble()
                                    val world=FloorLayoutPolicy.rotate(localX,localY,angle)
                                    val roomX=with(density){baseX.toDp()}.value+containerW.value/2+world[0]
                                    val roomY=with(density){baseY.toDp()}.value+containerH.value/2+world[1]
                                    val transferred=currentChairDrop(seatNo,roomX,roomY)
                                    if(!transferred) {
                                    val newParam = if (shape == FloorTableShape.ROUND) {
                                        FloorPlanLogic.roundParamFromPoint(
                                            with(density) { (droppedX - containerW / 2).toPx() }.toDouble(),
                                            with(density) { (droppedY - containerH / 2).toPx() }.toDouble()
                                        )
                                    } else {
                                        FloorPlanLogic.nearestPerimeterParam(
                                            ((droppedX - padX) / tableW).toDouble(),
                                            ((droppedY - padY) / tableH).toDouble()
                                        )
                                    }
                                    val updated = seatParams.toMutableList()
                                    if (seatNo - 1 in updated.indices) { updated[seatNo - 1] = newParam; localParams = updated; onSaveSeatArrangement(updated) }
                                    }
                                    chairDrag = Offset.Zero; chairDragging = false
                                },
                                onDragCancel = { chairDrag = Offset.Zero; chairDragging = false },
                                onDrag = { change, amount -> change.consume(); chairDrag += amount }
                            )
                        } else Modifier.clickable { onSeatClick(seatNo) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                FloorChair(state = state, groupColor = group?.let { floorGroupColor(it.optInt("color")) }, selected = isSelected, seatNo = seatNo, rotation = rotation, lifted = chairDragging)
            }
        }
    }
}

/**
 * One drawn chair, seen from above: a backrest bar and a cushion, turned
 * so the backrest faces away from the table. The cushion carries the
 * seat's state colour and number; a group rings it in the group's
 * colour, the group-selection mode in the primary colour.
 */
@Composable
private fun FloorChair(
    state: FloorSeatState,
    groupColor: Color?,
    selected: Boolean,
    seatNo: Int,
    rotation: Float,
    lifted: Boolean
) {
    val bg = when (state) {
        FloorSeatState.FREE -> salleIvory
        FloorSeatState.SEATED -> MaterialTheme.colorScheme.primary
        FloorSeatState.ORDERED -> MaterialTheme.colorScheme.secondary
        FloorSeatState.SERVED -> MaterialTheme.colorScheme.tertiary
    }
    val fg = when (state) {
        FloorSeatState.FREE -> salleNavy
        FloorSeatState.SEATED -> MaterialTheme.colorScheme.onPrimary
        FloorSeatState.ORDERED -> MaterialTheme.colorScheme.onSecondary
        FloorSeatState.SERVED -> MaterialTheme.colorScheme.onTertiary
    }
    val ring = when {
        selected -> 2.5.dp to MaterialTheme.colorScheme.primary
        groupColor != null -> 2.dp to groupColor
        else -> 1.dp to lerp(bg, Color.Black, 0.18f)
    }
    Box(Modifier.size(28.dp).rotate(rotation), contentAlignment = Alignment.TopCenter) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Backrest.
            Box(Modifier.width(19.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(lerp(bg, Color.Black, 0.16f)).border(0.5.dp, lerp(bg, Color.Black, 0.28f), RoundedCornerShape(3.dp)))
            Spacer(Modifier.height(1.5.dp))
            // Cushion with the seat number (kept upright against the rotation).
            Box(
                Modifier.size(19.dp).clip(RoundedCornerShape(6.dp))
                    .background(if (lifted) lerp(bg, Color.White, 0.18f) else bg)
                    .border(ring.first, ring.second, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) { Text(seatNo.toString(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = fg, modifier = Modifier.rotate(-rotation)) }
        }
    }
}

@Composable
private fun FloorTablePanel(
    ui: SectorWorkspace,
    table: JSONObject,
    session: JSONObject?,
    orders: List<FloorOrder>,
    seatByKey: Map<String, JSONObject>,
    groupByKey: Map<String, JSONObject>,
    now: Instant,
    granularity: String,
    canServe: Boolean,
    canEdit: Boolean,
    busy: Boolean,
    // Défaut n° 6 : en présentation étroite, le même panneau est hébergé
    // dans un dialogue — `bare` retire la carte englobante et le titre,
    // que le dialogue fournit déjà.
    bare: Boolean = false,
    onAddSeat: () -> Unit,
    onOpenSession: () -> Unit,
    onOrderTable: (JSONObject) -> Unit,
    onPayTable: (JSONObject) -> Unit,
    onSelectSession: (String?) -> Unit
) {
    val data = table.floorData()
    val capacity = data.optInt("capacity", 0).coerceIn(0, 24)
    val label = table.optString("label")
    val sessionId = session?.optString("id")
    val body: @Composable ColumnScope.() -> Unit = {
        if(data.optBoolean("temporary"))Text("Séance : $capacity places · plan permanent : ${data.optInt("baseCapacity")} places",style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!bare) Text("Table $label", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            else Spacer(Modifier.weight(1f))
            if (session != null) Text("Serveur : ${session.optString("server")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..capacity).forEach { seatNo ->
                val seat = FloorPlanLogic.seatLabel(label, seatNo)
                val record = if (sessionId == null) null else seatByKey[sessionId + "|" + seat]
                val state = if (sessionId == null) FloorSeatState.FREE else FloorPlanLogic.seatState(record?.optString("status"), orders, seat)
                val group = if (sessionId == null) null else (groupByKey[sessionId + "|" + seat] ?: groupByKey[sessionId+"|"])
                OpalineFilterChip(
                    selected = state != FloorSeatState.FREE, enabled = !busy,
                    onClick = { ui.floorSeat = table.optString("id") to seatNo },
                    label = {
                        val total = if (sessionId == null) 0L else FloorPlanLogic.seatTotal(orders, seat)
                        Text(buildString {
                            append(seat); append(" · "); append(seatStateWord(state).substringBefore(" ·"))
                            if (record != null && state != FloorSeatState.FREE) { append(" · "); append(FloorPlanLogic.elapsedText(record.optString("installed_at"), now)) }
                            if (total > 0) { append(" · "); append(moneyText(total)) }
                            if (group != null) { append(" · "); append(group.optString("label")) }
                        })
                    }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (session == null) {
                if (canServe) Button(enabled = !busy, onClick = onOpenSession) { Text(androidx.compose.ui.res.stringResource(R.string.ui_1693455ca064)) }
            } else {
                if (canServe && granularity != "SEAT") OutlinedButton(enabled = !busy, onClick = { onOrderTable(session) }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_c9e9f6ece484)) }
                if (canServe) {
                    val tableServed = orders.filter { it.status == "SERVED" }.sumOf { it.fixedAmount ?: lineAmount(it.quantity, it.price) }
                    TextButton(enabled = !busy, onClick = { onSelectSession(sessionId) }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_08022b518668)) }
                    if (tableServed > 0) TextButton(enabled = !busy, onClick = { onPayTable(session) }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_d6e53d8b2288)) }
                }
            }
        }
        // Spécification de Steve, point 3 : depuis la table, ajouter une
        // chaise — le geste direct, sans passer par l'édition complète
        // de la table. La capacité grandit d'un cran (plafond du modèle :
        // 24) et la nouvelle chaise apparaît sur le plan à une place
        // libre de l'arrangement.
        if (canServe && capacity < 24) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(enabled = !busy, onClick = onAddSeat) { Text(androidx.compose.ui.res.stringResource(R.string.ui_8fb0d61f0ad3)) }
            }
        }
    }
    if (bare) Column(Modifier.fillMaxWidth()) { body() }
    else OpalineCard(Modifier.fillMaxWidth()) { body() }
}

private fun floorQty(milli: Long): String = if (milli % 1000L == 0L) (milli / 1000).toString() else (milli / 1000.0).toString().trimEnd('0').trimEnd('.')

private fun floorLineStatus(status: String): String = when (status) {
    "ORDERED" -> "Commandée"
    "PREPARING" -> "En préparation"
    "READY" -> "Prête"
    "SERVED" -> "Servie"
    else -> status
}

@Composable
private fun FloorSeatDialog(
    ui: SectorWorkspace,
    table: JSONObject,
    seatNo: Int,
    session: JSONObject?,
    orders: List<JSONObject>,
    seatByKey: Map<String, JSONObject>,
    groupByKey: Map<String, JSONObject>,
    now: Instant,
    actorId: String,
    canServe: Boolean,
    canEdit: Boolean,
    busy: Boolean,
    supplyName: (String) -> String,
    runSector: (String, JSONObject) -> Unit,
    openOrder: (sessionId: String, seatLabel: String) -> Unit,
    openPay: (session: JSONObject, lines: List<JSONObject>, payer: String) -> Unit,
    openGroupPay: (group: JSONObject, servedLines: List<JSONObject>) -> Unit,
    onRemoveSeat: () -> Unit
) {
    val tableLabel = table.optString("label")
    val seat = FloorPlanLogic.seatLabel(tableLabel, seatNo)
    val sessionId = session?.optString("id")
    val sessionOrders = if (sessionId == null) emptyList() else orders.filter { it.optString("session") == sessionId }
    val record = if (sessionId == null) null else seatByKey[sessionId + "|" + seat]
    val state = FloorPlanLogic.seatState(record?.optString("status"), sessionOrders.floorOrders(), seat)
    val seatLines = sessionOrders.filter { it.optString("seat") == seat && it.optString("status") != "CANCELLED" && it.optString("status") != "PAID" }
    val servedLines = seatLines.filter { it.optString("status") == "SERVED" }
    val pendingLines = seatLines.filter { it.optString("status") in listOf("ORDERED", "PREPARING", "READY") }
    val total = FloorPlanLogic.seatTotal(sessionOrders.floorOrders(), seat)
    val personPresent=record!=null && record.optString("status")!="DONE" && record.floorData().optBoolean("personPresent",true)
    val group = if (sessionId == null) null else (groupByKey[sessionId + "|" + seat] ?: groupByKey[sessionId+"|"])
    val groupServedLines = if (group == null) emptyList() else {
        val members = group.optJSONArray("members") ?: JSONArray()
        val collected = mutableListOf<JSONObject>()
        for (i in 0 until members.length()) {
            val member = members.getJSONObject(i)
            collected += orders.filter { it.optString("session") == member.optString("session") && it.optString("seat") == member.optString("seat") && it.optString("status") == "SERVED" }
        }
        collected
    }
    // Suppression d'une chaise libre : confirmation en deux temps dans
    // le dialogue même, sans dialogue par-dessus le dialogue.
    var confirmRemove by remember { mutableStateOf(false) }
    OpalineDialog(
        onDismissRequest = { ui.floorSeat = null },
        title = { Text("Place $seat") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(seatStateWord(state), fontWeight = FontWeight.SemiBold)
                    if (record != null && state != FloorSeatState.FREE) Text(androidx.compose.ui.res.stringResource(R.string.ui_6e01f78b9eb4) + FloorPlanLogic.elapsedText(record.optString("installed_at"), now), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (group != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(floorGroupColor(group.optInt("color"))))
                        Text("${group.optString("label")} · facturation commune", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (seatLines.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_ea1ecd8fc0e7), fontWeight = FontWeight.SemiBold)
                    seatLines.forEach { line ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text("${supplyName(line.optString("supply"))} × ${floorQty(line.optLong("quantity"))}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Text(floorLineStatus(line.optString("status")), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(moneyText(serviceBill(listOf(line))), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_c9b3c38247f7), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(moneyText(total), fontWeight = FontWeight.Bold)
                    }
                }
                if(record!=null && !personPresent && seatLines.isNotEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_2af03f9d4cf0),color=MaterialTheme.colorScheme.tertiary,style=MaterialTheme.typography.bodySmall)
                if (canServe) {
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        when (state) {
                            FloorSeatState.FREE -> Button(enabled = !busy, onClick = {
                                runSector("SEAT_IN", JSONObject().put("id", sessionId ?: newId()).put("table", table.optString("id")).put("seatNo", seatNo).put("server", actorId))
                            }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(R.string.ui_8bd1be890bd3)) }
                            FloorSeatState.SEATED -> {
                                Button(enabled = !busy && sessionId != null, onClick = { ui.floorSeat = null; openOrder(sessionId!!, seat) }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(R.string.ui_16af7be312e1)) }
                                if (record != null) TextButton(enabled = !busy, onClick = {
                                    runSector("SEAT_OUT", JSONObject().put("session", sessionId).put("seat", seat)); ui.floorSeat = null
                                }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_fd5b426ad1ad)) }
                                // Spécification de Steve, point 3 : le
                                // déplacement vers une autre table doit
                                // être proposé dès qu'un client est assis,
                                // pas seulement après sa première commande.
                                if (record != null) TextButton(enabled = !busy, onClick = { ui.floorSeat = null; ui.floorMove = table.optString("id") to seatNo }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_1f41cb6d2c03)) }
                            }
                            else -> {
                                if (pendingLines.isNotEmpty()) Button(enabled = !busy, onClick = {
                                    runSector("SEAT_SERVED", JSONObject().put("session", sessionId).put("seat", seat))
                                }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(R.string.ui_084d74048699)) }
                                OutlinedButton(enabled = !busy && sessionId != null, onClick = { ui.floorSeat = null; openOrder(sessionId!!, seat) }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(R.string.ui_174d0d30c309)) }
                                if (group != null && groupServedLines.isNotEmpty()) Button(enabled = !busy, onClick = {
                                    ui.floorSeat = null; openGroupPay(group, groupServedLines)
                                }, modifier = Modifier.fillMaxWidth()) { Text("Facturer le groupe ${group.optString("label")}") }
                                else if (servedLines.isNotEmpty() && session != null) Button(enabled = !busy, onClick = {
                                    ui.floorSeat = null; openPay(session, servedLines, seat)
                                }, modifier = Modifier.fillMaxWidth()) { Text(if (pendingLines.isEmpty()) "Il a fini et il a payé" else "Régler les lignes servies") }
                                TextButton(enabled = !busy, onClick = { ui.floorSeat = null; ui.floorMove = table.optString("id") to seatNo }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_1f41cb6d2c03)) }
                                if (group != null) TextButton(enabled = !busy, onClick = {
                                    runSector("GROUP_DISSOLVE", JSONObject().put("group", group.optString("id"))); ui.floorSeat = null
                                }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_c6f311bf59d4)) }
                            }
                        }
                    }
                }
                // Spécification de Steve, point 3 : supprimer la chaise
                // depuis son propre dialogue — une place LIBRE seulement,
                // et seulement si aucune place plus loin n'est en service
                // (retirer une chaise renumérote celles qui la suivent :
                // leurs étiquettes portent le service en cours). Geste
                // d'organisation : droit d'édition du plan, pas de service.
                if (canEdit && state == FloorSeatState.FREE) {
                    val capacity = table.floorData().optInt("capacity", 0).coerceIn(1, 24)
                    // Les membres d'un groupe sont référencés par leur
                    // étiquette : une place de groupe, même terminée,
                    // bloque le retrait tant que le groupe existe.
                    val laterBlocked = sessionId != null && ((seatNo + 1)..capacity).any { laterNo ->
                        val laterSeat = FloorPlanLogic.seatLabel(tableLabel, laterNo)
                        groupByKey[sessionId + "|" + laterSeat] != null ||
                            FloorPlanLogic.seatState(seatByKey[sessionId + "|" + laterSeat]?.optString("status"), sessionOrders.floorOrders(), laterSeat) != FloorSeatState.FREE
                    }
                    Spacer(Modifier.height(12.dp))
                    if (capacity <= 1) {
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_156bfe2eff3d), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (group != null) {
                        Text("Cette place appartient au groupe ${group.optString("label")} : dissolvez le groupe avant de retirer la chaise.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (laterBlocked) {
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_5d7d85fa2b3c), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (confirmRemove) {
                        Button(enabled = !busy, onClick = { ui.floorSeat = null; onRemoveSeat() }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)) { Text(androidx.compose.ui.res.stringResource(R.string.ui_eb3b76d2f38a)) }
                        TextButton(enabled = !busy, onClick = { confirmRemove = false }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_bc5a938bc666)) }
                    } else {
                        OutlinedButton(enabled = !busy, onClick = { confirmRemove = true }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(R.string.ui_03ce55f25ae4)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { ui.floorSeat = null }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d)) } }
    )
}


@Composable
private fun FloorGeneratorDialog(initialZone:String,existing:Int,busy:Boolean,onDismiss:()->Unit,onGenerate:(String,Int,Boolean,Int,List<Int>)->Unit) {
    var count by rememberSaveable(initialZone){mutableIntStateOf(minOf(4,60-existing).coerceAtLeast(1))}
    var standard by rememberSaveable(initialZone){mutableIntStateOf(4)}
    var letters by rememberSaveable(initialZone){mutableStateOf(false)}
    var index by rememberSaveable(initialZone){mutableIntStateOf(0)}
    val capacities=remember(initialZone){mutableStateMapOf<Int,Int>()}
    val selected=index.coerceIn(0,count-1)
    val values=List(count){capacities[it] ?: standard}
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text("Équiper $initialZone")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=530.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Text("$existing tables en place. Elles restent inchangées.")
            SalleCounter("Tables à ajouter",count,1,(60-existing).coerceAtLeast(1),!busy && existing<60){count=it}
            Row(verticalAlignment=Alignment.CenterVertically){Text("Identifiants alphabétiques",Modifier.weight(1f));Switch(letters,{letters=it})}
            SalleCounter("Chaises par défaut",standard,1,24,!busy){standard=it}
            if(count>1)SalleCounter("Table à personnaliser",selected+1,1,count,!busy){index=it-1}
            SalleFurniturePreview("${selected+1}",values[selected],FloorPlanLogic.tableShape(values[selected]))
            SalleCounter("Chaises de la nouvelle table ${selected+1}",values[selected],1,24,!busy){capacities[selected]=it}
            Text("Après ajout : ${existing+count} tables · ${values.sum()} nouvelles places",style=MaterialTheme.typography.titleSmall)
            if(existing>=60)Text("Cette zone compte déjà 60 tables.",color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={Button(enabled=!busy && existing+count<=60,onClick={onGenerate(initialZone,existing+count,letters,standard,values)}){Text("Ajouter au plan")}},dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text("Annuler")}})
}

@Composable
private fun FloorGroupDialog(
    ui: SectorWorkspace,
    group: JSONObject,
    tables: List<JSONObject>,
    sessions: List<JSONObject>,
    orders: List<JSONObject>,
    busy: Boolean,
    canServe: Boolean,
    supplyName: (String) -> String,
    runSector: (String, JSONObject) -> Unit,
    openGroupPay: (group: JSONObject, servedLines: List<JSONObject>) -> Unit
) {
    val members = group.optJSONArray("members") ?: JSONArray()
    val sessionById = sessions.associateBy { it.optString("id") }
    val tableById = tables.associateBy { it.optString("id") }
    fun memberLines(member: JSONObject): List<JSONObject> = orders.filter { it.optString("session") == member.optString("session") && it.optString("seat") == member.optString("seat") && it.optString("status") != "CANCELLED" && it.optString("status") != "PAID" }
    val allLines = (0 until members.length()).flatMap { memberLines(members.getJSONObject(it)) }
    val servedLines = allLines.filter { it.optString("status") == "SERVED" }
    val grandTotal = serviceBill(allLines)
    val tableMembers=group.optJSONArray("tableMembers")?.objects() ?: emptyList()
    OpalineDialog(
        onDismissRequest = { ui.floorGroup = null },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(floorGroupColor(group.optInt("color"))))
                Text(group.optString("label"))
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if(tableMembers.isNotEmpty()) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_f7858ab5ac15)+tableMembers.joinToString(" + "){tableById[it.optString("table_id")]?.optString("label") ?: "Table"},style=MaterialTheme.typography.titleSmall)
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_98aa75641392),style=MaterialTheme.typography.bodySmall)
                }
                for (i in 0 until members.length()) {
                    val member = members.getJSONObject(i)
                    val tableLabel = tableById[sessionById[member.optString("session")]?.optString("table_id")]?.optString("label") ?: "?"
                    val lines = memberLines(member)
                    Text("Table $tableLabel · Place ${member.optString("seat")}", fontWeight = FontWeight.SemiBold)
                    lines.forEach { line ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                            Text("${supplyName(line.optString("supply"))} × ${floorQty(line.optLong("quantity"))}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Text(floorLineStatus(line.optString("status")), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(moneyText(serviceBill(listOf(line))), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    if (lines.isEmpty()) Text(androidx.compose.ui.res.stringResource(R.string.ui_8243ae53553f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }
                Row(Modifier.fillMaxWidth()) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_24d2a7ca8989), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(moneyText(grandTotal), fontWeight = FontWeight.Bold)
                }
                if (canServe) {
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (servedLines.isNotEmpty()) Button(enabled = !busy, onClick = { ui.floorGroup = null; openGroupPay(group, servedLines) }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(R.string.ui_92ef353ef25f)) }
                        TextButton(enabled = !busy, onClick = { runSector("GROUP_DISSOLVE", JSONObject().put("group", group.optString("id"))); ui.floorGroup = null }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_c6f311bf59d4)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { ui.floorGroup = null }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d)) } }
    )
}

/** Searchable non-spatial route: same callbacks, permissions and seat identities as the plan. */
@Composable private fun FloorAccessibleList(tables: List<JSONObject>,sessions: Map<String,JSONObject>,orders: List<JSONObject>,seats: Map<String,JSONObject>,groups: Map<String,JSONObject>,focused: String?,selection: List<String>,organize: Boolean,onTable: (JSONObject)->Unit,onSeat: (JSONObject,Int)->Unit,onSavePosition: (JSONObject,Double,Double)->Unit) {
    var query by rememberSaveable {mutableStateOf("")}
    var positionTable by remember {mutableStateOf<JSONObject?>(null)}
    var selectedTable by rememberSaveable {mutableStateOf(focused)}
    var page by rememberSaveable {mutableIntStateOf(0)}
    var onlyAvailable by rememberSaveable {mutableStateOf(false)}
    val filtered=tables.filter {it.optString("label").contains(query.trim(),true) && (!onlyAvailable || sessions[it.optString("id")]==null)}.sortedBy {it.optString("label")}
    val lastPage=((filtered.size-1).coerceAtLeast(0))/20
    LaunchedEffect(query,filtered.size){page=page.coerceIn(0,lastPage)}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        OpalineField(query,{query=it;page=0},androidx.compose.ui.res.stringResource(R.string.b56_search_table))
        FilterChip(selected=onlyAvailable,onClick={onlyAvailable=!onlyAvailable;page=0},label={Text("Tables libres seulement")})
        if(filtered.isEmpty())Text("Aucune table ne correspond à la recherche.",style=MaterialTheme.typography.bodySmall)
        Text(androidx.compose.ui.res.stringResource(R.string.b56_list_help),style=MaterialTheme.typography.bodySmall)
        Column(Modifier.fillMaxWidth().heightIn(max=300.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            filtered.drop(page.coerceIn(0,lastPage)*20).take(20).forEach {table ->
                val id=table.optString("id");val capacity=table.floorData().optInt("capacity").coerceIn(0,24)
                OutlinedButton(onClick={selectedTable=id},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).semantics {selected=selectedTable==id}) {
                    Text("${table.optString("label")} · $capacity places · ${if(sessions[id]==null)"libre" else "séance ouverte"}")
                }
            }
        }
        if(filtered.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.b56_no_table))
        Row {TextButton(enabled=page>0,onClick={page--},modifier=Modifier.heightIn(min=48.dp)){Text(androidx.compose.ui.res.stringResource(R.string.b56_previous))};Text("${page.coerceIn(0,lastPage)+1}/${lastPage+1}",Modifier.align(Alignment.CenterVertically));TextButton(enabled=page<lastPage,onClick={page++},modifier=Modifier.heightIn(min=48.dp)){Text(androidx.compose.ui.res.stringResource(R.string.b56_next))}}
        tables.firstOrNull {it.optString("id")==selectedTable}?.let {table ->
            val id=table.optString("id");val session=sessions[id];val sessionId=session?.optString("id");val label=table.optString("label")
            Button(onClick={onTable(table)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(androidx.compose.ui.res.stringResource(R.string.b56_table_actions,label))}
            if(organize)OutlinedButton(onClick={positionTable=table},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(androidx.compose.ui.res.stringResource(R.string.b56_position))}
            Column(Modifier.fillMaxWidth().heightIn(max=320.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                (1..table.floorData().optInt("capacity").coerceIn(0,24)).forEach {number ->
                    val seat=FloorPlanLogic.seatLabel(label,number);val key="$sessionId|$seat"
                    val state=FloorPlanLogic.seatState(seats[key]?.optString("status"),if(sessionId==null)emptyList() else orders.filter {it.optString("session")==sessionId}.floorOrders(),seat)
                    val group=groups[key] ?: groups["$sessionId|"]
                    OutlinedButton(onClick={onSeat(table,number)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).semantics {selected=key in selection}) {
                        Text("$seat · ${when(state){FloorSeatState.FREE->"libre";FloorSeatState.SEATED->"installé";FloorSeatState.ORDERED->"commandé";FloorSeatState.SERVED->"servi";else->state.name}}${group?.let {" · groupe "+it.optString("label",it.optString("id"))}.orEmpty()}")
                    }
                }
            }
        }
    }
    positionTable?.let {table ->
        val d=table.floorData();val current=FloorPlanLogic.positionOf(if(d.has("fx"))d.optDouble("fx") else null,if(d.has("fy"))d.optDouble("fy") else null,d.optInt("x"),d.optInt("y"))
        var x by rememberSaveable(table.optString("id")){mutableFloatStateOf(current.first.toFloat())}
        var y by rememberSaveable(table.optString("id")){mutableFloatStateOf(current.second.toFloat())}
        AlertDialog(onDismissRequest={positionTable=null},title={Text(androidx.compose.ui.res.stringResource(R.string.b56_position))},text={Column {
            Text(androidx.compose.ui.res.stringResource(R.string.b56_position_help))
            Text("X : ${(x*100).toInt()} %");Slider(value=x,onValueChange={x=it},valueRange=0f..1f,steps=19)
            Text("Y : ${(y*100).toInt()} %");Slider(value=y,onValueChange={y=it},valueRange=0f..1f,steps=19)
        }},confirmButton={TextButton(onClick={onSavePosition(table,x.toDouble(),y.toDouble());positionTable=null}){Text(androidx.compose.ui.res.stringResource(R.string.b56_save))}},dismissButton={TextButton(onClick={positionTable=null}){Text(androidx.compose.ui.res.stringResource(R.string.b56_cancel))}})
    }

}
