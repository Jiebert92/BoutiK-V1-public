package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private fun moveData(row: JSONObject?)=runCatching {JSONObject(row?.optString("data").orEmpty().ifBlank {"{}"})}.getOrDefault(JSONObject())
private fun movePerson(row: JSONObject?)=row!=null && row.optString("status")!="DONE" && moveData(row).optBoolean("personPresent",true)
private fun moveRows(rows: List<JSONObject>,session: String?,seat: String)=rows.filter {it.optString("session")==session && it.optString("seat")==seat && it.optString("status") !in setOf("PAID","CANCELLED")}
private fun moveSnapshot(rows: List<JSONObject>)=JSONArray(rows.map {JSONObject().put("id",it.getString("id")).put("revision",it.getLong("revision"))})

/** Review freezes a payload. Repository rechecks all revisions before any change commits. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun FloorServiceMoveDialog(sourceTable: JSONObject,seatNo: Int,tables: List<JSONObject>,
    sessionByTable: Map<String,JSONObject>,seatByKey: Map<String,JSONObject>,orders: List<JSONObject>,groups: List<JSONObject>,
    busy: Boolean,supplyName: (String)->String,onDismiss: ()->Unit,onMove: (JSONObject)->Unit) {
    val sourceId=sourceTable.optString("id")
    val sourceSession=sessionByTable[sourceId]
    if(sourceSession==null){LaunchedEffect(Unit){onDismiss()};return}
    val sourceSeat=FloorPlanLogic.seatLabel(sourceTable.optString("label"),seatNo)
    // Freeze the source when the dialog opens. Do not silently include a later order.
    val frozenSource=remember(sourceId,seatNo){JSONObject(sourceSession.toString())}
    val frozenTable=remember(sourceId,seatNo){JSONObject(sourceTable.toString())}
    val sourceRecord=remember(sourceId,seatNo){seatByKey[frozenSource.optString("id")+"|"+sourceSeat]?.let {JSONObject(it.toString())}}
    val sourceLines=remember(sourceId,seatNo){moveRows(orders,frozenSource.optString("id"),sourceSeat).map {JSONObject(it.toString())}}
    val personPresent=movePerson(sourceRecord)
    var mode by remember(sourceId,seatNo){mutableStateOf(if(personPresent)"PERSON_ONLY" else "LINES_ONLY")}
    val chosen=remember(sourceId,seatNo){mutableStateListOf<String>()}
    var targetId by remember {mutableStateOf("")}
    var targetNo by remember {mutableStateOf<Int?>(null)}
    var merge by remember {mutableStateOf(false)}
    var reason by remember {mutableStateOf("")}
    var review by remember {mutableStateOf<JSONObject?>(null)}
    val target=tables.firstOrNull {it.optString("id")==targetId}
    val targetSession=target?.let {sessionByTable[it.optString("id")]}
    val targetSeat=if(target!=null && targetNo!=null)FloorPlanLogic.seatLabel(target.optString("label"),targetNo!!) else ""
    val targetRecord=seatByKey[targetSession?.optString("id").orEmpty()+"|"+targetSeat]
    val targetLines=moveRows(orders,targetSession?.optString("id"),targetSeat)
    val personMoves=mode!="LINES_ONLY"
    val selected=when(mode){"PERSON_ONLY"->emptyList();"PERSON_ALL"->sourceLines;else->sourceLines.filter {it.optString("id") in chosen}}
    val remaining=sourceLines.filter {line ->selected.none {it.optString("id")==line.optString("id")}}
    val targetBusy=movePerson(targetRecord)||targetLines.isNotEmpty()
    fun groupId(session: String?,seat: String): String? {
        if(session==null)return null
        return groups.firstOrNull {group ->
            val members=group.optJSONArray("members") ?: JSONArray()
            (0 until members.length()).any {i ->val member=members.getJSONObject(i);member.optString("session")==session && (member.optString("seat")==seat || (member.optString("seat").isBlank() && (group.optJSONArray("tableMembers")?.length() ?: 0)>0))}
        }?.optString("id")
    }
    val boundary=target!=null && targetNo!=null && groupId(frozenSource.optString("id"),sourceSeat)!=groupId(targetSession?.optString("id"),targetSeat)
    val samePlace=targetId==sourceId && targetNo==seatNo
    val valid=target!=null && targetNo!=null && !samePlace && !boundary && reason.isNotBlank() && sourceLines.size<=100 &&
        (!personMoves || personPresent) && (mode!="LINES_ONLY" || selected.isNotEmpty()) &&
        (if(personMoves)!targetBusy else !targetBusy||merge)
    fun label(value: String)=when(value){"PERSON_ONLY"->"Personne seule";"PERSON_ALL"->"Personne et toutes ses consommations";else->"Lignes sélectionnées uniquement"}
    fun amount(rows: List<JSONObject>)=rows.sumOf {lineAmount(it.optLong("quantity"),it.optLong("price"))}
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(if(review==null)"Déplacer depuis $sourceSeat" else "Vérifier le déplacement")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=580.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            if(review==null) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_d6ac7b9bc627),fontWeight=FontWeight.SemiBold)
                listOf("PERSON_ONLY","PERSON_ALL","LINES_ONLY").forEach {value ->
                    Row(Modifier.fillMaxWidth()) {
                        RadioButton(selected=mode==value,enabled=!busy && (value=="LINES_ONLY"||personPresent),onClick={mode=value;chosen.clear();merge=false;targetNo=null})
                        TextButton(enabled=!busy && (value=="LINES_ONLY"||personPresent),onClick={mode=value;chosen.clear();merge=false;targetNo=null}){Text(label(value))}
                    }
                }
                Text(when(mode){"PERSON_ONLY"->"La personne change de place. Toutes ses consommations restent à l’origine et devront y être réglées ou transférées ensuite.";"PERSON_ALL"->"La personne et toutes les lignes non réglées changent de place. Les lignes payées ou annulées restent dans l’historique.";else->"Seules les lignes cochées changent de place. Aucune personne ne se déplace. Une ligne est transférée en entier, sans fractionnement de quantité."},style=MaterialTheme.typography.bodySmall)
                if(!personPresent)Text(androidx.compose.ui.res.stringResource(R.string.ui_cd243d2900d5))
                if(mode=="LINES_ONLY") {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_54ac41638e15),fontWeight=FontWeight.SemiBold)
                    sourceLines.forEach {line ->
                        Row(Modifier.fillMaxWidth()) {
                            Checkbox(checked=line.optString("id") in chosen,enabled=!busy,onCheckedChange={checked ->val id=line.optString("id");if(checked){if(id !in chosen)chosen.add(id)}else chosen.remove(id)})
                            Column(Modifier.weight(1f)) {
                                Text(supplyName(line.optString("supply"))+" × "+qtyText(line.optLong("quantity")))
                                Text(line.optString("status")+" · "+moneyText(lineAmount(line.optLong("quantity"),line.optLong("price"))),style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if(sourceLines.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_4ae31a5832d1))
                }
                if(sourceLines.size>100)Text(androidx.compose.ui.res.stringResource(R.string.ui_1c52ee0595fd),color=MaterialTheme.colorScheme.error)
                HorizontalDivider()
                FormSubsection("Déplacement de service","Destination",2)
                CatalogChoice(CatalogField("Table d’arrivée",choices=tables.map {it.optString("id") to it.optString("label")}),targetId,{targetId=it;targetNo=null;merge=false},!busy)
                if(target!=null) {
                    val capacity=moveData(target).optInt("capacity",0).coerceIn(0,24)
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_043ea72d3589),fontWeight=FontWeight.SemiBold)
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        (1..capacity).filter {targetId!=sourceId||it!=seatNo}.forEach {no ->
                            val seat=FloorPlanLogic.seatLabel(target.optString("label"),no)
                            val record=seatByKey[targetSession?.optString("id").orEmpty()+"|"+seat]
                            val occupied=movePerson(record)||moveRows(orders,targetSession?.optString("id"),seat).isNotEmpty()
                            OpalineFilterChip(selected=targetNo==no,enabled=!busy && (!personMoves||!occupied),onClick={targetNo=no;merge=false},label={Text(seat+if(occupied)" · en cours" else "")})
                        }
                    }
                    if(capacity==0)Text(androidx.compose.ui.res.stringResource(R.string.ui_ee0e298e1478))
                }
                if(mode=="LINES_ONLY" && targetBusy)Row {
                    Checkbox(checked=merge,enabled=!busy,onCheckedChange={merge=it})
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_b29b23c175bd),modifier=Modifier.weight(1f))
                }
                if(boundary)Text(androidx.compose.ui.res.stringResource(R.string.ui_27f8097d4157),color=MaterialTheme.colorScheme.error)
                FormSubsection("Déplacement de service","Motif et validation",3)
                OpalineField(reason,{reason=it.take(500)},"Motif du déplacement")
                Text("À transférer : ${selected.size} ligne(s) · ${moneyText(amount(selected))}. À laisser : ${remaining.size} ligne(s) · ${moneyText(amount(remaining))}.",style=MaterialTheme.typography.bodySmall)
            } else {
                val frozen=review!!
                Text(label(frozen.getString("mode")),fontWeight=FontWeight.Bold)
                Text("${frozen.getString("seatFrom")} → ${frozen.getString("seat")}")
                Text(if(frozen.getString("mode")=="LINES_ONLY")"Aucune personne déplacée." else "Une personne déplacée ; aucun changement du nombre total de personnes.")
                Text("Lignes transférées : ${frozen.getJSONArray("orders").length()} · ${frozen.getString("summaryMoved")}")
                val names=frozen.getJSONArray("summaryLines")
                for(i in 0 until names.length())Text(androidx.compose.ui.res.stringResource(R.string.ui_f11efe9e7422)+names.getString(i),style=MaterialTheme.typography.bodySmall)
                Text("Restent à l’origine : ${frozen.getString("summaryRemaining")}")
                Text("Motif : ${frozen.getString("reason")}")
                Text(androidx.compose.ui.res.stringResource(R.string.ui_149610cb04ef),style=MaterialTheme.typography.bodySmall)
            }
        }
    },confirmButton={Button(enabled=!busy && (review!=null||valid),onClick={
        if(review!=null){val payload=JSONObject(review.toString());onMove(payload);onDismiss()}
        else if(valid) {
            val dest=target!!;val sourceSid=frozenSource.getString("id")
            review=JSONObject().put("mode",mode).put("session",sourceSid).put("sourceRevision",frozenSource.getLong("revision"))
                .put("sourceTable",frozenTable.getString("id")).put("sourceTableRevision",frozenTable.getLong("revision"))
                .put("seatFrom",sourceSeat).put("sourceSeatRevision",sourceRecord?.optLong("revision") ?: -1L)
                .put("sourceOrders",moveSnapshot(sourceLines)).put("orders",JSONArray(selected.map {it.getString("id")}))
                .put("targetTable",dest.getString("id")).put("targetTableRevision",dest.getLong("revision"))
                .put("targetSession",targetSession?.optString("id") ?: JSONObject.NULL).put("targetRevision",targetSession?.optLong("revision") ?: -1L)
                .put("seat",targetSeat).put("targetSeatRevision",targetRecord?.optLong("revision") ?: -1L)
                .put("targetOrders",moveSnapshot(targetLines)).put("mergeConfirmed",merge).put("reason",reason.trim())
                .put("sourceGroup",groupId(sourceSid,sourceSeat) ?: JSONObject.NULL).put("targetGroup",groupId(targetSession?.optString("id"),targetSeat) ?: JSONObject.NULL)
                .put("summaryLines",JSONArray(selected.map {supplyName(it.optString("supply"))+" × "+qtyText(it.optLong("quantity"))}))
                .put("summaryMoved",moneyText(amount(selected))).put("summaryRemaining","${remaining.size} ligne(s) · ${moneyText(amount(remaining))}")
        }
    }){Text(if(review==null)"Vérifier" else "Confirmer le déplacement")}},dismissButton={
        Row {if(review!=null)TextButton(enabled=!busy,onClick={review=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_42e37604b638))};TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}}
    })
}
