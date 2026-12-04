package cm.multicommerce.client

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

internal fun supplyGroupId(line: String,index: Int): String = if(index==0)line else
    UUID.nameUUIDFromBytes("supply-group:$line:$index".toByteArray(Charsets.UTF_8)).toString()

internal fun packQuantity(quantity: String,pack: org.json.JSONObject,sku: String): Long =
    CatalogPolicy.convert(sku,pack.getString("base_unit"),listOf(CatalogPolicy.NativePart(quantity,pack.getString("label"),
        CatalogPolicy.Packaging(pack.getString("id"),sku,pack.getString("base_unit"),pack.getLong("numerator"),pack.getLong("denominator"),
            CatalogPolicy.ConversionKind.valueOf(pack.getString("kind")))))).stockQuantityMilli()

internal fun originalShares(amount: String,weights: List<Long>): List<String> {
    val total=FxPolicy.amount(amount)
    require(weights.isNotEmpty() && weights.all {it>0})
    val sum=weights.fold(0L){a,b -> Math.addExact(a,b)}
    val scale=maxOf(0,minOf(6,18-(total.precision()-total.scale())))
    var rest=total
    return weights.mapIndexed {index,weight ->
        val part=if(index==weights.lastIndex)rest else total.multiply(BigDecimal.valueOf(weight)).divide(BigDecimal.valueOf(sum),scale,RoundingMode.DOWN)
        rest=rest.subtract(part)
        part.stripTrailingZeros().toPlainString()
    }
}

internal fun stockAsPack(milli: Long,snapshot: org.json.JSONObject): String? = runCatching {
    BigDecimal.valueOf(milli,3).multiply(BigDecimal.valueOf(snapshot.getLong("denominator")))
        .divide(BigDecimal.valueOf(snapshot.getLong("numerator")),6,RoundingMode.UNNECESSARY).stripTrailingZeros().toPlainString()
}.getOrNull()

internal fun receiptPackQuantity(text: String,snapshot: org.json.JSONObject,sku: String,allowZero: Boolean): Long {
    if(allowZero && text.trim().replace(',','.').toBigDecimalOrNull()?.signum()==0)return 0L
    val pack=org.json.JSONObject(snapshot.toString()).put("id",snapshot.getString("packaging_id")).put("label",snapshot.getString("entered_packaging"))
    return packQuantity(text,pack,sku)
}
