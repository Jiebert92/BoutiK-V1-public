package cm.multicommerce.client

/** Values are frozen on main before any command is queued. */
data class PurchaseNativeInput(val quantity: String,val packagingId: String)
data class ReceiptInput(val received: Long,val accepted: Long,val refused: Long,val pending: Long)

data class VariantDraft(val sku: String,val family: String,val name: String,val baseUnit: String,val attributes: Map<String,String>,val price: Long?)

/** VF-3 : une ligne d'une commande multi-produits (Master §20.1). Chaque ligne reste une ligne d'approvisionnement ordinaire, créée par le même code que l'achat simple ; seul l'en-tête de commande les regroupe. */
data class PurchaseOrderLineInput(val supply: String,val lot: String,val lotLabel: String,val sku: String,val parts: List<PurchaseNativeInput>,val purchaseAmount: Long?,val expiry: String?)

/** Une variante et ses présentations natives dans un achat groupé. */
data class PackagingSetupInput(val id:String,val label:String,val numerator:Long,val denominator:Long=1L,val sell:Boolean=false)
data class MultiVariantPurchaseInput(val draft: VariantDraft,val supply: String,val parts: List<PurchaseNativeInput>,val packagingSetups: List<PackagingSetupInput> = emptyList(),val salePackagingIds: List<String> = emptyList())
