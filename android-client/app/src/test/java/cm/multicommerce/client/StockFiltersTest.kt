package cm.multicommerce.client
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
class StockFiltersTest {
 private val today=LocalDate.of(2026,11,20)
 private val items=listOf(
   StockItem("A","Câble","m",100,1000,0,null),
   StockItem("B-REF","Article expiré","u",100,1000,0,"2026-11-19"),
   StockItem("C","À contrôler","u",100,0,1000,null),
   StockItem("D","Épuisé","u",100,0,0,null),
   StockItem("E","Expire aujourd’hui","u",100,1000,0,"2026-11-20"))
 @Test fun availableExcludesExpired(){assertEquals(listOf("A","E"),filterStock(items,"",StockFilter.AVAILABLE,today).map{it.id})}
 @Test fun pendingRemainsSeparate(){assertEquals("C",filterStock(items,"",StockFilter.PENDING,today).single().id)}
 @Test fun searchByReference(){assertEquals("B-REF",filterStock(items,"B-REF",StockFilter.ALL,today).single().id)}
 @Test fun emptyExcludesPending(){assertEquals("D",filterStock(items,"",StockFilter.EMPTY,today).single().id)}
 @Test fun expirationIsStrictlyBeforeToday(){assertEquals("B-REF",filterStock(items,"",StockFilter.EXPIRED,today).single().id)}
 @Test fun blankAndEmptyList(){assertTrue(filterStock(emptyList()," ",StockFilter.ALL,today).isEmpty())}
 @Test fun quarantineIsNotEmptyStock() {
   val isolated=StockItem("Q","Isole","u",100,0,0,null,2000)
   assertTrue(filterStock(listOf(isolated),"",StockFilter.EMPTY,today).isEmpty())
   assertEquals("Q",filterStock(listOf(isolated),"",StockFilter.QUARANTINE,today).single().id)
 }
 // VF-4 (§14): sale search by alias, product reference, variant and
 // accent-insensitive name — the catalogue's matching, reused.
 private val searchable=listOf(
   StockItem("S1","Robe wax · Couleur : Rouge · Taille : M","pièce",15000,5,0,null,product="SKU-ROBE-1",searchKeys=listOf("robe africaine","tissu wax")),
   StockItem("S2","Câble HDMI 2 m","pièce",3500,8,0,null,product="SKU-CABLE-9"))
 @Test fun searchByAlias(){assertEquals("S1",filterStock(searchable,"africaine",StockFilter.ALL,today).single().id)}
 @Test fun searchByProductReference(){assertEquals("S2",filterStock(searchable,"SKU-CABLE",StockFilter.ALL,today).single().id)}
 @Test fun searchByVariantAttribute(){assertEquals("S1",filterStock(searchable,"rouge",StockFilter.ALL,today).single().id)}
 @Test fun searchIgnoresAccentsAndCase(){assertEquals("S2",filterStock(searchable,"CABLE hdmi",StockFilter.ALL,today).single().id)}
 @Test fun searchStillRespectsBucketFilter(){assertTrue(filterStock(searchable,"africaine",StockFilter.EMPTY,today).isEmpty())}
}
