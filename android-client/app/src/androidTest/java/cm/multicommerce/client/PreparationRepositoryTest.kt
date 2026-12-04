package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.json.JSONObject

/** Supplied for Android/SQLCipher execution; not executed by the local JVM checks. */
@RunWith(AndroidJUnit4::class)
class PreparationRepositoryTest {
 private lateinit var context: Context
 private lateinit var repo: LocalCommerce
 private lateinit var name: String
 @Before fun setup(){
  context=ApplicationProvider.getApplicationContext();name="preparation-${newId()}.db"
  repo=LocalCommerce(context,LocalActor("owner","OWNER","TEST","a",AccessPolicy.permissions),name)
  repo.addProduct("p","p","Article","piece",1000)
  repo.addSupply("s","s","lot","p","Fournisseur","F","20","piece",20000,null)
  repo.receive("r","s",20000,20000,0,0,"Réception")
  repo.initializePreparationStations(newId())
  command("OPEN",json("id" to "session","people" to 1,"server" to "Serveur"))
 }
 @After fun cleanup(){repo.close();TestDatabaseFiles.delete(context,name)}
 private fun command(action: String,p: JSONObject)=repo.sectorCommand(newId(),action,p.put("reason","Recette préparation").toString())
 private fun station(id: String)=repo.sectorView().catalogRows("preparationStations").single {it.getString("id")==id}
 private fun configure(prep: Boolean,id: String=if(prep)"KITCHEN" else "DIRECT"){
  val old=repo.sectorView().catalogRows("preparationRules").firstOrNull {it.getString("product")=="p"}
  repo.saveProductPreparation(newId(),"p",prep,id,old?.getLong("revision") ?: -1L,station(id).getLong("revision"),"Service produit")
 }
 private fun payload(id: String="o",session: String="session",seat: String=""): JSONObject {
  val rule=repo.sectorView().catalogRows("preparationRules").firstOrNull {it.getString("product")=="p"}
  val p=json("id" to id,"session" to session,"supply" to "s","quantity" to 1000,"price" to 1000,"seat" to seat)
  if(rule!=null)p.put("ruleRevision",rule.getLong("revision")).put("stationRevision",station(rule.getString("station")).getLong("revision"))
  return p
 }
 private fun order(id: String="o")=repo.sectorView().catalogRows("orders").single {it.getString("id")==id}
 private fun meta(id: String="o")=JSONObject(order(id).getString("data")).getJSONObject("preparation")
 private fun available()=repo.snapshot().stock.single {it.id=="s"}.available
 private fun denied(code: String,work: ()->Unit){try{work();fail("Expected $code")}catch(e: Exception){assertTrue(e.message.orEmpty(),e.message.orEmpty().contains(code))}}
 @Test fun missingRuleRefusesWithoutStockReservation(){val before=available();denied("PREPARATION_RULE_REQUIRED"){command("ORDER",payload())};assertEquals(before,available());assertTrue(repo.sectorView().catalogRows("orders").isEmpty())}
 @Test fun directProductSkipsPreparation(){configure(false);command("ORDER",payload());assertEquals("BAR",order().getString("route"));assertFalse(meta().getBoolean("requiresPreparation"));command("ORDER_STATE",json("id" to "o","revision" to 0,"status" to "SERVED"));assertEquals("SERVED",order().getString("status"))}
 @Test fun cocktailInBarUsesPreparation(){configure(true,"BAR_PREP");command("DOCUMENT",json("id" to "restaurant","kind" to "CONFIG","label" to "Bar","revision" to -1,"data" to json("mode" to "BAR","granularity" to "TABLE")));command("ORDER",payload());assertEquals("KITCHEN",order().getString("route"));assertEquals("BAR_PREP",meta().getString("stationId"));denied("SECTOR_ORDER_TRANSITION"){command("ORDER_STATE",json("id" to "o","revision" to 0,"status" to "SERVED"))}}
 @Test fun renamePreservesOldSnapshot(){configure(true);command("ORDER",payload());val old=meta().getString("stationLabel");repo.savePreparationStation(newId(),"KITCHEN","Cuisine chaude",true,true,station("KITCHEN").getLong("revision"),"Renommage");command("ORDER",payload("o2"));assertEquals(old,meta().getString("stationLabel"));assertEquals("Cuisine chaude",meta("o2").getString("stationLabel"))}
 @Test fun ruleChangeOnlyAffectsNewOrders(){configure(false);command("ORDER",payload());configure(true,"GRILL");command("ORDER",payload("o2"));assertEquals("BAR",order().getString("route"));assertEquals("KITCHEN",order("o2").getString("route"));assertEquals("GRILL",meta("o2").getString("stationId"))}
 @Test fun staleRuleRefusesBeforeStockMove(){configure(false);val p=payload();configure(true);val before=available();denied("PREPARATION_RULE_CHANGED"){command("ORDER",p)};assertEquals(before,available())}
 @Test fun staleStationRefusesBeforeStockMove(){configure(false);val p=payload();repo.savePreparationStation(newId(),"DIRECT","Comptoir principal",false,true,station("DIRECT").getLong("revision"),"Renommage");val before=available();denied("PREPARATION_RULE_CHANGED"){command("ORDER",p)};assertEquals(before,available())}
 @Test fun incompatibleRuleRejected(){denied("PREPARATION_STATION_INVALID"){repo.saveProductPreparation(newId(),"p",false,"KITCHEN",-1,station("KITCHEN").getLong("revision"),"Test")}}
 @Test fun assignedStationCannotBeDeactivated(){configure(true);denied("PREPARATION_STATION_IN_USE"){repo.savePreparationStation(newId(),"KITCHEN","Cuisine",true,false,station("KITCHEN").getLong("revision"),"Désactivation")}}
 @Test fun pendingSnapshotPreventsDeactivation(){configure(true);command("ORDER",payload());configure(true,"GRILL");denied("PREPARATION_STATION_IN_USE"){repo.savePreparationStation(newId(),"KITCHEN","Cuisine",true,false,station("KITCHEN").getLong("revision"),"Désactivation")}}
 @Test fun seatServiceRequiresPreparationReady(){
  configure(true);command("DOCUMENT",json("id" to "t","kind" to "TABLE","label" to "A","revision" to -1,"data" to json("zone" to "Salle","capacity" to 4,"fx" to 0.3,"fy" to 0.3)))
  command("SEAT_IN",json("id" to "floor","table" to "t","seatNo" to 1,"server" to "Serveur"));command("ORDER",payload(session="floor",seat="A1"))
  denied("PREPARATION_NOT_READY"){command("SEAT_SERVED",json("session" to "floor","seat" to "A1"))};assertEquals("ORDERED",order().getString("status"))
  command("ORDER_STATE",json("id" to "o","revision" to 0,"status" to "PREPARING"));command("ORDER_STATE",json("id" to "o","revision" to 1,"status" to "READY"));command("SEAT_SERVED",json("session" to "floor","seat" to "A1"));assertEquals("SERVED",order().getString("status"))
 }
 @Test fun defaultsAreRepeatable(){val before=repo.sectorView().catalogRows("preparationStations").size;repo.initializePreparationStations(newId());assertEquals(before,repo.sectorView().catalogRows("preparationStations").size)}
 @Test fun manualRouteCannotOverrideProduct(){configure(false);denied("PREPARATION_MANUAL_ROUTE_FORBIDDEN"){command("ORDER",payload().put("route","KITCHEN"))}}
 @Test fun anotherStoreCannotConfigureProduct(){val other=LocalCommerce(context,LocalActor("owner","OWNER","TEST","other",AccessPolicy.permissions),name);try{other.initializePreparationStations(newId());denied("PRODUCT_UNKNOWN_OR_FORBIDDEN"){other.saveProductPreparation(newId(),"p",false,"DIRECT",-1,0,"Test portée")}}finally{other.close()}}
 @Test fun unauthorizedProfileCannotConfigure(){val seller=LocalCommerce(context,LocalActor("seller","SELLER","TEST","a",setOf("sale.read","sale.validate")),name);try{try{seller.initializePreparationStations(newId());fail("Expected permission refusal")}catch(e: Exception){assertTrue(e.message.orEmpty().isNotBlank())}}finally{seller.close()}}
}
