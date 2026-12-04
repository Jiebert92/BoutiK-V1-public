package cm.multicommerce.client

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** A quote is directional: one source currency unit equals rate target units. */
data class FxQuote(val source: String,val target: String,val rate: String,val date: String,val provider: String) {
    fun checked(): FxQuote {
        require(source.matches(Regex("[A-Z]{3}")) && target.matches(Regex("[A-Z]{3}")))
        require(rate.length in 1..50 && rate.matches(Regex("[0-9]+([.][0-9]+)?")))
        val n=BigDecimal(rate);require(n.signum()>0 && n.precision()<=30 && n.scale() in 0..18)
        LocalDate.parse(date);require(!LocalDate.parse(date).isAfter(LocalDate.now()))
        return this
    }
}
object FxPolicy {
    fun amount(text: String): BigDecimal {
        require(text.length in 1..40)
        val clean=text.trim().replace(",",".");require(clean.matches(Regex("[0-9]+([.][0-9]{1,6})?")))
        val n=BigDecimal(clean);require(n.signum()>=0 && n.precision()<=18 && n.scale() in 0..6)
        return n
    }
    /** Existing operational ledger stores whole shop currency units; original decimal is retained. */
    fun toShop(text: String,quote: FxQuote): Long = amount(text).multiply(BigDecimal(quote.checked().rate))
        .setScale(0,RoundingMode.HALF_UP).longValueExact().also {require(it in 0..999999999999999L)}
    fun fromShop(shop: Long,quote: FxQuote): String {
        require(shop in 0..999999999999999L)
        return BigDecimal.valueOf(shop).divide(BigDecimal(quote.checked().rate),6,RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString()
    }
    fun stale(date: String,today: LocalDate=LocalDate.now()): Boolean = LocalDate.parse(date).isBefore(today.minusDays(3))
}
