package cm.multicommerce.client
import java.time.LocalDate

enum class StockFilter(val title: String) { ALL("Tous"), AVAILABLE("Disponible"), PENDING("À décider"), EXPIRED("Expiré"), EMPTY("Épuisé"), QUARANTINE("Quarantaine") }
fun filterStock(items: List<StockItem>,query: String,filter: StockFilter,today: LocalDate=LocalDate.now()): List<StockItem> {
    val needle=query.trim().take(500)
    // VF-4 (§14): the sale search matches like the catalogue — name and
    // variant (the name carries the variant attributes) through the shared
    // accent-insensitive search key, the product reference (SKU) and the
    // supply reference, and the product's alias keys ("appellations").
    val key=if(needle.isBlank())"" else runCatching {CatalogPolicy.searchKey(needle)}.getOrDefault(needle.lowercase())
    return items.filter { item ->
        val expired=item.expiry?.let { runCatching { LocalDate.parse(it).isBefore(today) }.getOrDefault(true) } ?: false
        (needle.isBlank() || item.id.contains(needle,true) || item.product.contains(needle,true) ||
            runCatching {CatalogPolicy.searchKey(item.name)}.getOrDefault(item.name.lowercase()).contains(key) ||
            item.searchKeys.any {it.contains(key)}) && when(filter) {
            StockFilter.ALL -> true
            StockFilter.AVAILABLE -> item.available>0 && !expired
            StockFilter.PENDING -> item.pending>0
            StockFilter.EXPIRED -> expired
            StockFilter.QUARANTINE -> item.quarantine>0
            StockFilter.EMPTY -> item.available==0L && item.pending==0L && item.quarantine==0L
        }
    }
}
