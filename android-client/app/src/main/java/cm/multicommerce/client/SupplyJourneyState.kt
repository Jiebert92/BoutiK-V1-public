package cm.multicommerce.client

import androidx.compose.runtime.*
import java.time.LocalDate
import org.json.JSONObject
import org.json.JSONArray

class SupplyJourneyLine(val id: String=newId(),val lot: String=newId()) {
    var product by mutableStateOf("")
    var amount by mutableStateOf("")
    var expiry by mutableStateOf("")
    val parts=mutableStateListOf<PurchasePartDraft>().apply {add(PurchasePartDraft())}
    val fees=mutableStateListOf<PurchaseFeeDraft>()
    var received by mutableStateOf("")
    var accepted by mutableStateOf("")
    var refused by mutableStateOf("0")
    var pending by mutableStateOf("0")
    var discrepancy by mutableStateOf(false)
    var reason by mutableStateOf("")
}
class SupplyJourneyState(val direct: Boolean,val operation: String=newId(),val order: String=newId(),val newLot: String=newId()) {
    var returnPage by mutableIntStateOf(-1)
    var saveStatus by mutableStateOf("")
    var selectedLot by mutableStateOf("")
    var lotReference by mutableStateOf("")
    var lotLabel by mutableStateOf("")
    var lotDate by mutableStateOf(LocalDate.now().toString())
    val lotCharges=mutableStateListOf<SupplyLotChargeInput>()
    var page by mutableIntStateOf(0)
    var supplier by mutableStateOf("")
    var currency by mutableStateOf("")
    var quote by mutableStateOf<FxQuote?>(null)
    var date by mutableStateOf(LocalDate.now().toString())
    var expected by mutableStateOf("")
    var invoice by mutableStateOf("")
    var priceMode by mutableStateOf("DETAILED")
    var globalAmount by mutableStateOf("")
    var globalBasis by mutableStateOf("CUSTOM")
    var paymentCurrency by mutableStateOf("")
    var fundingSource by mutableStateOf("CAPITAL")
    var paidShop by mutableStateOf("0")
    var paid by mutableStateOf("0")
    var method by mutableStateOf("CASH")
    var note by mutableStateOf("")
    var error by mutableStateOf("")
    var editing by mutableIntStateOf(0)
    var lineEditor by mutableStateOf(false)
    val lines=mutableStateListOf<SupplyJourneyLine>().apply {add(SupplyJourneyLine())}
    fun payload(): String = json("version" to 1,"direct" to direct,"operation" to operation,"order" to order,"newLot" to newLot,
        "returnPage" to returnPage,"selectedLot" to selectedLot,"lotReference" to lotReference,"lotLabel" to lotLabel,"lotDate" to lotDate,
        "lotCharges" to JSONArray(lotCharges.map {json("id" to it.id,"label" to it.label,"amount" to it.amount,"basis" to it.basis)}),"page" to page,"supplier" to supplier,"currency" to currency,
        "date" to date,"expected" to expected,"invoice" to invoice,"priceMode" to priceMode,"globalAmount" to globalAmount,"globalBasis" to globalBasis,"paid" to paid,"method" to method,"note" to note,
        "editing" to editing,"lineEditor" to lineEditor,"fundingSource" to fundingSource,"paymentCurrency" to paymentCurrency,"paidShop" to paidShop,
        "lines" to JSONArray(lines.map {line ->json("id" to line.id,"lot" to line.lot,"product" to line.product,"amount" to line.amount,
            "expiry" to line.expiry,"received" to line.received,"accepted" to line.accepted,"refused" to line.refused,
            "pending" to line.pending,"discrepancy" to line.discrepancy,"reason" to line.reason,
            "parts" to JSONArray(line.parts.map {json("quantity" to it.quantity,"packaging" to it.packaging,"price" to it.groupPrice,"fee" to it.groupFee,"weight" to it.allocationWeight,"metric" to it.allocationMetric,"feeType" to it.groupFeeType,"receivedGroup" to it.receivedGroup,"refusedGroup" to it.refusedGroup,"pendingGroup" to it.pendingGroup)}),
            "fees" to JSONArray(line.fees.map {json("type" to it.type,"amount" to it.amount)}))})).toString()
    companion object {
        fun restore(payload: String): SupplyJourneyState {
            require(payload.length<=250000) {"DRAFT_INVALID"}
            val p=JSONObject(payload);require(p.getInt("version")==1) {"DRAFT_VERSION_UNSUPPORTED"}
            val d=SupplyJourneyState(p.getBoolean("direct"),p.getString("operation"),p.getString("order"),p.getString("newLot"))
            d.returnPage=p.optInt("returnPage",-1);d.selectedLot=p.optString("selectedLot");d.lotReference=p.optString("lotReference");d.lotLabel=p.optString("lotLabel");d.lotDate=p.optString("lotDate",LocalDate.now().toString())
                p.catalogRows("lotCharges").forEach {d.lotCharges.add(SupplyLotChargeInput(it.getString("id"),it.getString("label"),it.getLong("amount"),it.getString("basis")))};d.page=p.optInt("page").coerceIn(0,4)
            d.supplier=p.optString("supplier");d.currency=p.optString("currency");d.date=p.optString("date")
            d.expected=p.optString("expected");d.invoice=p.optString("invoice");d.priceMode=p.optString("priceMode","DETAILED");d.globalAmount=p.optString("globalAmount");d.globalBasis=p.optString("globalBasis","CUSTOM");d.paid=p.optString("paid","0")
            d.fundingSource=p.optString("fundingSource","CAPITAL")
            d.paymentCurrency=p.optString("paymentCurrency",d.currency);d.paidShop=p.optString("paidShop","")
            d.method=p.optString("method","CASH");d.note=p.optString("note");d.lineEditor=p.optBoolean("lineEditor",false)
            val saved=p.getJSONArray("lines");require(saved.length() in 1..50) {"DRAFT_INVALID"};d.lines.clear()
            for(i in 0 until saved.length()) {
                val l=saved.getJSONObject(i);val line=SupplyJourneyLine(l.getString("id"),l.getString("lot"))
                line.product=l.optString("product");line.amount=l.optString("amount");line.expiry=l.optString("expiry")
                line.received=l.optString("received");line.accepted=l.optString("accepted");line.refused=l.optString("refused","0")
                line.pending=l.optString("pending","0");line.discrepancy=l.optBoolean("discrepancy");line.reason=l.optString("reason")
                val parts=l.getJSONArray("parts");require(parts.length() in 1..50) {"DRAFT_INVALID"};line.parts.clear()
                for(j in 0 until parts.length()) {val part=parts.getJSONObject(j);line.parts.add(PurchasePartDraft().apply {quantity=part.optString("quantity");packaging=part.optString("packaging");groupPrice=part.optString("price");groupFee=part.optString("fee");allocationWeight=part.optString("weight","1");allocationMetric=part.optString("metric");groupFeeType=part.optString("feeType");receivedGroup=part.optString("receivedGroup");refusedGroup=part.optString("refusedGroup","0");pendingGroup=part.optString("pendingGroup","0")})}
                val fees=l.getJSONArray("fees");require(fees.length()<=50) {"DRAFT_INVALID"}
                for(j in 0 until fees.length()) {val fee=fees.getJSONObject(j);line.fees.add(PurchaseFeeDraft().apply {type=fee.optString("type");amount=fee.optString("amount")})}
                d.lines.add(line)
            }
            d.editing=p.optInt("editing").coerceIn(d.lines.indices);d.saveStatus="Brouillon récupéré. Vérifiez le taux de change avant validation."
            return d
        }
    }

}
data class SupplyJourneyInput(val id: String,val lot: String,val product: String,
    val parts: List<PurchaseNativeInput>,val originalAmount: String,val expiry: String?,
    val receipt: ReceiptInput?,val reason: String,val fees: List<Pair<String,Long>>)
