package cm.multicommerce.client

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import android.os.Build
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun OpalineHelp(label: String="En savoir plus",text: String) {
    var show by remember {mutableStateOf(false)}
    TextButton(onClick={show=true}) {Text(label)}
    if(show)OpalineDialog(onDismissRequest={show=false},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_79a44c26e0c1))},text={
        Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState())) {Text(text)}
    },confirmButton={TextButton(onClick={show=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_4b5987eb0427))}})
}
@Composable fun SecretField(value: String,onValue: (String)->Unit,label: String,numeric: Boolean=false) {
    OutlinedTextField(value=value,onValueChange={onValue(it.take(128))},label={Text(label)},singleLine=true,
        modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(10.dp),visualTransformation=PasswordVisualTransformation(),
        keyboardOptions=KeyboardOptions(keyboardType=if(numeric)KeyboardType.NumberPassword else KeyboardType.Password))
}
// Store code proposed from the shop name: letters of the shop, completed by
// the company, then digits — always exactly three characters, always editable.
private fun proposedStoreCode(shop: String,company: String): String {
    val letters=java.text.Normalizer.normalize("$shop $company",java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"),"").uppercase(java.util.Locale.ROOT).filter {it in 'A'..'Z' || it in '0'..'9'}
    return (letters+"100").take(3)
}

/**
 * Panneau de marque de l'écran d'identification et de première
 * configuration (rebranding BoutiK décidé par le propriétaire) : les
 * panneaux vectoriels officiels de la marque remplacent l'ancienne
 * présentation « une application, cinq métiers » et l'ancien nom.
 * Tablette : le panneau VERTICAL remplit la colonne prévue, en portrait
 * comme en paysage — l'image s'adapte à l'espace, sans aucun défilement.
 * Smartphone : le panneau HORIZONTAL remplit toute la zone du haut,
 * juste au-dessus de « Bienvenue chez vous » — le lettrage BoutiK y
 * remplace le nom, le logo au sac y remplace le carré à la fleur.
 * Modification n° 14 du propriétaire : le panneau ne peint plus AUCUN
 * fond propre — le rectangle crème a été retiré des vecteurs et la zone
 * ne pose plus de couleur : le fond de l'écran, celui de l'apparence en
 * cours (clair ou sombre, avec sa teinte), se voit partout, en
 * continuité, sans rectangle qui tranche. En mode sombre, la variante
 * « nuit » des vecteurs éclaircit les encres posées sur le fond
 * (lettrage, slogan, étiquettes et contours des métiers, anses du sac)
 * pour qu'elles restent lisibles ; le sac et ses couleurs de marque ne
 * changent pas. Un halo lumineux (opalineBrandGlow) entoure le bloc
 * entier — logo, slogan et les cinq métiers — dans les deux modes.
 * Le [sector] est conservé pour la stabilité des appels et n'est
 * volontairement plus affiché : le panneau est l'entrée de
 * l'application, pas l'intérieur d'un métier.
 */
@Composable private fun AccessVisualPanel(sector: Int,modifier: Modifier,compact: Boolean,showcase: Boolean=false) {
    if(compact) {
        Box(modifier.opalineBrandGlow(),contentAlignment=Alignment.Center) {
            Image(painterResource(R.drawable.boutik_panel_horizontal),"BoutiK",
                Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
        }
    } else {
        Box(modifier.opalineBrandGlow(),contentAlignment=Alignment.Center) {
            Image(painterResource(R.drawable.boutik_panel_vertical),"BoutiK",
                Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
        }
    }
}

@Composable private fun AccessSectorTiles(selected: Int,onSelect: (Int)->Unit) {
    val c=MaterialTheme.colorScheme
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        sectorNames.indices.chunked(2).forEach { row ->
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                row.forEach { i ->
                    val active=i==selected
                    val shape=RoundedCornerShape(18.dp)
                    Column(Modifier.weight(1f).clip(shape)
                        .background(if(active)c.primaryContainer else c.surface)
                        .border(if(active)2.dp else 1.dp,if(active)c.primary else c.outline,shape)
                        .clickable {onSelect(i)}.padding(8.dp),
                        verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Image(painterResource(sectorImages[i]),null,
                            Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp)),contentScale=ContentScale.Crop)
                        Text(sectorNames[i],fontSize=11.sp,lineHeight=14.sp,
                            fontWeight=if(active)FontWeight.Bold else FontWeight.Medium,
                            color=if(active)c.onPrimaryContainer else c.onSurface)
                    }
                }
                repeat(2-row.size) {Spacer(Modifier.weight(1f))}
            }
        }
    }
}

@Composable fun AccessEntry(vm: SecurityViewModel,legacy: Boolean,shopDefault: String,ownerDefault: String,
    confirmed: Boolean,onConfirm: ()->Unit,sectorDefault: Int=0,loginDefault: String="",
    onSetup: (String,String,String,String,String,CharArray,CharArray?,Int,String,String,String,String,String,String,String,String)->Unit) {
    val state=vm.state
    val c=MaterialTheme.colorScheme
    var step by rememberSaveable {mutableIntStateOf(0)}
    var company by rememberSaveable {mutableStateOf(shopDefault)}
    var shop by rememberSaveable {mutableStateOf(shopDefault)}
    // VF-5: fiche boutique dès la création — adresse, ville et téléphone
    // sont facultatifs ici (création toujours rapide) et se complètent
    // ensuite dans « Mon équipe & mes boutiques » ; ils alimentent les
    // documents, à commencer par les factures (Master §15).
    // Modification n° 8 — établissement : courriel, NIU et site internet,
    // facultatifs eux aussi, dès la création.
    var shopAddress by rememberSaveable {mutableStateOf("")}
    var shopCity by rememberSaveable {mutableStateOf("")}
    var shopPhone by rememberSaveable {mutableStateOf("")}
    var shopEmail by rememberSaveable {mutableStateOf("")}
    var shopNiu by rememberSaveable {mutableStateOf("")}
    var shopWebsite by rememberSaveable {mutableStateOf("")}
    var code by rememberSaveable {mutableStateOf("")}
    var codeEdited by remember {mutableStateOf(false)}
    var sector by rememberSaveable {mutableIntStateOf(sectorDefault.coerceIn(0,4))}
    // Modification n° 2 : pays et monnaie de travail, pré-remplis depuis la
    // région de l'appareil (Locale, sans aucune permission) ; région
    // inconnue ou hors liste = Cameroun / FCFA, le comportement historique.
    val detectedCountry=remember {CountryPresets.forLocale(java.util.Locale.getDefault().country)}
    var countryIso by rememberSaveable {mutableStateOf(detectedCountry.iso)}
    var currencyCode by rememberSaveable {mutableStateOf(detectedCountry.currencyCode)}
    var owner by rememberSaveable {mutableStateOf(ownerDefault)}
    // Modification n° 8 : le champ identifiant démarre sur le dernier
    // identifiant ayant réussi une connexion (fourni par l'hôte depuis
    // les préférences d'affichage). Simple valeur initiale : le champ
    // reste un champ normal, effaçable — une autre personne tape le sien
    // et c'est cette valeur qui sert à la connexion. Avant la première
    // connexion réussie, loginDefault est vide et rien ne change. La
    // détection « a-t-il un PIN » (modification n° 3) et le bouton
    // biométrique lisent ce même état : ils réagissent à l'identifiant
    // pré-rempli exactement comme s'il venait d'être tapé.
    var login by rememberSaveable {mutableStateOf(loginDefault)}
    var password by remember {mutableStateOf("")}
    var repeat by remember {mutableStateOf("")}
    var pin by remember {mutableStateOf("")}
    var pinRepeat by remember {mutableStateOf("")}
    var localError by remember {mutableStateOf("")}
    var recovery by remember {mutableStateOf(false)}
    // Modification n° 3 : la connexion s'ouvre sur le PIN. pinChoice vaut
    // -1 (automatique), 0 (mot de passe choisi à la main) ou 1 (PIN choisi).
    // En automatique : PIN dès l'ouverture ; si l'identifiant saisi n'a
    // aucun PIN (installations anciennes), repli propre sur le mot de
    // passe dès que la vérification revient. Le bouton biométrique, qui
    // déverrouille déjà par le PIN scellé, reste cohérent avec ce défaut.
    var pinChoice by rememberSaveable {mutableIntStateOf(-1)}
    var pinKnown by remember {mutableStateOf<Boolean?>(null)}
    LaunchedEffect(login,state.configured) {
        if(!state.configured || login.isBlank())pinKnown=null
        else vm.loadLoginHasPin(login) {pinKnown=it}
    }
    val usePin=when(pinChoice) {1->true;0->false;else->pinKnown!=false}
    // The store code follows the shop name until the owner edits it by hand.
    LaunchedEffect(shop,company) {if(!codeEdited)code=proposedStoreCode(shop,company)}
    // Before sign-in the saved trade is shown; during setup the panel and the
    // backdrop follow the trade being chosen, tile by tile.
    val bgSector=if(state.configured)sectorDefault.coerceIn(0,4) else sector
    // The three setup field groups, shared verbatim by the phone steps and
    // by the deployed tablet page (T11): same fields, same state, same order.
    val accountFields: @Composable ColumnScope.() -> Unit = {
        OpalineField(owner,{owner=it},"Votre nom")
        OpalineField(login,{login=it},"Identifiant de connexion")
        SecretField(password,{password=it},"Phrase de passe · 6 caractères minimum")
        SecretField(repeat,{repeat=it},"Confirmer la phrase de passe")
    }
    val pinFields: @Composable ColumnScope.() -> Unit = {
        SecretField(pin,{pin=it.filter {ch -> ch.isDigit()}.take(12)},"PIN · 6 à 12 chiffres",numeric=true)
        SecretField(pinRepeat,{pinRepeat=it.filter {ch -> ch.isDigit()}.take(12)},"Confirmer le PIN",numeric=true)
    }
    val shopFields: @Composable ColumnScope.() -> Unit = {
        OpalineField(company,{company=it},"Entreprise")
        OpalineField(shop,{shop=it},"Boutique / établissement")
        Text(androidx.compose.ui.res.stringResource(R.string.ui_6b2b8f1b80e0),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
        AccessSectorTiles(sector,{sector=it})
        OpalineField(code,{code=it.take(3).uppercase();codeEdited=true},"Code unique · 3 lettres ou chiffres")
        // Modification n° 2 : pays et monnaie sur UNE ligne — deux petits
        // sélecteurs côte à côte, listes pré-chargées en dialogue vertical.
        // La monnaie suit le pays choisi, puis se règle indépendamment.
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                AccessChoice("Pays",CountryPresets.countries.map {it.iso to "${it.name} · ${it.dial}"},countryIso) {iso ->
                    countryIso=iso
                    CountryPresets.byIso(iso)?.let {currencyCode=it.currencyCode}
                }
            }
            Box(Modifier.weight(1f)) {
                AccessChoice("Monnaie",CountryPresets.currencies.map {it.code to "${it.symbol} · ${it.label}"},currencyCode) {currencyCode=it}
            }
        }
        OpalineField(shopAddress,{shopAddress=it},"Adresse · facultative")
        OpalineField(shopCity,{shopCity=it},"Ville / quartier · facultatif")
        OpalinePhoneField(shopPhone,{shopPhone=it},"Téléphone · facultatif")
        // Modification n° 8 — établissement : courriel, NIU et site
        // internet — facultatifs, jamais bloquants ; le courriel et le NIU
        // figurent dans l'en-tête des factures quand ils sont renseignés.
        OpalineField(shopEmail,{shopEmail=it},"Adresse courriel · facultative",keyboard=KeyboardType.Email)
        OpalineField(shopNiu,{shopNiu=it},"NIU · facultatif")
        OpalineField(shopWebsite,{shopWebsite=it},"Site internet · facultatif")
    }
    val form: @Composable ColumnScope.() -> Unit = {
        if(state.loading)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(!state.configured && LocalOpalineWindowWidth.current>=600.dp) {
            // T11 — tablet first configuration: no more "Continuer" chain.
            // The three groups stand side by side (or deployed one under
            // the other in portrait) and ONE button validates everything,
            // in the phone steps' order, with the same merchant messages.
            val accountPanel: @Composable (Modifier) -> Unit = { modifier ->
                OpalineCard(modifier) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_fa4b9032110e),fontWeight=FontWeight.Bold)
                    accountFields()
                    OpalineHelp(text="Retenez votre identifiant et votre phrase de passe. Ils ne seront pas affichés à nouveau.")
                }
            }
            val pinPanel: @Composable (Modifier) -> Unit = { modifier ->
                OpalineCard(modifier) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_c8a6648b5cba),fontWeight=FontWeight.Bold)
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_9076aa39c01d),fontSize=12.sp,lineHeight=18.sp)
                    pinFields()
                    OpalineHelp(text="Évitez les chiffres identiques et les suites simples : ils sont refusés. Le PIN partage la temporisation des essais avec le mot de passe, et un remplacement du mot de passe le désactive.")
                }
            }
            if(LocalOpalineWindowWidth.current>=1280.dp) {
                Row(horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                    accountPanel(Modifier.weight(1f))
                    pinPanel(Modifier.weight(1f))
                }
            } else {
                accountPanel(Modifier.fillMaxWidth())
                pinPanel(Modifier.fillMaxWidth())
            }
            OpalineCard(Modifier.fillMaxWidth()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_5b498007dc89),fontWeight=FontWeight.Bold)
                shopFields()
                if(legacy && !confirmed)OutlinedButton(onClick=onConfirm,enabled=!state.loading){Text(androidx.compose.ui.res.stringResource(R.string.ui_7e697b73bc1b))}
                OpalineHelp(text=if(legacy)"Pour une boutique existante, la confirmation Android vérifie le verrouillage de l’appareil, pas l’identité juridique du propriétaire. Aucune vente, facture ou quantité n’est supprimée." else "Le code unique identifie votre boutique dans vos références. Il est proposé à partir de son nom ; vous pouvez le modifier avant de créer l’espace.")
            }
            Button(enabled=!state.loading && (!legacy || confirmed),onClick={
                localError=when {
                    password!=repeat -> "Les deux phrases de passe sont différentes."
                    else -> runCatching {
                        nonblank(owner);AccessPolicy.login(login)
                        val chars=password.toCharArray()
                        try {AccessPolicy.password(chars)} finally {chars.fill('\u0000')}
                    }.exceptionOrNull()?.let(::accessError) ?: ""
                }
                if(localError.isEmpty()) {
                    localError=when {
                        pin!=pinRepeat -> "Les deux PIN sont différents."
                        else -> runCatching {
                            val chars=pin.toCharArray()
                            try {AccessPolicy.pin(chars)} finally {chars.fill('\u0000')}
                        }.exceptionOrNull()?.let(::accessError) ?: ""
                    }
                }
                if(localError.isEmpty()) {
                    localError=runCatching {nonblank(company);nonblank(shop);AccessPolicy.storeCode(code);AccessPolicy.optionalEmail(shopEmail)}.exceptionOrNull()?.let(::accessError) ?: ""
                }
                if(localError.isEmpty()) {
                    val secret=password.toCharArray()
                    val pinSecret=pin.toCharArray()
                    password="";repeat="";pin="";pinRepeat=""
                    onSetup(company,shop,code,owner,login,secret,pinSecret,sector,shopAddress,shopCity,shopPhone,countryIso,currencyCode,shopEmail,shopNiu,shopWebsite)
                }
            },modifier=Modifier.fillMaxWidth()){Text(if(legacy)"Protéger ma boutique" else "Créer mon espace")}
            OpalineError(localError.ifBlank {state.message})
        } else OpalineCard(Modifier.fillMaxWidth()) {
            if(state.configured) {
                OpalineField(login,{login=it},"Identifiant")
                OpalineTabs(listOf("PIN personnel","Mot de passe"),if(usePin)0 else 1,{pinChoice=if(it==0)1 else 0;password=""})
                SecretField(password,{password=it},if(usePin)"PIN personnel" else "Mot de passe",numeric=usePin)
                Button(enabled=!state.loading,onClick={val secret=password.toCharArray();password="";vm.login(login,secret,usePin)},modifier=Modifier.fillMaxWidth()) {Text(androidx.compose.ui.res.stringResource(R.string.ui_0ac3d2cb3005))}
                BiometricUnlockButton(vm,login,{localError=it})
                TextButton(enabled=!state.loading,onClick={recovery=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_f6b040ab77b6))}
                OpalineHelp(text="La connexion est locale à cet appareil. Après cinq essais refusés, le compte attend cinq minutes. Aucun mot de passe n’est prérempli. En cas d’oubli, utilisez le code de secours créé à l’avance dans Mon équipe & mes boutiques. Sans ce code, ne désinstallez pas l’application : aucune récupération automatique n’est possible.")
            } else when(step) {
                0 -> {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_523e1279b91d),fontWeight=FontWeight.Bold)
                    accountFields()
                    Button(enabled=!state.loading,onClick={
                        localError=when {
                            password!=repeat -> "Les deux phrases de passe sont différentes."
                            else -> runCatching {
                                nonblank(owner);AccessPolicy.login(login)
                                val chars=password.toCharArray()
                                try {AccessPolicy.password(chars)} finally {chars.fill('\u0000')}
                            }.exceptionOrNull()?.let(::accessError) ?: ""
                        }
                        if(localError.isEmpty())step=1
                    },modifier=Modifier.fillMaxWidth()){Text(androidx.compose.ui.res.stringResource(R.string.ui_3bc3807f225b))}
                    OpalineHelp(text="Retenez votre identifiant et votre phrase de passe. Ils ne seront pas affichés à nouveau.")
                }
                1 -> {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_35991263a907),fontWeight=FontWeight.Bold)
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_8cf2f61a8875),fontSize=12.sp,lineHeight=18.sp)
                    pinFields()
                    Button(enabled=!state.loading,onClick={
                        localError=when {
                            pin!=pinRepeat -> "Les deux PIN sont différents."
                            else -> runCatching {
                                val chars=pin.toCharArray()
                                try {AccessPolicy.pin(chars)} finally {chars.fill('\u0000')}
                            }.exceptionOrNull()?.let(::accessError) ?: ""
                        }
                        if(localError.isEmpty()) {step=2}
                    },modifier=Modifier.fillMaxWidth()){Text(androidx.compose.ui.res.stringResource(R.string.ui_3bc3807f225b))}
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        TextButton(onClick={step=0}){Text(androidx.compose.ui.res.stringResource(R.string.ui_8135e1859b67))}
                    }
                    OpalineHelp(text="Évitez les chiffres identiques et les suites simples : ils sont refusés. Le PIN partage la temporisation des essais avec le mot de passe, et un remplacement du mot de passe le désactive.")
                }
                else -> {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_c9c5ef4307c6),fontWeight=FontWeight.Bold)
                    shopFields()
                    if(legacy && !confirmed)OutlinedButton(onClick=onConfirm,enabled=!state.loading){Text(androidx.compose.ui.res.stringResource(R.string.ui_7e697b73bc1b))}
                    Button(enabled=!state.loading && (!legacy || confirmed),onClick={
                        localError=runCatching {nonblank(company);nonblank(shop);AccessPolicy.storeCode(code);AccessPolicy.optionalEmail(shopEmail)}.exceptionOrNull()?.let(::accessError) ?: ""
                        if(localError.isEmpty()) {
                            val secret=password.toCharArray()
                            val pinSecret=pin.toCharArray()
                            password="";repeat="";pin="";pinRepeat=""
                            onSetup(company,shop,code,owner,login,secret,pinSecret,sector,shopAddress,shopCity,shopPhone,countryIso,currencyCode,shopEmail,shopNiu,shopWebsite)
                        }
                    },modifier=Modifier.fillMaxWidth()){Text(if(legacy)"Protéger ma boutique" else "Créer mon espace")}
                    TextButton(onClick={step=1}){Text(androidx.compose.ui.res.stringResource(R.string.ui_fbf3d47d69c6))}
                    OpalineHelp(text=if(legacy)"Pour une boutique existante, la confirmation Android vérifie le verrouillage de l’appareil, pas l’identité juridique du propriétaire. Aucune vente, facture ou quantité n’est supprimée." else "Le code unique identifie votre boutique dans vos références. Il est proposé à partir de son nom ; vous pouvez le modifier avant de créer l’espace.")
                }
            }
            OpalineError(localError.ifBlank {state.message})
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(c.background)
        .drawBehind {
            // Same sector wash as the work shell (T1): radial accent at ~6 %.
            drawRect(Brush.radialGradient(listOf(c.primary.copy(alpha=0.06f),androidx.compose.ui.graphics.Color.Transparent),
                center=Offset(size.width*0.5f,size.height*0.20f),radius=maxOf(size.width,size.height)*0.65f))
        }
        .imePadding()) {
        // Environment backdrop: the current trade's line-art motif across
        // the full width, barely visible behind the whole screen — present,
        // never dominant (no photo: owner's corrected directive).
        // Welcome: preserve brand glow, remove trade-specific background motifs.
        CompositionLocalProvider(LocalOpalineWindowWidth provides maxWidth) {
            if(maxWidth>=600.dp) {
                // Tablet, portrait or landscape: visual panel on the left,
                // form on the right at a comfortable width.
                val viewportHeight=maxHeight
                Row(Modifier.fillMaxSize()) {
                    // Sign-in keeps its balanced panel; the deployed setup
                    // (T11) gives the form more room and reads top-down.
                    AccessVisualPanel(bgSector,Modifier.weight(if(state.configured)1.05f else 0.75f).fillMaxHeight(),compact=false)
                    Column(Modifier.weight(1f).fillMaxHeight().padding(28.dp)) {
                        OpalinePageHeader(if(state.configured)"Votre espace en sécurité" else "Bienvenue chez vous",
                            if(state.configured)"Connectez-vous pour continuer." else if(legacy)"Protégez votre boutique existante, sans effacer ses données." else "Trois étapes pour préparer votre commerce.")
                        Spacer(Modifier.height(16.dp))
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                        if(state.configured) {
                            Column(Modifier.widthIn(max=480.dp).heightIn(min=viewportHeight-56.dp).align(Alignment.CenterHorizontally),
                                verticalArrangement=Arrangement.Center) {
                                Column(verticalArrangement=Arrangement.spacedBy(14.dp),content=form)
                            }
                        } else {
                            Column(verticalArrangement=Arrangement.spacedBy(14.dp),content=form)
                        }
                    }
                }
                }
            } else {
                // Phone: compact visual panel on top, form below; one scroll
                // as a fallback for the keyboard and large text.
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    AccessVisualPanel(bgSector,Modifier.fillMaxWidth().padding(top=16.dp).height(if(state.configured)232.dp else 196.dp),compact=true,showcase=state.configured)
                    Column(Modifier.padding(horizontal=20.dp,vertical=6.dp)) {
                        OpalinePageHeader(if(state.configured)"Votre espace en sécurité" else "Bienvenue chez vous",
                            if(state.configured)"Connectez-vous pour continuer" else "Trois étapes pour préparer votre commerce")
                        if(legacy && !state.configured)Text("Protégez votre boutique existante, sans effacer ses données.")
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=6.dp),
                        verticalArrangement=Arrangement.spacedBy(if(state.configured)6.dp else 12.dp),content=form)
                }
            }
        }
    }
    if(recovery)OwnerRecoveryDialog(vm,onDismiss={recovery=false})
    // MODIFICATION 7 : après une connexion par PIN réussie, l'activation
    // biométrique est proposée par un simple dialogue SUR cet écran —
    // la session validée attend la réponse avant d'ouvrir l'accueil.
    if(state.biometricOffer)state.biometricOfferUser?.let {userId -> BiometricEnrollOfferDialog(vm,userId)}
}
// ---- USR-002 (reliquat) : biométrie facultative, interface ----
// Merchant sentences for prompt errors (never a raw platform code).
private fun biometricPromptErrorMessage(errorCode: Int): String=when(errorCode) {
    BiometricPolicy.ERROR_LOCKOUT -> "Trop d’essais d’empreinte. Utilisez votre PIN pour cette fois."
    BiometricPolicy.ERROR_LOCKOUT_PERMANENT -> "Empreinte bloquée sur cet appareil. Utilisez votre PIN, puis réactivez l’empreinte dans Mon compte."
    BiometricPolicy.ERROR_HW_UNAVAILABLE -> "Le lecteur biométrique est momentanément indisponible. Utilisez votre PIN."
    else -> "Déverrouillage biométrique interrompu. Utilisez votre PIN."
}
private fun biometricAvailabilityText(availability: BiometricPolicy.Availability): String=when(availability) {
    BiometricPolicy.Availability.NO_HARDWARE -> "Empreinte / visage : cet appareil n’a pas de lecteur compatible."
    BiometricPolicy.Availability.NOT_ENROLLED -> "Empreinte / visage : enregistrez d’abord une empreinte ou votre visage dans les réglages Android de l’appareil."
    BiometricPolicy.Availability.TEMPORARILY_UNAVAILABLE -> "Empreinte / visage : momentanément indisponible sur cet appareil."
    BiometricPolicy.Availability.UNSUPPORTED -> "Empreinte / visage : non disponible sur cette version d’Android."
    BiometricPolicy.Availability.AVAILABLE -> ""
}

/**
 * Lock-screen biometric unlock: shown only when the typed identifier
 * has an armed record AND the device offers a strong biometric. The
 * prompt decrypts the sealed PIN (biometric-bound Keystore key); the
 * decrypted PIN then goes through the ordinary PIN login. A key the
 * enrollment change has permanently invalidated drops the record and
 * the offer, with one merchant sentence — the PIN pad stays.
 *
 * MODIFICATION 7 : la biométrie est proposée D'ABORD — le prompt
 * système s'ouvre dès l'arrivée sur l'écran de verrouillage, une
 * seule fois par affichage (la clé est l'enregistrement armé : un
 * autre identifiant, donc un autre enregistrement, relance une fois).
 * L'annuler laisse le formulaire PIN / mot de passe utilisable, avec
 * un libellé clair, et le bouton reste pour relancer le prompt à la
 * main. Un échec de connexion par PIN ne relance jamais le prompt.
 */
@Composable private fun BiometricUnlockButton(vm: SecurityViewModel,login: String,onError: (String)->Unit) {
    val context=LocalContext.current
    val activity=context as? android.app.Activity
    val availability=remember {BiometricGate.availability(context)}
    var record by remember {mutableStateOf<BiometricPolicy.Record?>(null)}
    val state=vm.state
    // Enregistrement pour lequel le prompt automatique a déjà été
    // lancé dans cet affichage ; un refus ne relance rien.
    var autoLaunchedFor by remember {mutableStateOf<String?>(null)}
    var promptDismissed by remember {mutableStateOf(false)}
    LaunchedEffect(login,state.message) {
        if(login.isBlank())record=null
        else vm.loadBiometricRecord(login) {record=it}
    }
    val current=record
    if(current==null || availability!=BiometricPolicy.Availability.AVAILABLE || activity==null)return
    fun invalidate(message: String) {
        vm.invalidateBiometric(login)
        BiometricGate.deleteKey(current.userId)
        record=null
        onError(message)
    }
    fun launchPrompt() {
        onError("")
        if(!BiometricGate.keyExists(current.userId)) {
            invalidate("L’empreinte a été désactivée sur cet appareil. Connectez-vous par PIN, puis réactivez-la dans Mon compte.")
            return
        }
        val cipher=try {BiometricGate.decryptCipher(current.userId,current.blob)} catch(invalidated: KeyPermanentlyInvalidatedException) {
                invalidate("Une nouvelle empreinte ou un nouveau visage a été enregistré sur l’appareil : l’empreinte a été désactivée. Connectez-vous par PIN.")
                return
            } catch(failure: Exception) {
                onError("Déverrouillage biométrique indisponible. Utilisez votre PIN.")
                return
            }
        // BiometricGate.prompt is @RequiresApi(29). This button only
        // exists when availability == AVAILABLE, which already implies
        // API 29+; the explicit check states that contract locally.
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) {
            BiometricGate.prompt(activity,cipher,onSuccess={authenticated ->
                val pinBytes=runCatching {BiometricGate.open(authenticated,current.blob)}.getOrNull()
                if(pinBytes==null)onError("Déverrouillage biométrique interrompu. Utilisez votre PIN.")
                else {
                    val pin=String(pinBytes,Charsets.UTF_8).toCharArray();pinBytes.fill(0)
                    vm.biometricLogin(login,pin)
                }
            },onError={code ->
                when(BiometricPolicy.promptErrorAction(code)) {
                    // Annulé par le marchand (ou bouton « Utiliser le
                    // PIN » du prompt) : silence, le formulaire reste
                    // utilisable et le libellé ci-dessous l'indique.
                    BiometricPolicy.PromptErrorAction.SILENT -> promptDismissed=true
                    BiometricPolicy.PromptErrorAction.INVALIDATE ->
                        invalidate("L’empreinte ou le visage enregistré a changé sur l’appareil : l’empreinte a été désactivée. Connectez-vous par PIN.")
                    BiometricPolicy.PromptErrorAction.SHOW_MESSAGE -> onError(biometricPromptErrorMessage(code))
                }
            })
        }
    }
    LaunchedEffect(current,state.loading) {
        if(state.loading || autoLaunchedFor==current.blob)return@LaunchedEffect
        autoLaunchedFor=current.blob
        promptDismissed=false
        launchPrompt()
    }
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        OutlinedButton(enabled=!state.loading,onClick={launchPrompt()},modifier=Modifier.fillMaxWidth()) {Text(androidx.compose.ui.res.stringResource(R.string.ui_a73724fabf1d))}
        if(promptDismissed)Text("Ou entrez votre PIN ou votre mot de passe ci-dessus.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The biometric setting of "Mon compte": one line + its state, next to
 * the PIN it unlocks. Arming asks the current PIN first (verified by
 * the repository through the shared throttled path), then the system
 * prompt seals that PIN under the biometric-bound key. Disarming
 * erases the record and deletes the key. Without a PIN, or without a
 * strong biometric on the device, one sober line says why.
 *
 * MODIFICATION 7 : la variante « démarrage » (startup) a disparu avec
 * l'écran dédié LoginEnrollmentPanel — l'activation à la connexion
 * passe désormais par le dialogue BiometricEnrollOfferDialog ; ce
 * réglage ne sert plus que « Mon compte », tel quel.
 */
@Composable private fun BiometricSettingsRow(vm: SecurityViewModel,session: AccessSession) {
    val c=MaterialTheme.colorScheme
    val context=LocalContext.current
    val activity=context as? android.app.Activity
    val availability=remember {BiometricGate.availability(context)}
    var armed by remember {mutableStateOf(false)}
    var loaded by remember {mutableStateOf(false)}
    var status by remember {mutableStateOf("")}
    var confirming by remember {mutableStateOf(false)}
    var pin by remember {mutableStateOf("")}
    LaunchedEffect(session.token) {vm.loadBiometricArmed {armed=it;loaded=true}}
    when {
        availability!=BiometricPolicy.Availability.AVAILABLE ->
            Text(biometricAvailabilityText(availability),fontSize=12.sp,color=c.onSurfaceVariant)
        !session.pinConfigured ->
            Text(androidx.compose.ui.res.stringResource(R.string.ui_f9fe655d474e),fontSize=12.sp,color=c.onSurfaceVariant)
        else -> {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_ded4ab35a64c),Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                Switch(checked=armed,enabled=loaded && activity!=null,onCheckedChange={want ->
                    if(want) {pin="";status="";confirming=true}
                    else vm.disarmBiometric {error ->
                        if(error==null) {BiometricGate.deleteKey(session.user);armed=false;status="Empreinte désactivée."}
                        else status=accessError(error)
                    }
                })
            }
            if(status.isNotBlank())Text(status,fontSize=12.sp,color=c.onSurfaceVariant)
        }
    }
    if(confirming)OpalineDialog(onDismissRequest={confirming=false;pin=""},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_906ca1867041))},text={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_0ab8547270df),fontSize=12.sp)
            SecretField(pin,{pin=it.take(12)},"Votre PIN personnel",numeric=true)
        }
    },confirmButton={Button(enabled=pin.isNotBlank() && activity!=null,onClick={
        val pinValue=pin;pin="";confirming=false
        vm.prepareBiometricArm(pinValue.toCharArray()) {fingerprint,error ->
            if(error!=null || fingerprint==null) {
                status=if(error!=null)accessError(error) else "Activation impossible. Réessayez."
            } else {
                val launched=runCatching {
                    BiometricGate.ensureKey(session.user)
                    val cipher=BiometricGate.encryptCipher(session.user)
                    // BiometricGate.prompt is @RequiresApi(29): this
                    // flow only opens when availability == AVAILABLE,
                    // which already implies API 29+. The explicit check
                    // states that contract locally; the else branch is
                    // unreachable and, if it ever ran, would fail the
                    // launch exactly like any other launch failure.
                    if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) {
                        BiometricGate.prompt(activity!!,cipher,onSuccess={authenticated ->
                            val blob=runCatching {BiometricGate.seal(authenticated,pinValue.toByteArray(Charsets.UTF_8))}.getOrNull()
                            if(blob==null)status="Activation de l’empreinte interrompue. Réessayez."
                            else vm.completeBiometricArm(blob,fingerprint,session.token) {completion ->
                                if(completion==null) {armed=true;status="Empreinte activée."}
                                else status=accessError(completion)
                            }
                        },onError={code ->
                            if(BiometricPolicy.promptErrorAction(code)==BiometricPolicy.PromptErrorAction.SHOW_MESSAGE)
                                status=biometricPromptErrorMessage(code)
                        })
                    } else error("BIOMETRIC_UNSUPPORTED_SDK")
                }
                if(launched.isFailure)status="Activation de l’empreinte impossible sur cet appareil."
            }
        }
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_77bf4e88dbc8))}})
}

/**
 * MODIFICATION 7 : dialogue d'activation biométrique de la première
 * connexion — affiché SUR l'écran de connexion, pas sur un écran
 * dédié. Le PIN vient d'être validé pour la connexion : il n'est pas
 * redemandé, le ViewModel en retient une copie (voir
 * preparePendingBiometricArm) que ce dialogue efface après le
 * scellement, l'échec ou l'annulation. « Oui » ouvre DIRECTEMENT le
 * prompt système de l'appareil ; un doigt / visage reconnu scelle le
 * PIN puis ouvre l'accueil. « Non » (ou fermer le dialogue) ouvre
 * l'accueil sans activer. Annuler le prompt système ouvre aussi
 * l'accueil sans activer : l'activation reste possible dans Mon compte.
 */
@Composable private fun BiometricEnrollOfferDialog(vm: SecurityViewModel,userId: String) {
    val context=LocalContext.current
    val activity=context as? android.app.Activity
    var status by remember {mutableStateOf("")}
    var arming by remember {mutableStateOf(false)}
    fun enter() {vm.publishPendingSession()}
    fun arm() {
        if(arming)return
        if(activity==null) {status="Activation de la reconnaissance biométrique impossible sur cet appareil.";return}
        arming=true;status=""
        vm.preparePendingBiometricArm {fingerprint,pin,error ->
            if(error!=null || fingerprint==null || pin==null) {
                pin?.fill('\u0000')
                status=if(error!=null)accessError(error) else "Activation impossible. Réessayez."
                arming=false
                return@preparePendingBiometricArm
            }
            val launched=runCatching {
                BiometricGate.ensureKey(userId)
                val cipher=BiometricGate.encryptCipher(userId)
                // BiometricGate.prompt is @RequiresApi(29): l'offre
                // n'est faite que si availability == AVAILABLE, ce qui
                // implique déjà API 29+ ; la vérification explicite
                // énonce ce contrat localement.
                if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) {
                    BiometricGate.prompt(activity,cipher,onSuccess={authenticated ->
                        val pinBytes=String(pin).toByteArray(Charsets.UTF_8)
                        pin.fill('\u0000')
                        val blob=runCatching {BiometricGate.seal(authenticated,pinBytes)}.getOrNull()
                        pinBytes.fill(0)
                        if(blob==null) {status="Activation de la reconnaissance biométrique interrompue. Réessayez.";arming=false}
                        else vm.completePendingBiometricArm(blob,fingerprint) {completion ->
                            if(completion==null)enter()
                            else {status=accessError(completion);arming=false}
                        }
                    },onError={code ->
                        pin.fill('\u0000')
                        when(BiometricPolicy.promptErrorAction(code)) {
                            // Prompt annulé par le marchand : on entre
                            // sans activer, sans insister.
                            BiometricPolicy.PromptErrorAction.SILENT -> enter()
                            BiometricPolicy.PromptErrorAction.INVALIDATE -> {
                                status="La reconnaissance biométrique a changé sur cet appareil : l’activation n’est pas possible. Réessayez plus tard."
                                arming=false
                            }
                            BiometricPolicy.PromptErrorAction.SHOW_MESSAGE -> {
                                status=biometricPromptErrorMessage(code)
                                arming=false
                            }
                        }
                    },title="Activer la reconnaissance biométrique",subtitle="Confirmez votre empreinte digitale ou votre visage")
                } else error("BIOMETRIC_UNSUPPORTED_SDK")
            }
            if(launched.isFailure) {
                pin.fill('\u0000')
                status="Activation de la reconnaissance biométrique impossible sur cet appareil."
                arming=false
            }
        }
    }
    OpalineDialog(onDismissRequest={if(!arming)enter()},title={Text("Reconnaissance biométrique")},text={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("Voulez-vous activer la reconnaissance biométrique (empreinte digitale ou reconnaissance faciale) ?")
            Text("Vos prochaines connexions pourront se faire par empreinte digitale ou reconnaissance faciale, sans taper votre PIN.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(status.isNotBlank())Text(status,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    },confirmButton={Button(enabled=!arming,onClick={arm()}){Text("Oui")}},
    dismissButton={TextButton(enabled=!arming,onClick={enter()}){Text("Non")}})
}
@Composable fun PasswordPanel(vm: SecurityViewModel,required: Boolean=false) {
    var current by remember {mutableStateOf("")};var next by remember {mutableStateOf("")};var confirm by remember {mutableStateOf("")}
    var setupPin by remember {mutableStateOf(false)};var pin by remember {mutableStateOf("")};var pinConfirm by remember {mutableStateOf("")}
    var error by remember {mutableStateOf("")}
    OpalineCard(Modifier.fillMaxWidth()) {
        Text(if(required)"Choisissez votre phrase de passe" else "Changer mon mot de passe",fontSize=21.sp,fontWeight=FontWeight.Bold)
        SecretField(current,{current=it},if(required)"Mot de passe temporaire" else "Mot de passe actuel")
        SecretField(next,{next=it},"Nouvelle phrase de passe · 6 caractères minimum")
        SecretField(confirm,{confirm=it},"Confirmer")
        if(required) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("Créer aussi un NIP personnel",Modifier.weight(1f))
                Switch(setupPin,{setupPin=it;if(!it){pin="";pinConfirm=""}},enabled=!vm.state.loading)
            }
            if(setupPin) {
                SecretField(pin,{pin=it},"NIP · au moins 6 chiffres",numeric=true)
                SecretField(pinConfirm,{pinConfirm=it},"Confirmer le NIP",numeric=true)
            }
        }
        Button(enabled=!vm.state.loading,onClick={
            error=when {
                next!=confirm -> "Les deux phrases sont différentes."
                required && setupPin && pin!=pinConfirm -> "Les deux NIP sont différents."
                else -> ""
            }
            if(error.isBlank()) {
                val a=current.toCharArray();val b=next.toCharArray();val c=if(required && setupPin)pin.toCharArray() else null
                current="";next="";confirm="";pin="";pinConfirm="";vm.password(a,b,c)
            }
        }){Text(androidx.compose.ui.res.stringResource(R.string.ui_963ae4344832))}
        OpalineError(error.ifBlank {vm.state.message})
    }
}
@Composable fun <T> OpalinePaged(items: List<T>,size: Int=4,content: @Composable (T)->Unit) {
    var page by rememberSaveable {mutableIntStateOf(0)}
    val last=if(items.isEmpty())0 else (items.size-1)/size
    val current=page.coerceIn(0,last)
    OpalineGrid(items.drop(current*size).take(size),content=content)
    if(last>0)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        TextButton(enabled=current>0,onClick={page=current-1}){Text(androidx.compose.ui.res.stringResource(R.string.ui_30b0e9a45aba))}
        Text("${current+1} / ${last+1}")
        TextButton(enabled=current<last,onClick={page=current+1}){Text(androidx.compose.ui.res.stringResource(R.string.ui_df2df3bc713a))}
    }
}
@Composable fun AccessChoice(label: String,options: List<Pair<String,String>>,selected: String,onSelect: (String)->Unit) {
    CatalogChoice(CatalogField(label,choices=options),selected,onSelect)
}

/**
 * Modification n° 10 — la barre de rubriques de « Mon équipe & mes
 * boutiques » sur les présentations compactes (smartphone, tablette
 * portrait). La rangée de pastilles génériques est remplacée par cinq
 * vraies cellules construites sur une seule bande : l'icône propre de
 * chaque rubrique (avec le halo de la charte), son libellé court ;
 * et pour la rubrique active, le traitement des sélections de
 * référence de l'app — fond vif primaryContainer, cadre primary de
 * 2 dp qui ne disparaît jamais.
 * Aucun défilement horizontal ; la bande fait ~54 dp là où les
 * pastilles, réparties sur trois rangées, en prenaient ~112.
 */
@Composable private fun SecurityRubricBar(names: List<String>,icons: Map<String,Int>,shortNames: Map<String,String>,
    selected: Int,onSelect: (Int)->Unit) {
    val c=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i,name ->
            val active=i==selected
            val shape=RoundedCornerShape(16.dp)
            Column(Modifier.weight(1f).clip(shape)
                .background(if(active)c.primaryContainer else c.surface)
                .border(if(active)2.dp else 1.dp,if(active)c.primary else c.outline,shape)
                .clickable {onSelect(i)}
                .padding(horizontal=2.dp,vertical=8.dp),
                horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(4.dp)) {
                OpalineHaloIcon(icons[name] ?: R.drawable.ic_clients,22.dp)
                Text(shortNames[name] ?: name,fontSize=10.sp,lineHeight=12.sp,maxLines=1,
                    overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center,
                    fontWeight=if(active)FontWeight.Bold else FontWeight.Medium,
                    color=if(active)c.onPrimaryContainer else c.onSurfaceVariant)
            }
        }
    }
}

@Composable fun SecurityScreen(vm: SecurityViewModel, storeSectorPreset: Int=-1, storePresetNonce: Int=0,onOperatingCosts: (String)->Unit={},onStoreFunding: ((String)->Unit)?=null) {
    val state=vm.state;val session=state.session ?: return;val overview=state.overview
    var tab by rememberSaveable {mutableIntStateOf(0)}
    var form by remember {mutableStateOf("")};var selectedUser by remember {mutableStateOf<AccountSummary?>(null)}
    // Volet « Employés Bento & Salaires » : fiche employé ouverte depuis
    // le répertoire (null = liste des onglets) ; salaire que le
    // propriétaire se verse, édité dans la fiche établissement (avec sa
    // valeur initiale, pour ne l'enregistrer que s'il a changé).
    var employeeDetail by remember {mutableStateOf<AccountSummary?>(null)}
    var ownerSalary by remember {mutableStateOf("")}
    var ownerSalaryInitial by remember {mutableStateOf("")}
    var name by remember {mutableStateOf("")};var login by remember {mutableStateOf("")};var password by remember {mutableStateOf("")}
    var sid by remember {mutableStateOf(session.store.id)};var role by remember {mutableStateOf("EMPLOYEE")}
    var reason by remember {mutableStateOf("")};var code by remember {mutableStateOf("")}
    var rights by remember {mutableStateOf(setOf<String>())}
    // Titre du profil à la carte (plan BoutiK-V1, modification 5) : titre
    // saisi quand « Personnalisé · à la carte » est choisi, pré-rempli
    // avec le titre enregistré en modification d'accès.
    var individualTitle by remember {mutableStateOf("")}
    var editingRole by remember {mutableStateOf<String?>(null)}
    var editingStore by remember {mutableStateOf<String?>(null)}
    var storeSector by remember {mutableIntStateOf(session.store.sector)}
    // VF-5: fiche boutique complète (adresse, ville, téléphone) dans le
    // formulaire d'établissement ; le logo se gère depuis la carte boutique.
    // Modification n° 8 — établissement : courriel, NIU et site internet.
    var storeAddress by remember {mutableStateOf("")}
    var storeCity by remember {mutableStateOf("")}
    var storePhone by remember {mutableStateOf("")}
    var storeEmail by remember {mutableStateOf("")}
    var storeNiu by remember {mutableStateOf("")}
    var storeWebsite by remember {mutableStateOf("")}
    // Défaut n° 1 : depuis le sélecteur d'environnement, un métier couvert
    // sans boutique propose la création — le formulaire « Nouvel
    // établissement » s'ouvre avec ce métier pré-sélectionné (le refus
    // LICENSE_SECTOR_NOT_COVERED du dépôt reste le garde-fou final).
    LaunchedEffect(storePresetNonce) {
        if(storeSectorPreset in 0..4) {
            form="store";editingStore=null;name="";code="";storeSector=storeSectorPreset;storeAddress="";storeCity="";storePhone="";storeEmail="";storeNiu="";storeWebsite="";reason=""
        }
    }
    var logoTarget by remember {mutableStateOf<String?>(null)}
    val logoContext=LocalContext.current
    val logoPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        val target=logoTarget;logoTarget=null
        if(uri!=null && target!=null) {
            vm.mutate {repo,token ->
                val image=logoContext.contentResolver.openInputStream(uri)?.use {SectorPhotos.normalise(it,512)} ?: error("SECTOR_PHOTO_FORMAT")
                try {repo.setStoreLogo(token,target,image)} finally {image.fill(0)}
            }
        }
    }
    // VF-8 (Master §10-02) : fiche employé détaillée — mêmes patrons que la
    // fiche boutique (VF-5) : photo importée depuis la fiche de la
    // personne, formulaire complet dans le dialogue, rien d'obligatoire.
    // Volet « Employés Bento & Salaires » : le formulaire (EmployeeFormDialog)
    // porte son propre état, initialisé depuis la fiche — plus d'état
    // partagé emp* ici.
    var photoEditorUser by remember {mutableStateOf<String?>(null)}
    photoEditorUser?.let {uid -> EmployeePortraitEditor(vm,uid,overview?.employeeProfiles?.get(uid)?.photoPath){photoEditorUser=null} }

    var ownerPassword by remember {mutableStateOf("")}
    var localError by remember {mutableStateOf("")}
    // Titre du profil à la carte (plan BoutiK-V1, modification 5) : le
    // nom du rôle individuel est stocké en base (roles.name) ; la fiche
    // « Mon compte » et les en-têtes l'affichent quand la session tient
    // un rôle individuel, au lieu du repli générique « Profil
    // personnalisé ». Les profils standards passent par labels comme avant.
    val sessionRoleName=overview?.roles.orEmpty().firstOrNull {it.id==session.role}?.name
        ?: AccessPolicy.labels[session.role] ?: "Profil personnalisé"
    // Heading block shared by the compact layout (top of the page) and the
    // tablet master-detail layout (top of the section list, T11).
    val heading: @Composable ColumnScope.() -> Unit = {
        OpalinePageHeader("Mon équipe & mes boutiques","${session.store.name} · $sessionRoleName")
        if(state.loading)LinearProgressIndicator(Modifier.fillMaxWidth())
        OpalineError(localError.ifBlank {state.message})
    }
    // Modification n° 10 : en-tête compact des présentations non étendues.
    // Le titre complet « Mon équipe & mes boutiques » tenait sur deux
    // lignes à 28 sp et poussait tout l'écran vers le bas ; il passe sur
    // UNE ligne à 20 sp (le titre complet est conservé — il tient sur
    // les largeurs de téléphone courantes, l'ellipse ne sert que de
    // garde-fou pour les très grands textes système), le sous-titre sur
    // une ligne aussi. L'en-tête perd ~55 dp : le contenu remonte.
    val compactHeading: @Composable ColumnScope.() -> Unit = {
        Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_545e4ef00b7e),fontSize=20.sp,lineHeight=24.sp,fontWeight=FontWeight.Bold,
                maxLines=1,overflow=TextOverflow.Ellipsis)
            Text("${session.store.name} · $sessionRoleName",
                fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if(state.loading)LinearProgressIndicator(Modifier.fillMaxWidth())
        OpalineError(localError.ifBlank {state.message})
    }
    val isOwner=session.role=="OWNER"
    // MOD-001: creating profiles and tuning rights one by one is an Expert
    // capability — its tab leaves the Standard view unless carved.
    val profilesExpert=ModePolicy.isExpertVisible(ModePolicy.ORG_PROFILES,LocalOpalineModeConfig.current)
    val ownerTabs=if(profilesExpert)listOf("Mon compte","Équipe","Boutiques","Profils & droits","Sécurité") else listOf("Mon compte","Équipe","Boutiques","Sécurité")
    val tabNames=if(isOwner)ownerTabs else listOf("Mon compte")
    // Une icône propre par rubrique, partagée par le panneau étendu
    // (tablette paysage) et la barre de rubriques compacte (n° 10).
    val tabIcons=mapOf("Mon compte" to R.drawable.ic_clients,"Équipe" to R.drawable.ic_team,
        "Boutiques" to R.drawable.ic_store,"Profils & droits" to R.drawable.ic_sliders,"Sécurité" to R.drawable.ic_lock)
    // Libellés courts de la barre compacte : les noms complets restent
    // ceux des destinations, du contenu et du panneau tablette.
    val tabShortNames=mapOf("Mon compte" to "Compte","Profils & droits" to "Profils")
    // The five rubrics' content, unchanged: the compact layout stacks it
    // under the tabs, the tablet master-detail shows it in the right pane.
    val tabContent: @Composable ColumnScope.() -> Unit = {
    when(tabNames.getOrNull(tab) ?: "Mon compte") {
        "Mon compte" -> {
            // Modification n° 10 : la page n'est plus un empilement de
            // textes cliquables. Une carte identité (la personne, son
            // rôle, sa boutique, le sélecteur d'établissement), une carte
            // sécurité dont chaque action est une vraie ligne d'action
            // (icône dédiée, libellé, chevron), puis le verrouillage en
            // bouton plein. Aucune fonction ajoutée ni retirée : mêmes
            // formulaires, mêmes câblages, mêmes textes d'aide.
            OpalineCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(13.dp)) {
                    OpalineHaloIcon(R.drawable.ic_clients,30.dp)
                    Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                        Text(session.name,fontSize=20.sp,fontWeight=FontWeight.Bold)
                        Text("$sessionRoleName · ${session.store.name}",
                            fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                AccessChoice("Établissement",overview?.stores.orEmpty().map {it.id to "${it.code} · ${it.name}"},session.store.id,{vm.switchStore(it)})
            }
            OpalineCard(Modifier.fillMaxWidth()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_e20a865a1fd3),fontSize=16.sp,fontWeight=FontWeight.Bold)
                OpalineActionRow(R.drawable.ic_lock,"Changer mon mot de passe") {form="password"}
                HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                OpalineActionRow(R.drawable.ic_pin,if(session.pinConfigured)"Changer mon PIN personnel" else "Créer mon PIN personnel") {form="pin"}
                OpalineHelp(label="À propos du PIN",text="Votre PIN est personnel : vous seul le choisissez. Il contient de 6 à 12 chiffres et partage la temporisation des essais avec le mot de passe. Le mot de passe reste nécessaire pour modifier les accès sensibles. Un remplacement du mot de passe désactive l’ancien PIN.")
                HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                BiometricSettingsRow(vm,session)
                if(session.role=="OWNER") {
                    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                    val expiry=overview?.recoveryExpiresAt
                    Text(if(expiry!=null && expiry>System.currentTimeMillis())"Code de secours actif jusqu’au ${java.time.Instant.ofEpochMilli(expiry).atZone(java.time.ZoneId.systemDefault()).toLocalDate()}" else "Créez un code de secours pour protéger votre accès.",fontSize=12.sp)
                    OpalineActionRow(R.drawable.ic_help,"Créer / renouveler le code de secours",enabled=!state.loading) {form="recovery";ownerPassword=""}
                }
                OpalineHelp(text="Les droits sont contrôlés dans le dépôt, pas seulement dans les menus. Le passage en arrière-plan verrouille la session. Les vérificateurs de mot de passe sont protégés par Android Keystore ; les bases locales (commerce et accès) sont chiffrées par SQLCipher, avec une clé protégée par Android Keystore.")
            }
            Button(onClick={vm.lock()},modifier=Modifier.fillMaxWidth()){Text(androidx.compose.ui.res.stringResource(R.string.ui_ab5b9e9d742c))}
        }
        "Équipe" -> {
            // Volet « Employés Bento & Salaires » (approche 2) : le
            // répertoire en carrousel de badges remplace la liste de
            // grosses cartes ; la fiche s'ouvre depuis un badge.
            EmployeeDirectory(vm,session,overview,
                onAddUser={form="user";name="";login="";password="";role="EMPLOYEE";rights=emptySet();individualTitle=""},
                onOpen={employeeDetail=it})
        }
        "Boutiques" -> {
            // Modification n° 10 : l'ajout devient une carte d'action
            // construite (icône, libellé) et la carte
            // d'établissement est recomposée — le logo (mécanisme VF-5)
            // ou, à défaut, l'image du métier en vraie place visuelle à
            // gauche ; en regard : le nom, le badge « Actuelle » pour la
            // boutique courante, le métier et le code, les coordonnées ;
            // dessous, les actions en vrais boutons : « Ouvrir » plein,
            // « Modifier » et le logo en boutons secondaires. Mêmes
            // câblages qu'auparavant ; avec une ou deux boutiques la
            // page tient sans défilement sur smartphone.
            val addShape=RoundedCornerShape(20.dp)
            val addColors=MaterialTheme.colorScheme
            Row(Modifier.fillMaxWidth().clip(addShape)
                .background(addColors.surface).border(1.dp,addColors.outline,addShape)
                .clickable(enabled=!state.loading) {form="store";editingStore=null;name="";code="";storeSector=session.store.sector;storeAddress="";storeCity="";storePhone="";storeEmail="";storeNiu="";storeWebsite="";reason="";ownerSalary="";ownerSalaryInitial=""}
                .padding(horizontal=16.dp,vertical=14.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                OpalineHaloIcon(R.drawable.ic_add,24.dp)
                Text(androidx.compose.ui.res.stringResource(R.string.ui_38193f24e48f),fontSize=15.sp,fontWeight=FontWeight.SemiBold)
            }
            OpalinePaged(overview?.stores.orEmpty()) {store -> OpalineCard(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                    // VF-5: le logo de la boutique, qui apparaît aussi
                    // dans le volet et le rail ; sans logo, l'image du
                    // métier tient la même place visuelle.
                    if(store.logoPath.isNotBlank())StoreLogoImage(store.logoPath,Modifier.size(72.dp))
                    else Image(painterResource(sectorImages[store.sector.coerceIn(0,4)]),null,
                        Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)),contentScale=ContentScale.Crop)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(store.name,fontSize=17.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f,fill=false))
                            if(store.id==session.store.id)Box(Modifier.clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal=8.dp,vertical=3.dp)) {
                                Text(androidx.compose.ui.res.stringResource(R.string.ui_75f19b3c1639),fontSize=10.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Text("${sectorNames[store.sector.coerceIn(0,4)]} · ${store.code}",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        // Modification n° 8 — établissement : courriel,
                        // NIU et site internet affichés sur la carte quand
                        // ils sont renseignés.
                        val contact=listOf(store.city,store.phone,store.email).filter {it.isNotBlank()}.joinToString(" · ")
                        if(contact.isNotBlank())Text(contact,fontSize=12.sp)
                        if(store.address.isNotBlank())Text(store.address,fontSize=12.sp)
                        if(store.niu.isNotBlank())Text("NIU : ${store.niu}",fontSize=12.sp)
                        if(store.website.isNotBlank())Text(store.website,fontSize=12.sp)
                    }
                }
                if(store.address.isBlank() && store.city.isBlank() && store.phone.isBlank() && store.email.isBlank() && store.niu.isBlank() && store.website.isBlank())
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_3bbca2b1d1ff),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={vm.switchStore(store.id)},modifier=Modifier.weight(1f)){Text(androidx.compose.ui.res.stringResource(R.string.ui_9fb440435a04))}
                    OutlinedButton(onClick={form="store";editingStore=store.id;name=store.name;code=store.code;storeSector=store.sector;storeAddress=store.address;storeCity=store.city;storePhone=store.phone;storeEmail=store.email;storeNiu=store.niu;storeWebsite=store.website;reason="";ownerSalary=overview?.employeeProfiles?.get(session.user)?.grossMonthly?.takeIf {it>0}?.toString() ?: "";ownerSalaryInitial=ownerSalary},modifier=Modifier.weight(1f)){Text(androidx.compose.ui.res.stringResource(R.string.ui_42e37604b638))}
                }
                onStoreFunding?.let { open ->
                    OutlinedButton(enabled=!state.loading,onClick={open(store.id)},modifier=Modifier.fillMaxWidth()){Text("Trésorerie du magasin")}
                }
                OutlinedButton(enabled=!state.loading,onClick={onOperatingCosts(store.id)},modifier=Modifier.fillMaxWidth()){Text(androidx.compose.ui.res.stringResource(R.string.ui_a560d002ba21))}
                OutlinedButton(enabled=!state.loading,onClick={logoTarget=store.id;logoPicker.launch(arrayOf("image/*"))},modifier=Modifier.fillMaxWidth()){Text(if(store.logoPath.isBlank())"Importer le logo" else "Changer le logo")}
            }}
        }
        "Profils & droits" -> {
            Button(enabled=!state.loading,onClick={form="role";editingRole=null;name="";rights=emptySet();reason=""}){Text(androidx.compose.ui.res.stringResource(R.string.ui_00033815fdcb))}
            OpalinePaged(overview?.roles.orEmpty().filterNot {it.id.startsWith("CUSTOM-PERSONAL-")}) {p -> OpalineCard(Modifier.fillMaxWidth()) {
                Text(p.name,fontWeight=FontWeight.Bold);Text("${p.rights.size} autorisations")
                OpalineHelp(label="Voir les droits",text=p.rights.sorted().joinToString("\n") {permissionLabel(it)})
                if(p.id.startsWith("CUSTOM-"))TextButton(onClick={
                    form="role";editingRole=p.id;name=p.name;rights=p.rights;reason=""
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_6bbe02249c30)) }
            }}
        }
        "Sécurité" -> {
            TextButton(onClick={vm.refresh()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d7d646faaecb))}
            OpalinePaged(overview?.events.orEmpty(),size=3) {e ->
                var detail by remember(e.id) {mutableStateOf(false)}
                OpalineCard(Modifier.fillMaxWidth()) {
                    Text(securityEventLabel(e.event),fontWeight=FontWeight.Bold)
                    Text(e.at,fontSize=11.sp)
                    Text(e.reason,fontSize=12.sp)
                    TextButton(onClick={detail=!detail}){Text(if(detail)"Masquer le détail" else "Qui / quoi / avant / après")}
                    if(detail) {
                        Text("Auteur : ${e.actor} · Établissement : ${e.store}",fontSize=11.sp)
                        Text("Cible : ${e.target}",fontSize=11.sp)
                        Text("Avant : ${securityStateText(e.before)}",fontSize=11.sp)
                        Text("Après : ${securityStateText(e.after)}",fontSize=11.sp)
                    }
                }
            }
            Text(androidx.compose.ui.res.stringResource(R.string.ui_c07d2119f442),fontSize=11.sp)
        }
    }
    }
    // Volet « Employés Bento & Salaires » : quand une fiche employé est
    // ouverte depuis le répertoire, elle remplace le contenu de
    // l'onglet (les deux présentations) ; « ‹ Équipe » revient à la liste.
    // Le titre du profil d'accès sert de fonction de repli quand la
    // fonction dédiée de la fiche est vide.
    val detailRoleName: (AccountSummary)->String = {detailUser ->
        val membership=overview?.memberships.orEmpty().firstOrNull {it.user==detailUser.id && it.store==session.store.id}
        val role=membership?.role
        overview?.roles.orEmpty().firstOrNull {it.id==role}?.name ?: AccessPolicy.labels[role] ?: ""
    }
    val content: @Composable ColumnScope.() -> Unit = {
        val detailUser=employeeDetail
        if(detailUser!=null) {
            EmployeeDetail(vm,session,detailUser,
                overview?.employeeProfiles?.get(detailUser.id) ?: EmployeeProfile(detailUser.id),
                detailRoleName(detailUser),
                onBack={employeeDetail=null},
                onEdit={selectedUser=detailUser;form="employee";reason="";ownerPassword=""},
                onManageAccess={selectedUser=detailUser;form="access";reason=""
                    val grant=overview?.memberships?.firstOrNull {it.user==detailUser.id}
                    sid=grant?.store ?: session.store.id
                    role=if(grant?.role?.startsWith("CUSTOM-PERSONAL-")==true)"INDIVIDUAL" else grant?.role ?: "EMPLOYEE"
                    individualTitle=if(grant?.role?.startsWith("CUSTOM-PERSONAL-")==true) overview?.roles.orEmpty().firstOrNull {it.id==grant.role}?.name ?: "" else ""
                },
                onToggleStatus={selectedUser=detailUser;form="status";reason=""},
                onResetPassword={selectedUser=detailUser;form="reset";reason="";password="";ownerPassword=""},
                onEditPhoto={photoEditorUser=detailUser.id})
        } else tabContent()
    }
    // T11 — presentations: phone and tablet portrait keep the tabs over a
    // single internally scrolled column (page 14 owns its scroll now);
    // tablet landscape deploys master-detail — the rubric list stays on
    // the left, the chosen rubric fills the right pane at once. The edit
    // dialogs below stay modal on every format: they are one-shot edits,
    // not step chains.
    val expanded=opalineExpanded(LocalOpalineWindowWidth.current.value.toInt(),LocalDensity.current.fontScale)
    if(expanded) {
        val c=MaterialTheme.colorScheme
        Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
            Column(Modifier.width(280.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                heading()
                tabNames.forEachIndexed { i,name ->
                    val active=tab.coerceIn(tabNames.indices)==i
                    val shape=RoundedCornerShape(18.dp)
                    val entry=Modifier.fillMaxWidth().clip(shape)
                        .background(if(active)c.primaryContainer else c.surfaceVariant.copy(alpha=0.45f))
                        .border(1.dp,if(active)c.primary else c.outline,shape)
                    Row(entry.testTag("security-nav-$i").clickable { tab=i }
                        .padding(horizontal=12.dp,vertical=11.dp),
                        verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        OpalineHaloIcon(tabIcons[name] ?: R.drawable.ic_clients,24.dp)
                        Text(name,fontSize=13.sp,lineHeight=17.sp,
                            fontWeight=if(active)FontWeight.Bold else FontWeight.Medium,
                            color=if(active)c.onPrimaryContainer else c.onSurface)
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(15.dp)) {
                content()
            }
        }
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement=Arrangement.spacedBy(15.dp)) {
            compactHeading()
            // Une seule rubrique (non-propriétaire) : rien à sélectionner,
            // la barre ne s'affiche pas. Fiche employé ouverte : la barre
            // laisse place au bouton « ‹ Équipe » de la fiche.
            if(tabNames.size>1 && employeeDetail==null)SecurityRubricBar(tabNames,tabIcons,tabShortNames,tab.coerceIn(tabNames.indices)) {tab=it}
            content()
        }
    }
    state.recoveryCode?.let {code -> RecoveryCodeDisplay(code,onDismiss={vm.dismissRecovery()})}
    // Volet « Employés Bento & Salaires » : la fiche employé a son propre
    // dialogue (EmployeeFormDialog, 3 onglets) ; les autres formulaires
    // gardent le dialogue générique.
    if(form=="employee" && selectedUser!=null) {
        val detailUser=selectedUser!!
        EmployeeFormDialog(vm,session,detailUser,
            overview?.employeeProfiles?.get(detailUser.id) ?: EmployeeProfile(detailUser.id),
            detailRoleName(detailUser),
            onClose={form="";password="";ownerPassword="";localError=""})
    } else if(form.isNotEmpty())OpalineDialog(onDismissRequest={form="";password="";ownerPassword="";localError=""},title={Text(when(form){"user"->"Ajouter une personne";"store"->if(editingStore==null)"Nouvel établissement" else "Modifier l’établissement";"role"->"Profil personnalisé";"password"->"Mot de passe";"reset"->"Réinitialiser un accès";"recovery"->"Code de secours propriétaire";"pin"->"Mon PIN personnel";else->selectedUser?.name ?: "Accès"})},text={
        Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            // Modification n° 3 : une erreur côté dépôt (après validation
            // locale) arrivait en state.message mais restait invisible ici
            // — seuls les messages locaux s'affichaient.
            OpalineError(localError.ifBlank {state.message})
            if(form in setOf("user","store","role","access","status"))
                SecretField(ownerPassword,{ownerPassword=it},"Confirmez votre mot de passe propriétaire")
            when(form) {
                "password" -> PasswordPanel(vm)
                "pin" -> PersonalPinPanel(vm)
                "user" -> {
                    OpalineField(name,{name=it},"Nom")
                    OpalineField(login,{login=it},"Identifiant")
                    SecretField(password,{password=it},"Mot de passe temporaire · 6 caractères minimum")
                    AccessChoice("Établissement",overview?.stores.orEmpty().map {it.id to it.name},sid,{sid=it})
                    AccessChoice("Profil",overview?.roles.orEmpty().filter {it.id!="OWNER" && !it.id.startsWith("CUSTOM-PERSONAL-")}.map {it.id to it.name}+listOf("INDIVIDUAL" to "Personnalisé · à la carte"),role,{role=it;if(it=="INDIVIDUAL"){rights=emptySet();individualTitle=""}})
                    if(role=="INDIVIDUAL") {
                        // Titre du profil à la carte (plan BoutiK-V1,
                        // modification 5) : juste avant l'éditeur de
                        // droits ; vide = enregistré « Personnalisé ».
                        OpalineField(individualTitle,{individualTitle=it},"Titre du profil · ex. Gérant")
                        IndividualRightsEditor(rights,{rights=it})
                    }
                }
                "store" -> {
                    OpalineField(name,{name=it},"Nom de l’établissement")
                    OpalineField(code,{code=it.take(3)},"Code unique · 3 caractères")
                    AccessChoice("Activité",sectorNames.mapIndexed {i,n -> i.toString() to n},storeSector.toString(),{storeSector=it.toInt()})
                    // VF-5: adresse, ville et téléphone — facultatifs à la
                    // création (elle reste rapide), complétables ensuite ;
                    // ils apparaissent sur les documents de la boutique.
                    OpalineField(storeAddress,{storeAddress=it},"Adresse · facultative")
                    OpalineField(storeCity,{storeCity=it},"Ville / quartier · facultatif")
                    OpalinePhoneField(storePhone,{storePhone=it},"Téléphone · facultatif")
                    // Modification n° 8 — établissement : courriel, NIU et
                    // site internet — facultatifs, jamais bloquants.
                    OpalineField(storeEmail,{storeEmail=it},"Adresse courriel · facultative",keyboard=KeyboardType.Email)
                    OpalineField(storeNiu,{storeNiu=it},"NIU · facultatif")
                    OpalineField(storeWebsite,{storeWebsite=it},"Site internet · facultatif")
                    if(editingStore!=null)OpalineField(reason,{reason=it},"Motif obligatoire")
                    // Volet « Employés Bento & Salaires » : salaire que le
                    // propriétaire se verse (facultatif, en modification
                    // seulement). C'est le salaire brut mensuel de sa
                    // propre fiche employé : il est inclus dans le total
                    // « Salaires & charges de personnel ». Jamais bloquant :
                    // vide, l'application utilise simplement les salaires
                    // connus.
                    if(editingStore!=null) {
                        OpalineMoneyField(ownerSalary,{ownerSalary=it},"Salaire que je me verse (FCFA / mois) · facultatif")
                        Text("Facultatif : si vous vous versez un salaire, il est inclus dans le total « Salaires & charges de personnel » des charges d'exploitation. Laissez vide sinon.",fontSize=12.sp)
                    }
                    // Modification n° 8 — établissement : documents de la
                    // boutique (création, douane, impôts, régularisation…),
                    // chiffrés et conservés en permanence ; la section
                    // n'apparaît qu'en modification, l'établissement
                    // devant exister avant d'y rattacher un document.
                    val storeIdForDocs=editingStore
                    if(storeIdForDocs!=null)StoreDocumentsPanel(vm,storeIdForDocs,ownerPassword)
                }
                "recovery" -> {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_62118cfdcd99))
                    SecretField(ownerPassword,{ownerPassword=it},"Votre mot de passe propriétaire")
                    OpalineHelp(text="Code valable un an, à usage unique, pour un mot de passe oublié sur cet appareil. Il ne restaure ni les données supprimées ni une clé Android perdue. Aucun code n’est envoyé automatiquement.")
                }
                "reset" -> {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_cb92b1390bb5))
                    SecretField(ownerPassword,{ownerPassword=it},"Votre mot de passe propriétaire")
                    SecretField(password,{password=it},"Mot de passe temporaire · 6 caractères minimum")
                    OpalineField(reason,{reason=it},"Motif obligatoire")
                }
                "access" -> {
                    fun selectStore(store:String) {
                        sid=store
                        val assigned=overview?.memberships.orEmpty().firstOrNull {it.user==selectedUser?.id && it.store==store}?.role
                        role=if(assigned?.startsWith("CUSTOM-PERSONAL-")==true)"INDIVIDUAL" else assigned ?: "REMOVE"
                        rights=overview?.roles.orEmpty().firstOrNull {it.id==assigned}?.rights.orEmpty()
                        // Titre du profil à la carte (plan BoutiK-V1,
                        // modification 5) : le titre enregistré pour cet
                        // établissement est pré-rempli ; un autre
                        // établissement, un autre titre (ou vide).
                        individualTitle=if(assigned?.startsWith("CUSTOM-PERSONAL-")==true) overview?.roles.orEmpty().firstOrNull {it.id==assigned}?.name ?: "" else ""
                    }
                    LaunchedEffect(selectedUser?.id){selectStore(sid)}
                    AccessChoice("Établissement",overview?.stores.orEmpty().map {it.id to it.name},sid,::selectStore)
                    val profiles=overview?.roles.orEmpty().filter {it.id!="OWNER" && !it.id.startsWith("CUSTOM-PERSONAL-")}
                    AccessChoice("Profil",listOf("REMOVE" to "Retirer l’accès")+profiles.map {it.id to it.name}+listOf("INDIVIDUAL" to "Personnalisé · à la carte"),role,{next ->
                        if(next=="INDIVIDUAL") {
                            rights=profiles.firstOrNull {it.id==role}?.rights ?: if(role=="INDIVIDUAL")rights else emptySet()
                            if(role!="INDIVIDUAL")individualTitle=""
                        }
                        role=next
                    })
                    val profile=profiles.firstOrNull {it.id==role}
                    if(role=="INDIVIDUAL") {
                        OpalineField(individualTitle,{individualTitle=it},"Titre du profil · ex. Gérant")
                        IndividualRightsEditor(rights,{rights=it})
                    }
                    else profile?.let {
                        OpalineHelp(label="Autorisations du profil",text=it.rights.sorted().joinToString("\n") {permissionLabel(it)}.ifBlank {"Aucune autorisation."})
                        TextButton(onClick={rights=it.rights;role="INDIVIDUAL";individualTitle=""}){Text("Personnaliser ces droits")}
                    }
                    OpalineField(reason,{reason=it},"Motif obligatoire")
                }
                "status" -> {Text("Confirmer ${if(selectedUser?.enabled==true)"la désactivation" else "la réactivation"} de ce compte.");OpalineField(reason,{reason=it},"Motif obligatoire")}
                // VF-8 (Master §9-01/03) : les droits regroupés par les onze
                // familles du cahier des charges, en liste défilante — plus
                // de pagination 5 par 5 — avec le marquage des droits
                // sensibles du §9.
                "role" -> {
                    OpalineField(name,{name=it},"Nom du profil")
                    PermissionGroups.groups.forEach { (group,permissions) ->
                        Text(group,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                        permissions.forEach { p ->
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                Checkbox(checked=p in rights,onCheckedChange={rights=if(it)rights+p else rights-p})
                                Column {
                                    Text(permissionLabel(p),fontSize=12.sp)
                                    if(p in PermissionGroups.sensitive)Text(androidx.compose.ui.res.stringResource(R.string.ui_73cbb84dd08c),fontSize=10.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    OpalineField(reason,{reason=it},"Motif obligatoire")
                }
            }
        }
    },confirmButton={if(form!="password" && form!="pin")Button(enabled=!state.loading,onClick={
        val action=form;val n=name;val l=login;val store=sid;val r=role;val why=reason
        val user=selectedUser;val permissions=rights;val storeCode=code;val sector=storeSector
        val title=individualTitle
        val sAddress=storeAddress;val sCity=storeCity;val sPhone=storePhone
        val sEmail=storeEmail;val sNiu=storeNiu;val sWebsite=storeWebsite
        val eOwnerSalary=ownerSalary;val eOwnerSalaryInitial=ownerSalaryInitial
        val roleId=editingRole;val storeId=editingStore
        val validation=runCatching {
            if(action in setOf("user","store","role","access","status"))require(ownerPassword.isNotBlank()) {"REAUTH_REQUIRED"}
            when(action) {
                "user" -> {nonblank(n);AccessPolicy.login(l);validateSecret(password)}
                "store" -> {nonblank(n);AccessPolicy.storeCode(storeCode);AccessPolicy.optionalEmail(sEmail);if(storeId!=null)nonblank(why)
                    if(eOwnerSalary.isNotBlank())parseMoney(eOwnerSalary)}
                "role" -> {nonblank(n);nonblank(why);AccessPolicy.grants(permissions)}
                "access","status" -> {require(user!=null);nonblank(why)}
                "reset" -> {require(user!=null);validateSecret(password);nonblank(why);require(ownerPassword.isNotBlank())}
                "recovery" -> require(ownerPassword.isNotBlank())
                else -> error("UNKNOWN_ACTION")
            }
        }
        if(validation.isFailure)localError=accessError(validation.exceptionOrNull()!!)
        else {
            val secret=password.toCharArray();val ownerSecret=ownerPassword.toCharArray()
            password="";ownerPassword="";form="";localError=""
            if(action=="recovery") {secret.fill('\u0000');vm.rotateRecovery(ownerSecret)}
            else vm.mutate(cleanup={secret.fill('\u0000');ownerSecret.fill('\u0000')}) {repo,token ->
                if(action in setOf("user","store","role","access","status"))repo.reauthenticateOwner(token,ownerSecret)
                when(action) {
                    "user" -> repo.addUser(token,n,l,secret,store,r,permissions.takeIf {r=="INDIVIDUAL"},individualTitle=title)
                    "store" -> if(storeId==null)repo.addStore(token,n,storeCode,sector,sAddress,sCity,sPhone,sEmail,sNiu,sWebsite) else {
                        repo.updateStore(token,storeId,n,storeCode,sector,why,sAddress,sCity,sPhone,sEmail,sNiu,sWebsite)
                        // Volet « Employés Bento & Salaires » : salaire que
                        // le propriétaire se verse — enregistré seulement
                        // s'il a changé (vide = 0 = non renseigné).
                        if(eOwnerSalary!=eOwnerSalaryInitial)
                            repo.setOwnerSalary(token,storeId,if(eOwnerSalary.isBlank())0L else parseMoney(eOwnerSalary),why)
                    }
                    "access" -> repo.setAccess(token,user!!.id,store,r.takeUnless {it=="REMOVE" || it=="INDIVIDUAL"},why,permissions.takeIf {r=="INDIVIDUAL"},individualTitle=title)
                    "status" -> repo.setEnabled(token,user!!.id,!user.enabled,why)
                    "role" -> repo.saveRole(token,roleId,n,permissions,why)
                    "reset" -> repo.resetUserPassword(token,user!!.id,ownerSecret,secret,why)
                }
            }
        }
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_71dc74873e23))}})
}
private fun validateSecret(value: String) {
    val chars=value.toCharArray()
    try {AccessPolicy.password(chars)} finally {chars.fill('\u0000')}
}

fun securityEventLabel(event: String): String=mapOf(
    "SENSITIVE_REAUTH" to "Action sensible confirmée", "LOGIN" to "Connexion", "CREDENTIAL_FAILED" to "Vérification refusée", "ACCESS_CHANGED" to "Accès modifié",
    "ROLE_CHANGED" to "Profil modifié", "USER_STATUS" to "État du compte modifié", "USER_CREATED" to "Compte créé",
    "STORE_CREATED" to "Établissement créé", "STORE_UPDATED" to "Établissement modifié", "STORE_SWITCHED" to "Établissement sélectionné", "STORE_LOGO_UPDATED" to "Logo de l’établissement mis à jour",
    "STORE_DOCUMENT_ADDED" to "Document d’établissement ajouté", "STORE_DOCUMENT_REMOVED" to "Document d’établissement retiré",
    "EMPLOYEE_PROFILE_UPDATED" to "Fiche employé mise à jour", "EMPLOYEE_PHOTO_UPDATED" to "Photo de l’employé mise à jour",
    "EMPLOYEE_ID_DOCUMENT_ADDED" to "Pièce d’identité ajoutée", "EMPLOYEE_ID_DOCUMENT_UPDATED" to "Pièce d’identité modifiée",
    "EMPLOYEE_ID_DOCUMENT_REMOVED" to "Pièce d’identité retirée", "EMPLOYEE_EMERGENCY_CONTACTS_UPDATED" to "Contacts d’urgence mis à jour",
    "EMPLOYEE_SALARY_UPDATED" to "Salaire du propriétaire mis à jour", "USER_RENAMED" to "Compte renommé",
    "PERSONAL_PIN_CHANGED" to "PIN personnel modifié", "OWNER_RECOVERY_ROTATED" to "Code de secours renouvelé", "OWNER_RECOVERED" to "Accès propriétaire récupéré",
    "BIOMETRIC_ARMED" to "Empreinte activée", "BIOMETRIC_DISARMED" to "Empreinte désactivée", "BIOMETRIC_UNLOCK" to "Déverrouillage par empreinte", "BIOMETRIC_INVALIDATED" to "Empreinte invalidée",
    "OWNER_RECOVERY_FAILED" to "Récupération refusée", "PASSWORD_CHANGED" to "Mot de passe modifié", "PASSWORD_RESET" to "Accès réinitialisé",
    "SPACE_CREATED" to "Espace créé", "LEGACY_SPACE_CLAIMED" to "Boutique existante protégée", "LOGOUT" to "Déconnexion"
)[event] ?: "Événement de sécurité"

fun securityStateText(raw: String): String = runCatching {
    val state=org.json.JSONObject(raw)
    if(state.length()==0)"Détail non enregistré pour cet événement."
    else state.keys().asSequence().toList().sorted().joinToString("\n") {key ->
        val value=state.get(key)
        val label=mapOf("name" to "Nom","code" to "Code","sector" to "Activité","role" to "Profil",
            "permissions" to "Autorisations","store" to "Établissement","enabled" to "Actif",
            "address" to "Adresse","city" to "Ville","phone" to "Téléphone",
            "email" to "Courriel","niu" to "NIU","website" to "Site internet",
            "category" to "Catégorie","document" to "Document",
            "idType" to "Pièce d'identité","idNumber" to "Numéro de pièce","idExpiry" to "Expiration de la pièce",
            "contract" to "Type de contrat","hireDate" to "Date d'embauche","emergencyName" to "Contact d'urgence",
            "emergencyPhone" to "Téléphone d'urgence","notes" to "Notes",
            "jobTitle" to "Fonction","trialEnd" to "Fin de période d'essai",
            "grossMonthly" to "Salaire brut mensuel","chargesMonthly" to "Charges mensuelles",
            "contacts" to "Contacts d'urgence","type" to "Type de pièce","number" to "Numéro de pièce")[key] ?: key
        val text=when {
            value==org.json.JSONObject.NULL -> "Aucun"
            key=="permissions" && value is org.json.JSONArray -> (0 until value.length()).joinToString(", ") {permissionLabel(value.getString(it))}.ifBlank {"Aucune"}
            key=="sector" && value is Number -> sectorNames.getOrNull(value.toInt()) ?: "Non renseignée"
            key=="role" -> AccessPolicy.labels[value.toString()] ?: "Profil personnalisé (${value})"
            value is Boolean -> if(value)"Oui" else "Non"
            else -> value.toString()
        }
        "$label : $text"
    }
}.getOrDefault("Détail non lisible ; l’événement original est conservé.")

@Composable private fun RecoveryCodeDisplay(code: CharArray,onDismiss: ()->Unit) {
    var confirmed by remember {mutableStateOf(false)}
    OpalineDialog(onDismissRequest=onDismiss,title={Text(androidx.compose.ui.res.stringResource(R.string.ui_a86871a430f2))},text={
        Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_2288114b15f2))
            Text(String(code),fontSize=17.sp,fontWeight=FontWeight.Bold)
            Text(androidx.compose.ui.res.stringResource(R.string.ui_7fc905d08ad1),fontSize=12.sp)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(checked=confirmed,onCheckedChange={confirmed=it})
                Text(androidx.compose.ui.res.stringResource(R.string.ui_40c0cd6ba2a7),fontSize=12.sp)
            }
        }
    },confirmButton={Button(enabled=confirmed,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})
}
@Composable private fun OwnerRecoveryDialog(vm: SecurityViewModel,onDismiss: ()->Unit) {
    var code by remember {mutableStateOf("")}
    var password by remember {mutableStateOf("")}
    var confirm by remember {mutableStateOf("")}
    var error by remember {mutableStateOf("")}
    OpalineDialog(onDismissRequest={code="";password="";confirm="";onDismiss()},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_5fd5bd6c50d5))},text={
        Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_a53f4d489146),fontSize=12.sp)
            SecretField(code,{code=it},"Code de secours propriétaire")
            SecretField(password,{password=it},"Nouvelle phrase de passe · 6 caractères minimum")
            SecretField(confirm,{confirm=it},"Confirmer")
            OpalineError(error.ifBlank {vm.state.message})
        }
    },confirmButton={Button(enabled=!vm.state.loading,onClick={
        val valid=runCatching {require(password==confirm);validateSecret(password)}
        if(valid.isFailure)error="Vérifiez la confirmation et les 6 caractères minimum."
        else {
            val secret=code.toCharArray();val next=password.toCharArray()
            code="";password="";confirm="";vm.recover(secret,next);onDismiss()
        }
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_ba30d74b205b))}})
}

@Composable private fun PersonalPinPanel(vm: SecurityViewModel) {
    var current by remember {mutableStateOf("")}
    var pin by remember {mutableStateOf("")}
    var confirm by remember {mutableStateOf("")}
    var error by remember {mutableStateOf("")}
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        SecretField(current,{current=it},"Votre mot de passe actuel")
        SecretField(pin,{pin=it.take(12)},"Votre nouveau PIN · 6 à 12 chiffres",numeric=true)
        SecretField(confirm,{confirm=it.take(12)},"Confirmer le PIN",numeric=true)
        OpalineError(error.ifBlank {vm.state.message})
        Button(enabled=!vm.state.loading,onClick={
            val chars=pin.toCharArray()
            val valid=try {runCatching {require(pin==confirm) {"PIN_FORMAT"};AccessPolicy.pin(chars)}} finally {chars.fill('\u0000')}
            if(valid.isFailure)error=accessError(valid.exceptionOrNull()!!)
            else {
                val password=current.toCharArray();val next=pin.toCharArray()
                current="";pin="";confirm="";vm.personalPin(password,next)
            }
        }){Text(androidx.compose.ui.res.stringResource(R.string.ui_963ae4344832))}
    }
}

@Composable private fun IndividualRightsEditor(rights:Set<String>,onChange:(Set<String>)->Unit) {
    var openGroup by remember {mutableStateOf("")}
    var help by remember {mutableStateOf<Pair<String,String>?>(null)}
    val mapped=PermissionGroups.groups.flatMap {it.second}.toSet()
    val extra=AccessPolicy.permissions.minus(mapped).sorted()
    val groups=if(extra.isEmpty())PermissionGroups.groups else PermissionGroups.groups+listOf("Autres droits" to extra)
    Text("${rights.size} autorisation(s)",style=MaterialTheme.typography.titleSmall)
    groups.forEach {(group,permissions) ->
        TextButton(onClick={openGroup=if(openGroup==group)"" else group}){Text("$group · ${permissions.count {it in rights}} / ${permissions.size}")}
        if(openGroup==group)permissions.forEach {p ->
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(permissionLabel(p),Modifier.weight(1f),fontSize=13.sp)
                Switch(p in rights,{onChange(if(it)rights+p else rights-p)})
                TextButton(onClick={help=group to p}){Text("ⓘ")}
            }
        }
    }
    help?.let {(group,p) ->
        OpalineDialog(onDismissRequest={help=null},title={Text(permissionLabel(p))},text={
            val detail=when(p){
                "cash.close" -> "Permet de saisir les montants comptés et de clôturer sa session de caisse. La supervision d’une autre caisse reste réservée au propriétaire et au gérant." 
                "supplier.accounts" -> "Permet de consulter les comptes fournisseurs et les soldes de trésorerie. D’autres droits peuvent être requis pour modifier une écriture."
                "credit.approve" -> "Permet d’approuver du crédit et autorise certains mouvements sensibles de trésorerie, avec les autres droits requis."
                "cash.use" -> "Permet d’enregistrer des mouvements sur sa caisse ouverte, notamment des dépenses courantes dans la limite des espèces disponibles."
                else -> "Autorise l’action « ${permissionLabel(p)} » dans le module $group, pour cette boutique. Ne donne pas automatiquement les autres droits du module."
            }
            Text(detail)
        },confirmButton={TextButton(onClick={help=null}){Text("Fermer")}})
    }
}
