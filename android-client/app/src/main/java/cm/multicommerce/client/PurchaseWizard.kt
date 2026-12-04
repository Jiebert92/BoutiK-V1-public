package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.LocalDate

class PurchasePartDraft {
    var localId by mutableStateOf(newId())
    var label by mutableStateOf("")
    var numerator by mutableStateOf("1")
    var denominator by mutableStateOf("1")
    var groupPrice by mutableStateOf("")
    var groupFee by mutableStateOf("")
    var allocationWeight by mutableStateOf("1")
    var allocationMetric by mutableStateOf("")
    var groupFeeType by mutableStateOf("")
    var receivedGroup by mutableStateOf("")
    var refusedGroup by mutableStateOf("0")
    var pendingGroup by mutableStateOf("0")
    var quantity by mutableStateOf("")
    var packaging by mutableStateOf("")
    fun clear() {quantity="";packaging="";label="";numerator="1";denominator="1"}
}
/** Un frais direct saisi pendant l'achat (spec §4.1, porte 1) : compté après l'enregistrement de l'achat. */
class PurchaseFeeDraft {
    var type by mutableStateOf("")
    var amount by mutableStateOf("")
    fun clear() {type="";amount=""}
}
class PurchaseWizard(val variant: VariantDraft?=null,val variants: List<VariantDraft> = variant?.let(::listOf) ?: emptyList()) {
    val operation=newId();val supply=newId();val newLot=newId()
    val activeVariants: List<VariantDraft> = variants.ifEmpty {variant?.let(::listOf) ?: emptyList()}
    val variantParts=mutableStateListOf<VariantPackagingDraft>().apply { activeVariants.forEach {add(VariantPackagingDraft())} }
    var page by mutableIntStateOf(0)
    var mode by mutableStateOf("TRACKED")
    var product by mutableStateOf(activeVariants.firstOrNull()?.sku ?: "")
    var supplier by mutableStateOf("")
    var lot by mutableStateOf("")
    var lotLabel by mutableStateOf("")
    var lotLabelTouched by mutableStateOf(false)
    var invoice by mutableStateOf("")
    var amount by mutableStateOf("")
    var expiry by mutableStateOf("")
    val parts=mutableStateListOf<PurchasePartDraft>().apply {add(PurchasePartDraft())}
    val fees=mutableStateListOf<PurchaseFeeDraft>()
    var received by mutableStateOf("")
    var accepted by mutableStateOf("0")
    var refused by mutableStateOf("0")
    var pending by mutableStateOf("0")
    var gapType by mutableStateOf("")
    var gapReason by mutableStateOf("")
    var reason by mutableStateOf("")
    var error by mutableStateOf("")
    /** Ouvert depuis « Nouveau produit » : le sous-parcours de création du produit s'affiche d'abord (voie A, spec §2.1). */
    var startWithProduct by mutableStateOf(false)
    /** VF-5 : produit créé pendant cet assistant (sa photo sera proposée après l'enregistrement). */
    var createdProduct by mutableStateOf<String?>(null)
    /** Modification n° 12 : facture fournisseur filmée/importée pendant
     * l'assistant — fichier en attente dans le cache, identifiant
     * d'attache réservé ; l'hôte la joint à la ligne créée après
     * l'enregistrement réussi (voir attachPendingDocument). clear()
     * n'efface PAS le fichier : en cas de succès l'hôte en a encore
     * besoin ; en cas d'abandon, l'assistant appelle
     * [discardPendingInvoice] avant de se fermer. */
    var pendingInvoicePath by mutableStateOf<String?>(null)
    val pendingInvoiceId=newId()
    fun discardPendingInvoice() {pendingInvoicePath?.let {runCatching {java.io.File(it).delete()}};pendingInvoicePath=null}
    fun clear() {parts.forEach {it.clear()};parts.clear();fees.forEach {it.clear()};fees.clear();product="";supplier="";lot="";lotLabel="";lotLabelTouched=false;invoice="";amount="";expiry="";received="";accepted="0";refused="0";pending="0";gapType="";gapReason="";reason="";error="";startWithProduct=false;pendingInvoicePath=null}
}

@Composable fun PurchaseWizardDialog(w: PurchaseWizard,view: JSONObject,busy: Boolean,canReceive: Boolean,
    sector: Int=0,extraUnits: List<Pair<String,String>> = emptyList(),onAddUnit: (Pair<String,String>)->Unit={},
    canWriteCosts: Boolean=false,onQuickCreate: (((LocalCommerce)->()->Unit)->Unit)?=null,
    onFeeWarning: ((String)->Unit)?=null,onDismiss: ()->Unit,onSave: ((LocalCommerce)->()->Unit)->Unit) {
    val draftItem=w.activeVariants.firstOrNull()?.let {draft ->json("product" to draft.sku,"family" to draft.family,"family_name" to draft.name,"base_unit" to draft.baseUnit,"attributes" to JSONObject(draft.attributes),"archived" to 0,"family_archived" to 0)}
    val localItems=remember {mutableStateListOf<JSONObject>()}
    val localSuppliers=remember {mutableStateListOf<JSONObject>()}
    val localPacks=remember {mutableStateListOf<JSONObject>()}
    val items=(view.catalogRows("items")+listOfNotNull(draftItem)+localItems).filter {it.optInt("archived")==0 && it.optInt("family_archived")==0}
    val suppliers=(view.catalogRows("suppliers")+localSuppliers).filter {it.optInt("archived")==0}
    val item=items.firstOrNull {it.getString("product")==w.product}
    val unit=item?.getString("base_unit").orEmpty()
    val packs=run {
        val fromView=view.catalogRows("packaging")+localPacks
        val synthetic=item?.let {json("id" to ("unit:"+it.getString("product")),"product" to it.getString("product"),"label" to it.getString("base_unit"),"base_unit" to it.getString("base_unit"),"numerator" to 1,"denominator" to 1,"kind" to "DETERMINISTIC","archived" to 0)}
        (fromView+listOfNotNull(synthetic)).distinctBy {it.getString("id")}.filter {it.getString("product")==w.product && it.optInt("archived")==0}
    }
    val lots=view.catalogRows("lots")
    val categories=view.catalogRows("categories").filter {it.optInt("archived")==0}
    var supplierDialog by remember {mutableStateOf(false)}
    var productDialog by remember {mutableStateOf(w.startWithProduct)}
    var packDialog by remember {mutableStateOf(false)}
    fun conversion(): CatalogPolicy.Conversion {
        checkRule(item!=null,"PRODUCT_UNKNOWN_OR_FORBIDDEN")
        val parts=w.parts.map {part ->
            val p=packs.firstOrNull {it.getString("id")==part.packaging} ?: error("PACKAGING_UNKNOWN_OR_ARCHIVED")
            CatalogPolicy.NativePart(part.quantity,p.getString("label"),CatalogPolicy.Packaging(p.getString("id"),w.product,p.getString("base_unit"),p.getLong("numerator"),p.getLong("denominator"),CatalogPolicy.ConversionKind.valueOf(p.getString("kind"))))
        }
        return CatalogPolicy.convert(w.product,unit,parts)
    }
    fun validatePage(page: Int=w.page) {
        when(page) {
            0 -> {checkRule(item!=null,"PRODUCT_UNKNOWN_OR_FORBIDDEN");checkRule(w.mode!="DIRECT" || canReceive,"PERMISSION_DENIED")}
            1 -> {checkRule(suppliers.any {it.getString("id")==w.supplier},"SUPPLIER_UNKNOWN_OR_ARCHIVED");conversion().stockQuantityMilli()
                // Modification n° 12 (point 5) : plus de « Nom du lot »
                // demandé — le libellé interne du lot est généré par le
                // système (voir saveWizard) et sa référence LOT-… est
                // attribuée à la création.
                if(w.invoice.isNotBlank())CatalogPolicy.label(w.invoice)}
            2 -> {parseMoney(w.amount) // N° 13 : le prix d'achat est OBLIGATOIRE dans les deux modes (vide = étape incomplète)
                if(w.expiry.isNotBlank())LocalDate.parse(w.expiry)
                w.fees.forEach {fee -> CatalogPolicy.label(fee.type);parseMoney(fee.amount)}}
            3 -> {if(w.mode=="DIRECT") {
                val received=parseQty(w.received);val accepted=parseQtyZero(w.accepted);val refused=parseQtyZero(w.refused);val pending=parseQtyZero(w.pending)
                CatalogPolicy.receipt(conversion().stockQuantityMilli(),0,received,accepted,refused,pending)
                if(refused>0 || pending>0)checkRule(w.gapReason.isNotBlank() || w.reason.isNotBlank(),"RECEIPT_REASON_REQUIRED")
            }}
        }
    }
    LaunchedEffect(w.page) {
        if(w.page==3 && w.mode=="DIRECT")runCatching {conversion()}.getOrNull()?.let {conv ->
            if(w.received.isBlank()) {w.received=qtyText(conv.baseQuantityMilli);w.accepted=w.received}
        }
    }
    val stepTitles=listOf("Produit","Fournisseur et quantité","Prix et frais","Vérification")
    // T11: on tablet the wizard deploys its four sections in the
    // wide window and saves in one go; on phone it keeps its pages.
    val deployed=opalineFormLayout(LocalOpalineWindowWidth.current.value.toInt())==OpalineFormLayout.DEPLOYED
    fun saveWizard() {
            val op=w.operation;val id=w.supply;val lot=w.lot.ifBlank {w.newLot}
            // Modification n° 12 (point 5) : pour un nouveau lot, le
            // libellé interne est GÉNÉRÉ par le système (fournisseur ·
            // date, déjà pré-rempli à la sélection du fournisseur) —
            // l'utilisateur ne tape plus de nom de lot ; l'identité
            // affichée du lot est sa référence LOT-… (VF-8).
            val autoLabel="${suppliers.firstOrNull {it.getString("id")==w.supplier}?.getString("name").orEmpty()} · ${LocalDate.now()}"
            val label=if(w.lot.isBlank())w.lotLabel.ifBlank {autoLabel} else lots.first {it.getString("id")==w.lot}.catalogText("label").ifBlank {lots.first {it.getString("id")==w.lot}.catalogText("reference")}.ifBlank {w.lot}
            val mode=w.mode;val sku=w.product;val supplier=w.supplier;val invoice=w.invoice.ifBlank {"Sans facture pour le moment"}
            val parts=w.parts.map {PurchaseNativeInput(it.quantity,it.packaging)}
            val amount=w.amount.takeIf {it.isNotBlank()}?.let(::parseMoney);val expiry=w.expiry.ifBlank {null}
            val direct=if(mode=="DIRECT")ReceiptInput(parseQty(w.received),parseQtyZero(w.accepted),parseQtyZero(w.refused),parseQtyZero(w.pending)) else null
            val refusedNow=if(mode=="DIRECT")parseQtyZero(w.refused) else 0;val pendingNow=if(mode=="DIRECT")parseQtyZero(w.pending) else 0
            val reason=when {
                refusedNow>0 || pendingNow>0 -> listOf(w.gapType,w.gapReason.ifBlank {w.reason}).filter {it.isNotBlank()}.joinToString(" — ").ifBlank {"Écart constaté à la réception"}
                else -> w.reason.ifBlank {"Achat enregistré"}
            }
            val variants=w.activeVariants
            onSave {repo -> {when {
                variants.isEmpty() -> repo.createPurchase(op,id,lot,label,mode,sku,supplier,invoice,parts,amount,expiry,direct,reason)
                variants.size==1 -> repo.createVariantPurchase(op,id,lot,label,mode,variants.first(),supplier,invoice,parts,amount,expiry,direct,reason)
                else -> repo.createVariantPurchases(op,lot,label,mode,variants.mapIndexed {index,draft ->
                    val vp=w.variantParts[index]
                    val setups=vp.purchaseParts.filter {it.packaging.startsWith("new:")}.map {part -> PackagingSetupInput(part.packaging.removePrefix("new:"),part.label,part.numerator.toLong(),part.denominator.toLong(),vp.salePacks.any {s -> s.packaging==part.packaging})}
                    MultiVariantPurchaseInput(draft,newId(),vp.purchaseParts.map { PurchaseNativeInput(it.quantity,it.packaging.removePrefix("new:")) },setups,vp.salePacks.map {it.packaging.removePrefix("new:")})
                },supplier,invoice,amount,expiry,reason)
            };Unit}}
    }
    val wizardSection: @Composable (Int) -> Unit = { pageIndex ->
        when(pageIndex) {
            0 -> {
                if(canReceive) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_157394a960de),fontWeight=FontWeight.SemiBold)
                    if(w.mode=="DIRECT")Button(enabled=!busy,onClick={}){Text(androidx.compose.ui.res.stringResource(R.string.ui_6d2820a41069))}
                    else OutlinedButton(enabled=!busy,onClick={w.mode="DIRECT";w.lot=""}){Text(androidx.compose.ui.res.stringResource(R.string.ui_6d2820a41069))}
                    if(w.mode=="TRACKED")Button(enabled=!busy,onClick={}){Text(androidx.compose.ui.res.stringResource(R.string.ui_dcff3d0a08bd))}
                    else OutlinedButton(enabled=!busy,onClick={w.mode="TRACKED";w.lot=""}){Text(androidx.compose.ui.res.stringResource(R.string.ui_dcff3d0a08bd))}
                } else Text(androidx.compose.ui.res.stringResource(R.string.ui_80d56f2a69ef),fontWeight=FontWeight.SemiBold)
                if(w.variant==null) {
                    CatalogChoice(CatalogField("Produit",choices=items.map {it.getString("product") to catalogItemName(it)}),w.product,{w.product=it;w.parts.forEach {part->part.packaging=""}},!busy)
                    if(onQuickCreate!=null)TextButton(enabled=!busy,onClick={productDialog=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_23e8aadef425))}
                } else Text(draftItem?.let(::catalogItemName).orEmpty(),style=MaterialTheme.typography.titleMedium)
            }
            1 -> {
                // Modification n° 12 (point 3) : le « + » de création du
                // fournisseur est SUR LA LIGNE du sélecteur, évident au
                // premier coup d'œil — l'ancien bouton texte du bas de
                // l'étape disparaît (remplacé par ce « + »).
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.Bottom) {
                    Box(Modifier.weight(1f)) {
                        CatalogChoice(CatalogField("Fournisseur",choices=suppliers.map {it.getString("id") to it.getString("name")}),w.supplier,{selected ->
                            w.supplier=selected
                            if(w.lot.isBlank() && !w.lotLabelTouched)suppliers.firstOrNull {it.getString("id")==selected}?.let {w.lotLabel="${it.getString("name")} · ${LocalDate.now()}"}
                        },!busy)
                    }
                    if(onQuickCreate!=null)OutlinedButton(enabled=!busy,onClick={supplierDialog=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_a318c24216de),fontSize=20.sp,fontWeight=FontWeight.Bold)}
                }
                if(w.activeVariants.size>1) {
                    Text("Variantes de cet achat",fontSize=14.sp,fontWeight=FontWeight.Bold)
                    w.activeVariants.forEachIndexed {index,draft ->
                        val variantPack=w.variantParts[index]
                        VariantPackagingCard(
                            title=draft.attributes.values.joinToString(" · "),
                            draft=variantPack,
                            packs=packs,
                            enabled=!busy,
                            onCreatePackaging=onQuickCreate?.let { quick -> { packDialog=true } }
                        )
                    }
                } else w.parts.forEachIndexed {index,part ->
                    Text("Présentation ${index+1}",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                    OpalineField(part.quantity,{if(!busy)part.quantity=it},"Quantité achetée")
                    CatalogChoice(CatalogField("Conditionnement",choices=packs.map {it.getString("id") to it.getString("label")}),part.packaging,{part.packaging=it},!busy)
                    if(w.parts.size>1)TextButton(enabled=!busy,onClick={w.parts.removeAt(index).clear()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_4ba3593061a5))}
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    if(w.activeVariants.size<=1 && w.parts.size<50)TextButton(enabled=!busy,onClick={w.parts.add(PurchasePartDraft())}){Text(androidx.compose.ui.res.stringResource(R.string.ui_8f2de2e32913))}
                    if(onQuickCreate!=null && item!=null)TextButton(enabled=!busy,onClick={packDialog=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_107665821eea))}
                }
                val preview=runCatching {conversion()}.getOrNull()
                if(preview!=null)Text("${if(preview.requiresVerification)"À vérifier : " else ""}= ${qtyText(preview.baseQuantityMilli)} $unit",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                CatalogChoice(CatalogField("Lot",choices=listOf("" to "Nouveau lot · numéro attribué automatiquement")+lots.map {it.getString("id") to lotDisplayName(it)}),w.lot,{w.lot=it},!busy)
                OpalineField(w.invoice,{if(!busy)w.invoice=it},"N° de facture fournisseur · facultatif")
                // Modification n° 12 (point 6) : la facture se filme ou
                // s'importe ICI, au niveau du champ — elle sera jointe
                // à l'achat à l'enregistrement.
                PendingDocumentCapture(busy,w.pendingInvoicePath) {w.pendingInvoicePath=it}
            }
            2 -> {
                OpalineMoneyField(w.amount,{if(!busy)w.amount=it},if(w.mode=="DIRECT")"Prix d'achat total" else "Prix d'achat convenu")
                val preview=runCatching {conversion()}.getOrNull();val total=w.amount.toLongOrNull()
                if(preview!=null && total!=null && preview.baseQuantityMilli>0)Text("soit environ ${moneyText(total*1000/preview.baseQuantityMilli)} par $unit",fontSize=13.sp)
                if(canWriteCosts) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_da864781a861),fontWeight=FontWeight.SemiBold)
                    w.fees.forEachIndexed {index,fee ->
                        CatalogChoice(CatalogField("Type de frais",choices=CatalogPresets.directChargeTypes.map {it to it},createLabel="+ Autre frais…",createFirst=true,onCreate={it}),fee.type,{fee.type=it},!busy)
                        OpalineMoneyField(fee.amount,{if(!busy)fee.amount=it},"Montant")
                        TextButton(enabled=!busy,onClick={w.fees.removeAt(index).clear()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_9190800d06be))}
                    }
                    TextButton(enabled=!busy,onClick={w.fees.add(PurchaseFeeDraft())}){Text(androidx.compose.ui.res.stringResource(R.string.ui_7f3872acf21d))}
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {OpalineDateField(w.expiry,{if(!busy)w.expiry=it},"Date de péremption · facultative")}
                    TextButton(enabled=!busy,onClick={w.expiry=""}){Text(androidx.compose.ui.res.stringResource(R.string.ui_e69b2d335af2))}
                }
                OpalineField(w.reason,{if(!busy)w.reason=it},"Remarque · facultative")
            }
            3 -> {
                val supplierName=suppliers.firstOrNull {it.getString("id")==w.supplier}?.getString("name").orEmpty()
                val result=runCatching {conversion()}.getOrNull()
                Text(w.parts.joinToString(" + ") {part -> part.quantity+" "+(packs.firstOrNull {it.getString("id")==part.packaging}?.getString("label") ?: "")}+
                    " de ${item?.let(::catalogItemName).orEmpty()} chez $supplierName",fontWeight=FontWeight.SemiBold)
                if(result!=null)Text("= ${qtyText(result.baseQuantityMilli)} $unit",fontSize=13.sp)
                Text("Lot : ${lots.firstOrNull {it.getString("id")==w.lot}?.let(::lotDisplayName) ?: "Nouveau lot · numéro attribué automatiquement"}",fontSize=13.sp)
                if(w.invoice.isNotBlank())Text("Facture fournisseur : ${w.invoice}",fontSize=13.sp)
                val feesTotal=w.fees.sumOf {it.amount.toLongOrNull() ?: 0}
                Text("Achat ${w.amount.takeIf {it.isNotBlank()}?.let {moneyText(it.toLong())} ?: "non renseigné"}${if(feesTotal>0)" · Frais ${moneyText(feesTotal)}" else ""}",fontSize=13.sp)
                if(w.mode=="TRACKED") {
                    OpalineHelp(text="Aucun stock n'entre maintenant. Vous enregistrerez la réception quand la marchandise arrivera.")
                } else {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_edacbb90adbd),fontWeight=FontWeight.SemiBold)
                    OpalineField(w.received,{if(!busy){val old=w.received;w.received=it;if(w.accepted=="0" || w.accepted==old)w.accepted=it}},"Reçu · $unit")
                    OpalineField(w.accepted,{if(!busy)w.accepted=it},"Accepté")
                    OpalineField(w.refused,{if(!busy)w.refused=it},"Refusé")
                    OpalineField(w.pending,{if(!busy)w.pending=it},"À décider")
                    val partition=runCatching {parseQty(w.received) to (parseQtyZero(w.accepted)+parseQtyZero(w.refused)+parseQtyZero(w.pending))}.getOrNull()
                    if(partition!=null)Text(if(partition.first==partition.second)"Reçu = Accepté + Refusé + À décider" else "Reçu doit être égal à Accepté + Refusé + À décider.",fontSize=12.sp)
                    if((runCatching {parseQtyZero(w.refused)}.getOrNull() ?: 0)>0 || (runCatching {parseQtyZero(w.pending)}.getOrNull() ?: 0)>0) {
                        CatalogChoice(CatalogField("Type d’écart",choices=CatalogPresets.receiptGapTypes.map {it to it}),w.gapType,{w.gapType=it},!busy)
                        OpalineField(w.gapReason,{if(!busy)w.gapReason=it},"Pourquoi ce refus / cette mise de côté")
                    }
                }
            }
        }
    }
    LaunchedEffect(w.mode,w.product,w.parts.map {it.quantity to it.packaging}) {
        if(deployed && w.mode=="DIRECT")runCatching {conversion()}.getOrNull()?.let {conv ->
            if(w.received.isBlank()) {w.received=qtyText(conv.baseQuantityMilli);w.accepted=w.received}
        }
    }
    // Modification n° 12 : abandonner l'assistant efface la facture en
    // attente (elle ne doit pas survivre à un achat qui n'aura pas lieu).
    fun dismiss() {w.discardPendingInvoice();onDismiss()}
    // Modification n° 12 (point 7) : « Continuer » reste éteint tant
    // que l'étape affichée est incomplète — la complétude EST la
    // validation de l'étape (validatePage), donc le bouton s'allume
    // exactement quand l'étape passerait. En présentation déployée,
    // toutes les étapes doivent être complètes pour enregistrer.
    val stepComplete=if(deployed)(0..3).all {runCatching {validatePage(it)}.isSuccess}
        else runCatching {validatePage(w.page)}.isSuccess
    OpalineDialog(onDismissRequest={if(!busy)dismiss()},title={Text(if(deployed)"Enregistrer un achat" else "${stepTitles[w.page.coerceIn(0,3)]} · ${w.page+1}/4")},text={
        Column(Modifier.heightIn(max=if(deployed)620.dp else 450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(deployed) {
                stepTitles.indices.forEach { p ->
                    Text("${p+1} · ${stepTitles[p]}",fontWeight=FontWeight.Bold)
                    wizardSection(p)
                }
            } else wizardSection(w.page)
            OpalineError(w.error)
        }
    },confirmButton={Button(enabled=!busy && stepComplete,onClick={
        runCatching {
            if(deployed) {
                (0..3).forEach {validatePage(it)};w.error=""
                saveWizard()
            } else {
                validatePage();w.error=""
                if(w.page<3)w.page++ else saveWizard()
            }
        }.onFailure {w.error=catalogError(it)}
    }){Text(if(!deployed && w.page<3)"Continuer" else if(w.mode=="DIRECT")"Enregistrer et mettre en stock" else "Enregistrer la commande")}},dismissButton={Row {
        if(!deployed && w.page>0)TextButton(enabled=!busy,onClick={w.page--}){Text(androidx.compose.ui.res.stringResource(R.string.ui_ef23a5940244))}
        TextButton(enabled=!busy,onClick={dismiss()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}
    }},wide=true)
    if(supplierDialog)SupplierFormDialog(title="Nouveau fournisseur",initial=null,onDismiss={supplierDialog=false}) {result ->
        val name=result.name;val phone=result.phone;val address=result.address;val notes=result.notes
        val id=newId()
        onQuickCreate?.invoke {repo -> {repo.saveSupplier(newId(),id,name,phone.ifBlank {null},address.ifBlank {null},notes.ifBlank {null},"Création depuis l'achat",result.country,result.kind,result.currency,result.contact,result.city,result.leadDays,result.terms,email=result.email.ifBlank {null});Unit}}
        localSuppliers.add(json("id" to id,"name" to name,"phone" to phone,"address" to address,"notes" to notes,"country" to result.country,"currency" to result.currency,"archived" to 0))
        w.supplier=id
        if(w.lot.isBlank() && !w.lotLabelTouched)w.lotLabel="$name · ${LocalDate.now()}"
        supplierDialog=false
    }
    if(productDialog)NewProductDialog(categories=categories,extraUnits=extraUnits,sector=sector,busy=busy,
        onDismiss={productDialog=false},
        onCreateCategory={name -> val cid=newId();onQuickCreate?.invoke {repo -> {repo.saveCategory(newId(),cid,name,null,"Création depuis l'achat");Unit}};cid},
        onAddUnit=onAddUnit,
        onCreate={name,category,unitValue,brand,model,segment ->
            val familyId=newId();val sku=newId()
            onQuickCreate?.invoke {repo -> {repo.createFamily(newId(),familyId,sku,name,unitValue,0,category,brand,model,segment);Unit}}
            localItems.add(json("product" to sku,"family" to familyId,"family_name" to name,"base_unit" to unitValue,"attributes" to "{}","archived" to 0,"family_archived" to 0))
            w.product=sku;w.createdProduct=sku;w.parts.forEach {part -> part.packaging=""}
            productDialog=false
        })
    if(packDialog && item!=null)NewPackagingDialog(busy=busy,onDismiss={packDialog=false},baseUnit=item.catalogText("base_unit"),extraFormats=view.catalogRows("referenceChoices").filter {it.getString("kind")=="FORMAT"}.map {it.getString("value")}) {label,num,den,kind ->
        val packId=newId();val sku=w.product
        onQuickCreate?.invoke {repo -> {repo.savePackaging(newId(),packId,sku,label,null,num,den,kind,"Conditionnement créé pendant l'achat");Unit}}
        localPacks.add(json("id" to packId,"product" to sku,"label" to label,"base_unit" to unit,"numerator" to num,"denominator" to den,"kind" to kind,"archived" to 0))
        packDialog=false
    }
}

/** Sous-parcours P1 (spec §2.2) : identité du produit, sans quitter l'achat. Partagé avec l'assistant de commande multi-produits (VF-3). */
@Composable fun NewProductDialog(categories: List<JSONObject>,extraUnits: List<Pair<String,String>>,sector: Int,busy: Boolean,
    onDismiss: ()->Unit,onCreateCategory: (String)->String,onAddUnit: (Pair<String,String>)->Unit,
    onCreate: (name: String,category: String?,unit: String,brand: String?,model: String?,segment: String?)->Unit) {
    var name by remember {mutableStateOf("")}
    var category by remember {mutableStateOf("")}
    var unitValue by remember {mutableStateOf("pièce")}
    var brand by remember {mutableStateOf("")}
    var model by remember {mutableStateOf("")}
    var segment by remember {mutableStateOf("")}
    var detailsOpen by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf("")}
    val unitOptions=CatalogPresets.units+extraUnits
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_aa42c3027789))},text={
        Column(Modifier.heightIn(max=430.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            FormSubsection("Produit","Identification et catégorie",1)
            OpalineField(name,{name=it},"Nom du produit")
            CatalogChoice(CatalogField("Catégorie",choices=listOf("" to "Sans catégorie")+categories.map {it.getString("id") to it.getString("name")},createLabel="+ Créer une catégorie…",quickCreate=true,onCreate=onCreateCategory),category,{category=it},!busy)
            FormSubsection("Produit","Unité et conditionnement",2)
            CatalogChoice(CatalogField("Unité de base",choices=unitOptions,createLabel="+ Autre unité…",quickCreate=true,onCreate={typed ->
                val code=typed.trim().lowercase();if(unitOptions.none {it.first==code})onAddUnit(code to typed.trim());code}),unitValue,{unitValue=it},!busy)
            if(!detailsOpen)TextButton(enabled=!busy,onClick={detailsOpen=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_7d7646d40937))}
            if(detailsOpen) {
                FormSubsection("Produit","Marque et modèle",3)
                OpalineField(brand,{brand=it},"Marque · facultative")
                OpalineField(model,{model=it},"Modèle · facultatif")
                if(sector==2)CatalogChoice(CatalogField("Segment",choices=listOf("" to "Sans segment")+CatalogPresets.segments.map {it to it}),segment,{segment=it},!busy)
            }
            OpalineError(error)
        }
    },confirmButton={Button(enabled=!busy && runCatching {CatalogPolicy.label(name)}.isSuccess,onClick={
        runCatching {CatalogPolicy.label(name);onCreate(name.trim(),category.ifBlank {null},unitValue,brand.ifBlank {null},model.ifBlank {null},segment.ifBlank {null})}
            .onFailure {error=catalogError(it)}
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_10d16cfd7efd))}},dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
}

/** Création d'un conditionnement sans quitter l'achat (spec §3.2). Partagé avec l'assistant de commande multi-produits (VF-3). */
@Composable fun NewPackagingDialog(busy:Boolean,onDismiss:()->Unit,baseUnit:String="",extraFormats:List<String> = emptyList(),
    initial:org.json.JSONObject?=null,saleOnly:Boolean=false,errorMessage:String="",onCreate:(String,Long,Long,String)->Unit) {
    var label by remember {mutableStateOf(initial?.catalogText("label").orEmpty())}
    var num by remember {mutableStateOf(initial?.catalogText("numerator") ?: "")}
    var den by remember {mutableStateOf(initial?.catalogText("denominator") ?: "1")}
    var kind by remember {mutableStateOf(initial?.catalogText("kind") ?: "DETERMINISTIC")}
    var details by remember {mutableStateOf(initial!=null && (den!="1" || kind!="DETERMINISTIC"))}
    var createName by remember {mutableStateOf(false)}
    var newName by remember {mutableStateOf("")}
    val presets=CatalogPresets.packagingPresets(baseUnit)
    val n=num.toLongOrNull();val d=den.toLongOrNull()
    val valid=runCatching {CatalogPolicy.Packaging("preview","preview",baseUnit.ifBlank {"unité"},requireNotNull(n),requireNotNull(d),CatalogPolicy.ConversionKind.valueOf(kind));CatalogPolicy.label(label)}.isSuccess
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(if(initial==null)"Ajouter un conditionnement" else "Modifier le conditionnement")},text={
        Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            SearchCreateChoice("Conditionnement",(presets.map {it.label}+CatalogPresets.formats+extraFormats+listOf(label)).filter {it.isNotBlank()}.distinct().map {it to it},label,{value ->
                if(label!=value){
                    label=value
                    val preset=presets.firstOrNull {it.label==value}
                    num=preset?.numerator?.toString().orEmpty();den=preset?.denominator?.toString() ?: "1";kind=preset?.kind ?: "DETERMINISTIC"
                    if(den!="1")details=true
                }
            },!busy,{createName=true})
            OpalineField(num,{num=it},"Unités de stock *",keyboard=KeyboardType.Number,enabled=!busy,groupDigits=true)
            if(!details)TextButton(onClick={details=true}){Text("Détails de l’équivalence")}
            if(details){
                OpalineField(den,{den=it},"Pour combien de conditionnements ?",keyboard=KeyboardType.Number,enabled=!busy,groupDigits=true)
                if(!saleOnly)SearchCreateChoice("Nature de l’équivalence",CatalogPresets.conversionKinds,kind,{kind=it},!busy)
            }
            if(n!=null && d!=null && n>0 && d>0)Text("${MoneyEntry.format(d.toString())} conditionnement(s) = ${MoneyEntry.format(n.toString())} $baseUnit")
            Text("Confirmez l’équivalence réelle avant d’enregistrer. L’achat et la vente utilisent le même stock.")
            OpalineError(errorMessage)
        }
    },confirmButton={Button(enabled=!busy && valid,onClick={onCreate(CatalogPolicy.label(label),requireNotNull(n),requireNotNull(d),kind)}){Text("Enregistrer")}},
        dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text("Annuler")}})
    if(createName)OpalineDialog(onDismissRequest={createName=false},title={Text("Nouveau conditionnement")},text={OpalineField(newName,{newName=it},"Nom *")},
        confirmButton={Button(enabled=runCatching {CatalogPolicy.label(newName)}.isSuccess,onClick={
            label=CatalogPolicy.label(newName);num="";den="1";kind="DETERMINISTIC";newName="";createName=false
        }){Text("Utiliser ce nom")}},dismissButton={TextButton(onClick={createName=false}){Text("Annuler")}})
}
