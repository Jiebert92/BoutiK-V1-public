package cm.multicommerce.client

data class SupplyLotChargeInput(val id: String,val label: String,val amount: Long,val basis: String)
data class SupplyNewLotInput(val id: String,val label: String,val effectiveDate: String,val charges: List<SupplyLotChargeInput>)
data class SupplyProofInput(val id: String,val name: String,val mime: String,val bytes: ByteArray)
