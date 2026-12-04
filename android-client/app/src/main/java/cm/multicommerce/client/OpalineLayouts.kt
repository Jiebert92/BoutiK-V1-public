package cm.multicommerce.client

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Pure presentation policies: testable without an Android runtime.
fun opalineColumns(width: Int, productTiles: Boolean, fontScale: Float): Int = when {
    fontScale>=1.5f -> if(width>=720)2 else 1
    productTiles && width>=650 -> 3
    productTiles && width>=320 -> 2
    !productTiles && width>=700 -> 2
    else -> 1
}
fun opalineExpanded(width: Int, fontScale: Float): Boolean = width>=900 && fontScale<1.5f

// T11 — tablet deployment policies for settings and form-like screens.
// Below 600 dp (phone) nothing changes: forms keep their guided pages and
// the settings keep their single column. From 600 dp up, forms deploy all
// their fields at once and the settings open into columns; from the
// expanded width up, settings and account screens become master-detail.
enum class OpalineFormLayout { PAGED, DEPLOYED }
fun opalineFormLayout(width: Int): OpalineFormLayout =
    if(width>=600) OpalineFormLayout.DEPLOYED else OpalineFormLayout.PAGED

enum class OpalineSettingsLayout { SINGLE, TWO_COLUMNS, MASTER_DETAIL }
fun opalineSettingsLayout(width: Int, fontScale: Float): OpalineSettingsLayout = when {
    opalineExpanded(width,fontScale) -> OpalineSettingsLayout.MASTER_DETAIL
    width>=600 -> OpalineSettingsLayout.TWO_COLUMNS
    else -> OpalineSettingsLayout.SINGLE
}

data class OpalineAlert(val id: String,val title: String,val body: String,val icon: Int,val page: Int,val filter: StockFilter?)

@Composable fun ColumnScope.OpalineViewport(page: Int,content: @Composable ColumnScope.()->Unit) {
    key(page) {
        // Bounded workspaces own their scroll. Never nest them in an unbounded scroll container.
        // T11: the settings (10) and the account/team/stores screen (14) own
        // their scroll too — on tablet they run master-detail panes with
        // independent scrolling, on phone they scroll internally as before.
        val bounded=page in listOf(1,2,8,10,14,16)
        val scroll=rememberScrollState()
        val phone=LocalOpalineWindowWidth.current<600.dp
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column((if(bounded)Modifier.fillMaxSize() else Modifier.fillMaxSize().verticalScroll(scroll))
                .padding(horizontal=if(LocalOpalineWindowWidth.current>=600.dp)34.dp else 17.dp,vertical=12.dp),
                verticalArrangement=Arrangement.spacedBy(15.dp),content=content)
            // Phone home only (owner's decision): while the single scrolling
            // column can still go down, a floating charter bubble at the
            // bottom right offers the jump to the bottom; it disappears once
            // the end is reached. No pagination anywhere on the home.
            if(page==0 && phone) {
                val showDown by remember { derivedStateOf { scroll.canScrollForward } }
                val scope=rememberCoroutineScope()
                val c=MaterialTheme.colorScheme
                if(showDown)Box(Modifier.align(Alignment.BottomEnd).padding(end=14.dp,bottom=14.dp).size(48.dp)
                    .testTag("home-scroll-down")
                    .clip(CircleShape)
                    .background(c.surface)
                    .border(1.dp,c.outline,CircleShape)
                    .clickable { scope.launch { scroll.animateScrollTo(scroll.maxValue) } },
                    contentAlignment=Alignment.Center) {
                    Image(painterResource(R.drawable.ic_arrow),null,Modifier.size(22.dp).graphicsLayer { rotationZ=90f })
                }
            }
        }
    }
}

@Composable fun OpalinePageHeader(title: String,subtitle: String="") {
    // Refonte, Chantier 0 (Charte E4) : le sous-titre d'ambiance par
    // défaut disparaît — le sous-titre est OPTIONNEL et ne s'affiche
    // que s'il dit l'état ou la prochaine action (« 3 réceptions vous
    // attendent »), jamais une phrase de doctrine. Une seule ligne
    // sur smartphone.
    val phone=LocalOpalineWindowWidth.current<600.dp
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(title,fontSize=if(phone)28.sp else 32.sp,
            lineHeight=37.sp,fontWeight=FontWeight.Bold)
        if(subtitle.isNotBlank())Text(subtitle,fontSize=12.sp,lineHeight=19.sp,
            color=MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines=if(phone)1 else Int.MAX_VALUE,
            overflow=if(phone)androidx.compose.ui.text.style.TextOverflow.Ellipsis else androidx.compose.ui.text.style.TextOverflow.Clip)
    }
}

@Composable fun OpalineRecordHeading(title: String,body: String,icon: Int) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(13.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(39.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp,MaterialTheme.colorScheme.outline,RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center) {
            Image(painterResource(icon),null,Modifier.size(25.dp))
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text(title,fontSize=14.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold)
            Text(body,fontSize=11.sp,lineHeight=18.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * A built action row — the app's standard "ligne d'action": the
 * function's own halo icon, its label (and an optional current-value
 * detail), and a chevron, the whole row clickable. It replaces stacked
 * clickable text lines in work screens (owner's rule: actions are
 * presented as real elements, not lines of text). Used by « Mon
 * compte » (security actions) and by the catalogue's compact category
 * zone (modification n° 10 / n° 11).
 */
@Composable fun OpalineActionRow(icon: Int,label: String,detail: String="",enabled: Boolean=true,onClick: ()->Unit) {
    val c=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled=enabled,onClick=onClick)
        .padding(horizontal=4.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        OpalineHaloIcon(icon,24.dp)
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(label,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
            if(detail.isNotBlank())Text(detail,fontSize=12.sp,color=c.onSurfaceVariant)
        }
        Text(androidx.compose.ui.res.stringResource(R.string.ui_7bb37df5cb36),fontSize=22.sp,color=c.onSurfaceVariant)
    }
}

@Composable fun OpalineEmpty(title: String,body: String,icon: Int) {
    OpalineCard(Modifier.fillMaxWidth().testTag("empty-state")) { OpalineRecordHeading(title,body,icon) }
}

@Composable fun <T> OpalineGrid(items: List<T>,productTiles: Boolean=false,content: @Composable (T)->Unit) {
    val fontScale=LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns=opalineColumns(maxWidth.value.toInt(),productTiles,fontScale)
        Column(verticalArrangement=Arrangement.spacedBy(15.dp)) {
            items.chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(15.dp)) {
                    group.forEach { item -> Box(Modifier.weight(1f)) { content(item) } }
                    repeat(columns-group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * Modification n° 9 — the app's one selection chip. A raw Material 3
 * FilterChip cannot show its selection here: by design its SELECTED
 * border is transparent (FilterChipDefaults paints the frame away when
 * the chip is selected) and its selected fill is secondaryContainer,
 * which the Opaline scheme maps to the very same soft tone as
 * surfaceVariant — a whisper away from the page background. The tapped
 * tab therefore lost its frame and read as a flat, unmarked pill
 * (owner: « on ne sait pas s'il est sélectionné »). This wrapper keeps
 * the Material chip's behaviour (semantics, ripple, check mark) and
 * paints the selection the way the app's hand-drawn selectors already
 * do (sector tiles, settings and organisation nav rows):
 * primaryContainer fill, a 2 dp primary frame that never disappears,
 * onPrimaryContainer label and icons. (The selected chip used to also
 * carry the charter's top light strip; that light simulation was
 * removed with the rest of the relief, modification n° 15 — the
 * colored frame and fill remain the selection signal.) Unselected
 * chips keep the discreet outline frame they have today (same outline
 * color and 1 dp width as the Material defaults).
 */
@Composable fun OpalineFilterChip(selected: Boolean,onClick: ()->Unit,
    label: @Composable ()->Unit,modifier: Modifier = Modifier,enabled: Boolean = true,
    leadingIcon: (@Composable ()->Unit)? = null) {
    val c=MaterialTheme.colorScheme
    FilterChip(selected=selected,onClick=onClick,label=label,modifier=modifier,
        enabled=enabled,leadingIcon=leadingIcon,
        colors=FilterChipDefaults.filterChipColors(
            selectedContainerColor=c.surfaceVariant,
            selectedLabelColor=c.onSurface,
            selectedLeadingIconColor=c.onPrimaryContainer,
            selectedTrailingIconColor=c.onPrimaryContainer),
        border=FilterChipDefaults.filterChipBorder(
            enabled=enabled,selected=selected,
            borderColor=c.outline,selectedBorderColor=c.primary,
            borderWidth=1.dp,selectedBorderWidth=2.dp))
}

@Composable fun OpalineTabs(labels: List<String>,index: Int,onSelect: (Int)->Unit) {
    // No horizontal scrolling in menus (owner's rule, smartphone first): tabs
    // wrap onto rows and share the width, so every entry is visible at once.
    val perRow=if(LocalOpalineWindowWidth.current<600.dp)2 else 3
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        labels.chunked(perRow).forEachIndexed { r,rowLabels ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                rowLabels.forEachIndexed { j,label ->
                    val i=r*perRow+j
                    OpalineFilterChip(selected=index==i,onClick={onSelect(i)},label={Text(label)},modifier=Modifier.weight(1f))
                }
                repeat(perRow-rowLabels.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable fun OpalineTwoPanels(primary: @Composable ()->Unit,secondary: @Composable ()->Unit) {
    val expanded=ViewportPolicy.twoPanels(LocalOpalineWindowWidth.current.value.toDouble(),LocalOpalineWindowHeight.current.value.toDouble(),LocalDensity.current.fontScale.toDouble())
    if(expanded)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
        Box(Modifier.weight(1.2f)){primary()};Box(Modifier.weight(1f)){secondary()}
    } else Column(verticalArrangement=Arrangement.spacedBy(15.dp)) {primary();secondary()}
}

@Composable fun ColumnScope.OpalineSaleWorkspace(cartCount: Int,catalog: @Composable ColumnScope.()->Unit,basket: @Composable ColumnScope.()->Unit,
    // Refonte, Chantier 3 bis : quand l'appelant fournit une action
    // d'encaissement directe (checkoutLabel non null — panier non vide),
    // la barre du bas du mode compact devient DOUBLE : la zone
    // récapitulative ouvre le panier pour le modifier, le bouton
    // principal ouvre directement le dialogue d'encaissement. Sans
    // étiquette, la barre garde son comportement historique (un seul
    // bouton « Voir le panier »).
    checkoutLabel: String? = null,checkoutEnabled: Boolean = true,onCheckout: ()->Unit = {}) {
    var showBasket by rememberSaveable { mutableStateOf(false) }
    val expanded=ViewportPolicy.salePanels(LocalOpalineWindowWidth.current.value.toDouble(),LocalOpalineWindowHeight.current.value.toDouble(),LocalDensity.current.fontScale.toDouble())
    val tabletMode=tabletWorkbenchMode()
    val useTwoPanes=if(isWorkbenchTablet())tabletMode==2 else expanded
    val catalogScroll=rememberScrollState()
    val basketScroll=rememberScrollState()
    BackHandler(enabled=showBasket && !useTwoPanes) {showBasket=false}
    if(useTwoPanes) {
        Row(Modifier.weight(1f).fillMaxWidth().testTag("sale-expanded"),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(if(tabletMode==2)1.55f else 2.2f).fillMaxHeight().verticalScroll(catalogScroll),verticalArrangement=Arrangement.spacedBy(15.dp),content=catalog)
            Column(Modifier.weight(1f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(basketScroll)) {
                    OpalineCard(Modifier.fillMaxWidth().testTag("persistent-basket"),content=basket)
                }
                if(tabletMode==2 && checkoutLabel!=null) {
                    Button(enabled=checkoutEnabled,onClick=onCheckout,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("tablet-checkout")) {
                        Text(checkoutLabel)
                    }
                }
            }
        }
    } else {
        Column(Modifier.weight(1f).fillMaxWidth().testTag("sale-compact"),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            if(showBasket) {
                TextButton(onClick={showBasket=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_62a1a2435ca6))}
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(basketScroll),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    OpalineCard(Modifier.fillMaxWidth(),content=basket)
                }
            } else {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(catalogScroll),verticalArrangement=Arrangement.spacedBy(15.dp),content=catalog)
                if(checkoutLabel!=null) {
                    // Barre double (Chantier 3 bis) : le récapitulatif
                    // (nombre de lignes) ouvre le panier pour le MODIFIER
                    // (quantités, prix négocié, client — un toucher) ;
                    // « Encaisser » ouvre directement le dialogue
                    // d'encaissement fusionné, qui contient le vrai
                    // panier. Cas simple téléphone : « + » → « Encaisser »
                    // (barre) → « Encaisser » (dialogue) = 3 touchers,
                    // 0 saisie, comme la tablette.
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={showBasket=true},modifier=Modifier.weight(1f).heightIn(min=48.dp),shape=RoundedCornerShape(18.dp)) {
                            Text(when(cartCount){1->"Voir le panier · 1 ligne";else->"Voir le panier · $cartCount lignes"})
                        }
                        Button(onClick=onCheckout,enabled=checkoutEnabled,modifier=Modifier.weight(1f).heightIn(min=48.dp),shape=RoundedCornerShape(18.dp)) {
                            Text(checkoutLabel!!)
                        }
                    }
                } else {
                    Button(onClick={showBasket=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(18.dp)) {
                        Text(when(cartCount){0->"Voir le panier · vide";1->"Voir le panier · 1 ligne";else->"Voir le panier · $cartCount lignes"})
                    }
                }
            }
        }
    }
}

@Composable fun <T> ColumnScope.OpalineListDetail(items: List<T>,keyOf: (T)->String,emptyTitle: String,emptyBody: String,
    header: @Composable ColumnScope.()->Unit = {},summary: @Composable (T)->Unit,detail: @Composable ColumnScope.(T)->Unit,
    // Refonte, Chantier 0 (Charte E4/E5) : le texte du panneau vide est
    // paramétré par l'appelant — fini le « Sélectionnez un
    // approvisionnement » codé en dur qui s'affichait dans tous les
    // parcours. Défauts neutres, en langage commerçant.
    detailEmptyTitle: String="Sélectionnez un élément",
    detailEmptyBody: String="Son détail et ses actions apparaîtront ici.") {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen=items.firstOrNull { keyOf(it)==selectedId }
    val expanded=ViewportPolicy.twoPanels(LocalOpalineWindowWidth.current.value.toDouble(),LocalOpalineWindowHeight.current.value.toDouble(),LocalDensity.current.fontScale.toDouble())
    BackHandler(enabled=chosen!=null && !expanded){selectedId=null}
    val list: @Composable ColumnScope.()->Unit = {
        header()
        if(items.isEmpty())OpalineEmpty(emptyTitle,emptyBody,R.drawable.ic_stock)
        // Refonte, Chantier 0 (Charte E6) : plus de pagination — la
        // liste défile en continu dans la colonne déjà défilante du
        // composant (défilement continu borné par le panneau).
        items.forEach { item ->
            val active=keyOf(item)==selectedId
            OpalineCard(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .semantics {role=Role.Button;selected=active}.clickable {selectedId=keyOf(item)}) {
                summary(item)
                Text(if(active)"Sélectionné" else "Consulter →",fontSize=11.sp,color=MaterialTheme.colorScheme.primary)
            }
        }
    }
    val panel: @Composable ColumnScope.()->Unit = {
        if(chosen==null)OpalineEmpty(detailEmptyTitle,detailEmptyBody,R.drawable.ic_stock)
        else key(keyOf(chosen)) {
            TextButton(onClick={selectedId=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_9d9c734f7178))}
            OpalineCard(Modifier.fillMaxWidth()) {detail(chosen)}
        }
    }
    if(expanded)Row(Modifier.weight(1f).fillMaxWidth().testTag("list-detail-expanded"),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
        Column(Modifier.weight(1.25f).fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(15.dp),content=list)
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(15.dp),content=panel)
    } else Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(15.dp)) {
        if(chosen==null)list() else panel()
    }
}

/**
 * Refonte, Chantier 0 (Charte E5) — LE patron « résultat en langage
 * commerçant » : un résultat du moteur se présente en paires
 * libellé/valeur nommées et mises en forme, JAMAIS en JSON brut.
 * [OpalineResultRows] pour les paires explicites de l'appelant ;
 * [OpalineJsonResult] pour un objet du moteur : les clés deviennent
 * des libellés (carte [labels] de l'appelant, à défaut la clé rendue
 * lisible), les valeurs sont traduites (dates en français long,
 * booléens en Oui/Non, nombres groupés, listes comptées avec le
 * pluriel accordé). Les chantiers métier adoptent ce patron pour les
 * relevés, constats, traçabilités, mouvements et journaux.
 */
@Composable fun OpalineResultRows(rows: List<Pair<String,String>>) {
    rows.forEach { (label,value) -> OpalineFact(label,value) }
}

@Composable fun OpalineJsonResult(json: org.json.JSONObject,labels: Map<String,String> = emptyMap(),
    hiddenKeys: Set<String> = emptySet()) {
    OpalineResultRows(opalineResultRowsOf(json,labels,hiddenKeys))
}

/** Pure flattening of an engine object into merchant rows (testable). */
fun opalineResultRowsOf(json: org.json.JSONObject,labels: Map<String,String> = emptyMap(),
    hiddenKeys: Set<String> = emptySet(),prefix: String = ""): List<Pair<String,String>> {
    val rows=mutableListOf<Pair<String,String>>()
    val keys=json.keys()
    while(keys.hasNext()) {
        val key=keys.next()
        if(key in hiddenKeys)continue
        val label=prefix+(labels[key] ?: key.replace('_',' ').replaceFirstChar { it.uppercase() })
        when(val raw=json.opt(key)) {
            null,org.json.JSONObject.NULL -> rows.add(label to "—")
            is org.json.JSONObject -> rows.addAll(opalineResultRowsOf(raw,labels,hiddenKeys,"$label · "))
            is org.json.JSONArray -> rows.add(label to when(raw.length()) {
                0 -> "Aucun"; 1 -> "1 élément"; else -> "${raw.length()} éléments" })
            else -> rows.add(label to opalineResultValue(raw))
        }
    }
    return rows
}

/** One engine value in merchant words: never a raw code or ISO string. */
fun opalineResultValue(raw: Any): String = when(raw) {
    is Boolean -> if(raw)"Oui" else "Non"
    is Int,is Long -> java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(raw)
    is Double -> if(raw%1.0==0.0)java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(raw.toLong())
        else raw.toString().replace('.',',')
    is Number -> raw.toString().replace('.',',')
    is String -> {
        val datePart=raw.take(10)
        val parsed=if(datePart.length==10 && (raw.length==10 || raw.getOrNull(10)=='T'))
            runCatching { java.time.LocalDate.parse(datePart) }.getOrNull() else null
        if(parsed!=null) {
            val day=parsed.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy",java.util.Locale.FRANCE))
            val time=if(raw.length>=16 && raw.getOrNull(10)=='T')raw.substring(11,16) else ""
            if(time.isBlank())day else "$day · $time"
        } else raw
    }
    else -> raw.toString()
}

@Composable fun OpalineFact(label: String,value: String) {
    // Stack at large text; values never truncate silently.
    if(LocalDensity.current.fontScale>=1.5f)Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Text(label,fontSize=12.sp);Text(value,fontWeight=FontWeight.Bold)
    } else Row(Modifier.fillMaxWidth().padding(vertical=7.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(label,Modifier.weight(1f),fontSize=12.sp)
        Text(value,Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.Bold)
    }
    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
}

@Composable fun OpalineStockFacts(item: StockItem) {
    Text(item.name,fontSize=21.sp,fontWeight=FontWeight.Bold)
    Text("Référence : ${item.id}",fontSize=11.sp)
    OpalineFact("Disponible", "${qtyText(item.available)} ${item.unit}")
    OpalineFact("À décider", "${qtyText(item.pending)} ${item.unit}")
    OpalineFact("Quarantaine", "${qtyText(item.quarantine)} ${item.unit}")
    OpalineFact("Expiration",item.expiry ?: "Non renseignée")
}

@Composable fun OpalinePurchaseFacts(item: StockItem) {
    Text("Lot ${item.lot}",fontSize=21.sp,fontWeight=FontWeight.Bold)
    Text(item.name,fontWeight=FontWeight.SemiBold)
    OpalineFact("Fournisseur",item.supplier)
    OpalineFact("Commandé", "${qtyText(item.ordered)} ${item.unit}")
    OpalineFact("Reçu", "${qtyText(item.received)} ${item.unit}")
    OpalineFact("Accepté à réception", "${qtyText(item.accepted)} ${item.unit}")
    OpalineFact("Refusé à réception", "${qtyText(item.refused)} ${item.unit}")
    OpalineFact("À décider maintenant", "${qtyText(item.pending)} ${item.unit}")
    OpalineHelp(text="Les cumuls de réception décrivent le contrôle initial. Les décisions ultérieures sont tracées dans les mouvements ; elles ne réécrivent pas les réceptions.")
}

@Composable fun OpalineAuditCard(entry: org.json.JSONObject) {
    var expanded by rememberSaveable(entry.optString("id")) { mutableStateOf(false) }
    OpalineCard(Modifier.fillMaxWidth()) {
        OpalineRecordHeading(entry.optString("event"),"${entry.optString("at")} · ${entry.optString("actor")}",R.drawable.ic_history)
        Text("Entité : ${entry.optString("object_id")}",fontSize=11.sp)
        Text("Motif : ${entry.optString("reason")}",fontSize=12.sp)
        TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Masquer le détail" else "Voir avant / après")}
        if(expanded) {
            // Refonte, Chantier 0 (Charte E5) : les états avant/après
            // passent par la présentation commerçante — plus jamais le
            // JSON brut à l'écran. Un état illisible n'est pas affiché
            // en brut : il est dit indisponible en clair.
            Text("Opération : ${entry.optString("op")}",fontSize=11.sp)
            val beforeRaw=entry.optString("before_state")
            val afterRaw=entry.optString("after_state")
            val before=beforeRaw.takeIf {it.isNotBlank()}?.let {runCatching {org.json.JSONObject(it)}.getOrNull()}
            val after=afterRaw.takeIf {it.isNotBlank()}?.let {runCatching {org.json.JSONObject(it)}.getOrNull()}
            if(before!=null) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_a6594f80458a),fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                OpalineJsonResult(before)
            }
            if(after!=null) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_6f0f4bbdb64a),fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                OpalineJsonResult(after)
            }
            if(before==null && after==null && (beforeRaw.isNotBlank() || afterRaw.isNotBlank()))
                OpalineFact("Détail","Non disponible en clair")
        }
    }
}
