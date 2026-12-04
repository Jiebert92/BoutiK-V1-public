package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Single scrolling purchase workspace; all commits still use the transactional repository. */
@Composable fun SupplyJourney(commerce: CommerceViewModel,d: SupplyJourneyState,initial: JSONObject,sector: Int,
    onClose: ()->Unit,onSaved: ()->Unit) {
    val repo=commerce.repository;val busy=commerce.state.busy;val context=LocalContext.current
    var view by remember {mutableStateOf(initial)}
    var fundingShortfall by remember(d.operation){mutableStateOf<Long?>(null)}
    var fundingOpen by remember(d.operation){mutableStateOf(false)}
    val draftPayload=d.payload()
    SideEffect {
        if(!SupplyCheckpoint.save(context,repo.actor,if(d.direct)"DIRECT" else "ORDER",draftPayload))
            d.saveStatus="Sauvegarde de sécurité impossible. Ne fermez pas l’application."
    }
    LaunchedEffect(draftPayload) {
        commerce.saveSupplyDraft(if(d.direct)"DIRECT" else "ORDER",d.operation,draftPayload) {saved ->
            d.saveStatus=if(saved)"" else "Sauvegarde impossible. Réessayez avant de quitter."
        }
    }
    val latestDraftPayload by rememberUpdatedState(draftPayload)
    DisposableEffect(d.operation) {onDispose {commerce.saveSupplyDraft(if(d.direct)"DIRECT" else "ORDER",d.operation,latestDraftPayload)}}
    fun saveAndClose() {
        commerce.saveSupplyDraft(if(d.direct)"DIRECT" else "ORDER",d.operation,d.payload()) {saved ->
            if(saved)onClose() else d.error="Sauvegarde impossible. Réessayez avant de quitter."
        }
    }
    var supplierForm by remember {mutableStateOf(false)}
    var supplierEdit by remember {mutableStateOf<JSONObject?>(null)}
    var supplierRemoval by remember {mutableStateOf(false)}
    var articleMore by remember {mutableStateOf(false)}
    var chargesExpanded by remember {mutableStateOf(true)}
    var supplierInfo by remember {mutableStateOf(false)}
    var articleInfo by remember {mutableStateOf<Int?>(null)}
    var chargeWithdrawal by remember {mutableStateOf<JSONObject?>(null)}
    var withdrawalReason by remember {mutableStateOf("")}
    var productForm by remember {mutableStateOf(false)}
    var partToConfigure by remember {mutableIntStateOf(0)}
    var forSalePackaging by remember {mutableStateOf(false)}
    var packagingForm by remember {mutableStateOf(false)}
    var variantForm by remember {mutableStateOf(false)}
    var lotForm by remember {mutableStateOf(false)}
    var lotLabel by remember {mutableStateOf(d.lotLabel)}
    var lotDate by remember {mutableStateOf(d.lotDate)}
    val kind=if(d.direct)"DIRECT" else "ORDER"
    val proofScope=rememberCoroutineScope()
    var proof by remember(d.operation) {mutableStateOf<SupplyProofInput?>(null)}
    var proofBusy by remember(d.operation) {mutableStateOf(true)}
    var proofPicking by remember(d.operation) {mutableStateOf(false)}
    LaunchedEffect(d.operation) {
        try {proof=withContext(Dispatchers.IO){SupplyCheckpoint.loadProof(context,repo.actor,kind,d.operation)}} catch(e: kotlinx.coroutines.CancellationException){throw e} catch(ignored: Exception){d.error="La pièce du brouillon est illisible. Joignez-la de nouveau si nécessaire."} finally {proofBusy=false}
    }
    fun changeProof(next: SupplyProofInput?) {
        proofBusy=true
        proofScope.launch {
            try {
                withContext(Dispatchers.IO){SupplyCheckpoint.saveProof(context,repo.actor,kind,d.operation,next)}
                proof?.bytes?.fill(0);proof=next;d.error=""
            } catch(e: kotlinx.coroutines.CancellationException){throw e} catch(ignored: Exception){next?.bytes?.fill(0);d.error="Le justificatif n’a pas pu être enregistré dans le brouillon."} finally {proofBusy=false}
        }
    }
    DisposableEffect(Unit) {onDispose {proof?.bytes?.fill(0)}}
    var chargeForm by remember {mutableStateOf(false)}
    var chargeEdit by remember {mutableStateOf<JSONObject?>(null)}
    var chargeLabel by remember {mutableStateOf("")}
    var chargeAmount by remember {mutableStateOf("")}
    var chargeBasis by remember {mutableStateOf("PURCHASE_VALUE")}
    // Modification n° 6 — OCR : lignes pré-remplies restant à vérifier
    // (ids), message de confirmation après lecture, et nom de fournisseur
    // lu mais non reconnu dans le catalogue.
    var ocrCheckIds by remember {mutableStateOf(setOf<String>())}
    var ocrNotice by remember {mutableStateOf("")}
    var ocrSupplierHint by remember {mutableStateOf<String?>(null)}
    val categories=view.catalogRows("categories").filter {it.optInt("archived")==0}
    val items=view.catalogRows("items").filter {it.optInt("archived")==0 && it.optInt("family_archived")==0}
    val suppliers=view.catalogRows("suppliers").filter {it.optInt("archived")==0}
    val supplier=suppliers.firstOrNull {it.getString("id")==d.supplier}
    val target=LocaleSettingsHolder.currencyCode
    val pendingLot=d.selectedLot==d.newLot
    val storedLot=view.catalogRows("lots").firstOrNull {it.getString("id")==d.selectedLot}
    LaunchedEffect(d.operation,pendingLot) {
        if(pendingLot && d.lotReference.isBlank()) {
            val lotId=d.newLot
            commerce.execute({repo.reserveDraftLot(lotId);Unit}) {result ->
                if(result.commandSucceeded)commerce.read(CommerceQuery.LotReference(lotId),{d.lotReference=it},{d.error=journeyError(it)})
                else d.error="Impossible de réserver le numéro du lot."
            }
        }
    }
    val lot=if(pendingLot)json("id" to d.newLot,"reference" to d.lotReference,"label" to d.lotLabel,"ordered_at" to d.lotDate) else storedLot
    val storedCharges=view.catalogRows("lotCharges").filter {it.getString("lot")==d.selectedLot}
    val charges=if(pendingLot)d.lotCharges.map {json("id" to it.id,"label" to it.label,"amount" to it.amount,"basis" to it.basis,"revision" to -1)} else storedCharges
    var paymentQuote by remember {mutableStateOf<FxQuote?>(null)}
    fun refresh(after: ()->Unit={}) {
        commerce.read(CommerceQuery.Catalog,{view=it;commerce.workspace.catalog.view=it;after()},{d.error=catalogError(it)})
    }
    fun run(work: ()->Unit,after: ()->Unit={}) {
        if(busy)return
        commerce.execute(work) {result ->
            if(result.commandSucceeded) {d.error="";refresh(after)}
            else d.error=catalogError(result.commandError ?: IllegalStateException("Enregistrement impossible"))
        }
    }
    fun item(line: SupplyJourneyLine)=items.firstOrNull {it.getString("product")==line.product}
    fun packs(line: SupplyJourneyLine)=view.catalogRows("packaging").filter {it.getString("product")==line.product && it.optInt("archived")==0}
    fun conversion(line: SupplyJourneyLine): CatalogPolicy.Conversion {
        val product=item(line) ?: error("PRODUCT_UNKNOWN_OR_FORBIDDEN")
        return CatalogPolicy.convert(line.product,product.getString("base_unit"),line.parts.map {part ->
            val pack=packs(line).firstOrNull {it.getString("id")==part.packaging} ?: error("PACKAGING_UNKNOWN_OR_ARCHIVED")
            CatalogPolicy.NativePart(part.quantity,pack.getString("label"),CatalogPolicy.Packaging(pack.getString("id"),line.product,product.getString("base_unit"),pack.getLong("numerator"),pack.getLong("denominator"),CatalogPolicy.ConversionKind.valueOf(pack.getString("kind"))))
        })
    }
    fun partPack(line: SupplyJourneyLine,part: PurchasePartDraft)=packs(line).first {it.getString("id")==part.packaging}
    fun groupReceipt(line: SupplyJourneyLine,part: PurchasePartDraft): ReceiptInput {
        val pack=partPack(line,part)
        val ordered=packQuantity(part.quantity,pack,line.product)
        if(!line.discrepancy)return ReceiptInput(ordered,ordered,0,0)
        fun optional(text: String): Long = if(text.trim().replace(',','.').toBigDecimalOrNull()?.signum()==0)0L else packQuantity(text,pack,line.product)
        val received=optional(part.receivedGroup.ifBlank {part.quantity})
        val refused=optional(part.refusedGroup);val pending=optional(part.pendingGroup)
        val accepted=Math.subtractExact(received,Math.addExact(refused,pending))
        checkRule(received<=ordered && accepted>=0,"RECEIPT_PARTITION_INVALID")
        checkRule((received==ordered && refused==0L && pending==0L) || line.reason.isNotBlank(),"RECEIPT_REASON_REQUIRED")
        return ReceiptInput(received,accepted,refused,pending)
    }
    fun validateLine(line: SupplyJourneyLine) {
        conversion(line).stockQuantityMilli()
        line.parts.forEach {part ->
            packQuantity(part.quantity,partPack(line,part),line.product)
            if(d.priceMode=="DETAILED")FxPolicy.amount(part.groupPrice.ifBlank {if(line.parts.size==1)line.amount else ""})
            if(part.groupFee.isNotBlank()) {parseMoney(part.groupFee);CatalogPolicy.label(part.groupFeeType)}
            if(d.direct)groupReceipt(line,part)
        }
        if(line.expiry.isNotBlank())LocalDate.parse(line.expiry)
        line.fees.forEach {CatalogPolicy.label(it.type);parseMoney(it.amount)}
    }
    fun globalWeights(): List<Long> {
        if(d.globalBasis=="QUANTITY") {
            checkRule(d.lines.map {item(it)?.catalogText("base_unit")}.distinct().size==1,"COST_WEIGHT_DIMENSION_MISMATCH")
            return d.lines.flatMap {line ->line.parts.map {part ->
                packQuantity(part.quantity,packs(line).first {it.getString("id")==part.packaging},line.product)
            }}
        }
        return d.lines.flatMap {line ->line.parts.map {part ->
            if(d.globalBasis=="CUSTOM")part.allocationWeight.toLong().also {require(it in 1..1_000_000)}
            else FxPolicy.amount(part.allocationMetric).movePointRight(6).longValueExact().also {require(it in 1..1_000_000_000_000L)}
        }}
    }
    fun globalPreview(): Map<String,Long> {
        if(d.priceMode!="GLOBAL")return emptyMap()
        val q=d.quote ?: return emptyMap()
        val weights=globalWeights()
        var index=0
        return CostEngine.allocate(FxPolicy.toShop(d.globalAmount,q),CostEngine.AllocationBasis.valueOf(d.globalBasis),
            d.lines.flatMap {line ->line.parts.mapIndexed {i,_ ->
                CostEngine.AllocationTarget(supplyGroupId(line.id,i),"allocation",CostEngine.Exact(weights[index++],1))
            }}).shares
    }
    fun validateAll() {
        checkRule(lot!=null,"LOT_REQUIRED");checkRule(supplier!=null,"SUPPLIER_UNKNOWN_OR_ARCHIVED")
        checkRule(d.lines.isNotEmpty(),"ORDER_LINES_INVALID");d.lines.forEach {validateLine(it)}
        val day=LocalDate.parse(d.date);checkRule(!day.isAfter(LocalDate.now()),"RECEIPT_DATE_FUTURE")
        if(!d.direct && d.expected.isNotBlank())LocalDate.parse(d.expected)
        val q=d.quote ?: error("FX_RATE_REQUIRED");q.checked()
        checkRule(q.source==d.currency && q.target==target,"FX_RATE_REQUIRED")
        val paid=parseMoney(d.paidShop)
        if(paid>0) {
            val p=paymentQuote ?: error("FX_RATE_REQUIRED");p.checked()
            checkRule(p.source==d.paymentCurrency && p.target==target,"FX_RATE_REQUIRED");FxPolicy.amount(d.paid)
        }
        val total=if(d.priceMode=="GLOBAL")FxPolicy.toShop(d.globalAmount,q).also {globalWeights()} else
            d.lines.fold(0L){sum,line ->
                line.parts.fold(sum){subtotal,part ->
                    Math.addExact(subtotal,FxPolicy.toShop(part.groupPrice.ifBlank {line.amount},q))
                }
            }
        SupplierPaymentSplit.of(total,paid)
    }
    LaunchedEffect(d.supplier,d.currency,target) {
        if(d.currency.isNotBlank())d.quote=FxRates.preferred(context,repo.actor.store,d.currency,target)
        if(d.paymentCurrency.isBlank())d.paymentCurrency=d.currency
    }
    LaunchedEffect(d.paymentCurrency,target) {
        paymentQuote=FxRates.preferred(context,repo.actor.store,d.paymentCurrency,target)
        if(d.paidShop.isBlank())paymentQuote?.let {q ->runCatching {FxPolicy.toShop(d.paid,q)}.getOrNull()?.let {d.paidShop=it.toString()}}
    }
    var activeStep by remember(d.operation) {mutableIntStateOf(d.page.coerceIn(0,2))}
    /**
     * Modification n° 6 — application d'une facture lue par OCR au
     * BROUILLON uniquement : aucune écriture en base ici. Le fournisseur
     * est rapproché par nom normalisé (sinon simple indice) ; chaque
     * ligne lue devient une [SupplyJourneyLine] (article rapproché du
     * catalogue quand c'est possible, sinon saisie libre à compléter ;
     * conditionnement « unité » par défaut quand l'article est reconnu).
     * Les lignes douteuses restent marquées « À vérifier » jusque dans
     * la liste des articles. La facture lue devient le justificatif du
     * brouillon, sauf si l'utilisateur en a déjà joint un. Le fichier
     * source (cache) est effacé ensuite. L'utilisateur est conduit à
     * l'étape Articles pour vérifier et corriger avant tout enregistrement.
     */
    fun applyOcrDraft(result: OcrDraftResult) {
        val wanted=result.supplierName?.let {normalizeOcrName(it)}.orEmpty()
        val matchedSupplier=if(wanted.isBlank()) null else suppliers.firstOrNull {supplier ->
            val candidate=normalizeOcrName(supplier.getString("name"))
            candidate.isNotBlank() && (candidate==wanted || candidate.contains(wanted) || wanted.contains(candidate))
        }
        if(matchedSupplier!=null) {
            d.supplier=matchedSupplier.getString("id")
            d.currency=matchedSupplier.catalogText("currency")
            d.quote=null
            ocrSupplierHint=null
        } else ocrSupplierHint=result.supplierName
        if(d.lines.size==1 && d.lines[0].product.isBlank() &&
            d.lines[0].parts.all {it.quantity.isBlank() && it.groupPrice.isBlank()}) d.lines.removeAt(0)
        val checkIds=mutableSetOf<String>()
        for(draft in result.lines) {
            val line=SupplyJourneyLine()
            line.product=draft.matchedProductId.orEmpty()
            val part=line.parts[0]
            part.quantity=draft.quantity
            if(draft.matchedProductId!=null) part.packaging="unit:${draft.matchedProductId}"
            val unit=OcrInvoiceParser.parseAmountFr(draft.unitPrice)
            val total=OcrInvoiceParser.parseAmountFr(draft.lineTotal)
            val qty=OcrInvoiceParser.parseAmountFr(draft.quantity)
            part.groupPrice=when {
                unit!=null -> draft.unitPrice
                total!=null && (qty==null || qty.compareTo(java.math.BigDecimal.ONE)==0) -> draft.lineTotal
                else -> ""
            }
            line.amount=part.groupPrice
            if(draft.confidence==OcrFieldConfidence.TO_VERIFY || draft.matchedProductId==null) checkIds.add(line.id)
            d.lines.add(line)
        }
        ocrCheckIds=ocrCheckIds+checkIds
        val source=result.sourceFile
        if(proof==null && source!=null) {
            runCatching {
                val bytes=source.readBytes()
                changeProof(SupplyProofInput(newId(),d.invoice.trim().ifBlank {"Facture importée (OCR)"},"image/jpeg",bytes))
            }
        }
        source?.delete()
        val recognised=result.lines.count {it.confidence==OcrFieldConfidence.RECOGNIZED}
        ocrNotice=buildString {
            append("Facture lue : ${result.lines.size} ligne(s) ajoutée(s) au brouillon")
            if(recognised<result.lines.size) append(" — ${result.lines.size-recognised} à vérifier ci-dessous")
            append(". ")
            if(matchedSupplier!=null) append("Fournisseur : ${matchedSupplier.getString("name")}. ")
            else if(result.supplierName!=null) append("Fournisseur lu « ${result.supplierName} » non reconnu : choisissez-le à l’étape « Lot + fournisseur ». ")
            append("Vérifiez chaque ligne avant d’enregistrer.")
        }
        d.error=""
        if(result.lines.isNotEmpty()) {activeStep=1;d.page=1}
    }
    val canSave=runCatching {validateAll()}.isSuccess && !d.lineEditor && !proofBusy && !proofPicking
    val inlineArticle=tabletWorkbenchMode()>0 && activeStep==1
    val articleFields: @Composable ()->Unit = {
                    val line=d.lines[d.editing.coerceIn(d.lines.indices)]
                    Text("Article et variantes",style=MaterialTheme.typography.titleMedium)
                    item(line)?.let {selected ->
                        val variants=items.filter {it.catalogText("family")==selected.catalogText("family") && it.catalogText("product")!=selected.catalogText("product")}
                        if(variants.isNotEmpty())Text("Combinaisons commercialisées",style=MaterialTheme.typography.labelLarge)
                        variants.take(5).forEach {variant ->
                            JourneyCompactRow(catalogItemName(variant)) {
                                TextButton(enabled=!busy,onClick={val sku=variant.getString("product");line.product=sku;line.parts.forEach {it.packaging=""};line.parts[0].packaging="unit:$sku"}){Text("Utiliser")}
                            }
                        }
                    }
                    SearchCreateChoice("Produit ou variante *",items.map {it.getString("product") to catalogItemName(it)},line.product,{id ->
                        line.product=id;line.parts.forEach {it.packaging=""};if(line.parts.size==1)line.parts[0].packaging="unit:$id"
                    },!busy,if("catalog.write" in repo.actor.permissions)({productForm=true}) else null)
                    if("catalog.write" in repo.actor.permissions) {
                        if(item(line)!=null)OutlinedButton(enabled=!busy,onClick={variantForm=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_2cfda753bed2))}
                    }
                    HorizontalDivider();Text("J’achète en",style=MaterialTheme.typography.titleSmall)
                    line.parts.forEachIndexed {index,part ->
                        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            Column(Modifier.weight(1f)) {
                                OpalineField(part.quantity,{part.quantity=it},"Quantité *",keyboard=KeyboardType.Decimal,groupDigits=true)
                                SearchCreateChoice("Conditionnement *",packs(line).map {it.getString("id") to it.getString("label")},part.packaging,{part.packaging=it},!busy,if("catalog.write" in repo.actor.permissions)({partToConfigure=index;forSalePackaging=false;packagingForm=true}) else null)
                            }
                            if(line.parts.size>1)JourneyActions(enabled=!busy,onRemove={line.parts.removeAt(index)})
                        }
                        if(line.parts.size>1)TextButton(onClick={line.parts.removeAt(index)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_e032ff50d13c))}
                    }
                    if(line.parts.size<20)TextButton(onClick={line.parts.add(PurchasePartDraft())}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3f7a9e1fe253))}
                    runCatching {conversion(line)}.getOrNull()?.let {Text("Stock équivalent : ${qtyText(it.baseQuantityMilli)} ${item(line)?.catalogText("base_unit")}")}
                    if(item(line)!=null) {
                        HorizontalDivider()
                        Text("Je vends en",style=MaterialTheme.typography.titleSmall)
                        Text("L’unité de stock reste disponible en caisse.")
                        val sku=line.product
                        val refs=view.catalogRows("referenceChoices")
                        packs(line).filter {it.catalogText("kind")=="DETERMINISTIC" && it.catalogText("id")!="unit:$sku" && it.optInt("archived")==0}.forEach {pack ->
                            val id=pack.getString("id")
                            key(id) {SaleFormatCard(pack,refs,busy,"catalog.write" in repo.actor.permissions,
                                onToggle={active ->run({repo.setSalePackaging(newId(),id,active);Unit})},
                                onTariff={amount ->run({repo.setSalePackageTariff(newId(),id,sku,amount);Unit})})}
                        }
                        if("catalog.write" in repo.actor.permissions)OutlinedButton(enabled=!busy,onClick={forSalePackaging=true;packagingForm=true},modifier=Modifier.fillMaxWidth()){Text("+ Ajouter un conditionnement de vente")}
                    }
                    HorizontalDivider()
                    TextButton(onClick={articleMore=!articleMore}){Text(if(articleMore)"Réduire les informations complémentaires" else "Informations complémentaires")}
                    if(articleMore)OpalineDateField(line.expiry,{line.expiry=it},"Péremption · facultative")
                    Button(enabled=!busy && runCatching {conversion(line).stockQuantityMilli(); if(line.expiry.isNotBlank())LocalDate.parse(line.expiry)}.isSuccess,onClick={try {conversion(line).stockQuantityMilli();d.lineEditor=false;d.error=""}catch(e: Exception){d.error=journeyError(e)}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_1d9259b5a5ef))}
    }
    if(fundingOpen)StoreFundingDialog(commerce,{fundingOpen=false})
    fundingShortfall?.let {available ->
        fun setPayment(value:Long) {
            val original=if(value==0L)"0" else runCatching {FxPolicy.fromShop(value,checkNotNull(paymentQuote))}.getOrNull()
            if(original==null){d.error="Ajustez le montant dans la monnaie réellement payée.";fundingShortfall=null;return}
            d.paid=original;d.paidShop=value.toString();d.error="";fundingShortfall=null
        }
        OpalineDialog(onDismissRequest={fundingShortfall=null},title={Text("Ajuster le paiement")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Disponible pour le moyen choisi : ${moneyText(available)}",style=MaterialTheme.typography.titleMedium)
                Text("Le montant demandé dépasse ce solde. Vous pouvez ajuster le paiement ou enregistrer sans paiement. Le reste dû est porté au compte fournisseur.")
                if("credit.approve" in repo.actor.permissions)TextButton(onClick={fundingShortfall=null;fundingOpen=true}){Text("Ouvrir la trésorerie pour faire un apport")}
                TextButton(onClick={setPayment(0L)}){Text("Tout prendre à crédit")}
            }
        },confirmButton={
            if(available>0L)Button(onClick={setPayment(minOf(available,parseMoney(d.paidShop)))}){Text("Utiliser le disponible")}
        },dismissButton={TextButton(onClick={fundingShortfall=null}){Text("Modifier le montant")}})
    }
    PurchaseWorkspaceFrame(if(d.direct)"Enregistrer un achat direct" else "Créer une commande",busy,if(activeStep==0)lot!=null && supplier!=null else if(activeStep==1)d.lines.isNotEmpty() && d.lines.all {runCatching {conversion(it).stockQuantityMilli()}.isSuccess} else canSave,d.error,::saveAndClose,onSave={
        if(activeStep<2) {
            activeStep++;d.page=activeStep
        } else
        try {
            validateAll();d.error=""
            val quote=d.quote!!;val payQuote=if(parseMoney(d.paidShop)==0L)FxQuote(target,target,"1",d.date,"IDENTITY") else checkNotNull(paymentQuote)
            val global=d.globalAmount.takeIf {d.priceMode=="GLOBAL"}
            val weights=if(global!=null)globalWeights() else emptyList()
            val shares=global?.let {originalShares(it,weights)}
            var groupIndex=0
            val allocation=linkedMapOf<String,Long>()
            val lines=d.lines.flatMap {line ->
                line.parts.mapIndexed {index,part ->
                    val id=supplyGroupId(line.id,index)
                    val price=if(shares!=null) {
                        val position=groupIndex++;allocation[id]=weights[position];shares[position]
                    } else part.groupPrice.ifBlank {line.amount}
                    val fees=if(part.groupFee.isBlank())emptyList() else listOf(part.groupFeeType to parseMoney(part.groupFee))
                    val legacy=if(index==0)line.fees.map {it.type to parseMoney(it.amount)} else emptyList()
                    SupplyJourneyInput(id,d.selectedLot,line.product,listOf(PurchaseNativeInput(part.quantity,part.packaging)),price,line.expiry.ifBlank {null},if(d.direct)groupReceipt(line,part) else null,line.reason,fees+legacy)
                }
            }
            val operation=d.operation;val order=d.order;val direct=d.direct;val supplierId=d.supplier;val invoice=d.invoice
            val date=d.date;val expected=d.expected.ifBlank {null};val paid=if(parseMoney(d.paidShop)==0L)"0" else d.paid;val method=d.method
            val reason=d.note.ifBlank {"Approvisionnement"};val paidShop=parseMoney(d.paidShop)
            val newLot=if(pendingLot)SupplyNewLotInput(d.newLot,d.lotLabel,d.lotDate,d.lotCharges.toList()) else null
            val basis=d.globalBasis;val source=d.fundingSource
            val attachment=proof?.let {it.copy(name=invoice.trim().ifBlank {it.name},bytes=it.bytes.copyOf())}
            commerce.execute({
                try {
                    repo.saveSupplyJourney(operation,order,direct,supplierId,invoice,lines,quote,date,expected,paid,method,reason,payQuote,paidShop,newLot,attachment,global,allocation,basis,source)
                    runCatching {SupplyCheckpoint.clearProof(context,repo.actor,kind)}
                    Unit
                } finally {attachment?.bytes?.fill(0)}
            }) {result ->
                if(result.commandSucceeded){proof?.bytes?.fill(0);proof=null;onSaved()}
                else if(result.commandError?.message=="CAPITAL_INSUFFICIENT") {
                    commerce.read(CommerceQuery.Funding,{funds ->
                        fundingShortfall=funds.getJSONObject("balances").optLong(method).coerceAtLeast(0L)
                    },{d.error=fundingError(it)})
                } else d.error=catalogError(result.commandError ?: IllegalStateException("Enregistrement impossible"))
            }
        }catch(e: Exception){d.error=journeyError(e)}
    },actionLabel=when(activeStep){0 -> "Continuer : articles";1 -> "Continuer : paiement";else -> if(d.direct)"Enregistrer l’achat" else "Enregistrer la commande"},navigation={
        JourneySteps(listOf("Lot + fournisseur","Article + variantes + conditionnements","Prix + justificatif"),activeStep){activeStep=it;d.page=it}
    }) {
        if(inlineArticle && d.lineEditor && d.lines.isNotEmpty()) {
            OpalineCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("Article ${d.editing+1} · ${d.lines.size} dans le brouillon",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    TextButton(enabled=!busy,onClick={d.lineEditor=false}){Text("Retour aux articles")}
                }
                articleFields()
            }
        } else if(activeStep==0) {
        // Modification n° 6 — entrée OCR : photo ou import de la facture,
        // lecture puis pré-remplissage du brouillon (voir applyOcrDraft).
        PurchaseSection("OCR", "Importer une facture") {
            OcrInvoiceImportSection(busy,suppliers,items,::applyOcrDraft)
        }
        PurchaseSection("1", "Lot d’approvisionnement") {
            SearchCreateChoice("Lot d’approvisionnement *",view.catalogRows("lots").map {it.getString("id") to "${it.catalogText("reference")} · ${it.catalogText("label")}"},d.selectedLot,{d.selectedLot=it},!busy,{lotForm=true})
            lot?.let {active ->
                val number=active.catalogText("reference")
                val label=active.catalogText("label")
                val date=DateEntry.displayText(active.catalogText("ordered_at").take(10))
                JourneyCompactRow(label.ifBlank {number.ifBlank {"Lot existant"}},listOf(if(label.isBlank())"" else number,date).filter {it.isNotBlank()}.joinToString(" · "),R.drawable.ic_backup) {
                    JourneyActions(enabled=!busy,onEdit=if(pendingLot)({lotLabel=d.lotLabel;lotDate=d.lotDate;lotForm=true}) else null,
                        onRemove={d.selectedLot="";if(pendingLot){d.lotLabel="";d.lotCharges.clear()}},removeLabel="Retirer du brouillon")
                }
            }
        }
        PurchaseSection("2", "Fournisseur") {
            SearchCreateChoice("Fournisseur *",suppliers.map {it.getString("id") to it.getString("name")},d.supplier,{id ->d.supplier=id;d.currency=suppliers.firstOrNull {it.getString("id")==id}?.catalogText("currency").orEmpty();d.quote=null},!busy,{supplierEdit=null;supplierForm=true})
            // Modification n° 6 — fournisseur lu par OCR mais non reconnu :
            // simple indice, l'utilisateur choisit dans la liste.
            ocrSupplierHint?.let {hint ->
                Text("Fournisseur lu par OCR : « $hint » — non reconnu, choisissez-le ci-dessus.",
                    fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            supplier?.let {active ->OpalineCard(Modifier.fillMaxWidth()) {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(active.getString("name"),style=MaterialTheme.typography.titleSmall)
                        Text(listOf(active.catalogText("phone"),active.catalogText("currency")).filter {it.isNotBlank()}.joinToString(" · "))
                    }
                    JourneyInfo {supplierInfo=true}
                    JourneyActions(enabled=!busy,onEdit={supplierEdit=active;supplierForm=true},onRemove=if(repo.actor.role=="OWNER")({supplierRemoval=true}) else null,removeLabel="Supprimer")
                }
            }}
        }
        if(lot!=null)OpalineCard(Modifier.fillMaxWidth()) {
                Row {Text("Charges communes",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                    TextButton(onClick={chargesExpanded=!chargesExpanded}){Text(if(chargesExpanded)"Réduire" else "Afficher")}}
                if(chargesExpanded) {

                val lotReceived=view.catalogRows("supplies").any {it.catalogText("lot")==d.selectedLot && it.optLong("received")>0}
                if(lotReceived)OpalineHelp(text="Les frais déjà publiés sont conservés. Ajoutez un frais tardif comme ajustement distinct.")
                charges.forEach {c ->
                    val basis=when(c.getString("basis")){"PURCHASE_VALUE" -> "Valeur d’achat";"QUANTITY" -> "Quantité";else -> "Parts égales"}
                    JourneyCompactRow("${c.getString("label")} · ${moneyText(c.getLong("amount"))}",basis) {
                        val canManage="cost.write" in repo.actor.permissions
                        JourneyActions(enabled=!busy,
                            onEdit=if(!lotReceived && canManage)({chargeEdit=c;chargeLabel=c.getString("label");chargeAmount=c.getLong("amount").toString();chargeBasis=c.getString("basis");chargeForm=true}) else null,
                            onRemove=if(canManage)({
                                if(pendingLot)d.lotCharges.removeAll {it.id==c.getString("id")}
                                else {chargeWithdrawal=c;withdrawalReason=""}
                            }) else null)
                    }
                }
                if("cost.write" in repo.actor.permissions)OutlinedButton(onClick={chargeEdit=null;chargeLabel="";chargeAmount="";chargeBasis="PURCHASE_VALUE";chargeForm=true},modifier=Modifier.fillMaxWidth()){Text(if(lotReceived)"+ Ajouter un frais tardif" else "+ Ajouter une charge commune")}
                }
                HorizontalDivider()
                Text("Total · ${moneyText(charges.fold(0L){sum,c ->Math.addExact(sum,c.getLong("amount"))})}",style=MaterialTheme.typography.titleMedium)
        }
        }
        if(activeStep==1) {
        // Modification n° 6 — confirmation après lecture OCR.
        if(ocrNotice.isNotBlank()) Text(ocrNotice,fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
        PurchaseSection("3", "Articles") {
            OpalineCard(Modifier.fillMaxWidth()) {
                Text(supplier?.getString("name") ?: "Articles du fournisseur",style=MaterialTheme.typography.titleMedium)
                d.lines.forEachIndexed {index,line ->
                    if(index>0)HorizontalDivider()
                    Row {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                                val selected=item(line)
                                val slug=CategoryThumbs.resolve(categories,selected?.catalogText("category"))
                                val image=ProductThumbs.resId(slug) ?: R.drawable.ic_store
                                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(image),null,Modifier.size(28.dp))
                                Text(selected?.let(::catalogItemName) ?: "Article à compléter",style=MaterialTheme.typography.labelLarge)
                            }
                            val summary=line.parts.filter {it.quantity.isNotBlank()}.joinToString(" + ") {part ->
                                "${part.quantity} ${packs(line).firstOrNull {it.getString("id")==part.packaging}?.catalogText("label").orEmpty()}"
                            }
                            if(summary.isNotBlank())Text(summary,style=MaterialTheme.typography.bodySmall)
                            // Modification n° 6 — ligne pré-remplie par OCR, à vérifier.
                            if(line.id in ocrCheckIds) Text("À vérifier — valeurs lues par OCR",fontSize=11.sp,color=MaterialTheme.colorScheme.error)
                        }
                        if(line.product.isBlank())TextButton(enabled=!busy,onClick={d.editing=index;d.lineEditor=true;ocrCheckIds=ocrCheckIds-line.id;ocrNotice=""}){Text("Compléter")}
                        else {
                            JourneyInfo {articleInfo=index}
                            JourneyActions(enabled=!busy,onEdit={d.editing=index;d.lineEditor=true;ocrCheckIds=ocrCheckIds-line.id;ocrNotice=""},onRemove={d.lines.removeAt(index);if(d.lines.isEmpty())d.lines.add(SupplyJourneyLine())})
                        }
                    }
                }
            }
            OutlinedButton(enabled=!busy && d.lines.size<50 && lot!=null && supplier!=null,onClick={val empty=d.lines.indexOfFirst {it.product.isBlank()};if(empty<0)d.lines.add(SupplyJourneyLine());d.editing=if(empty>=0)empty else d.lines.lastIndex;d.lineEditor=true},modifier=Modifier.fillMaxWidth()){Text("+ Ajouter un article / une variante")}
        }
        }
        if(activeStep==2) {
        PurchaseSection("4", "Dates et justificatif") {
            Text("Commande",style=MaterialTheme.typography.titleSmall)
            OpalineDateField(d.date,{d.date=it},if(d.direct)"Date de réception *" else "Date de commande *")
            OpalineField(d.invoice,{d.invoice=it},"Nom ou référence du justificatif · facultatif")
            Text("Justificatif",style=MaterialTheme.typography.titleSmall)
            SupplyProofPicker(busy || proofBusy,proof,d.invoice,::changeProof,{d.error=it},{proofPicking=it})
            HorizontalDivider();Text("Livraison",style=MaterialTheme.typography.titleSmall)
            if(!d.direct)OpalineDateField(d.expected,{d.expected=it},"Livraison attendue · facultative")
            else d.lines.forEach {line ->
                Text(item(line)?.let(::catalogItemName).orEmpty())
                Row {Text("Réception conforme",Modifier.weight(1f));Switch(!line.discrepancy,{ok ->line.discrepancy=!ok})}
                if(line.discrepancy) {
                    line.parts.forEach {part ->
                        val label=runCatching {partPack(line,part).getString("label")}.getOrDefault("Conditionnement")
                        Text("$label · prévu ${part.quantity}",style=MaterialTheme.typography.labelLarge)
                        OpalineField(part.receivedGroup,{part.receivedGroup=it},"Reçu · vide = tout le groupe")
                        OpalineField(part.refusedGroup,{part.refusedGroup=it},"Refusé")
                        OpalineField(part.pendingGroup,{part.pendingGroup=it},"À décider")
                    }
                    OpalineField(line.reason,{line.reason=it},"Constat d’écart *")
                }
            }
        }
        PurchaseSection("5", "Paiement") {
            run {
                AccessChoice("Prix d’achat",listOf("DETAILED" to "Détaillé par groupe","GLOBAL" to "Global pour la commande"),d.priceMode,{d.priceMode=it})
                if(d.priceMode=="GLOBAL") {
                    OpalineField(d.globalAmount,{d.globalAmount=it},"Total fournisseur · ${d.currency}",keyboard=KeyboardType.Decimal,groupDigits=true)
                    AccessChoice("Ventiler le prix global",listOf("CUSTOM" to "Coefficients manuels","QUANTITY" to "Quantités de même unité","WEIGHT" to "Poids total (kg)","VOLUME" to "Volume total (L)","PURCHASE_VALUE" to "Valeurs de référence"),d.globalBasis,{d.globalBasis=it})
                    OpalineHelp(text=if(d.globalBasis=="QUANTITY")"Toutes les lignes doivent utiliser la même unité de stock." else if(d.globalBasis=="CUSTOM")"Laissez 1 partout pour des parts égales, ou saisissez les poids de chaque groupe." else "Saisissez la mesure totale de chaque groupe, dans la même unité. La valeur de référence n’est pas le prix réparti.")
                }
            }
            val preview=runCatching {globalPreview()}.getOrDefault(emptyMap())
            d.lines.filter {it.product.isNotBlank()}.forEach {line ->
                OpalineCard(Modifier.fillMaxWidth()) {
                    Text(item(line)?.let(::catalogItemName) ?: "Article",style=MaterialTheme.typography.titleMedium)
                    HorizontalDivider();Text("Prix et frais spécifiques",style=MaterialTheme.typography.titleSmall)
                    line.parts.forEachIndexed {index,part ->
                        HorizontalDivider()
                        val label=packs(line).firstOrNull {it.getString("id")==part.packaging}?.catalogText("label").orEmpty()
                        Text("Groupe ${index+1} · ${part.quantity} $label")
                        preview[supplyGroupId(line.id,index)]?.let {Text("Part du prix : ${moneyText(it)}")}
                        if(d.priceMode=="DETAILED")OpalineField(part.groupPrice,{part.groupPrice=it},"Prix d’achat du groupe · ${d.currency}",keyboard=KeyboardType.Decimal,groupDigits=true)
                        else if(d.globalBasis=="CUSTOM")OpalineField(part.allocationWeight,{part.allocationWeight=it},"Coefficient de ventilation",keyboard=KeyboardType.Number,groupDigits=true)
                        else if(d.globalBasis!="QUANTITY")OpalineField(part.allocationMetric,{part.allocationMetric=it},when(d.globalBasis){
                            "WEIGHT" -> "Poids total du groupe (kg)";"VOLUME" -> "Volume total du groupe (L)";else -> "Valeur de référence · ${d.currency}"
                        },keyboard=KeyboardType.Decimal,groupDigits=true)
                        if("cost.write" in repo.actor.permissions) {
                            var feeOpen by remember(line.id,index) {mutableStateOf(false)}
                            OutlinedButton(enabled=!busy,onClick={feeOpen=true}){Text(if(part.groupFee.isBlank())"+ Frais du groupe" else "${part.groupFeeType} · ${moneyText(part.groupFee.toLongOrNull() ?: 0L)}")}
                            if(feeOpen)ChargeEditor("Frais de cette variante et de ce format",busy,CatalogPresets.directChargeTypes,part.groupFeeType,part.groupFee,
                                onClose={feeOpen=false},onRemove=if(part.groupFee.isNotBlank())({part.groupFee="";part.groupFeeType="";feeOpen=false}) else null) {label,amount ->
                                part.groupFeeType=label;part.groupFee=amount.toString();feeOpen=false
                            }
                        }
                    }
                    if(d.direct && "cost.write" in repo.actor.permissions) {
                        var lineFeeOpen by remember(line.id) {mutableStateOf(false)}
                        var feeIndex by remember(line.id) {mutableIntStateOf(-1)}
                        line.fees.forEachIndexed {index,fee ->
                            OutlinedButton(enabled=!busy,onClick={feeIndex=index;lineFeeOpen=true}) {Text("${fee.type} · ${fee.amount}")}
                        }
                        TextButton(enabled=!busy,onClick={feeIndex=-1;lineFeeOpen=true}){Text("+ Frais spécifique à l’article")}
                        if(lineFeeOpen) {
                            val fee=line.fees.getOrNull(feeIndex)
                            ChargeEditor("Frais spécifique à l’article",busy,CatalogPresets.directChargeTypes,fee?.type.orEmpty(),fee?.amount.orEmpty(),
                                onClose={lineFeeOpen=false},onRemove=if(fee!=null)({line.fees.removeAt(feeIndex);lineFeeOpen=false}) else null) {label,amount ->
                                val targetFee=fee ?: PurchaseFeeDraft().also {line.fees.add(it)}
                                targetFee.type=label;targetFee.amount=amount.toString();lineFeeOpen=false
                            }
                        }
                    }
                }
            }

            val acquisition=runCatching {if(d.priceMode=="GLOBAL")FxPolicy.toShop(d.globalAmount,d.quote!!) else d.lines.sumOf {line ->line.parts.sumOf {part ->FxPolicy.toShop(part.groupPrice.ifBlank {line.amount},d.quote!!)}}}.getOrNull()
            val common=charges.sumOf {it.getLong("amount")}
            if(acquisition!=null)OpalineCard(Modifier.fillMaxWidth()) {
                Row {Text("Achat",Modifier.weight(1f));Text(moneyText(acquisition))}
                if(common>0)Row {Text("Charges communes",Modifier.weight(1f));Text(moneyText(common))}
                HorizontalDivider();Row {Text("Coût d’acquisition",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall);Text(moneyText(Math.addExact(acquisition,common)),style=MaterialTheme.typography.titleSmall)}
            }
            d.quote?.let {q ->Text("Acquisition : 1 ${q.source} = ${q.rate} ${q.target} · ${q.provider} · ${q.date}",style=MaterialTheme.typography.bodySmall)}
            AccessChoice("Monnaie réellement payée *",CountryPresets.currencies.map {it.code to "${it.code} · ${it.label}"},d.paymentCurrency,{d.paymentCurrency=it;d.paidShop=""})
            val pq=paymentQuote
            if(pq==null)Text("Taux indisponible : configurez un taux dans les paramètres.",color=MaterialTheme.colorScheme.error)
            else {
                Text("1 ${pq.source} = ${pq.rate} ${pq.target} · ${pq.provider} · ${pq.date}")
                OpalineField(d.paid,{value ->d.paid=value;runCatching {FxPolicy.toShop(value,pq)}.getOrNull()?.let {d.paidShop=it.toString()} ?: kotlin.run {d.paidShop=""}},"Montant payé * · ${pq.source}",keyboard=KeyboardType.Decimal,groupDigits=true)
                OpalineField(d.paidShop,{value ->d.paidShop=value;runCatching {FxPolicy.fromShop(parseMoney(value),pq)}.getOrNull()?.let {d.paid=it} ?: kotlin.run {d.paid=""}},"Montant final retenu * · $target",keyboard=KeyboardType.Number,groupDigits=true)
            }
            AccessChoice("Moyen de paiement *",listOf("CASH" to "Espèces","MOBILE_MONEY" to "Mobile Money","BANK" to "Virement","CARD" to "Carte"),d.method,{d.method=it})
            val paidPreview=runCatching {parseMoney(d.paidShop)}.getOrNull()
            if(paidPreview!=null && paidPreview>0)FundingSourceChoice(d.fundingSource,{d.fundingSource=it},busy)
            if(paidPreview!=null)runCatching {
                val quote=checkNotNull(d.quote)
                val bill=if(d.priceMode=="GLOBAL")FxPolicy.toShop(d.globalAmount,quote) else d.lines.sumOf {line ->line.parts.sumOf {part ->FxPolicy.toShop(part.groupPrice.ifBlank {line.amount},quote)}}
                SupplierPaymentSplit.of(bill,paidPreview)
            }.getOrNull()?.let {split ->
                Text("Imputé à cet achat : ${moneyText(split.applied)}")
                Text("Reste à payer sur cet achat : ${moneyText(split.due)}")
                if(split.advance>0)Text("Excédent au compte fournisseur : ${moneyText(split.advance)}")
            }
            TextButton(enabled=!busy,onClick={d.paid="0";d.paidShop="0";d.error=""}){Text("Mettre le paiement à zéro")}
            OpalineField(d.note,{d.note=it},"Remarque · facultative")
            Text("Le montant final en $target est utilisé pour le paiement et le solde fournisseur.")
        }
        }
        if(d.saveStatus.isNotBlank())OpalineError(d.saveStatus)
    }
    articleInfo?.let {index ->
        d.lines.getOrNull(index)?.let {line ->
            val article=item(line)
            OpalineDialog(onDismissRequest={articleInfo=null},title={Text(article?.let(::catalogItemName) ?: "Article")},text={
                Column(Modifier.heightIn(max=340.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("Référence : ${line.product}")
                    line.parts.forEach {part ->
                        val pack=packs(line).firstOrNull {it.catalogText("id")==part.packaging}?.catalogText("label").orEmpty()
                        Text("${part.quantity} $pack".trim())
                    }
                    runCatching {conversion(line)}.getOrNull()?.let {Text("Stock équivalent : ${qtyText(it.baseQuantityMilli)} ${article?.catalogText("base_unit").orEmpty()}")}
                }
            },confirmButton={TextButton(onClick={articleInfo=null}){Text("Fermer")}})
        }
    }
    if(lotForm)OpalineDialog(onDismissRequest={if(!busy)lotForm=false},title={Text(if(pendingLot)"Modifier le lot" else "Créer un lot")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            OpalineField(lotLabel,{lotLabel=it},"Libellé du lot · facultatif")
            OpalineDateField(lotDate,{lotDate=it},"Date effective du lot *")
            if(d.lotReference.isNotBlank())Text(d.lotReference,style=MaterialTheme.typography.labelLarge)
        }
    },confirmButton={Button(enabled=!busy && runCatching {LocalDate.parse(lotDate);CatalogPolicy.optionalLabel(lotLabel)}.isSuccess,onClick={
        val label=lotLabel.trim();val date=lotDate;val lotId=d.newLot
        commerce.execute({repo.reserveDraftLot(lotId);Unit}) {result ->
            if(result.commandSucceeded)commerce.read(CommerceQuery.LotReference(lotId),{number ->
                d.lotReference=number;d.lotLabel=label;d.lotDate=date;d.selectedLot=lotId;lotForm=false
            },{d.error=journeyError(it)})
            else d.error=journeyError(result.commandError ?: IllegalStateException("Numéro de lot indisponible"))
        }
    }){Text(if(pendingLot)"Enregistrer" else "Créer le lot")}})
    chargeWithdrawal?.let {charge ->
        OpalineDialog(onDismissRequest={if(!busy)chargeWithdrawal=null},title={Text("Retirer cette charge")},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(charge.getString("label"))
                OpalineHelp(text="Le retrait est journalisé. Aucun paiement ou mouvement de stock n’est créé.")
                OpalineField(withdrawalReason,{withdrawalReason=it},"Motif *")
            }
        },confirmButton={Button(enabled=!busy && withdrawalReason.isNotBlank(),onClick={
            val lotId=d.selectedLot;val reason=withdrawalReason.trim()
            run({repo.withdrawLotCharge(newId(),lotId,charge.getString("id"),charge.getLong("revision"),reason);Unit}){chargeWithdrawal=null}
        }){Text("Confirmer le retrait")}},dismissButton={TextButton(onClick={chargeWithdrawal=null}){Text("Annuler")}})
    }
    if(chargeForm) {
        val c=chargeEdit
        val types=CatalogPresets.directChargeTypes+charges.map {it.catalogText("label")}+view.catalogRows("referenceChoices").filter {it.catalogText("parent")=="@LOT_CHARGE"}.map {it.catalogText("value")}
        ChargeEditor("Charge commune au lot",busy,types,chargeLabel,chargeAmount,d.error,detail={
            SearchCreateChoice("Ventilation",listOf("PURCHASE_VALUE" to "Valeur d’acquisition","QUANTITY" to "Quantité · unités compatibles","CUSTOM" to "Parts égales"),chargeBasis,{chargeBasis=it},!busy)
        },onClose={chargeForm=false},onRemove=if(pendingLot && c!=null)({d.lotCharges.removeAll {it.id==c.getString("id")};chargeForm=false}) else null) {label,amount ->
            val id=c?.getString("id") ?: newId();val basis=chargeBasis
            if(pendingLot) {
                val charge=SupplyLotChargeInput(id,label,amount,basis)
                val index=d.lotCharges.indexOfFirst {it.id==id}
                if(index<0)d.lotCharges.add(charge) else d.lotCharges[index]=charge
                chargeForm=false
            } else run({repo.saveLotCommonCharge(newId(),d.selectedLot,id,label,amount,basis,c?.getLong("revision") ?: -1,"Charges communes depuis approvisionnement");Unit}) {chargeForm=false}
        }
    }

    if(!inlineArticle && d.lineEditor && d.lines.isNotEmpty())OpalineDialog(onDismissRequest={if(!busy)d.lineEditor=false},title={Text("Article ${d.editing+1}")},text={
        Column(Modifier.heightIn(max=560.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            articleFields()
        }
    },confirmButton={TextButton(enabled=!busy,onClick={d.lineEditor=false}){Text("Fermer")}},wide=true)
    if(supplierInfo && supplier!=null)OpalineDialog(onDismissRequest={supplierInfo=false},title={Text(supplier.getString("name"))},text={
        Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
            listOf("Type" to "kind","Téléphone" to "phone","Pays" to "country","Devise" to "currency","Contact" to "contact","Adresse" to "address","Ville" to "city","Notes" to "notes").forEach {(label,key) ->
                supplier.catalogText(key).takeIf {it.isNotBlank()}?.let {Text("$label : $it")}
            }
        }
    },confirmButton={
        JourneyActions(enabled=!busy,onEdit={supplierInfo=false;supplierEdit=supplier;supplierForm=true},onRemove=if(repo.actor.role=="OWNER")({supplierInfo=false;supplierRemoval=true}) else null,removeLabel="Supprimer")
    },dismissButton={TextButton(onClick={supplierInfo=false}){Text("Fermer")}})
    if(supplierRemoval && supplier!=null)OpalineDialog(onDismissRequest={supplierRemoval=false},title={Text("Supprimer ce fournisseur ?")},text={
        Text("${supplier.getString("name")} disparaîtra des sélecteurs. Les commandes déjà enregistrées sont conservées.")
    },confirmButton={Button(enabled=!busy,onClick={
        val id=supplier.getString("id")
        run({repo.ownerHideSupplier(newId(),id);Unit}) {d.supplier="";d.currency="";d.quote=null;supplierRemoval=false;supplierInfo=false}
    }){Text("Supprimer")}},dismissButton={TextButton(onClick={supplierRemoval=false}){Text("Annuler")}})
    if(supplierForm)SupplierFormDialog(if(supplierEdit==null)"Créer un fournisseur" else "Modifier le fournisseur",supplierEdit,true,{supplierForm=false},
        extraTypes=view.catalogRows("referenceChoices").filter {it.catalogText("parent")=="@SUPPLIER_TYPE"}.map {it.catalogText("value")},
        onNewType={value,done -> run({repo.saveReferenceChoice(newId(),"VALUE","@SUPPLIER_TYPE",value,-1,true,"Type fournisseur ajouté");Unit},done)}) {r ->
        val id=supplierEdit?.getString("id") ?: newId()
        run({repo.saveSupplier(newId(),id,r.name,r.phone,r.address,r.notes,"Fiche depuis approvisionnement",r.country,r.kind,r.currency,r.contact,r.city,r.leadDays,r.terms,email=r.email.ifBlank {null});Unit}) {
            d.supplier=id;d.currency=r.currency;supplierForm=false
        }
    }
    fun selectCreatedVariants(skus:List<String>) {
        val line=d.lines[d.editing.coerceIn(d.lines.indices)]
        val first=skus.first()
        val hadProduct=line.product.isNotBlank()
        line.product=first
        line.parts.forEach {it.packaging=""}
        if(line.parts.size==1)line.parts[0].packaging="unit:$first"
        if(hadProduct){line.parts.clear();line.parts.add(PurchasePartDraft().also {it.packaging="unit:$first"});line.amount="";line.fees.clear();line.received="";line.accepted="";line.refused="0";line.pending="0";line.discrepancy=false}
        skus.drop(1).forEach {sku ->d.lines.add(SupplyJourneyLine(lot=line.lot).also {it.product=sku;it.parts[0].packaging="unit:$sku"})}
    }
    if(productForm)ProductQuickJourney(commerce,categories,sector,{productForm=false},existingUnits=view.catalogRows("customUnits").map {it.getString("code") to it.getString("label")}) {skus ->
        selectCreatedVariants(skus);productForm=false;refresh()
    }
    if(packagingForm) {
        val line=d.lines[d.editing.coerceIn(d.lines.indices)]
        NewPackagingDialog(busy,{packagingForm=false},saleOnly=forSalePackaging,errorMessage=d.error,baseUnit=item(line)?.catalogText("base_unit").orEmpty(),extraFormats=view.catalogRows("referenceChoices").filter {it.getString("kind")=="FORMAT"}.map {it.getString("value")},onCreate={label,num,den,kind ->
            val id=newId();val sale=forSalePackaging
            if(sale && kind!="DETERMINISTIC")d.error="Un conditionnement de vente exige une équivalence exacte."
            else run({repo.savePackaging(newId(),id,line.product,label,null,num,den,kind,"Création pendant approvisionnement",sale);Unit}) {
                if(!sale)line.parts.getOrNull(partToConfigure)?.packaging=id
                packagingForm=false
            }
        })
    }
    if(variantForm) {
        val line=d.lines[d.editing.coerceIn(d.lines.indices)];val product=item(line)
        if(product!=null)VariantQuickDialog(commerce,product,{variantForm=false}) {skus ->selectCreatedVariants(skus);variantForm=false;refresh()}

    }
}

fun journeyError(error: Throwable): String=when(error.message) {
    "CAPITAL_INSUFFICIENT" -> fundingError(error)
    "CASH_SESSION_REQUIRED" -> "Ouvrez votre caisse avant de payer. Votre saisie est conservée."
    "COMMERCIAL_CASH_INSUFFICIENT" -> "Solde insuffisant pour ce moyen de paiement. Vérifiez la caisse ou choisissez 0 si le paiement n’a pas encore eu lieu."
    "PERMISSION_DENIED" -> "Votre profil ne permet pas cette opération ou ce paiement. Votre saisie est conservée."
    "COUNTRY_CURRENCY_REQUIRED" -> "Renseignez le pays et la monnaie dans la fiche du fournisseur."
    "FX_RATE_STALE" -> "Ce taux est ancien. Actualisez-le ou faites saisir un taux manuel par le propriétaire."
    "FX_RATE_REQUIRED" -> "Un taux de change valide est nécessaire. Consultez les réglages de change."
    "RECEIPT_DATE_FUTURE" -> "La date d’un achat déjà reçu ne peut pas être dans le futur."
    "LOT_CHARGE_FROZEN" -> "Cette charge est publiée. Ajoutez un frais tardif distinct."
    "OVERPAYMENT" -> "Le paiement dépasse le montant des articles."
    else -> if(error is NumberFormatException || error is IllegalArgumentException)"Vérifiez les montants, quantités et dates saisis." else catalogError(error)
}
