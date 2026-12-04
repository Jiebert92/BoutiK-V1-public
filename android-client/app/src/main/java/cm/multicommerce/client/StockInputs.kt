package cm.multicommerce.client

data class StockTransferInput(val supply: String,val targetProduct: String,val quantity: Long,val feeWeight: Long)
data class StockInitialInput(val supply: String,val lot: String,val product: String,val quantity: Long,val expiry: String?,val purchase: Long?)
