package cm.multicommerce.client

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

val LocalOpalineWindowWidth = compositionLocalOf { 0.dp }
val LocalOpalineWindowHeight = compositionLocalOf { 0.dp }
val LocalOpalineRights = compositionLocalOf { AccessPolicy.permissions }
/** MOD-001/002: display-mode configuration of the active store; null = not loaded yet (nothing is hidden). */
val LocalOpalineModeConfig = compositionLocalOf<ModePolicy.StoreModeConfig?> { null }

/** Sober « Expert » marker shown on Expert capabilities while they are visible. */
@Composable internal fun ExpertBadge() {
    val c=MaterialTheme.colorScheme
    Text(androidx.compose.ui.res.stringResource(R.string.ui_8b317b0c50ee),fontSize=9.sp,lineHeight=11.sp,fontWeight=FontWeight.Bold,color=c.onTertiaryContainer,
        modifier=Modifier.clip(RoundedCornerShape(50)).background(c.tertiaryContainer).padding(horizontal=6.dp,vertical=2.dp))
}

// Native implementation only. Frozen HTML is a design reference, never a WebView.
internal data class OpalineDestination(val page: Int, val title: String, val icon: Int)
// Refonte, Chantier 1 (Charte §4 bis, §5) : UNE table canonique des
// destinations, ordonnée par la hiérarchie du quotidien — d'abord les
// gestes de tous les jours (accueil, vendre, recevoir/acheter, stock,
// caisse), puis les objets du commerce (catalogue, fournisseurs,
// clients, factures, coûts), puis le suivi (à traiter, rapports,
// historique), puis la maison (mon métier, équipe & boutiques,
// réglages). Le rail tablette lit cette liste dans cet ordre ; le volet
// téléphone la regroupe en sections (drawerSections) SANS changer
// l'ordre relatif : téléphone et tablette racontent la même hiérarchie.
// Page 13's visible title is the active trade's name, substituted at render
// time in the rail and the drawer (both know the current store's sector).
private val destinations = listOf(
    OpalineDestination(0,"Accueil",R.drawable.ic_home),
    OpalineDestination(1,"Vendre",R.drawable.ic_sale),
    OpalineDestination(16,"Approvisionnement",R.drawable.ic_buy),
    OpalineDestination(2,"Stock",R.drawable.ic_stock),
    OpalineDestination(3,"Caisse",R.drawable.ic_cash),
    OpalineDestination(8,"Produits & catalogue",R.drawable.ic_tag),
    OpalineDestination(17,"Fournisseurs",R.drawable.ic_supplier),
    OpalineDestination(6,"Clients",R.drawable.ic_clients),
    OpalineDestination(4,"Mes factures",R.drawable.ic_invoice),
    OpalineDestination(15,"Coûts & prix",R.drawable.ic_costs),
    OpalineDestination(9,"À traiter",R.drawable.ic_alerts),
    OpalineDestination(7,"Rapports",R.drawable.ic_reports),
    OpalineDestination(5,"Historique",R.drawable.ic_history),
    OpalineDestination(13,"Mon métier",R.drawable.ic_store),
    OpalineDestination(14,"Mon équipe & mes boutiques",R.drawable.ic_team),
    OpalineDestination(10,"Réglages",R.drawable.ic_settings))

/**
 * Refonte, Chantier 0 (Charte E7) : la densité des cartes devient un
 * patron — STANDARD (21 dp, le remplissage historique) ou COMPACT
 * (13 dp, pour les états d'une ligne), au lieu des 21 dp uniformes
 * appliqués à tout. Un appelant qui passe [padding] explicitement
 * garde la main ; sinon la densité décide.
 */
enum class OpalineCardDensity { STANDARD, COMPACT }

@Composable fun OpalineCard(modifier: Modifier = Modifier, padding: Dp = Dp.Unspecified,
    density: OpalineCardDensity = OpalineCardDensity.STANDARD,
    /** Refonte, Chantier 1 (Charte N5/E3) : une carte peut AGIR — quand
     * [onClick] est fourni, toute la surface (remplissage compris) est
     * la cible du toucher, rognée à la forme de la carte. Null (défaut) :
     * carte d'affichage, comportement historique inchangé. */
    onClick: (()->Unit)? = null,
    content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val effectivePadding=if(padding!=Dp.Unspecified)padding else when(density) {
        OpalineCardDensity.STANDARD -> 21.dp
        OpalineCardDensity.COMPACT -> 13.dp
    }
    var cardModifier=modifier.clip(shape).background(c.surface)
        .border(1.dp,c.outline,shape)
    if(onClick!=null)cardModifier=cardModifier.clickable(onClick=onClick)
    Column(cardModifier.padding(effectivePadding),
        verticalArrangement=Arrangement.spacedBy(if(density==OpalineCardDensity.COMPACT)6.dp else 10.dp),content=content)
}

@Composable private fun OpalineNavItem(item: OpalineDestination, selected: Boolean,
    onClick: () -> Unit, modifier: Modifier = Modifier, labelled:Boolean=false) {
    val c=MaterialTheme.colorScheme
    if(!ModePolicy.pageVisible(item.page,LocalOpalineRights.current,LocalOpalineModeConfig.current))return
    val shape=RoundedCornerShape(30.dp)
    val itemModifier=modifier.clip(shape)
        .background(if(selected)c.primaryContainer else Color.Transparent)
    if(labelled) {
        Row(itemModifier.clickable(onClick=onClick).padding(horizontal=12.dp,vertical=8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            OpalineHaloIcon(item.icon,24.dp)
            Text(item.title,Modifier.weight(1f),style=MaterialTheme.typography.labelLarge,
                color=if(selected)c.onPrimaryContainer else c.onSurfaceVariant)
        }
        return
    }
    Column(itemModifier.clickable(onClick=onClick).padding(horizontal=3.dp,vertical=9.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
        OpalineHaloIcon(item.icon,24.dp)
        Text(item.title,fontSize=10.sp,lineHeight=12.sp,maxLines=2,textAlign=androidx.compose.ui.text.style.TextAlign.Center,
            color=if(selected)c.onPrimaryContainer else c.onSurfaceVariant,
            fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable private fun OpalineRailAction(icon: Int,title: String,onClick: ()->Unit) {
    // Bottom-of-rail action (e.g. Verrouiller): same visual language as a
    // navigation item, without a destination or a rights gate.
    val c=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(30.dp)
    Column(Modifier.width(76.dp).heightIn(min=64.dp).clip(shape).clickable(onClick=onClick)
        .padding(horizontal=3.dp,vertical=9.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
        OpalineHaloIcon(icon,24.dp)
        Text(title,fontSize=10.sp,lineHeight=12.sp,maxLines=2,textAlign=androidx.compose.ui.text.style.TextAlign.Center,
            color=c.onSurfaceVariant,fontWeight=FontWeight.Medium)
    }
}

@Composable fun OpalineShell(page: Int, appearance: Int, dark: Boolean, shop: String,
    cartCount: Int, onPage: (Int)->Unit, rights: Set<String> = AccessPolicy.permissions,
    stores: List<StoreAccess> = emptyList(), currentStore: StoreAccess? = null,
    onSwitchStore: (String)->Unit = {}, onSelectStore: ((StoreAccess)->Unit)? = null,
    onLock: (()->Unit)? = null,
    onSearch: ()->Unit = {},
    userName: String = "", userRole: String = "",
    showBack: Boolean = false, onBack: ()->Unit = {},
    onAlerts: ()->Unit = {},
    modeConfig: ModePolicy.StoreModeConfig? = null,
    /** VF-8 (STEVE-22) : métiers qui ont des boutiques mais dont aucune n'est couverte par la licence. */
    uncoveredSectors: Set<Int> = emptySet(),
    /** Défaut n° 1 : secteurs couverts par la licence (null = aucune restriction connue) et création d'établissement depuis le sélecteur. */
    coveredSectors: Set<Int>? = null,
    canCreateStore: Boolean = false,
    onCreateStore: (Int)->Unit = {},
    content: @Composable ColumnScope.() -> Unit) {
    val c=MaterialTheme.colorScheme
    // Environment selections go through onSelectStore when the host wires the
    // owner/employee switch dynamics; otherwise a plain store switch.
    val selectStore: (StoreAccess)->Unit = onSelectStore ?: { store -> onSwitchStore(store.id) }
    BoxWithConstraints(Modifier.fillMaxSize().background(c.background)
        .drawBehind {
            // CP-OP11 --sectorwash: radial wash of the current accent at ~5 % over the page background.
            drawRect(Brush.radialGradient(listOf(c.primary.copy(alpha=0.06f),Color.Transparent),
                center=Offset(size.width*0.5f,size.height*0.20f),radius=maxOf(size.width,size.height)*0.65f))
        }
        .safeDrawingPadding()) {
        val density=androidx.compose.ui.platform.LocalDensity.current
        val railWidth=(if (isWorkbenchTablet()) ViewportPolicy.railWidth(maxWidth.value.toDouble(),maxHeight.value.toDouble(),density.fontScale.toDouble()) else 0).dp
        val tablet=railWidth>0.dp
        val labelledRail=railWidth>96.dp
        // Phone navigation lives in a sliding left drawer (owner's decision):
        // no permanent bottom bar eats screen space when menus are not in use.
        var drawerOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        var railEnvDialog by remember { mutableStateOf(false) }
        CompositionLocalProvider(LocalOpalineWindowWidth provides maxWidth,LocalOpalineWindowHeight provides maxHeight,LocalOpalineRights provides rights,LocalOpalineModeConfig provides modeConfig) {
        Row(Modifier.fillMaxSize()) {
            if(tablet) {
                val railShape=RoundedCornerShape(topEnd=25.dp,bottomEnd=25.dp)
                val railSector=(currentStore?.sector ?: 0).coerceIn(0,4)
                Column(Modifier.testTag("tablet-rail").width(railWidth).fillMaxHeight().background(c.background)
                    .background(c.surface,railShape)
                    .border(1.dp,c.outline,railShape)
                    .padding(horizontal=9.dp,vertical=14.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    // Rail header: the environment switcher lives here on tablet,
                    // as in the phone drawer — trade icon and name, the current
                    // store just below. The block is a real button (chevron
                    // always shown) and ALWAYS opens the trade
                    // presentation screen, even with a single store.
                    val railHeaderShape=RoundedCornerShape(13.dp)
                    Column(Modifier.fillMaxWidth().clip(railHeaderShape)
                        .background(c.surfaceVariant).border(1.dp,c.outline,railHeaderShape)
                        .clickable { railEnvDialog=true }
                        .padding(horizontal=2.dp,vertical=5.dp),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        val railIconShape=RoundedCornerShape(11.dp)
                        Box(Modifier.size(38.dp).clip(railIconShape).background(c.surfaceVariant)
                            .border(1.dp,c.outline,railIconShape),contentAlignment=Alignment.Center) {
                            // VF-5: le logo de l'établissement, quand il est
                            // défini, tient lieu d'emblème dans le rail.
                            if(!currentStore?.logoPath.isNullOrBlank())StoreLogoImage(currentStore!!.logoPath,Modifier.size(30.dp))
                            else Image(painterResource(sectorIcons[railSector]),null,Modifier.size(26.dp))
                        }
                        Text(sectorNames[railSector],fontSize=9.sp,lineHeight=11.sp,maxLines=2,
                            textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=c.onSurface,fontWeight=FontWeight.Bold)
                        Text(currentStore?.name ?: shop,fontSize=9.sp,lineHeight=11.sp,maxLines=2,
                            textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=c.onSurfaceVariant)
                        if(modeConfig?.mode==ModePolicy.DisplayMode.EXPERT)
                            Text(androidx.compose.ui.res.stringResource(R.string.ui_abc34bf67038),fontSize=9.sp,lineHeight=11.sp,fontWeight=FontWeight.Bold,color=c.primary)
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_012e2748d600),fontSize=10.sp,lineHeight=11.sp,color=c.onSurfaceVariant)
                    }
                    HorizontalDivider(color=c.outlineVariant,thickness=1.dp,modifier=Modifier.padding(vertical=10.dp))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        // Refonte, Chantier 1 : le rail lit la table
                        // canonique EN ENTIER et dans son ordre (la même
                        // hiérarchie que le volet) — « Mon équipe & mes
                        // boutiques » n'est plus épinglé en double en bas ;
                        // seul Verrouiller reste une action de bas de rail.
                        destinations.forEach { item ->
                            val shown=if(item.page==13) item.copy(title=sectorNames[railSector],icon=sectorIcons[railSector]) else item
                            OpalineNavItem(shown,page==item.page,{onPage(item.page)},Modifier.fillMaxWidth().heightIn(min=if(labelledRail)48.dp else 64.dp),labelled=labelledRail)
                        }
                    }
                    HorizontalDivider(color=c.outlineVariant,thickness=1.dp,modifier=Modifier.padding(vertical=10.dp))
                    if(onLock!=null)OpalineRailAction(R.drawable.ic_lock,"Verrouiller",onLock)
                }
                if(railEnvDialog)OpalineEnvironmentPicker(stores=stores,currentStore=currentStore,uncoveredSectors=uncoveredSectors,
                    coveredSectors=coveredSectors,canCreateStore=canCreateStore,
                    onCreateStore={sector -> railEnvDialog=false; onCreateStore(sector)},
                    onDismiss={railEnvDialog=false},onSelect={store -> railEnvDialog=false; selectStore(store)})
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                // Work header (owner's layout): left group — the drawer button
                // as three bare bars at the EXTREME left, against the edge
                // (phone; the owner cancelled the little square), the lock in
                // its circle right next to it, then the visible back button
                // (every secondary screen, R1) — the whole left group sits as
                // far left as the bars. Right group — on the phone the owner
                // swapped the two: the search loupe first, then the alerts
                // bell where the loupe used to be (the tablet keeps its
                // original order, bell then loupe, lock last).
                // No name, no store name, no environment control here — those
                // live in the drawer / rail.
                Row(Modifier.fillMaxWidth().background(c.surface).height(if(tablet)64.dp else 52.dp)
                    .padding(start=if(tablet)17.dp else 2.dp,end=17.dp,top=6.dp,bottom=6.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                    if(!tablet) {
                        Box(Modifier.testTag("phone-menu-button").size(38.dp)
                            .clickable { drawerOpen=true },
                            contentAlignment=Alignment.Center) {
                            OpalineHaloIcon(R.drawable.ic_menu,23.dp,haloScale=1.5f,contentDescription="Menu")
                        }
                    }
                    if(!tablet && onLock!=null) {
                        // Smartphone only: the lock sits in the left group, in its
                        // circle, right next to the drawer button. On tablet it
                        // keeps its T3 place in the right group (see below).
                        IconButton(onClick=onLock,modifier=Modifier.testTag("header-lock").size(38.dp).border(1.dp,c.outline,CircleShape)) {
                            OpalineHaloIcon(R.drawable.ic_lock,23.dp,haloScale=1.5f,contentDescription="Verrouiller")
                        }
                    }
                    if(showBack) {
                        IconButton(onClick=onBack,modifier=Modifier.testTag("header-back").size(38.dp).border(1.dp,c.outline,CircleShape)) {
                            OpalineHaloIcon(R.drawable.ic_arrow,23.dp,modifier=Modifier.graphicsLayer { rotationZ=180f },haloScale=1.5f,contentDescription="Retour")
                        }
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_ef23a5940244),fontSize=12.sp,fontWeight=FontWeight.SemiBold,color=c.onSurface)
                    }
                    if(!tablet) {
                        // Refonte, Chantier 1 (Charte N4, test N3) : volet
                        // fermé, on sait où l'on est — le nom de la page
                        // courante vit dans l'en-tête du téléphone (la
                        // tablette le lit déjà sur son rail permanent).
                        // Page 13 = le nom du métier courant, comme dans
                        // les menus. Aucun nom inconnu : pas de titre.
                        val headerTitle=if(page==13)sectorNames[(currentStore?.sector ?: 0).coerceIn(0,4)]
                            else destinations.firstOrNull { it.page==page }?.title ?: ""
                        if(headerTitle.isNotBlank())Text(headerTitle,fontSize=15.sp,lineHeight=19.sp,
                            fontWeight=FontWeight.SemiBold,color=c.onSurface,maxLines=1,
                            overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                    }
                    if(tablet && onLock!=null) {
                        IconButton(onClick=onLock,modifier=Modifier.testTag("header-lock").size(38.dp).border(1.dp,c.outline,CircleShape)) {
                            OpalineHaloIcon(R.drawable.ic_lock,23.dp,haloScale=1.5f,contentDescription="Verrouiller")
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    // Phone: loupe and bell swapped (owner's correction) —
                    // the loupe stands where the bell was, the bell closes
                    // the row where the loupe used to be.
                    if(!tablet) {
                        IconButton(onClick=onSearch,modifier=Modifier.testTag("global-search").size(38.dp).border(1.dp,c.outline,CircleShape)) {
                            OpalineHaloIcon(R.drawable.ic_search,23.dp,haloScale=1.5f,contentDescription="Rechercher")
                        }
                    }
                    if(AccessPolicy.pageAllowed(9,rights)) {
                        IconButton(onClick=onAlerts,modifier=Modifier.testTag("header-alerts").size(38.dp).border(1.dp,c.outline,CircleShape)) {
                            OpalineHaloIcon(R.drawable.ic_alerts,23.dp,haloScale=1.5f,contentDescription="Alertes")
                        }
                    }
                    if(tablet) {
                        IconButton(onClick=onSearch,modifier=Modifier.testTag("global-search").size(38.dp).border(1.dp,c.outline,CircleShape)) {
                            OpalineHaloIcon(R.drawable.ic_search,23.dp,haloScale=1.5f,contentDescription="Rechercher")
                        }
                    }

                }
                HorizontalDivider(color=c.outlineVariant,thickness=1.dp)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().imePadding()) {
                    CompositionLocalProvider(LocalOpalineWindowWidth provides maxWidth,LocalOpalineWindowHeight provides maxHeight) {
                        Column(Modifier.fillMaxSize(),content=content)
                    }
                }
                if(!tablet && cartCount>0 && page!=1) {
                    // No permanent navigation bar on phone (the drawer owns
                    // navigation); only this contextual strip survives, and
                    // only while a sale is in progress, so the cashier can
                    // resume it from anywhere.
                    val shape=RoundedCornerShape(50.dp)
                    Row(Modifier.testTag("phone-cart-strip").padding(start=10.dp,end=10.dp,bottom=6.dp,top=4.dp)
                        .clip(shape).background(c.surface)
                        .border(1.dp,c.outline,shape)
                        .clickable { onPage(1) }.padding(horizontal=15.dp,vertical=10.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        Text(if(cartCount==1)"1 ligne en cours" else "$cartCount lignes en cours",fontSize=11.sp,modifier=Modifier.weight(1f))
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_10e502dfd65d),fontSize=11.sp,color=c.primary,fontWeight=FontWeight.Bold)
                    }
                }
            }
        }
            if(!tablet) {
                // Sliding left drawer: scrim + panel above the whole shell.
                // Tapping the scrim, pressing Back or choosing a destination
                // closes it; nothing of it remains on screen while closed.
                BackHandler(enabled=drawerOpen) { drawerOpen=false }
                AnimatedVisibility(visible=drawerOpen,enter=fadeIn(),exit=fadeOut()) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=0.45f))
                        .clickable { drawerOpen=false })
                }
                AnimatedVisibility(visible=drawerOpen,
                    enter=slideInHorizontally { -it }+fadeIn(),
                    exit=slideOutHorizontally { -it }+fadeOut()) {
                    OpalinePhoneDrawer(page=page,shop=shop,currentStore=currentStore,
                        userName=userName,userRole=userRole,
                        stores=stores,uncoveredSectors=uncoveredSectors,onSelectStore=selectStore,onLock=onLock,
                        coveredSectors=coveredSectors,canCreateStore=canCreateStore,
                        onCreateStore={sector -> drawerOpen=false; onCreateStore(sector)},
                        onNavigate={ drawerOpen=false; onPage(it) })
                }
            }
    }
    }
}

/**
 * Modification n° 16 (retour du propriétaire, 22 nov. 2026) : le
 * commerce actif du sélecteur d'environnements n'est plus marqué par
 * le fond plein jaune de sa ligne — un CONTOUR tout autour de
 * l'élément, DE LA MÊME COULEUR (la couleur « active » de la palette,
 * portée par primaryContainer : celle qui peignait l'ancien fond),
 * et qui CLIGNOTE : pulsation douce et régulière de l'opacité
 * (battement d'environ 1 s, jamais agressif), pour montrer que c'est
 * le commerce sélectionné.
 */
@Composable private fun Modifier.activeStoreOutline(shape: RoundedCornerShape): Modifier {
    val transition=rememberInfiniteTransition(label="active-store-outline")
    val alpha by transition.animateFloat(initialValue=0.60f,targetValue=1f,
        animationSpec=infiniteRepeatable(animation=tween(durationMillis=1200,easing=FastOutSlowInEasing),
            repeatMode=RepeatMode.Reverse),label="active-store-alpha")
    val color=MaterialTheme.colorScheme.primaryContainer
    return this.border(3.dp,color.copy(alpha=alpha),shape)
}

@Composable private fun OpalineEnvironmentRow(icon: Int,title: String,subtitle: String?,current: Boolean,onClick: (()->Unit)?) {
    val c=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(18.dp)
    // Modification n° 16 : la ligne du commerce actif perd son fond
    // plein — elle garde le fond discret des autres lignes et reçoit
    // le contour clignotant de la couleur active (voir ci-dessus).
    var rowModifier=Modifier.fillMaxWidth().clip(shape)
        .background(c.surfaceVariant.copy(alpha=0.45f))
    rowModifier=if(current)rowModifier.activeStoreOutline(shape)
        else rowModifier.border(1.dp,c.outline,shape)
    if(onClick!=null)rowModifier=rowModifier.clickable(onClick=onClick)
    Row(rowModifier.padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        val iconShape=RoundedCornerShape(12.dp)
        Box(Modifier.size(40.dp).clip(iconShape).background(c.surface).border(1.dp,c.outline,iconShape),contentAlignment=Alignment.Center) {
            Image(painterResource(icon),null,Modifier.size(26.dp))
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(title,fontSize=13.sp,fontWeight=FontWeight.Bold,color=c.onSurface)
            if(subtitle!=null)Text(subtitle,fontSize=11.sp,color=c.onSurfaceVariant)
        }
        // Active environment is indicated by its outline only.
    }
}

/**
 * Environment presentation screen — modification n° 4 du propriétaire :
 * les cinq métiers en GRANDES TUILES CARRÉES, grille adaptative (2 par
 * ligne en portrait, 3 en paysage / grand écran), image cartoon et nom
 * sur chaque tuile. Défaut n° 1 corrigé ici
 * même : avant, seules les lignes de boutiques sous chaque bande étaient
 * cliquables — la carte du métier ne l'était pas, et un métier sans
 * boutique n'offrait aucune cible, donc le clic ne faisait RIEN. Désormais
 * CHAQUE tuile est cliquable et produit un effet visible dans chaque cas :
 * métier avec une boutique → bascule selon la dynamique de l'hôte
 * (propriétaire : entrée directe ; employé vers un autre environnement :
 * identification) ; métier avec plusieurs boutiques → la liste des
 * boutiques s'ouvre sous la grille ; métier couvert sans boutique →
 * création proposée au propriétaire (formulaire du métier pré-sélectionné),
 * message clair pour l'employé ; métier non couvert → le message de
 * licence s'affiche dans l'écran. La boutique courante porte le badge
 * « Actuel » et son appui referme simplement l'écran. Aucun clic mort.
 */
@Composable fun OpalineEnvironmentPicker(stores: List<StoreAccess>,currentStore: StoreAccess?,
    onDismiss: ()->Unit,onSelect: (StoreAccess)->Unit,
    /** VF-8 (STEVE-22) : métiers ayant des boutiques, mais aucune couverte par la licence. */
    uncoveredSectors: Set<Int> = emptySet(),
    /** Défaut n° 1 : secteurs couverts par la licence (null = pas de restriction connue, période d'essai). */
    coveredSectors: Set<Int>? = null,
    /** Défaut n° 1 : la session peut-elle créer un établissement (propriétaire) ? */
    canCreateStore: Boolean = false,
    /** Défaut n° 1 : ouvrir le flux de création d'établissement, métier pré-sélectionné. */
    onCreateStore: (Int)->Unit = {}) {
    val c=MaterialTheme.colorScheme
    val currentSector=currentStore?.sector?.coerceIn(0,4)
    var notice by remember { mutableStateOf<String?>(null) }
    var expandedSector by remember { mutableStateOf<Int?>(null) }
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize(),color=c.background,contentColor=c.onSurface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(start=20.dp,end=8.dp,top=14.dp,bottom=6.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_b7c93a0a26b0),fontSize=20.sp,lineHeight=25.sp,fontWeight=FontWeight.Bold)
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_18f4af66c30d),fontSize=12.sp,color=c.onSurfaceVariant)
                    }
                    IconButton(onClick=onDismiss) {
                        Image(painterResource(R.drawable.ic_close),"Fermer",Modifier.size(22.dp))
                    }
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal=16.dp,vertical=8.dp),
                    verticalArrangement=Arrangement.spacedBy(14.dp)) {
                    notice?.let { message ->
                        OpalineCard(Modifier.fillMaxWidth()) {
                            Text(message,fontSize=12.sp,lineHeight=17.sp,color=c.onSurface)
                            TextButton(onClick={notice=null}) {Text(androidx.compose.ui.res.stringResource(R.string.ui_4b5987eb0427))}
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        // Grille adaptative : 2 tuiles par ligne en
                        // portrait (téléphone et tablette portrait),
                        // 3 par ligne en paysage / grand écran.
                        val columns=if(maxWidth>maxHeight)3 else 2
                        Column(verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            sectorNames.indices.chunked(columns).forEach { rowSectors ->
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                                    rowSectors.forEach { sector ->
                                        val sectorStores=stores.filter {it.sector.coerceIn(0,4)==sector}
                                        val notCovered=sector!=currentSector &&
                                            (sector in uncoveredSectors ||
                                                (coveredSectors!=null && sector !in coveredSectors))
                                        OpalineEnvironmentTile(sector,sectorStores.size,
                                            sectorStores.singleOrNull()?.name,
                                            isCurrent=sector==currentSector,notCovered=notCovered,
                                            canCreate=canCreateStore,
                                            modifier=Modifier.weight(1f)) {
                                            when {
                                                // Non couvert : le message de
                                                // licence, jamais un clic mort.
                                                notCovered -> notice=
                                                    if(sector in uncoveredSectors)
                                                        "Métier non couvert par votre licence : vos établissements de ce métier sont bien là, mais la licence ne les couvre pas. Renouvelez-la pour les rouvrir."
                                                    else "Métier non couvert par votre licence : la licence actuelle ne couvre pas ce métier. Ajoutez-la pour y entrer."
                                                // Une boutique : la bascule,
                                                // avec la dynamique de l'hôte
                                                // (directe ou identification).
                                                sectorStores.size==1 -> onSelect(sectorStores.first())
                                                // Plusieurs boutiques : le
                                                // choix s'ouvre sous la grille.
                                                sectorStores.size>1 -> {
                                                    expandedSector=if(expandedSector==sector)null else sector
                                                    notice=null
                                                }
                                                // Aucune boutique, métier
                                                // couvert : la création pour
                                                // le propriétaire…
                                                canCreateStore -> onCreateStore(sector)
                                                // …un message clair pour
                                                // l'employé sans ce droit.
                                                else -> notice="Aucun établissement dans ce métier pour le moment. La création d'un établissement est réservée au propriétaire : demandez-lui d'ouvrir ce métier pour vous."
                                            }
                                        }
                                    }
                                    repeat(columns-rowSectors.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                    expandedSector?.let { sector ->
                        val sectorStores=stores.filter {it.sector.coerceIn(0,4)==sector}
                        if(sectorStores.size>1) {
                            Text("Établissements · ${sectorNames[sector]}",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                            sectorStores.forEach { store ->
                                val isCurrent=store.id==currentStore?.id
                                OpalineEnvironmentRow(sectorIcons[sector],store.name,"Code ${store.code}",isCurrent,
                                    { onSelect(store) })
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

/**
 * Une grande tuile carrée d'environnement (modification n° 4) : l'image
 * cartoon du métier remplit la tuile, le nom et l'état se lisent sur le
 * voile du bas — badge « Actuel », mention « non couvert », nombre de
 * boutiques ou invitation à créer. La tuile ENTIÈRE est la cible du clic
 * (défaut n° 1) ; le parent décide de l'effet selon le cas.
 */
@Composable private fun OpalineEnvironmentTile(sector: Int,storeCount: Int,onlyStoreName: String?,
    isCurrent: Boolean,notCovered: Boolean,canCreate: Boolean,modifier: Modifier = Modifier,
    onClick: ()->Unit) {
    val c=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(22.dp)
    // Modification n° 16 : la tuile du métier du commerce actif reçoit
    // le même contour clignotant que la ligne du commerce actif, à la
    // place de sa bordure fixe — le badge « Actuel » reste.
    val tileModifier=modifier.aspectRatio(1f).clip(shape).background(c.surface)
        .let { base -> if(isCurrent)base.activeStoreOutline(shape) else base.border(1.dp,c.outline,shape) }
        .clickable(onClick=onClick)
    Box(tileModifier) {
        Image(painterResource(sectorImages[sector]),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            listOf(Color.Transparent,Color.Black.copy(alpha=0.55f)))))
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp),
            verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(sectorNames[sector],fontSize=16.sp,lineHeight=20.sp,
                    fontWeight=FontWeight.Bold,color=Color.White)
                // No vertical or text badge for the current environment.
            }
            Text(when {
                notCovered -> "Métier non couvert par votre licence"
                storeCount>1 -> "$storeCount établissements · touchez pour choisir"
                storeCount==1 -> onlyStoreName ?: ""
                canCreate -> "Aucun établissement · touchez pour en créer un"
                else -> "Aucun établissement"
            },fontSize=11.sp,lineHeight=14.sp,color=Color.White.copy(alpha=0.92f),maxLines=2)
        }
    }
}

// Every destination at one flat level for the phone drawer, grouped under
// plain section titles: the owner wants functions out of nested sub-menus.
// Refonte, Chantier 0 (Charte N1/M1) : les sections ne redéfinissent
// plus les destinations — elles RÉFÉRENCENT la table unique
// `destinations` ci-dessus, pour qu'un écran porte un seul nom et une
// seule icône partout (rail, volet, et demain toute navigation).
// Refonte, Chantier 1 (Charte §4 bis, §5, H1) : le regroupement lui-même
// est repensé pour que la hiérarchie se LISE dans la structure —
// « Au quotidien » ne contient que les gestes de tous les jours (les
// mêmes que les bulles de l'accueil), « Le commerce » les objets du
// métier, « Suivi » ce qui demande attention ou se consulte, « Ma
// boutique » la maison (métier, équipe, réglages, verrouillage). Fini
// la section à un seul item (« Mes clients ») et le titre sans verbe ni
// objet (« Piloter », écart M7) ; l'ordre relatif des destinations
// reste celui de la table canonique, comme sur le rail.
private fun destinationOf(page: Int): OpalineDestination = destinations.first { it.page==page }
private val drawerSections: List<Pair<String,List<OpalineDestination>>> = listOf(
    "Au quotidien" to listOf(
        destinationOf(0),destinationOf(1),destinationOf(16),destinationOf(2),destinationOf(3)),
    "Le commerce" to listOf(
        destinationOf(8),destinationOf(17),destinationOf(6),destinationOf(4),destinationOf(15)),
    "Suivi" to listOf(
        destinationOf(9),destinationOf(7),destinationOf(5)),
    "Ma boutique" to listOf(
        destinationOf(13),destinationOf(14),destinationOf(10)))

/**
 * Drawer sections visible for a rights set (pages filtered by
 * AccessPolicy.pageAllowed, empty sections hidden). The drawer must NEVER
 * open empty: if the rights plumbing ever yields nothing at all, fall back
 * to the full unfiltered sections rather than showing a blank panel.
 */
internal fun visibleDrawerSections(rights: Set<String>): List<Pair<String,List<OpalineDestination>>> =
    visibleDrawerSections(rights,null)

/**
 * Same filtering, with the store's Standard/Expert configuration applied on
 * top of the rights (MOD-001): an Expert destination disappears in Standard
 * mode unless the owner carved it into the permanent selection. A null
 * config filters by rights only.
 */
internal fun visibleDrawerSections(rights: Set<String>,config: ModePolicy.StoreModeConfig?): List<Pair<String,List<OpalineDestination>>> {
    val filtered=drawerSections
        .map { (title,items) -> title to items.filter { ModePolicy.pageVisible(it.page,rights,config) } }
        .filter { it.second.isNotEmpty() }
    return filtered.ifEmpty { drawerSections }
}

@Composable private fun OpalineDrawerItem(item: OpalineDestination, selected: Boolean, onClick: () -> Unit) {
    val c=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(30.dp)
    val itemModifier=Modifier.fillMaxWidth().clip(shape)
        .background(if(selected)c.primaryContainer else Color.Transparent)
    Row(itemModifier.clickable(onClick=onClick).padding(horizontal=12.dp,vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        OpalineHaloIcon(item.icon,24.dp)
        // Drawer menu texts one notch larger (owner's correction); the
        // layout itself is validated and does not move.
        Text(item.title,fontSize=14.sp,lineHeight=18.sp,maxLines=1,overflow=TextOverflow.Ellipsis,
            color=if(selected)c.onPrimaryContainer else c.onSurface,
            fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium,
            modifier=Modifier.weight(1f))
        // An Expert destination that stays visible carries its sober marker.
        if(ModePolicy.expertPageCapability(item.page)!=null && LocalOpalineModeConfig.current!=null)ExpertBadge()
    }
}

@Composable private fun OpalinePhoneDrawer(page: Int, shop: String, currentStore: StoreAccess?,
    userName: String, userRole: String, stores: List<StoreAccess> = emptyList(),
    uncoveredSectors: Set<Int> = emptySet(),
    coveredSectors: Set<Int>? = null, canCreateStore: Boolean = false,
    onCreateStore: (Int)->Unit = {},
    onSelectStore: (StoreAccess)->Unit = {}, onLock: (()->Unit)? = null, onNavigate: (Int)->Unit) {
    val c=MaterialTheme.colorScheme
    val rights=LocalOpalineRights.current
    val sections=visibleDrawerSections(rights,LocalOpalineModeConfig.current)
    val shape=RoundedCornerShape(topEnd=25.dp,bottomEnd=25.dp)
    Column(Modifier.testTag("phone-drawer").width(300.dp).fillMaxHeight()
        .background(c.surface,shape)
        .border(1.dp,c.outline,shape)
        .verticalScroll(rememberScrollState()).padding(horizontal=14.dp,vertical=18.dp),
        verticalArrangement=Arrangement.spacedBy(4.dp)) {
        // Drawer header (owner's specification): the environment switcher
        // lives here — the current trade's icon and name, the current store
        // JUST BELOW it. The block is a real button (chevron always
        // shown) and ALWAYS opens the trade presentation
        // screen — with a single store it used to sit inert, which the
        // owner reported as "I don't see it".
        var envDialog by remember { mutableStateOf(false) }
        val drawerSector=(currentStore?.sector ?: 0).coerceIn(0,4)
        val headerShape=RoundedCornerShape(13.dp)
        Column(Modifier.fillMaxWidth().clip(headerShape)
            .background(c.surfaceVariant).border(1.dp,c.outline,headerShape)
            .clickable { envDialog=true }
            .padding(horizontal=8.dp,vertical=7.dp),
            verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                val iconShape=RoundedCornerShape(11.dp)
                Box(Modifier.size(38.dp).clip(iconShape).background(c.surface)
                    .border(1.dp,c.outline,iconShape),contentAlignment=Alignment.Center) {
                    // VF-5: le logo de l'établissement, quand il est défini,
                    // tient lieu d'emblème dans l'en-tête du volet.
                    if(!currentStore?.logoPath.isNullOrBlank())StoreLogoImage(currentStore!!.logoPath,Modifier.size(30.dp))
                    else Image(painterResource(sectorIcons[drawerSector]),null,Modifier.size(26.dp))
                }
                Text(sectorNames[drawerSector],fontSize=14.sp,lineHeight=17.sp,fontWeight=FontWeight.Bold,
                    color=c.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                Text(androidx.compose.ui.res.stringResource(R.string.ui_012e2748d600),fontSize=14.sp,color=c.onSurfaceVariant)
            }
            Text(currentStore?.name ?: shop,fontSize=12.sp,lineHeight=15.sp,color=c.onSurfaceVariant,
                maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        if(envDialog)OpalineEnvironmentPicker(stores=stores,currentStore=currentStore,uncoveredSectors=uncoveredSectors,
            coveredSectors=coveredSectors,canCreateStore=canCreateStore,
            onCreateStore={sector -> envDialog=false; onCreateStore(sector)},
            onDismiss={envDialog=false},onSelect={store -> envDialog=false; onSelectStore(store)})
        if(userName.isNotBlank()) {
            Row(Modifier.padding(top=6.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(userName,fontSize=12.sp,fontWeight=FontWeight.SemiBold,color=c.onSurface,
                    maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                if(userRole.isNotBlank()) Text(userRole,fontSize=10.sp,color=c.onSurfaceVariant,maxLines=1)
                // Discreet current-mode marker (MOD-001): shown only in Expert mode.
                if(LocalOpalineModeConfig.current?.mode==ModePolicy.DisplayMode.EXPERT)
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_ec27d22a04ba),fontSize=10.sp,fontWeight=FontWeight.Bold,color=c.primary,maxLines=1)
            }
        }
        HorizontalDivider(color=c.outlineVariant,thickness=1.dp,modifier=Modifier.padding(vertical=10.dp))
        sections.forEach { (title,items) ->
            // Refonte, Chantier 1 : titres de section en casse normale et
            // corps lisible (les 10 sp en capitales forcées de l'héritage
            // se lisaient mal) — le titre dit le groupe, simplement.
            Text(title,fontSize=12.sp,lineHeight=16.sp,fontWeight=FontWeight.SemiBold,
                color=c.onSurfaceVariant,modifier=Modifier.padding(start=12.dp,top=8.dp,bottom=4.dp))
            items.forEach { item ->
                val shown=if(item.page==13) item.copy(title=sectorNames[drawerSector],icon=sectorIcons[drawerSector]) else item
                OpalineDrawerItem(shown,page==item.page) { onNavigate(item.page) }
            }
            // Session lock lives in "Ma boutique", with the account entries.
            if(title=="Ma boutique" && onLock!=null) {
                OpalineDrawerItem(OpalineDestination(-1,"Verrouiller",R.drawable.ic_lock),false) { onLock() }
            }
        }
    }
}

@Composable private fun OpalineHero(state: LocalSnapshot, sector: Int, p: OpalinePalette, compact: Boolean, onSale: ()->Unit) {
    val shape=RoundedCornerShape(30.dp)
    // Snapshot currently exposes the latest 100 invoices: do not label this as all-time turnover.
    val paid=state.invoices.sumOf { it.optLong("paid",0L) }
    // Refonte, Chantier 1 (Charte E1/E3) : la tuile est ramenée à sa
    // juste taille — elle porte UN chiffre et LE geste « Vendre » ; à
    // 148–210 dp (contre 164–265 dp hérités), l'espace rendu sert la
    // tâche : les priorités de l'accueil remontent dans le champ de
    // vision du téléphone.
    Box(Modifier.testTag("home-hero").fillMaxWidth().height(if(compact && LocalConfiguration.current.screenHeightDp<660)148.dp else if(compact)168.dp else 210.dp)
        .clip(shape).background(p.hero).border(1.dp,MaterialTheme.colorScheme.outline,shape)) {
        // CP-OP11 .heroart, resserré par la modification n° 5 du
        // propriétaire : la transition complète tient dans la PREMIÈRE
        // MOITIÉ de la tuile — à partir du milieu, l'image est nette et
        // sans voile de couleur. L'image couvre donc 62 % de la largeur
        // (elle démarre à 38 %) et son masque DstIn achève le fondu à
        // 0,19 de sa largeur, soit 49,8 % de la tuile ; le dégradé de la
        // couleur hero, lui, tombe à zéro à 50 % juste. Avant : image
        // 48 %, masque jusqu'à 0,34 (≈ 68 % de la tuile) et couleur encore
        // présente à 13 % au bord droit. L'opacité uniforme .82 de la
        // charte est conservée (ce n'est pas un dégradé).
        // Isolate the mask to the photo so that figures and background are never erased.
        Image(painterResource(sectorImages[sector]),null,
            Modifier.fillMaxHeight().fillMaxWidth(0.62f).align(Alignment.CenterEnd)
                .graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen;alpha=0.82f }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.horizontalGradient(0f to Color.Transparent,0.19f to Color.Black,1f to Color.Black),blendMode=BlendMode.DstIn)
                },contentScale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to p.hero,
            0.32f to p.hero.copy(alpha=0.95f),0.5f to p.hero.copy(alpha=0f))))
        Column(Modifier.fillMaxSize().padding(if(compact)16.dp else 22.dp),verticalArrangement=Arrangement.SpaceBetween) {
            // Le nom du métier en micro-libellé a disparu : l'image de la
            // tuile et le motif d'environnement le portent déjà (E1 —
            // aucun élément qui ne sert pas la tâche).
            Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_e5a0d84131e8),fontSize=9.sp,letterSpacing=0.8.sp,color=Color(0xfffff9ed))
                Row(verticalAlignment=Alignment.Bottom) {
                    Text(java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(paid),
                        fontFamily=FontFamily.Serif,fontSize=if(compact)32.sp else 40.sp,color=Color(0xfffff8e9),maxLines=1,modifier=Modifier.weight(1f))
                    Text(" "+LocaleSettingsHolder.currencySymbol,fontSize=10.sp,color=Color(0xfffff8e9),modifier=Modifier.padding(bottom=5.dp))
                }
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text((if(state.invoices.size==1)"1 facture récente" else "${state.invoices.size} factures récentes")+"\nHors règlements ultérieurs",fontSize=10.sp,lineHeight=14.sp,
                    color=Color(0xfffff4d8),modifier=Modifier.weight(1f))
                Surface(onClick=onSale,shape=RoundedCornerShape(13.dp),color=Color(0xfffffaf0),contentColor=p.hero) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_329c5f111ac8),fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(horizontal=13.dp,vertical=10.dp))
                }
            }
        }
    }
}

@Composable private fun OpalineActions(onPage: (Int)->Unit) {
    val colors=MaterialTheme.colorScheme
    val rights=LocalOpalineRights.current
    val mode=LocalOpalineModeConfig.current
    data class Bubble(val title:String,val page:Int,val icon:Int,val tag:String)
    val bubbles=listOf(
        Bubble("Vendre",1,R.drawable.ic_sale,"quick-1"),
        Bubble("Achats",16,R.drawable.ic_buy,"quick-16"),
        Bubble("Caisse",3,R.drawable.ic_cash,"quick-3"),
        Bubble("Stock",2,R.drawable.ic_stock,"quick-2")
    ).filter { ModePolicy.pageVisible(it.page,rights,mode) }
    if(bubbles.isEmpty())return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale=androidx.compose.ui.platform.LocalDensity.current.fontScale
        val columns=if(maxWidth<300.dp || (fontScale>=1.35f && maxWidth<480.dp)) 2 else 4
        val gap=if(maxWidth>=480.dp)16.dp else 12.dp
        val slot=(maxWidth-gap*(columns-1))/columns
        val bubbleSize=minOf(if(maxWidth>=480.dp)100.dp else 88.dp,slot)
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(gap)) {
            for (row in bubbles.chunked(columns)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(gap)) {
                    for (item in row) {
                        Column(Modifier.weight(1f).fillMaxHeight().testTag(item.tag)
                            .clickable(role=androidx.compose.ui.semantics.Role.Button) { onPage(item.page) }
                            .padding(vertical=4.dp),
                            verticalArrangement=Arrangement.spacedBy(8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            Box(Modifier.size(bubbleSize).clip(CircleShape).background(colors.surface)
                                .border(1.dp,colors.outline,CircleShape),contentAlignment=Alignment.Center) {
                                OpalineHaloIcon(item.icon,if(bubbleSize>=80.dp)36.dp else 30.dp)
                            }
                            Text(item.title,style=MaterialTheme.typography.labelLarge,
                                textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=colors.onSurface,fontWeight=FontWeight.SemiBold)
                        }
                    }
                    repeat(columns-row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable private fun OpalineMetrics(state: LocalSnapshot, onPage: (Int)->Unit, columns: Int = 2, compact: Boolean = false) {
    // Refonte, Chantier 1 (Charte E3/N5) : fini les compteurs
    // décoratifs. Deux des quatre cartes héritées répétaient une
    // information déjà portée ailleurs sur ce même écran — « Factures
    // récentes » doublait le compteur du Hero, « Lots à statuer » était
    // repris par « Vos priorités » et par « À traiter » : elles sont
    // retirées. Les deux compteurs conservés AGISSENT : toute la carte
    // est la cible (chevron visible) et mène à l'écran où l'on agit
    // sur le chiffre.
    data class Metric(val value: String,val label: String,val icon: Int,val page: Int)
    val values=listOf(
        Metric(state.customers.size.toString(),"Clients",R.drawable.ic_clients,6),
        Metric(state.stock.count { it.available>0 }.toString(),"Lots disponibles",R.drawable.ic_stock,2))
    val width=LocalOpalineWindowWidth.current.value.toDouble()
    val font=androidx.compose.ui.platform.LocalDensity.current.fontScale.toDouble()
    val count=ViewportPolicy.metricColumns(width,font,columns)
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        values.chunked(count).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                row.forEach { metric ->
                    OpalineCard(Modifier.weight(1f).fillMaxHeight().heightIn(min=if(compact)92.dp else 104.dp),
                        padding=if(compact)13.dp else 16.dp, density=OpalineCardDensity.COMPACT,
                        onClick={onPage(metric.page)}) {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            Image(painterResource(metric.icon),null,Modifier.size(22.dp))
                            Spacer(Modifier.weight(1f))
                            Text(androidx.compose.ui.res.stringResource(R.string.ui_7bb37df5cb36),fontSize=18.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(metric.value,fontSize=24.sp,fontWeight=FontWeight.SemiBold)
                        Text(metric.label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                repeat(count-row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Environment backdrop (owner's corrected directive): NO photo. A line-art
 * motif of the current trade — outline only, like a very large unfilled icon —
 * spanning the FULL WIDTH of the screen at the top, barely visible, tinted
 * with the sector accent (the scheme primary). Same treatment on the sign-in
 * screen and the home, phone and tablet alike; the T1 radial sector wash
 * underneath stays. Alpha stays very low so readability never suffers.
 */
@Composable fun OpalineSectorBackdrop(sector: Int, modifier: Modifier = Modifier) {
    val c=MaterialTheme.colorScheme
    val dark=c.background.luminance()<0.45f
    Image(painterResource(sectorMotifs[sector.coerceIn(0,4)]),null,
        modifier.graphicsLayer { alpha=if(dark)0.11f else 0.07f },
        colorFilter=ColorFilter.tint(c.primary),contentScale=ContentScale.FillWidth)
}

@Composable fun OpalineHome(state: LocalSnapshot, owner: String, sector: Int, appearance: Int, dark: Boolean, onPage: (Int)->Unit) {
    val p=opalinePalette(appearance,dark)
    Box(Modifier.fillMaxWidth()) {
        // Environment backdrop: the trade's line-art motif across the full
        // width, behind the content (see OpalineSectorBackdrop).
        OpalineSectorBackdrop(sector,Modifier.fillMaxWidth().align(Alignment.TopCenter))
        val windowWidth=LocalOpalineWindowWidth.current
        val phone=!isWorkbenchTablet() || windowWidth<600.dp
        val medium=!ViewportPolicy.twoPanels(windowWidth.value.toDouble(),LocalOpalineWindowHeight.current.value.toDouble(),
            androidx.compose.ui.platform.LocalDensity.current.fontScale.toDouble())
        Column(verticalArrangement=Arrangement.spacedBy(if(phone)10.dp else 18.dp)) {
            // No environment info line above the greeting (owner's
            // refinement): the home starts with "Bonjour" and the content.
            // Refonte, Chantier 1 (Charte E1) : le slogan « Le commerce,
            // sereinement. » a disparu — une phrase d'ambiance sans
            // action n'a pas sa place sur l'écran de travail.
            Text("Bonjour, $owner.",fontWeight=FontWeight.Bold,fontSize=if(phone)26.sp else 34.sp,lineHeight=32.sp)
            // Refonte, Chantier 1 (Charte N1, §5) : l'accueil a UNE
            // intention — « lancer le geste du moment et voir ce qui
            // attend ». Les deux panneaux portent donc leur vrai nom et
            // leur vrai rang : les PRIORITÉS (ce qui attend, principal)
            // d'abord, les dernières factures (suivi, secondaire) ensuite,
            // dans le même ordre sur les trois présentations.
            val prioritiesPanel: @Composable ()->Unit={
            OpalineCard(Modifier.fillMaxWidth()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_309a8622f292),fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                if(state.cash==null) TextButton(onClick={onPage(3)}) { Text(androidx.compose.ui.res.stringResource(R.string.ui_c81f48dce9b4)) }
                if(state.products.isEmpty()) TextButton(onClick={onPage(8)}) { Text(androidx.compose.ui.res.stringResource(R.string.ui_df233dab845a)) }
                if(state.stock.any { it.pending>0 }) TextButton(onClick={onPage(2)}) { Text(androidx.compose.ui.res.stringResource(R.string.ui_7e46d273bd28)) }
                if(state.receivables.isNotEmpty()) TextButton(onClick={onPage(6)}) { Text(androidx.compose.ui.res.stringResource(R.string.ui_7cf8758e9b25)) }
                if(state.cash!=null && state.products.isNotEmpty() && state.receivables.isEmpty() && state.stock.none { it.pending>0 })
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_1de004729fb0),fontSize=12.sp)
            }
            }
            val invoicesPanel: @Composable ()->Unit={
            OpalineCard(Modifier.fillMaxWidth()) {
                // Le titre dit le contenu réel (que des factures), et
                // chaque ligne porte son chevron : elle se touche, elle
                // ouvre « Mes factures » (Charte N5).
                Text(androidx.compose.ui.res.stringResource(R.string.ui_9f77df68a6e4),fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                if(state.invoices.isEmpty()) Text(androidx.compose.ui.res.stringResource(R.string.ui_ea80b5adc208),fontSize=12.sp,color=p.muted)
                state.invoices.take(3).forEach { invoice ->
                    Row(Modifier.fillMaxWidth().clickable { onPage(4) }.padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(invoice.optString("invoice").take(18),fontSize=12.sp,fontWeight=FontWeight.Bold)
                            Text(invoice.optString("customer").take(45),fontSize=10.sp,color=p.muted)
                        }
                        Text(moneyText(invoice.optLong("total")),fontSize=12.sp)
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_2c0b9cd234fb),fontSize=14.sp,color=p.muted)
                    }
                }
            }
            }
            // No explanatory text block on the home (owner's rule): explanations
            // live in Settings / legal notices, not on work screens.
            if(phone) {
                // No pagination on the phone home (owner's decision): one
                // scrolling column. Refonte, Chantier 1 : l'ordre est
                // celui du quotidien — Hero (le chiffre + Vendre), les
                // bulles, puis « Vos priorités » DANS le champ de vision
                // sans défilement (le Hero réduit et le slogan retiré
                // l'y ont fait remonter), les compteurs qui agissent,
                // et le suivi (dernières factures) en dernier.
                // OpalineViewport adds the floating down-arrow while the
                // column can still scroll.
                OpalineHero(state,sector,p,true,{onPage(1)})
                OpalineActions(onPage)
                prioritiesPanel()
                OpalineMetrics(state,onPage,compact=true)
                invoicesPanel()
            } else if(medium) {
                OpalineHero(state,sector,p,false,{onPage(1)})
                OpalineActions(onPage)
                OpalineMetrics(state,onPage,columns=2)
                OpalineTwoPanels(primary=prioritiesPanel,secondary=invoicesPanel)
            } else {
                OpalineHero(state,sector,p,false,{onPage(1)})
                OpalineActions(onPage)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            CompositionLocalProvider(LocalOpalineWindowWidth provides maxWidth) {
                                OpalineMetrics(state,onPage,columns=2)
                            }
                        }
                        invoicesPanel()
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        prioritiesPanel()
                    }
                }
            }
        }
    }
}


@Composable fun OpalineProduct(item: StockItem, enabled: Boolean, onAdd: ()->Unit, onOpen: (()->Unit)? = null) {
    // Refonte, Chantier 2 (Charte N3) : deux gestes distincts sur la
    // tuile — le « + » ajoute DIRECTEMENT 1 unité au prix du catalogue
    // (onAdd, aucun dialogue), et toucher le corps de la tuile ouvre le
    // dialogue de précision quantité/prix (onOpen, geste explicite,
    // jamais un passage obligé). onOpen null = comportement historique.
    OpalineCard(Modifier.fillMaxWidth().heightIn(min=230.dp),padding=12.dp,
        onClick=onOpen?.let { action -> { if(enabled) action() } }) {
        val imageShape=RoundedCornerShape(18.dp)
        Box(Modifier.fillMaxWidth().height(96.dp).clip(imageShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp,MaterialTheme.colorScheme.outline,imageShape),contentAlignment=Alignment.Center) {
            // VF-5: la photo du produit, quand elle existe, remplace le
            // symbole générique sur la tuile de vente. Fichier absent
            // (restauration) = retour discret au symbole, jamais d'erreur.
            // Refonte, Chantier 2 ter : chaîne de repli complète —
            // photo du produit → miniature de son type (niveau le plus
            // fin, résolue par le snapshot) → repère BoutiK en dernier
            // recours. Jamais un emplacement blanc.
            val photo=rememberPhotoBitmap(item.photoPath.ifBlank {null})
            val thumbRes=if(photo==null)ProductThumbs.resId(item.thumbSlug) else null
            if(photo!=null)Image(photo.asImageBitmap(),item.name,Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
            else if(thumbRes!=null)Image(painterResource(thumbRes),item.name,Modifier.fillMaxSize().padding(10.dp),contentScale=androidx.compose.ui.layout.ContentScale.Fit)
            else Image(painterResource(R.drawable.boutik_logo),null,Modifier.size(44.dp))
        }
        Text(item.name,fontSize=13.sp,lineHeight=19.sp,fontWeight=FontWeight.Bold)
        Text("${qtyText(item.available)} ${item.unit} disponibles",fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Text("${moneyText(item.price)} / ${item.unit}",Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.Bold)
            Button(onClick=onAdd,enabled=enabled,modifier=Modifier.size(48.dp)
                .semantics {contentDescription="Ajouter ${item.name}"},shape=CircleShape,contentPadding=PaddingValues(0.dp)) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_a318c24216de),fontSize=26.sp)
            }
        }
    }
}


