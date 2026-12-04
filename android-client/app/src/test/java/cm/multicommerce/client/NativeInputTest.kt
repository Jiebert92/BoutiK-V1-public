package cm.multicommerce.client
import org.junit.Assert.*
import org.junit.Test
class NativeInputTest {
 @Test fun smallestQuantity() { assertEquals(1L,parseQty("0,001")) }
 @Test fun exactLimit() { assertEquals(1000000000000L,parseMoney("1000000000000")) }
 @Test fun zeroMoney() { assertEquals(0L,parseMoney("0")) }
 @Test(expected=IllegalArgumentException::class) fun rejectZeroQuantity() { parseQty("0") }
 @Test(expected=IllegalArgumentException::class) fun rejectScientificQuantity() { parseQty("1e3") }
 @Test(expected=IllegalArgumentException::class) fun rejectExtremeExponent() { parseQty("1e2147483647") }
 @Test(expected=IllegalArgumentException::class) fun rejectLongQuantity() { parseQty("9".repeat(10000)) }
 @Test(expected=IllegalArgumentException::class) fun rejectLongMoney() { parseMoney("9".repeat(10000)) }
 @Test(expected=IllegalArgumentException::class) fun rejectMoneyAboveLimit() { parseMoney("1000000000001") }
 @Test(expected=IllegalArgumentException::class) fun rejectLineAboveLimit() { lineAmount(1000000000000L,1000000000000L) }
 @Test fun zeroCountAllowed() { assertEquals(0L,parseQtyZero("0")) }
 @Test fun fractionalCountAllowed() { assertEquals(1250L,parseQtyZero("1,250")) }
 @Test(expected=IllegalArgumentException::class) fun rejectScientificCount() { parseQtyZero("1e3") }
 @Test(expected=IllegalArgumentException::class) fun rejectLongCount() { parseQtyZero("9".repeat(10000)) }
 @Test(expected=IllegalArgumentException::class) fun rejectNegativeCount() { parseQtyZero("-1") }
}
