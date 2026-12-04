package cm.multicommerce.client

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class SalePresentationTest {
    private val first=SalePackSlice("selection","pack12","Casier","2",10000,24000)
    private val second=first.copy(stock=14000)
    private val lines=listOf(CartLine("a","Bière","bouteille",10000,750,listOf(first)),CartLine("b","Bière","bouteille",17000,750,listOf(second)))

    @Test fun packageAcrossTwoLotsKeepsOneInvoiceLineAndExactTotal() {
        val snapshots=JSONArray(lines.map {it.toJson().put("amount",lineAmount(it.qty,it.price))})
        val printed=checkNotNull(invoiceCommercialLines(lines,snapshots))
        assertEquals(2,printed.length())
        val pack=printed.getJSONObject(0)
        assertEquals("2",pack.getString("displayQty"))
        assertEquals(24000L,pack.getLong("qty"))
        assertEquals(18000L,pack.getLong("amount"))
        assertEquals(2250L,printed.getJSONObject(1).getLong("amount"))
        assertEquals(20250L,(0 until printed.length()).sumOf {printed.getJSONObject(it).getLong("amount")})
    }

    @Test fun removingAPackageRemovesEverySliceButKeepsLooseQuantity() {
        val remaining=dropPackSelections(lines,setOf("selection")).single()
        assertEquals("b",remaining.supply)
        assertEquals(3000L,remaining.qty)
        assertTrue(remaining.packs.isEmpty())
        assertEquals(first,SalePackSlice.read(first.jsonValue()))
    }

    @Test fun olderInvoiceFallbackAndAdjustedTotalRemainValid() {
        assertNull(invoiceCommercialLines(listOf(CartLine("a","Bière","bouteille",3000,750)),JSONArray()))
        val snapshots=JSONArray(listOf(lines[0].toJson().put("amount",7499L),lines[1].toJson().put("amount",12750L)))
        val printed=checkNotNull(invoiceCommercialLines(lines,snapshots))
        assertEquals(20249L,(0 until printed.length()).sumOf {printed.getJSONObject(it).getLong("amount")})
    }
}
