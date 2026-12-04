package cm.multicommerce.client

import org.json.JSONArray
import org.json.JSONObject

/** A commercial selection can consume several stock sources. The slice records only its own stock share. */
data class SalePackSlice(val group: String,val packaging: String,val label: String,val entered: String,val stock: Long,val expected: Long,val tariff: Long?=null,val billed: Long?=null) {
    fun jsonValue()=json("group" to group,"packaging" to packaging,"label" to label,"entered" to entered,"stock" to stock,"expected" to expected).apply {if(tariff!=null)put("tariff",tariff);if(billed!=null)put("billed",billed)}
    companion object {
        fun read(x: JSONObject)=SalePackSlice(x.getString("group"),x.getString("packaging"),x.getString("label"),x.getString("entered"),x.getLong("stock"),x.getLong("expected"),if(x.has("tariff"))x.getLong("tariff") else null,if(x.has("billed"))x.getLong("billed") else null)
    }
}
internal const val SALE_PRICE_PREFIX="@SALE_PRICE:"
internal fun packageTariff(refs: List<JSONObject>,id: String): Long? = refs.firstOrNull {it.optString("parent")==SALE_PRICE_PREFIX+id}?.optString("value")?.toLongOrNull()
internal fun packagePrice(quantity: String,tariff: Long): Long = bounded(java.math.BigDecimal(quantity.trim().replace(',','.')).also {
    checkRule(it.signum()>0 && it.scale()<=6,"SALE_PACK_QUANTITY")
}.multiply(java.math.BigDecimal.valueOf(tariff)).setScale(0,java.math.RoundingMode.HALF_UP).longValueExact())
internal fun tariffShares(total: Long,weights: List<Pair<String,Long>>): Map<String,Long> = CostEngine.allocate(total,CostEngine.AllocationBasis.CUSTOM,
    weights.map {(id,qty)->CostEngine.AllocationTarget(id,"stock",CostEngine.Exact(qty,1))}).shares
internal fun CartLine.billAmount(base: Long=price): Long {
    val fixed=packs.filter {it.billed!=null}
    val loose=qty-fixed.sumOf {it.stock}
    checkRule(loose>=0,"SALE_PACK_QUANTITY")
    return bounded(Math.addExact(fixed.sumOf {it.billed!!},if(loose==0L)0L else lineAmount(loose,base)))
}
internal fun mergeSaleCart(lines: List<CartLine>): List<CartLine> = lines.groupBy {it.supply to it.price}.values.map {parts ->
    parts.first().copy(qty=parts.fold(0L){n,l ->bounded(Math.addExact(n,l.qty),true)},packs=parts.flatMap {it.packs})
}
internal fun dropPackSelections(lines: List<CartLine>,groups: Set<String>): List<CartLine> = lines.mapNotNull {line ->
    val removed=line.packs.filter {it.group in groups}.sumOf {it.stock}
    if(removed==line.qty)null else line.copy(qty=line.qty-removed,packs=line.packs.filterNot {it.group in groups})
}
internal fun salePackLabels(lines: List<CartLine>): String = lines.flatMap {it.packs}.distinctBy {it.group}
    .joinToString(" · "){"${it.entered} ${it.label}"}

/** Leave stock, physical snapshots and invoice totals intact. Render a second, commercial projection. */
internal fun invoiceCommercialLines(lines: List<CartLine>,snapshots: JSONArray): JSONArray? {
    if(lines.none {it.packs.isNotEmpty()})return null
    val complete=lines.flatMap {it.packs}.groupBy {it.group}.filterValues {parts ->parts.sumOf {it.stock}==parts.first().expected}.keys
    val result=linkedMapOf<String,JSONObject>()
    fun store(key: String,row: JSONObject) {
        val prior=result[key]
        if(prior==null)result[key]=row else {
            prior.put("amount",Math.addExact(prior.getLong("amount"),row.getLong("amount")))
            prior.put("qty",Math.addExact(prior.getLong("qty"),row.getLong("qty")))
            prior.put("catalogAmount",Math.addExact(prior.getLong("catalogAmount"),row.getLong("catalogAmount")))
        }
    }
    for(i in lines.indices) {
        val line=lines[i];val snap=snapshots.getJSONObject(i)
        val parts=line.packs.groupBy {it.group}.values.map {pieces ->pieces.first().copy(stock=pieces.sumOf {it.stock})}
        val loose=line.qty-parts.sumOf {it.stock}
        checkRule(loose>=0,"SALE_PACK_QUANTITY")
        val weights=parts.map {it.group to it.stock}+(if(loose>0)listOf("loose" to loose) else emptyList())
        val amount=snap.getLong("amount")
        val fixed=line.packs.filter {it.billed!=null}.groupBy {it.group}.mapValues {(_,slices)->slices.sumOf {it.billed!!}}
        val shares=if(fixed.isNotEmpty() && amount==line.billAmount()) {
            val rest=weights.filterNot {it.first in fixed}
            fixed+(if(rest.isEmpty())emptyMap() else tariffShares(amount-fixed.values.sum(),rest))
        } else CostEngine.allocate(amount,CostEngine.AllocationBasis.CUSTOM,weights.map {(id,qty)->CostEngine.AllocationTarget(id,"stock",CostEngine.Exact(qty,1))}).shares
        val catalog=snap.optLong("catalogPrice",line.price)
        val catalogShares=if(amount==line.billAmount(catalog))shares else CostEngine.allocate(line.billAmount(catalog),CostEngine.AllocationBasis.CUSTOM,weights.map {(id,qty)->CostEngine.AllocationTarget(id,"stock",CostEngine.Exact(qty,1))}).shares
        for(part in parts)store(if(part.group in complete)"pack:${part.group}" else "partial:$i:${part.group}",json("name" to snap.getString("name"),"qty" to part.stock,"displayQty" to part.entered,"displayUnit" to part.label,"unit" to snap.getString("unit"),"amount" to shares.getValue(part.group),"catalogAmount" to catalogShares.getValue(part.group)).apply {if(part.group !in complete){remove("displayQty");remove("displayUnit");put("price",line.price);put("showUnitPrice",false)}})
        if(loose>0)store("loose:$i",JSONObject(snap.toString()).put("qty",loose).put("amount",shares.getValue("loose")).put("catalogAmount",catalogShares.getValue("loose")))
    }
    return JSONArray(result.values.toList())
}

internal fun serviceTariffSlice(row: JSONObject): SalePackSlice? = row.optString("data").takeIf {it.isNotBlank()}?.let {data ->
    JSONObject(data).optJSONObject("salePack")?.let {SalePackSlice.read(it)}
}
internal fun serviceBill(rows: List<JSONObject>): Long = mergeSaleCart(rows.map {row ->
    CartLine(row.getString("supply"),"","",row.getLong("quantity"),row.getLong("price"),listOfNotNull(serviceTariffSlice(row)))
}).sumOf {it.billAmount()}
