package cm.multicommerce.client
import org.junit.Test
import org.junit.Assert.*
class AmountTest {
 @Test fun exactQuantity() { assertEquals(1250L,parseQty("1,25")) }
 @Test fun halfUpPolicy() { assertEquals(1L,lineAmount(500,1)) }
 @Test fun noFloatingPoint() { assertEquals(375L,lineAmount(1250,300)) }
 @Test(expected=ArithmeticException::class) fun rejectExcessPrecision() { parseQty("1,0001") }
 @Test(expected=IllegalArgumentException::class) fun rejectNegativeMoney() { parseMoney("-1") }
}
