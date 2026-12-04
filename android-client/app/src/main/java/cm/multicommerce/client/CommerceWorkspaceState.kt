package cm.multicommerce.client

import androidx.compose.runtime.*
import org.json.JSONObject

/** Session-only screen state. Never persisted to Bundle/SavedState or shared across users. */
@Stable class CommerceWorkspaceState {
    val catalog=CatalogWorkspace()
    val costs=CostWorkspace()
    val governance=GovernanceWorkspace()
    val stockOps=StockWorkspace()
    val commercial=CommercialWorkspace()
    val suppliers=SuppliersWorkspace()
    val sectors=SectorWorkspace()
    val message = mutableStateOf("")
    val page = mutableIntStateOf(0)
    /** Visited-page stack for the visible back button and the system Back (R1). Home (0) is the root. */
    val pageStack = mutableStateListOf<Int>()
    val cashTab = mutableIntStateOf(0)
    val cashMove = mutableStateOf<JSONObject?>(null)
    val invoiceSale = mutableStateOf<JSONObject?>(null)
    fun navigateTo(target: Int) {
        if(target==page.value) return
        if(target==0) pageStack.clear() else pageStack.add(page.value)
        page.value=target
    }
    fun goBack(): Boolean {
        if(pageStack.isEmpty()) return false
        page.value=pageStack.removeAt(pageStack.lastIndex)
        return true
    }
    val cart = mutableStateOf<List<CartLine>>(emptyList())
    val draftOp = mutableStateOf(newId())
    val loaded = mutableStateOf(false)
    val selectedCustomer = mutableStateOf<String?>(null)
    val chooseCustomer = mutableStateOf(false)
    val customerQuery = mutableStateOf("")
    val productQuery = mutableStateOf("")
    val stockQuery = mutableStateOf("")
    val stockFilterIndex = mutableIntStateOf(0)
    val history = mutableStateOf<JSONObject?>(null)
    val inventoryView = mutableStateOf<JSONObject?>(null)
    val inventoryList = mutableStateOf<List<JSONObject>>(emptyList())
    val activity = mutableStateOf<JSONObject?>(null)
    val reportStart = mutableStateOf("")
    val reportEnd = mutableStateOf("")
    val accountView = mutableStateOf<JSONObject?>(null)
    val invoiceSearch = mutableStateOf("")
    val invoiceStart = mutableStateOf("")
    val invoiceEnd = mutableStateOf("")
    val invoiceFilter = mutableStateOf("ALL")
    val invoicePage = mutableStateOf<JSONObject?>(null)
    val auditSearch = mutableStateOf("")
    val auditStart = mutableStateOf("")
    val auditEnd = mutableStateOf("")
    val auditPage = mutableStateOf<JSONObject?>(null)
    val invoiceLive = mutableStateOf<JSONObject?>(null)
    val dialog = mutableStateOf<FormSpec?>(null)
    val invoice = mutableStateOf<JSONObject?>(null)
    val accountTab = mutableStateOf(0)
    val accountQuery = mutableStateOf("")
    /** Owner dashboard (DSH-001): false = this store only, true = all stores. */
    val dashboardGlobal = mutableStateOf(false)
    /** MOD-001/002: display-mode configuration of the active store; null until loaded (unfiltered). */
    val storeMode = mutableStateOf<ModePolicy.StoreModeConfig?>(null)
    val ownerDashboard = mutableStateOf<JSONObject?>(null)
    /** Alerts with lifecycle state (ALT-001) and the level filter of the page. */
    val alertsView = mutableStateOf<JSONObject?>(null)
    val alertsLevel = mutableStateOf<String?>(null)
    /**
     * VF-6 — présentation des factures : identité de la boutique
     * courante, modèle choisi pour cette boutique et couleurs PDF.
     * Alimentés par l'hôte, lus par les écrans de vente pour rendre et
     * partager la facture dans le modèle choisi.
     */
    val invoiceShop = mutableStateOf<InvoiceShop?>(null)
    val invoiceTemplate = mutableStateOf(InvoiceTemplate.CLASSIQUE)
    val invoiceColors = mutableStateOf<InvoicePdfColors?>(null)
    val purchaseTab = mutableStateOf(0)
    var supplyContext by mutableStateOf<SupplyContext?>(null)
    fun openSupply(direct: Boolean,supplier: String="",product: String="",lot: String="") {
        supplyContext=SupplyContext(direct,supplier,product,lot,page.value)
        navigateTo(16)
    }
    fun returnFromSupply(target: Int) {
        if(target<0 || target==16)return
        while(pageStack.isNotEmpty()) {if(pageStack.removeAt(pageStack.lastIndex)==target)break}
        page.value=target
    }
    fun clear() {
        catalog.clear()
        costs.clear()
        governance.clear()
        stockOps.clear()
        commercial.clear()
        suppliers.clear()
        sectors.clear()
        dialog.value?.clear()
        message.value = ""
        page.value = 0
        pageStack.clear()
        cashTab.value = 0
        cashMove.value = null
        invoiceSale.value = null
        cart.value = emptyList()
        draftOp.value = newId()
        loaded.value = false
        selectedCustomer.value = null
        chooseCustomer.value = false
        customerQuery.value = ""
        productQuery.value = ""
        stockQuery.value = ""
        stockFilterIndex.value = 0
        history.value = null
        inventoryView.value = null
        inventoryList.value = emptyList()
        activity.value = null
        reportStart.value = ""
        reportEnd.value = ""
        accountView.value = null
        invoiceSearch.value = ""
        invoiceStart.value = ""
        invoiceEnd.value = ""
        invoiceFilter.value = "ALL"
        invoicePage.value = null
        auditSearch.value = ""
        auditStart.value = ""
        auditEnd.value = ""
        auditPage.value = null
        invoiceLive.value = null
        dialog.value = null
        invoice.value = null
        accountTab.value = 0
        accountQuery.value = ""
        dashboardGlobal.value = false
        storeMode.value = null
        ownerDashboard.value = null
        alertsView.value = null
        alertsLevel.value = null
        invoiceShop.value = null
        invoiceTemplate.value = InvoiceTemplate.CLASSIQUE
        invoiceColors.value = null
        purchaseTab.value = 0
        supplyContext=null
    }
}

data class SupplyContext(val direct: Boolean,val supplier: String="",val product: String="",val lot: String="",val returnPage: Int=-1)
