package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.json.JSONArray
import org.json.JSONObject

/** Supplied for Android/SQLCipher execution. Not executed by the Linux/JVM checks. */
@RunWith(AndroidJUnit4::class)
class FloorServiceMoveRepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: LocalCommerce
    private lateinit var name: String
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext();name="floor-move-${newId()}.db"
        repo=LocalCommerce(context,LocalActor("owner","OWNER","TEST","a",AccessPolicy.permissions),name)
        repo.addProduct("p","p","Article","piece",1000)
        repo.addSupply("s","s","lot","p","Fournisseur","F","20","piece",20000,null)
        repo.receive("r","s",20000,20000,0,0,"Réception")
        repo.initializePreparationStations(newId())
        repo.saveProductPreparation(newId(),"p",false,"DIRECT",-1,0,"Fixture de service direct")
        table("ta","A");table("tb","B");table("tc","C")
        seatIn("ta","sa",1)
    }
    @After fun cleanup(){repo.close();TestDatabaseFiles.delete(context,name)}
    private fun command(action: String,p: JSONObject,op: String=newId())=repo.sectorCommand(op,action,p.put("reason","Recette déplacement").toString())
    private fun table(id: String,label: String)=command("DOCUMENT",json("id" to id,"kind" to "TABLE","label" to label,"revision" to -1,"data" to json("zone" to "Salle","capacity" to 4,"fx" to 0.3,"fy" to 0.3)))
    private fun seatIn(table: String,id: String,no: Int)=command("SEAT_IN",json("id" to id,"table" to table,"seatNo" to no,"server" to "Serveur"))
    private fun order(id: String)=command("ORDER",json("id" to id,"session" to "sa","supply" to "s","quantity" to 1000,"price" to 1000,"route" to "BAR","seat" to "A1"))
    private fun seat(session: String,label: String)=repo.sectorView().catalogRows("seats").single {it.getString("session")==session && it.getString("seat")==label}
    private fun present(row: JSONObject)=row.getString("status")!="DONE" && JSONObject(row.getString("data")).optBoolean("personPresent",true)
    private fun totalPeople()=repo.sectorView().catalogRows("sessions").filter {it.getString("status")=="OPEN"}.sumOf {it.getInt("people")}
    private fun snapshot(lines: List<JSONObject>)=JSONArray(lines.map {json("id" to it.getString("id"),"revision" to it.getLong("revision"))})
    private fun payload(mode: String,targetTable: String="tb",targetNo: Int=1,selected: List<String>?=null): JSONObject {
        val view=repo.sectorView();val docs=view.catalogRows("documents");val sessions=view.catalogRows("sessions")
        val sd=docs.single {it.getString("id")=="ta"};val td=docs.single {it.getString("id")==targetTable}
        val source=sessions.single {it.getString("id")=="sa"}
        val target=sessions.firstOrNull {it.catalogText("table_id")==targetTable && it.getString("status")=="OPEN"}
        val from="A1";val to=td.getString("label")+targetNo
        val sourceSeat=view.catalogRows("seats").firstOrNull {it.getString("session")=="sa" && it.getString("seat")==from}
        val targetSeat=view.catalogRows("seats").firstOrNull {it.getString("session")==target?.optString("id") && it.getString("seat")==to}
        val active=view.catalogRows("orders").filter {it.getString("status") !in setOf("PAID","CANCELLED")}
        val sourceLines=active.filter {it.getString("session")=="sa" && it.getString("seat")==from}
        val targetLines=active.filter {it.getString("session")==target?.optString("id") && it.getString("seat")==to}
        fun group(sid: String?,place: String)=view.catalogRows("groups").firstOrNull {g ->g.getJSONArray("members").objects().any {it.getString("session")==sid && (it.getString("seat")==place || it.getString("seat").isBlank())}}?.getString("id")
        return json("mode" to mode,"session" to "sa","sourceRevision" to source.getLong("revision"),"sourceTable" to "ta","sourceTableRevision" to sd.getLong("revision"),"seatFrom" to from,"sourceSeatRevision" to (sourceSeat?.optLong("revision") ?: -1L),"sourceOrders" to snapshot(sourceLines),"orders" to JSONArray(selected ?: if(mode=="PERSON_ALL")sourceLines.map {it.getString("id")} else emptyList<String>()),"targetTable" to targetTable,"targetTableRevision" to td.getLong("revision"),"targetSession" to target?.optString("id"),"targetRevision" to (target?.optLong("revision") ?: -1L),"seat" to to,"targetSeatRevision" to (targetSeat?.optLong("revision") ?: -1L),"targetOrders" to snapshot(targetLines),"mergeConfirmed" to false,"sourceGroup" to group("sa",from),"targetGroup" to group(target?.optString("id"),to))
    }
    private fun denied(code: String,work: ()->Unit){try{work();fail("Expected $code")}catch(e: Exception){assertTrue(e.message.orEmpty(),e.message.orEmpty().contains(code))}}
    @Test fun personAloneLeavesOrdersAndConservesPeople() {
        order("o1");val result=command("FLOOR_MOVE",payload("PERSON_ONLY"))
        assertEquals("sa",repo.sectorView().catalogRows("orders").single().getString("session"))
        assertFalse(present(seat("sa","A1")));assertTrue(present(seat(result.getString("targetSession"),"B1")));assertEquals(1,totalPeople())
    }
    @Test fun personAndAllLinesMoveWithoutStockChange() {
        order("o1");order("o2");val installed=seat("sa","A1").getString("installed_at");val before=repo.snapshot().stock.single {it.id=="s"}.available
        val result=command("FLOOR_MOVE",payload("PERSON_ALL"));val target=result.getString("targetSession")
        assertTrue(repo.sectorView().catalogRows("orders").all {it.getString("session")==target})
        assertEquals(before,repo.snapshot().stock.single {it.id=="s"}.available);assertEquals(installed,seat(target,"B1").getString("installed_at"));assertEquals(1,totalPeople())
        assertEquals("DONE",seat("sa","A1").getString("status"))
    }
    @Test fun selectedLinesDoNotMoveOrInventPerson() {
        order("o1");order("o2");val result=command("FLOOR_MOVE",payload("LINES_ONLY",selected=listOf("o2")))
        assertTrue(present(seat("sa","A1")));assertFalse(present(seat(result.getString("targetSession"),"B1")));assertEquals(1,totalPeople())
        val rows=repo.sectorView().catalogRows("orders");assertEquals("sa",rows.single {it.getString("id")=="o1"}.getString("session"));assertEquals("B1",rows.single {it.getString("id")=="o2"}.getString("seat"))
    }
    @Test fun sameTableOtherSeatConservesPeople() {
        command("FLOOR_MOVE",payload("PERSON_ONLY","ta",2));assertFalse(present(seat("sa","A1")));assertTrue(present(seat("sa","A2")));assertEquals(1,totalPeople())
    }
    @Test fun changedOrderSnapshotRefusesWithoutDestinationSession() {
        order("o1");val frozen=payload("PERSON_ALL");command("ORDER_STATE",json("id" to "o1","revision" to 0,"status" to "SERVED"))
        denied("FLOOR_MOVE_CHANGED"){command("FLOOR_MOVE",frozen)}
        assertTrue(repo.sectorView().catalogRows("sessions").none {it.catalogText("table_id")=="tb"});assertEquals("sa",repo.sectorView().catalogRows("orders").single().getString("session"))
    }
    @Test fun occupiedDestinationRefusesPersonMove() {
        seatIn("tb","sb",1);denied("SECTOR_SEAT_OCCUPIED"){command("FLOOR_MOVE",payload("PERSON_ONLY"))};assertEquals(2,totalPeople())
    }
    @Test fun linesToOccupiedPlaceRequireExplicitConfirmation() {
        order("o1");seatIn("tb","sb",1);val frozen=payload("LINES_ONLY",selected=listOf("o1"))
        denied("FLOOR_MOVE_MERGE_CONFIRM"){command("FLOOR_MOVE",frozen)}
        command("FLOOR_MOVE",frozen.put("mergeConfirmed",true));assertEquals(2,totalPeople());assertTrue(present(seat("sb","B1")))
    }
    @Test fun duplicateSelectedIdsRefused() {
        order("o1");denied("SECTOR_LINES"){command("FLOOR_MOVE",payload("LINES_ONLY",selected=listOf("o1","o1")))}
    }
    @Test fun repeatedOperationIsIdempotent() {
        order("o1");val frozen=payload("PERSON_ALL");val op=newId();val first=command("FLOOR_MOVE",frozen,op);val again=command("FLOOR_MOVE",frozen,op)
        assertEquals(canonicalJson(first),canonicalJson(again));assertEquals(1,totalPeople());assertEquals(1,repo.sectorView().catalogRows("orders").size)
    }
    @Test fun sameWholeTableGroupAllowsMove() {
        val view=repo.sectorView();val docs=view.catalogRows("documents");val sessions=view.catalogRows("sessions")
        repo.createFloorTableGroup(newId(),"g","Amis",0,listOf(floorSelection(docs.single {it.getString("id")=="ta"},sessions),floorSelection(docs.single {it.getString("id")=="tb"},sessions)),"Groupe test")
        order("o1");command("FLOOR_MOVE",payload("PERSON_ALL"));assertEquals(1,totalPeople());assertEquals(1,repo.sectorView().catalogRows("groups").size)
    }
    @Test fun differentGroupBoundaryRollsBackNewTargetSession() {
        val view=repo.sectorView();val docs=view.catalogRows("documents");val sessions=view.catalogRows("sessions")
        repo.createFloorTableGroup(newId(),"g","Amis",0,listOf(floorSelection(docs.single {it.getString("id")=="ta"},sessions),floorSelection(docs.single {it.getString("id")=="tb"},sessions)),"Groupe test")
        denied("FLOOR_MOVE_GROUP_BOUNDARY"){command("FLOOR_MOVE",payload("PERSON_ONLY","tc"))}
        assertTrue(repo.sectorView().catalogRows("sessions").none {it.catalogText("table_id")=="tc"})
    }
    @Test fun legacyFloorMoveCannotBypassExplicitMode() {
        denied("FLOOR_MOVE_USE_PLAN"){command("MOVE",json("session" to "sa","target" to "unknown","orders" to JSONArray()))}
    }
}
