package cm.multicommerce.client

import org.json.JSONObject

/** Immutable requests built on main: no Compose state is read on the database worker. */
sealed interface CommerceQuery<T> {
    fun execute(repository: LocalCommerce): T
    data class LotReference(val lot: String): CommerceQuery<String> {
        override fun execute(repository: LocalCommerce)=repository.draftLotReference(lot)
    }
    data class DeletedItems(val limit:Int=250): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.deletedItems(limit)
    }
    data class ChangeLog(val before: Long,val category: String="ALL",val day: String="",val endDay: String?=null,val search: String="",val authorId: String="",val objectId: String=""): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.changeLog(before,category,day,endDay,search,authorId,objectId)
    }
    data class Invoice(val sale: String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.originalInvoice(sale)
    }
    data class SectorPhoto(val id: String): CommerceQuery<ByteArray> {
        override fun execute(repository: LocalCommerce)=repository.sectorPhoto(id)
    }
    /** VF-5: référence fichier (chemin relatif + empreinte) d'une attache photo générique. */
    data class Attachment(val id: String): CommerceQuery<Pair<String,String>> {
        override fun execute(repository: LocalCommerce)=repository.attachmentPhoto(id)
    }
    data object Sectors: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.sectorView()
    }
    data object SupplierWorkspace: CommerceQuery<Pair<JSONObject,JSONObject?>> {
        override fun execute(repository: LocalCommerce): Pair<JSONObject,JSONObject?> {
            val catalog=repository.catalogView()
            val commercial=if("accounts.read" in repository.actor.permissions)repository.commercialView() else null
            return catalog to commercial
        }
    }
    data object Operating: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.operatingView()
    }
    data object InvoiceProfile: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.invoiceProfile()
    }
    data object ReferenceCopyOptions : CommerceQuery<JSONObject> {
        override fun execute(repository:LocalCommerce)=repository.referenceCopyOptions()
    }
    data object SupervisedCash : CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.supervisedCashSessions()
    }
    data class DailyCashExpenses(val session:String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.dailyCashExpenses(session)
    }
    data object OpeningCashAvailable: CommerceQuery<Long> {
        override fun execute(repository: LocalCommerce)=repository.openingCashAvailable()
    }
    data object Funding: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.fundingView()
    }
    data object References: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.referenceChoices()
    }
    data class Documents(val entity: String,val target: String,val subId: String?): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.documents(entity,target,subId)
    }
    data class DocumentBytes(val id: String): CommerceQuery<Pair<String,ByteArray>> {
        override fun execute(repository: LocalCommerce)=repository.documentBytes(id)
    }
    data object Commercial: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.commercialView()
    }
    data object StockOperations: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.stockOperationsView()
    }
    data class StockTargets(val store: String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.transferTargets(store)
    }
    data class Stocktake(val id: String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.stocktakeView(id)
    }
    data class Fefo(val product: String,val qty: Long): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.stockFefo(product,qty)
    }
    data class CostReferencePreview(val method: String,val from: String,val to: String,val effective: String,val base: Long): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.previewCostReference(method,from,to,effective,base)
    }
    data object Costs: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.costView()
    }
    data class CostQuote(val landed: String,val reference: String,val on: String,val kind: String,val margin: String,val step: Long,val rounding: String,val ownerPrice: Long): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.costQuote(landed,reference,on,kind,margin,step,rounding,ownerPrice)
    }
    data class CostObserved(val reference: String,val from: String,val to: String,val base: Long,val threshold: String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.costObserved(reference,from,to,base,threshold)
    }
    data class CostValuation(val product: String,val qty: Long,val method: String,val specific: String?): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.costValuation(product,qty,method,specific)
    }
    data object Catalog: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.catalogView()
    }
    data object Inventories: CommerceQuery<List<JSONObject>> {
        override fun execute(repository: LocalCommerce)=repository.inventories()
    }
    data class Inventory(val id: String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.inventory(id)
    }
    data class StockHistory(val supply: String,val cursor: Long=Long.MAX_VALUE): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.stockHistory(supply,cursor)
    }
    data class InvoiceStatus(val sale: String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.invoiceStatus(sale)
    }
    data class Invoices(val query: String,val start: String,val end: String,val status: String,val cursor: Long=Long.MAX_VALUE): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.browseInvoices(query,start,end,status,cursor)
    }
    data class Audit(val query: String,val start: String,val end: String,val cursor: Long=Long.MAX_VALUE): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.browseAudit(query,start,end,cursor)
    }
    data class GlobalSearch(val query: String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.globalSearch(query)
    }
    data class Statement(val customer: String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.statement(customer)
    }
    data class Activity(val start: String,val end: String): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.activityReport(start,end)
    }
    /** Display-mode configuration of the current store (MOD-001/MOD-002). */
    data object ModeConfig: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.modeConfig()
    }
    /** Alerts of the current store with their lifecycle state (ALT-001). */
    data object Alerts: CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.alertsView()
    }
    /** Owner dashboard, global view over the given company stores (DSH-001). */
    data class OwnerDashboard(val stores: List<String>): CommerceQuery<JSONObject> {
        override fun execute(repository: LocalCommerce)=repository.ownerDashboard(stores)
    }
}
