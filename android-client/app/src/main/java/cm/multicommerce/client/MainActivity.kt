package cm.multicommerce.client

import android.content.Intent
import android.app.KeyguardManager
import android.app.Activity
import android.view.WindowManager
import androidx.lifecycle.ViewModelProvider
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

val localPermissions=setOf("sale.negotiate","sale.return","sale.refund","customer.advance","customer.reserve","credit.approve","supplier.accounts","stock.transfer.send","stock.transfer.receive","stock.risk.decide","stock.initialize","catalog.write","buy.write","receive.validate","sale.validate","sale.draft","stock.read","stock.count","stock.hold","stock.release","sale.read","audit.read","cash.open","cash.use","cash.read","cash.close","customers.write","accounts.read","credit.allow","payment.receive","alerts.manage","dashboard.global","mode.manage")
val sectorNames=listOf("Bar & Restaurant","Quincaillerie","Mode & Shopping","Téléphonie & High-Tech","Alimentation & Supérette")
val sectorImages=listOf(R.drawable.sector_1,R.drawable.sector_2,R.drawable.sector_3,R.drawable.sector_4,R.drawable.sector_0)
val sectorIcons=listOf(R.drawable.ic_bottle,R.drawable.ic_tool,R.drawable.ic_shirt,R.drawable.ic_phone,R.drawable.ic_food)
// Line-art environment motifs (outline only, full-width backdrop), indexed
// like sectorNames: glass, wrench, hanger, smartphone, apple.
val sectorMotifs=listOf(R.drawable.bg_sector_0,R.drawable.bg_sector_1,R.drawable.bg_sector_2,R.drawable.bg_sector_3,R.drawable.bg_sector_4)
// A non-owner asked to enter another environment: the session is locked and
// this target survives until the next successful sign-in resolves it.
private data class PendingEnvironment(val sector: Int,val label: String)
// TEMPORAIRE — phase de tests (demande de Steve, 22 nov. 2026) : deux
// assouplissements PROVISOIRES, à REMETTRE sur son signal quand tous les
// tests seront complétés. Point de bascule unique : repasser chaque
// constante à true réactive la protection correspondante, sans autre
// modification de code.
//  - AUTO_LOCK_ON_EXIT_ENABLED : verrouillage automatique de la session
//    quand l'application passe en arrière-plan (onStop). Le verrouillage
//    MANUEL (« Verrouiller », cadenas) reste toujours actif.
//  - SCREEN_CAPTURE_PROTECTION_ENABLED : interdiction de capture d'écran
//    (FLAG_SECURE, qui masque aussi l'aperçu dans les applis récentes).
private object TestPhaseRelaxations {
    const val AUTO_LOCK_ON_EXIT_ENABLED=false
    const val SCREEN_CAPTURE_PROTECTION_ENABLED=false
}
class MainActivity: ComponentActivity() {
    // ALT-002: the POST_NOTIFICATIONS grant state (Android 13+) and the
    // contextual permission request, launched when the owner turns the
    // notifications setting on in Paramètres.
    private var notificationsGranted by mutableStateOf(false)
    private val notificationPermissionLauncher=registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted -> notificationsGranted=granted }
    private fun requestNotificationsPermission() {
        if(android.os.Build.VERSION.SDK_INT>=33)notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    // A tap on the grouped alert notification asks the session UI to land on
    // the alerts page once a session is (or becomes) available.
    private var openAlertsPending by mutableStateOf(false)
    override fun attachBaseContext(base: android.content.Context) {
        val language=base.getSharedPreferences("native-risk-02",MODE_PRIVATE).getString("app_language","fr").takeIf {it in setOf("fr","en")} ?: "fr"
        val configuration=android.content.res.Configuration(base.resources.configuration)
        configuration.setLocale(java.util.Locale.forLanguageTag(language))
        super.attachBaseContext(base.createConfigurationContext(configuration))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FxRates.schedule(applicationContext)
        // BKP-001: a staged restore is applied BEFORE anything opens a
        // database (the repositories are created lazily, at composition).
        // The swap re-verifies the staged files first; on any failure the
        // current databases stay untouched and the outcome is announced
        // after the owner signs in (last-restore.json).
        runCatching { BackupService.applyPendingRestore(applicationContext) }
        // TEMPORAIRE (tests) : voir TestPhaseRelaxations — captures autorisées.
        if(TestPhaseRelaxations.SCREEN_CAPTURE_PROTECTION_ENABLED)window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        notificationsGranted=AlertNotifications.canPost(this)
        if(intent?.getBooleanExtra(AlertNotifications.EXTRA_OPEN_ALERTS,false)==true)openAlertsPending=true
        setContent { Client() }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if(intent.getBooleanExtra(AlertNotifications.EXTRA_OPEN_ALERTS,false))openAlertsPending=true
    }
    private val access by lazy {ViewModelProvider(this)[SecurityViewModel::class.java]}
    private var deviceConfirmed by mutableStateOf(false)
    private var confirmationPending=false
    private var deviceMessage by mutableStateOf("")
    @Suppress("DEPRECATION") private fun confirmDevice() {
        val manager=getSystemService(KeyguardManager::class.java)
        val intent=manager.createConfirmDeviceCredentialIntent("Protéger la boutique","Confirmez le verrouillage de cet appareil pour rattacher les données existantes.")
        if(intent==null)deviceMessage="Activez un verrouillage Android dans les paramètres de l’appareil, puis réessayez."
        else {confirmationPending=true;startActivityForResult(intent,702)}
    }
    @Deprecated("Legacy credential confirmation result")
    override fun onActivityResult(requestCode: Int,resultCode: Int,data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==702) {confirmationPending=false;deviceConfirmed=resultCode==Activity.RESULT_OK}
    }
    private var deviceReceiverRegistered=false
    private val deviceLockReceiver=object: android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context,intent: Intent) {
            if(intent.action==Intent.ACTION_SCREEN_OFF)access.lock()
        }
    }
    override fun onStart() {
        super.onStart()
        if(!deviceReceiverRegistered) {
        val filter=android.content.IntentFilter(Intent.ACTION_SCREEN_OFF)
        if(android.os.Build.VERSION.SDK_INT>=33)registerReceiver(deviceLockReceiver,filter,android.content.Context.RECEIVER_NOT_EXPORTED)
        else { registerReceiver(deviceLockReceiver,filter) }
        deviceReceiverRegistered=true
        }
        if(getSystemService(KeyguardManager::class.java).isKeyguardLocked)access.lock()
    }
    override fun onResume() {
        super.onResume()
        if(getSystemService(KeyguardManager::class.java).isKeyguardLocked)access.lock()
    }
    override fun onDestroy() {
        runCatching {unregisterReceiver(deviceLockReceiver)}
        super.onDestroy()
    }
    override fun onStop() {
        // TEMPORAIRE (tests) : voir TestPhaseRelaxations — plus de
        // verrouillage automatique en quittant l'application.
        if(TestPhaseRelaxations.AUTO_LOCK_ON_EXIT_ENABLED && !isChangingConfigurations && !confirmationPending)access.lock()
        super.onStop()
    }
    @Composable private fun Client() {
        val security=access
        val appContext=applicationContext
        val prefs=remember { getSharedPreferences("native-risk-02",MODE_PRIVATE) }
        var configured by remember { mutableStateOf(prefs.getBoolean("configured",false)) }
        var pendingEnvironment by remember { mutableStateOf<PendingEnvironment?>(null) }
        // Défaut n° 1 : depuis le sélecteur d'environnement, un métier
        // couvert sans boutique propose la création — le nonce rouvre le
        // formulaire de la page 14 avec le métier pré-sélectionné.
        var createStoreSector by remember { mutableIntStateOf(-1) }
        var createStoreNonce by remember { mutableIntStateOf(0) }
        // Theme mode: SYSTEM by default (follows the device). A legacy explicit
        // "opaline_dark" choice is migrated once; afterwards only the mode is stored.
        var themeModeName by rememberSaveable { mutableStateOf(
            prefs.getString("opaline_theme_mode",null)?.takeIf { runCatching { OpalineThemeMode.valueOf(it) }.isSuccess }
                ?: if(prefs.contains("opaline_dark")) (if(prefs.getBoolean("opaline_dark",false)) OpalineThemeMode.DARK else OpalineThemeMode.LIGHT).name
                else OpalineThemeMode.SYSTEM.name) }
        val themeMode=OpalineThemeMode.valueOf(themeModeName)
        val systemDark=isSystemInDarkTheme()
        val dark=when(themeMode) { OpalineThemeMode.SYSTEM->systemDark; OpalineThemeMode.LIGHT->false; OpalineThemeMode.DARK->true }
        var appearance by rememberSaveable { mutableIntStateOf(prefs.getInt("opaline_appearance",1).coerceIn(0,5)) }
        // ALT-002 notification preferences (device-level, set in Paramètres):
        // important alerts on by default, "À traiter" included only on opt-in.
        var notifEnabled by remember { mutableStateOf(prefs.getBoolean("alerts_notifications",true)) }
        var notifIncludeHandle by remember { mutableStateOf(prefs.getBoolean("alerts_notifications_handle",false)) }
        val colors=opalineScheme(appearance,dark)
        MaterialTheme(colorScheme=colors, shapes=Shapes(
            small=RoundedCornerShape(10.dp), medium=RoundedCornerShape(13.dp),
            large=RoundedCornerShape(28.dp), extraLarge=RoundedCornerShape(30.dp)), typography=Typography(
            headlineMedium=androidx.compose.ui.text.TextStyle(fontSize=28.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold),
            titleLarge=androidx.compose.ui.text.TextStyle(fontSize=19.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold),
            bodyLarge=androidx.compose.ui.text.TextStyle(fontSize=14.sp,lineHeight=21.sp),
            bodyMedium=androidx.compose.ui.text.TextStyle(fontSize=13.sp,lineHeight=19.sp))) {
            Surface(Modifier.fillMaxSize()) {
                val accessState=security.state
                // Modification n° 2 : dès que l'espace est configuré, le pays
                // et la monnaie enregistrés alimentent le porteur global
                // (devise affichée partout, indicatif des téléphones).
                LaunchedEffect(accessState.configured) {
                    if(accessState.configured)security.loadLocale {iso,currency -> LocaleSettingsHolder.apply(iso,currency)}
                }
                val session=accessState.session
                if(session==null) {
                    Box(Modifier.fillMaxSize()) {
                        AccessEntry(security,legacy=configured,
                            shopDefault=prefs.getString("shop","") ?: "",ownerDefault=prefs.getString("owner","") ?: "",
                            confirmed=deviceConfirmed,onConfirm={confirmDevice()},sectorDefault=prefs.getInt("sector",0),
                            loginDefault=prefs.getString("last_login","") ?: "",onSetup={company,shop,code,name,login,password,pin,sector,address,city,phone,countryIso,currencyCode,shopEmail,shopNiu,shopWebsite ->
                                security.initialize(company,shop,code,name,login,password,
                                    prefs.getString("store",null).takeIf {configured},prefs.getString("user",null).takeIf {configured},deviceConfirmed,sector,pin,address,city,phone,countryIso,currencyCode,shopEmail,shopNiu,shopWebsite)
                            })
                        // A non-owner chose another environment: the session was
                        // locked and this sign-in is the gate to that environment.
                        pendingEnvironment?.let { pending ->
                            OpalineCard(Modifier.align(Alignment.TopCenter).padding(horizontal=16.dp,vertical=14.dp).widthIn(max=540.dp)) {
                                Text("Connectez-vous pour entrer dans l’environnement « ${pending.label} ».",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                                Text(androidx.compose.ui.res.stringResource(R.string.ui_fcf3934fe5c1),fontSize=11.sp,lineHeight=16.sp)
                                TextButton(onClick={pendingEnvironment=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}
                            }
                        }
                        if(deviceMessage.isNotBlank())OpalineError(deviceMessage)
                    }
                } else if(session.mustChange) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=32.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        PasswordPanel(security,required=true)
                        TextButton(onClick={security.lock()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_999b0b2dbc45))}
                    }
                } else key(session.token) {
                    val actor=remember(session.token) {LocalActor(session.user,session.role,prefs.getString("device",null) ?: newId().also {prefs.edit().putString("device",it).apply()},session.store.id,session.rights)}
                    val commerce=remember(session.token) {
                        ViewModelProvider(security.commerceStore,CommerceViewModel.Factory({
                            LocalCommerce(appContext,actor,authorizer={permission ->
                                check(security.isSessionActive(session.token)) {"SESSION_INVALID"}
                                security.repository.authorize(session.token,session.store.id,permission)
                            },transactionBoundary=security.repository.commandBoundary(session.token,session.store.id) {security.isSessionActive(session.token)},
                            scopeAuthorizer={store,permission -> check(security.isSessionActive(session.token)) {"SESSION_INVALID"};security.repository.authorizeCostScope(session.token,store,permission)},
                            transferAuthorizer={store,permission ->check(security.isSessionActive(session.token)) {"SESSION_INVALID"};security.repository.authorizeTransferScope(session.token,store,permission)},
                            dashboardAuthorizer={store,permission ->check(security.isSessionActive(session.token)) {"SESSION_INVALID"};security.repository.authorizeDashboardScope(session.token,store,permission)},
                            storeCodeProvider={session.store.code},
                            licenseGate={check(security.isSessionActive(session.token)) {"SESSION_INVALID"};security.repository.requireStoreSectorLicensed(session.store.id)},
                            licenseFactProvider={storeId -> security.repository.licenseAlertFact(storeId)},
                            storeCodesProvider={security.repository.companyStoreCodes(session.token)},
                            authFactProvider={storeId -> security.repository.authAlertFact(storeId)},
                            salaryMonthlyTotalProvider={security.repository.employeeSalaryMonthlyTotal(session.token,session.store.id)},
                            // Volet « Employés Bento & Salaires » : détail
                            // par salarié pour la boîte ⓘ de la ligne
                            // « Salaires du personnel ».
                            salaryBreakdownProvider={security.repository.employeeSalaryBreakdown(session.token,session.store.id)})
                        }) {security.isSessionActive(session.token)})[CommerceViewModel::class.java]
                    }
                    val repository=commerce.repository
                    val data=commerce.state.snapshot
                    val busy=commerce.state.busy
                    var message by commerce.workspace.message
                    var page by commerce.workspace.page
                    var cart by commerce.workspace.cart;var draftOp by commerce.workspace.draftOp;var loaded by commerce.workspace.loaded
                    var modeConfig by commerce.workspace.storeMode
                    var selectedCustomer by commerce.workspace.selectedCustomer
                    var chooseCustomer by commerce.workspace.chooseCustomer
                    var createInternationalCustomer by remember(session.token) {mutableStateOf(false)}
                    var customerQuery by commerce.workspace.customerQuery
                    var productQuery by commerce.workspace.productQuery
                    var activity by commerce.workspace.activity
                    var reportStart by commerce.workspace.reportStart
                    var reportEnd by commerce.workspace.reportEnd
                    var invoiceSearch by commerce.workspace.invoiceSearch
                    var invoiceStart by commerce.workspace.invoiceStart
                    var invoiceEnd by commerce.workspace.invoiceEnd
                    var invoiceFilter by commerce.workspace.invoiceFilter
                    var invoicePage by commerce.workspace.invoicePage
                    var auditSearch by commerce.workspace.auditSearch
                    var auditStart by commerce.workspace.auditStart
                    var auditEnd by commerce.workspace.auditEnd
                    var auditPage by commerce.workspace.auditPage
                    var invoiceLive by commerce.workspace.invoiceLive
                    // VF-6 — modèle de facture de la boutique courante :
                    // préférence d'affichage par boutique, conservée dans
                    // les mêmes SharedPreferences que l'apparence (ce n'est
                    // pas un droit d'accès), défaut Classique. L'identité
                    // de la boutique vient du profil VF-5 de la session.
                    var invoiceTemplateName by remember(session.store.id) { mutableStateOf(prefs.getString("invoice_template_"+session.store.id,null) ?: InvoiceTemplate.CLASSIQUE.name) }
                    val invoiceTemplate=InvoiceTemplate.fromName(invoiceTemplateName)
                    val invoiceShop=remember(session.store) { session.store.toInvoiceShop() }
                    LaunchedEffect(invoiceShop,invoiceTemplate,appearance) {
                        commerce.workspace.invoiceShop.value=invoiceShop
                        commerce.workspace.invoiceTemplate.value=invoiceTemplate
                        commerce.workspace.invoiceColors.value=invoicePdfColors(opalinePalette(appearance,false))
                    }
                    val refreshNeeded=commerce.state.refreshNeeded
                    var dialog by commerce.workspace.dialog;var invoice by commerce.workspace.invoice
                    fun act(work: ()->Unit,done: ()->Unit={}) {
                        if(commerce.state.busy)return
                        val submitted=dialog
                        submitted?.let {it.pending=true;it.error=""}
                        message=""
                        commerce.execute(work) {result ->
                            submitted?.pending=false
                            if(!result.commandSucceeded) {
                                val failure=result.commandError!!
                                if(failure.message?.startsWith("SESSION_")==true)security.lock()
                                else {message=friendly(failure);submitted?.error=message}
                            } else {
                                if(dialog===submitted)dialog=null
                                done()
                                if(result.refreshError!=null)message="Commande terminée, mais affichage non actualisé. Ne répétez pas l’opération : utilisez Actualiser."
                            }
                        }
                    }
                    fun <T> read(request: CommerceQuery<T>,done: (T)->Unit) {
                        if(commerce.state.busy)return
                        val submitted=dialog
                        submitted?.let {it.pending=true;it.error=""}
                        message=""
                        commerce.read(request,{value ->
                            submitted?.pending=false
                            if(dialog===submitted)dialog=null
                            done(value)
                        }) {failure ->
                            submitted?.pending=false
                            if(failure.message?.startsWith("SESSION_")==true)security.lock()
                            else {message=friendly(failure);submitted?.error=message}
                        }
                    }
                    fun saveCart(next: List<CartLine>,customer: String?=selectedCustomer) { val op=draftOp;act({repository.saveDraft(op,next,customer)},{cart=next;selectedCustomer=customer;message="Brouillon enregistré sur cet appareil."}) }
                    // After a confirmed sale, the created invoice sheet opens
                    // directly (T4): live status first, then the original
                    // document, so the sheet shows current after-sales state.
                    fun showCreatedInvoice(saleId: String) {
                        if(saleId.isBlank())return
                        read(CommerceQuery.InvoiceStatus(saleId)) {live -> invoiceLive=live;read(CommerceQuery.Invoice(saleId)) {created -> invoice=created}}
                    }
                    // Resolve a pending environment entry right after sign-in:
                    // switch to a store of that environment when the signed-in
                    // account holds one; otherwise refuse and keep the account in
                    // its own environment (where this sign-in landed it).
                    LaunchedEffect(session.token) {
                        val pending=pendingEnvironment
                        if(pending!=null) {
                            pendingEnvironment=null
                            val target=security.state.overview?.stores?.firstOrNull {it.sector==pending.sector}
                            if(target==null)message="Accès refusé : ce compte n’a pas accès à l’environnement « ${pending.label} ». Vous êtes resté dans votre environnement."
                            else if(target.id!=session.store.id)security.switchStore(target.id)
                        }
                    }
                    LaunchedEffect(Unit) {
                        if(!loaded && !commerce.state.busy)act({}, {
                            commerce.state.snapshot?.draft?.let { d ->
                                draftOp=d.getString("id")
                                selectedCustomer=if(d.isNull("customer"))null else d.getString("customer")
                                cart=JSONArray(d.getString("payload")).objects().map { l -> CartLine(l.getString("supply"),l.getString("name"),l.getString("unit"),l.getLong("qty"),l.getLong("price"),l.catalogRows("packs").map {SalePackSlice.read(it)}) }
                            };loaded=true
                        })
                    }
                    // A notification tap (or an attention row of another store
                    // in the owner dashboard) lands on the alerts page of the
                    // session that has just been established.
                    LaunchedEffect(session.token) {
                        if(openAlertsPending) {openAlertsPending=false;commerce.workspace.navigateTo(9)}
                    }
                    // BKP-001: after a restore applied at startup, the owner
                    // is told the outcome and the event is journalised in the
                    // RESTORED databases (the pre-restore request lives in
                    // the automatic point taken just before the restart).
                    LaunchedEffect(session.token) {
                        val note=BackupService.peekLastRestore(appContext)
                        if(note!=null && session.role=="OWNER") {
                            BackupService.clearLastRestore(appContext)
                            val label=note.optString("label")
                            when(note.optString("status")) {
                                "APPLIED" -> {
                                    act({repository.logBackupEvent(newId(),"BACKUP_RESTORED","Restauration appliquée au démarrage : $label")})
                                    security.executeBackup({security.repository.logBackupEvent(session.token,"BACKUP_RESTORED","Restauration appliquée au démarrage : $label")}) {}
                                    message="Restauration terminée : vos données actuelles sont celles de la sauvegarde « $label »."
                                }
                                "FAILED" -> message="La restauration préparée n’a pas pu être appliquée au démarrage. Vos données actuelles sont intactes."
                            }
                        }
                    }
                    // Load the alerts (with lifecycle) once the session data is
                    // ready: the "À traiter" page reuses this state and the
                    // notification evaluation below consumes it.
                    LaunchedEffect(loaded) {
                        if(loaded)read(CommerceQuery.Alerts) {result -> commerce.workspace.alertsView.value=result}
                    }
                    // MOD-001/002: the active store's display-mode configuration
                    // drives the menu filtering of the whole shell. Reloaded per
                    // session (a store switch starts a new session here).
                    LaunchedEffect(session.token,loaded) {
                        if(loaded)read(CommerceQuery.ModeConfig) {result -> modeConfig=parseStoreModeConfig(result)}
                    }
                    // LIC-002: the trades covered by the trial or by active
                    // licences filter the environment switcher below (the
                    // current store always stays listed: it remains open for
                    // consultation even when its trade is no longer covered).
                    var coveredSectors by remember { mutableStateOf<Set<Int>?>(null) }
                    LaunchedEffect(session.token) {
                        security.loadLicenseState {loadedState,_ -> if(loadedState!=null)coveredSectors=loadedState.coveredSectors }
                    }
                    // ALT-002 evaluation: post or clear the single grouped
                    // summary notification when the notifiable set changes.
                    val alertsData by commerce.workspace.alertsView
                    LaunchedEffect(alertsData,notifEnabled,notifIncludeHandle) {
                        val views=alertsData?.let { parseAlertViews(it) } ?: return@LaunchedEffect
                        val notifiable=AlertNotifications.notifiable(views,notifIncludeHandle)
                        val signature=AlertNotifications.signature(notifiable)
                        if(signature!=prefs.getString("alerts_notified_signature","")) {
                            prefs.edit().putString("alerts_notified_signature",signature).apply()
                            if(notifEnabled && notifiable.isNotEmpty())AlertNotifications.post(appContext,notifiable)
                            else AlertNotifications.cancel(appContext)
                        }
                    }
                    val state=data
                    var searchOpen by remember { mutableStateOf(false) }
                    // Refonte, Chantier 2 bis (Charte §4 ter) : fiche
                    // produit ouverte depuis la vente — la tuile touchée,
                    // la vue catalogue chargée à la demande pour alimenter
                    // la fiche (famille, variantes, conditionnements ; les
                    // prix et le stock viennent du snapshot), la quantité
                    // et l'erreur du dialogue de fiche.
                    var saleSheetItem by remember { mutableStateOf<StockItem?>(null) }
                    var saleSheetCatalog by remember { mutableStateOf<JSONObject?>(null) }
                    var saleSheetQty by remember { mutableStateOf("1") }
                    var saleSheetPack by remember { mutableStateOf("") }
                    var saleSheetError by remember { mutableStateOf("") }
                    // System Back follows the same visited-page stack as the
                    // visible back button in the shell header (R1).
                    BackHandler(enabled=page!=0) {if(!commerce.workspace.goBack())page=0}
                    // VF-8 (STEVE-22) : un métier dont les boutiques existent
                    // mais ne sont couvertes par aucune licence doit le DIRE
                    // dans le sélecteur, au lieu de se confondre avec un
                    // métier sans établissement.
                    val allStores=security.state.overview?.stores ?: emptyList()
                    val visibleStores=allStores.filter {store ->
                        coveredSectors==null || store.id==session.store.id || store.sector in coveredSectors!!}
                    val uncoveredSectors=allStores.map {it.sector.coerceIn(0,4)}
                        .filter {sector -> visibleStores.none {it.sector.coerceIn(0,4)==sector}}.toSet()
                    OpalineShell(page=page,appearance=appearance,dark=dark,
                        shop=session.store.name,cartCount=cart.size,rights=session.rights,
                        stores=visibleStores,uncoveredSectors=uncoveredSectors,
                        coveredSectors=coveredSectors,canCreateStore=session.role=="OWNER",
                        onCreateStore={sector -> createStoreSector=sector;createStoreNonce++;commerce.workspace.navigateTo(14)},
                        currentStore=session.store,
                        onSwitchStore={security.switchStore(it)},onSelectStore={store ->
                            when {
                                store.id==session.store.id -> Unit
                                // The owner moves between his environments freely,
                                // with no new sign-in.
                                session.role=="OWNER" -> security.switchStore(store.id)
                                // Another of their stores in the SAME environment:
                                // this session already authenticates that environment.
                                store.sector==session.store.sector -> security.switchStore(store.id)
                                // Another environment: sign-in is the gate. Lock and
                                // let the next successful sign-in resolve the target.
                                else -> {
                                    val targetSector=store.sector.coerceIn(0,4)
                                    pendingEnvironment=PendingEnvironment(targetSector,sectorNames[targetSector])
                                    security.lock()
                                }
                            }
                        },onSearch={searchOpen=true},
                        userName=session.name,userRole=AccessPolicy.labels[session.role] ?: session.role,
                        onLock={security.lock()},
                        showBack=page!=0,
                        onBack={if(!commerce.workspace.goBack())page=0},
                        onAlerts={commerce.workspace.navigateTo(9)},
                        modeConfig=modeConfig,
                        onPage={commerce.workspace.navigateTo(it)}) {
                        // The old name / Mon espace / Verrouiller row is gone from
                        // here: the name and Mon espace live in the shell header,
                        // Verrouiller in the drawer and at the rail bottom.
                        if(refreshNeeded)TextButton(enabled=!busy,onClick={act({})}){Text(androidx.compose.ui.res.stringResource(R.string.ui_78fb5b527072))}
                        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                        if(message.isNotBlank())Text(message,Modifier.padding(horizontal=20.dp,vertical=8.dp),color=MaterialTheme.colorScheme.primary)
                        OpalineViewport(page=page) {
                            if(state==null) {
                                Text(if(busy)"Ouverture de votre espace…" else "L’espace n’a pas pu être ouvert.")
                                if(!busy)Button(onClick={act({}, {loaded=true})}){Text(androidx.compose.ui.res.stringResource(R.string.ui_af273d956b5b))}
                            } else if(!AccessPolicy.pageAllowed(page,session.rights)) {
                                OpalineEmpty("Accès non autorisé","Cette destination n’est pas incluse dans votre profil.",R.drawable.ic_lock)
                                TextButton(onClick={commerce.workspace.navigateTo(0)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_61d8da049493))}
                            } else if(!ModePolicy.pageVisible(page,session.rights,modeConfig)) {
                                // MOD-001: the right exists but this destination is an
                                // Expert capability hidden by the current display mode.
                                OpalineEmpty("Capacité Expert","Cette rubrique fait partie des réglages Expert. Le propriétaire peut activer le mode Expert, ou la garder toujours visible, dans Réglages → Standard & Expert.",R.drawable.ic_sliders)
                                TextButton(onClick={commerce.workspace.navigateTo(0)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_61d8da049493))}
                            } else when(page) {
                                0 -> {
                                    // DSH-001: the owner can switch his home between
                                    // this store (local view, the usual home) and all
                                    // his stores (global view). Owner-only right, and
                                    // only meaningful with more than one store.
                                    val overviewStores=security.state.overview?.stores ?: emptyList()
                                    val canGlobal="dashboard.global" in session.rights && overviewStores.size>1
                                    var global by commerce.workspace.dashboardGlobal
                                    if(canGlobal) {
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                            OpalineFilterChip(selected=!global,onClick={global=false},label={Text(androidx.compose.ui.res.stringResource(R.string.ui_6f2cfb2d8286))},modifier=Modifier.weight(1f))
                                            OpalineFilterChip(selected=global,onClick={global=true},label={Text(androidx.compose.ui.res.stringResource(R.string.ui_c8094f48e87a))},modifier=Modifier.weight(1f))
                                        }
                                    }
                                    if(global && canGlobal) {
                                        LaunchedEffect(global,refreshNeeded) {
                                            read(CommerceQuery.OwnerDashboard(overviewStores.map { it.id })) {result -> commerce.workspace.ownerDashboard.value=result}
                                        }
                                        OpalineOwnerDashboard(data=commerce.workspace.ownerDashboard.value,stores=overviewStores,
                                            currentStoreId=session.store.id,
                                            onOpenStore={store -> if(store.id!=session.store.id)security.switchStore(store.id)},
                                            onAttention={store ->
                                                if(store.id==session.store.id)commerce.workspace.navigateTo(9)
                                                else {openAlertsPending=true;security.switchStore(store.id)}
                                            })
                                    } else OpalineHome(state=state,owner=session.name,
                                        sector=session.store.sector,appearance=appearance,dark=dark,onPage={commerce.workspace.navigateTo(it)})
                                }
                                1 -> {
                                    // Refonte, Chantier 2 (Charte N1/E4) : le titre
                                    // de l'écran EST le nom de la destination du
                                    // menu (« Vendre ») ; le sous-titre d'ambiance
                                    // disparaît (patron du Chantier 0).
                                    OpalinePageHeader("Vendre")
                                    // Refonte, Chantier 3 bis : le total du panier et
                                    // l'ouverture de l'encaissement sont définis UNE
                                    // fois ici et partagés par les deux portes — le
                                    // bouton « Encaisser » du panier et la barre
                                    // directe du mode compact — pour que l'état
                                    // CommercialCheckout construit soit strictement
                                    // le même des deux côtés (le même code, pas une
                                    // copie). L'hôte du dialogue est unique (plus
                                    // bas) : même commande sale(), même facture
                                    // automatique à la validation.
                                    val cartTotal=runCatching { bounded(cart.fold(0L){a,l->Math.addExact(a,l.billAmount())}) }.getOrNull()
                                    fun openCheckout() {
                                        runCatching {
                                            commerce.workspace.commercial.checkout=CommercialCheckout(cart.map {it.copy()},selectedCustomer,operation=draftOp)
                                            if(commerce.workspace.commercial.view==null)read(CommerceQuery.Commercial) {result -> commerce.workspace.commercial.view=result}
                                        }.onFailure {message=commercialError(it)}
                                    }
                                    OpalineSaleWorkspace(cartCount=cart.size,
                                        checkoutLabel=if(cart.isNotEmpty())cartTotal?.let { "Encaisser "+moneyText(it) } ?: "Encaisser" else null,
                                        checkoutEnabled=!busy && cartTotal!=null && cartTotal>0 && state.cash!=null,
                                        onCheckout={openCheckout()},catalog={
                                                                        OpalineField(productQuery,{productQuery=it},"Nom, référence ou variante")
                                                                        val availableProducts=filterStock(state.stock,"",StockFilter.AVAILABLE)
                                                                        // VF-4 (§14): the sale search goes through
                                                                        // filterStock — name, variant, product
                                                                        // reference and aliases, as in the catalogue.
                                                                        val visibleProducts=filterStock(state.stock,productQuery,StockFilter.AVAILABLE)
                                                                        if(availableProducts.isNotEmpty() && visibleProducts.isEmpty())InfoCard("Aucun résultat","Essayez un autre nom, une référence ou une variante. Votre panier est conservé.",R.drawable.ic_search)
                                                                        OpalineGrid(visibleProducts,productTiles=true) { item ->
                                                                            OpalineProduct(item,enabled=!busy && loaded,onAdd={
                                                                                // Refonte, Chantier 2 (Charte N3) : le « + »
                                                                                // ajoute DIRECTEMENT 1 unité au prix du
                                                                                // catalogue — le geste quotidien ne traverse
                                                                                // plus aucun dialogue. Même fusion de lignes
                                                                                // (produit + prix) et même garde qu'avant.
                                                                                runCatching {
                                                                                    checkRule(cart.size<200,"CART_TOO_LARGE")
                                                                                    val next=mergeSaleCart(cart+CartLine(item.id,item.name,item.unit,1000L,item.price))
                                                                                    saveCart(next)
                                                                                }.onFailure { message=friendly(it) }
                                                                            },onOpen={
                                                                                // Refonte, Chantier 2 bis (Charte §4 ter) :
                                                                                // toucher le corps de la tuile ouvre LA FICHE
                                                                                // du produit par-dessus la vente — le même
                                                                                // composant de lecture qu'au Catalogue. La
                                                                                // fiche porte la quantité et « Ajouter au
                                                                                // panier » (le contenu de l'ancien dialogue
                                                                                // d'ajout) : on n'empile plus deux dialogues.
                                                                                // Le « + » reste l'ajout direct d'une unité,
                                                                                // et le panier est intact au retour.
                                                                                saleSheetItem=item;saleSheetQty="1";saleSheetPack="";saleSheetError=""
                                                                                read(CommerceQuery.Catalog) {result -> saleSheetCatalog=result}
                                                                                }
                                                                            )
                                                                        }
                                    },basket={
                                    Text(androidx.compose.ui.res.stringResource(R.string.ui_94a5a6d3bf22),fontSize=21.sp,fontWeight=FontWeight.Bold)
                                                                        val selected=state.customers.firstOrNull { it["id"]==selectedCustomer }
                                                                        val canNegotiate="sale.negotiate" in session.rights
                                                                        // Refonte, Chantier 2 (Charte E1/H1) : le client
                                                                        // devient UNE ligne choisie — nom, solde et
                                                                        // plafond en détail, chevron, un toucher pour
                                                                        // choisir ou changer — au lieu de la carte
                                                                        // permanente « Client de la vente » et de son
                                                                        // bouton séparé.
                                                                        OpalineActionRow(icon=R.drawable.ic_clients,
                                                                            label=selected?.getValue("name") ?: "Client anonyme",
                                                                            detail=if(selected!=null)"Solde actuel : ${moneyText(selected.getValue("balance")!!.toLong())} · Plafond : ${moneyText(selected.getValue("credit_limit")!!.toLong())}" else "Paiement intégral requis · touchez pour choisir un client",
                                                                            enabled=!busy && loaded,onClick={customerQuery="";chooseCustomer=true})
                                                                        if(state.cash==null) OpalineCard(Modifier.fillMaxWidth()) {
                                                                            Text(androidx.compose.ui.res.stringResource(R.string.ui_6d3fbd95a15f),fontWeight=FontWeight.SemiBold)
                                                                            Text(androidx.compose.ui.res.stringResource(R.string.ui_0016a89b1156),fontSize=12.sp)
                                                                            TextButton(onClick={commerce.workspace.navigateTo(3)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c81f48dce9b4))}
                                                                        }
                                                                        if(state.stock.none { it.available>0 }) OpalineCard(Modifier.fillMaxWidth()) {
                                                                            Text(androidx.compose.ui.res.stringResource(R.string.ui_851c246c8872),fontWeight=FontWeight.SemiBold)
                                                                            Text(androidx.compose.ui.res.stringResource(R.string.ui_a4b5ba6d4d90),fontSize=12.sp)
                                                                            TextButton(onClick={commerce.workspace.navigateTo(2)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_358339d0100e))}
                                                                        }
                                                                        if(cart.isNotEmpty()) {
                                                                            Text(if(cart.size==1)"1 ligne" else "${cart.size} lignes",style=MaterialTheme.typography.titleLarge)
                                                                            // Refonte, Chantier 2 : quantités et prix se
                                                                            // modifient DANS le panier, sans rouvrir le
                                                                            // produit. − / + changent la quantité par
                                                                            // unité (à zéro, la ligne part) ; la quantité
                                                                            // affichée se touche pour saisir une valeur
                                                                            // exacte. Le prix ne se modifie que par le
                                                                            // geste explicite « Prix négocié » (arbitrage
                                                                            // n° 4), réservé au droit sale.negotiate ;
                                                                            // sans ce droit, le prix du catalogue
                                                                            // s'affiche, non modifiable. Chaque geste
                                                                            // repasse par saveCart, exactement comme
                                                                            // l'ancien « Retirer cette ligne » : le
                                                                            // panier et son moteur ne changent pas.
                                                                            val commercialPacks=cart.flatMap {it.packs}.distinctBy {it.group}
                                                                            commercialPacks.forEach {pack ->
                                                                                val source=cart.first {line ->line.packs.any {it.group==pack.group}}
                                                                                JourneyCompactRow(source.name,"${pack.entered} ${pack.label} · ${qtyText(pack.expected)} ${source.unit} en stock") {
                                                                                    JourneyActions(enabled=!busy,onRemove={saveCart(dropPackSelections(cart,setOf(pack.group)))},removeLabel="Retirer")
                                                                                }
                                                                            }
                                                                            cart.forEachIndexed { index,l ->
                                                                                val lineTotal=runCatching { lineAmount(l.qty,l.price) }.getOrNull()
                                                                                val packLabels=salePackLabels(listOf(l))
                                                                                if(packLabels.isNotBlank()) {
                                                                                    val loose=l.qty-l.packs.sumOf {it.stock}
                                                                                    if(loose>0)JourneyCompactRow(l.name,"${qtyText(loose)} ${l.unit} hors conditionnement") {
                                                                                        JourneyActions(enabled=!busy,onRemove={saveCart(cart.mapIndexed {i,line ->if(i==index)line.copy(qty=line.qty-loose) else line})})
                                                                                    }
                                                                                }
                                                                                else {
                                                                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                                                                    Text(l.name,Modifier.weight(1f),fontWeight=FontWeight.SemiBold)
                                                                                    Text(lineTotal?.let { moneyText(it) } ?: "Montant trop élevé",fontWeight=FontWeight.Bold)
                                                                                }
                                                                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                                                                    OutlinedButton(enabled=!busy,onClick={
                                                                                        val newQty=l.qty-1000L
                                                                                        if(newQty<=0)saveCart(cart.filterIndexed { i,_->i!=index })
                                                                                        else saveCart(cart.mapIndexed { i,line -> if(i==index)line.copy(qty=newQty) else line })
                                                                                    },modifier=Modifier.size(40.dp),shape=CircleShape,contentPadding=PaddingValues(0.dp)){Text(androidx.compose.ui.res.stringResource(R.string.ui_afba2418d6ae),fontSize=20.sp)}
                                                                                    TextButton(enabled=!busy,onClick={
                                                                                        dialog=FormSpec("Quantité · ${l.name}",listOf("Quantité (${l.unit})"),listOf(qtyText(l.qty)),keyboards=listOf(KeyboardType.Decimal),kinds=listOf(FieldKind.TEXT)) { v ->
                                                                                            val q=parseQty(v[0])
                                                                                            saveCart(cart.mapIndexed { i,line -> if(i==index)line.copy(qty=q) else line })
                                                                                        }
                                                                                    }){Text("${qtyText(l.qty)} ${l.unit}")}
                                                                                    OutlinedButton(enabled=!busy,onClick={
                                                                                        runCatching { saveCart(cart.mapIndexed { i,line -> if(i==index)line.copy(qty=bounded(Math.addExact(l.qty,1000L),true)) else line }) }.onFailure { message=friendly(it) }
                                                                                    },modifier=Modifier.size(40.dp),shape=CircleShape,contentPadding=PaddingValues(0.dp)){Text(androidx.compose.ui.res.stringResource(R.string.ui_a318c24216de),fontSize=20.sp)}
                                                                                    Spacer(Modifier.weight(1f))
                                                                                    if(canNegotiate)TextButton(enabled=!busy,onClick={
                                                                                        dialog=FormSpec("Prix négocié · ${l.name}",listOf("Prix unitaire négocié"),listOf(l.price.toString()),kinds=listOf(FieldKind.MONEY)) { v ->
                                                                                            val p=parseMoney(v[0])
                                                                                            saveCart(cart.mapIndexed { i,line -> if(i==index)line.copy(price=p) else line })
                                                                                        }
                                                                                    }){Text("Prix : ${moneyText(l.price)}")}
                                                                                    else Text("Prix : ${moneyText(l.price)}",style=MaterialTheme.typography.bodySmall)
                                                                                }
                                                                                TextButton(enabled=!busy,onClick={saveCart(cart.filterIndexed { i,_->i!=index })}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c011a87b0c1d))}
                                                                                }
                                                                                if(index<cart.lastIndex)HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                                                                            }
                                                                            val total=cartTotal // Chantier 3 bis : total partagé, calculé une fois avant OpalineSaleWorkspace (même formule).
                                                                            Text(total?.let { "Total : "+moneyText(it) } ?: "Montant trop élevé",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                                                                            // Refonte, Chantier 3 (Charte H6, arbitrage
                                                                            // n° 1 : fusionner) : UN SEUL parcours
                                                                            // d'encaissement. Ce bouton ouvre le dialogue
                                                                            // fusionné (CommercialCheckoutDialog) — le
                                                                            // panier d'abord, les espèces pré-remplies,
                                                                            // les exceptions derrière leurs entrées
                                                                            // nommées. L'ancien dialogue simple à 3 champs
                                                                            // a disparu ; la validation passe par le même
                                                                            // hôte que le retrait de réservation, donc par
                                                                            // la même commande sale() et le même
                                                                            // enchaînement automatique sur la facture.
                                                                            if(tabletWorkbenchMode()!=2)Button(enabled=!busy && total!=null && total>0 && state.cash!=null,onClick={openCheckout()},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)){Text(total?.let { "Encaisser "+moneyText(it) } ?: "Encaisser")}
                                                                            if("accounts.read" in actor.permissions) {
                                                                                // Refonte, Chantier 3 : le bouton « Finaliser la
                                                                                // vente · options avancées » a disparu — le
                                                                                // parcours fusionné couvre négociation, avance,
                                                                                // crédit et exception dans le dialogue
                                                                                // d'encaissement unique ouvert par « Encaisser ».
                                                                                // Reste ici la sortie réservation : créer une
                                                                                // réservation depuis ce panier (dans Clients).
                                                                                TextButton(enabled=!busy,onClick={commerce.workspace.commercial.tab=3;commerce.workspace.navigateTo(6)}) {Text(androidx.compose.ui.res.stringResource(R.string.ui_92e5368fc220))}
                                                                            }
                                                                            // L'aide ferme le flux du panier, en dernier :
                                                                            // « En savoir plus » à la demande (patron
                                                                            // OpalineHelp), jamais un texte permanent
                                                                            // entre le total et l'encaissement.
                                                                            OpalineHelp(text="Mobile Money et carte : enregistrement manuel uniquement, aucune transaction opérateur n’est déclenchée. La facture interne est automatique, même pour une vente anonyme. Aucun calcul fiscal.")
                                                                        }

                                    if(cart.isEmpty())OpalineEmpty("Votre panier est vide","Touchez le + d'un article pour commencer.",R.drawable.ic_sale)
                                    })
                                }
                                2 -> StockOperationsScreen(commerce,security.state.overview?.stores ?: emptyList())
                                3 -> {
                                    OpalinePageHeader("Ma caisse","Une session, des encaissements et une clôture tracée.")
                                    var cashTab by commerce.workspace.cashTab
                                    var cashMove by commerce.workspace.cashMove
                                    OpalineTabs(listOf("Ma caisse","Mouvements"),cashTab,{cashTab=it})
                                    if(cashTab==1) {
                                        val commercial=commerce.workspace.commercial
                                        LaunchedEffect(Unit) { if(commercial.view==null) read(CommerceQuery.Commercial) {result -> commercial.view=result} }
                                        OpalineHelp(text="Les avances reçues, remboursements et paiements fournisseurs sont inclus dans le théorique de clôture. L’utilisation d’une avance ne crée pas un deuxième encaissement.")
                                        StockRows(commercial.view?.catalogRows("cashMovements") ?: emptyList(),{it.getString("id")},{"${it.getString("kind")} · ${moneyText(it.getLong("amount"))} · ${it.getString("method")}"}){cashMove=it}
                                        cashMove?.let {move -> OpalineHelp(label="Détails du mouvement",text=move.toString(2))}
                                    } else if(state.cash==null) {
                                        InfoCard("Votre caisse est fermée","Ouvrez une session pour enregistrer les encaissements de ce magasin et de cet appareil.",R.drawable.ic_cash)
                                        var openingDialog by remember {mutableStateOf(false)}
                                        Button(enabled=!busy,onClick={openingDialog=true}){Text("Ouvrir la caisse")}
                                        if(openingDialog)FundingCashOpeningDialog(commerce,{openingDialog=false}){message="Session ouverte."}
                                    } else {
                                        Text("Session : ${state.cash.getString("id")}")
                                        if("cost.read" in repository.actor.permissions)OutlinedButton(enabled=!busy,onClick={commerce.workspace.costs.tab=3;commerce.workspace.governance.tab=2;commerce.workspace.navigateTo(15)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_2bcac60f1794))}
                                        state.expected?.let { e -> listOf("CASH" to "Espèces attendues","MOBILE_MONEY" to "Mobile Money enregistré","CARD" to "Carte enregistrée","BANK" to "Virement enregistré").forEach { (key,label) -> InfoCard(label,moneyText(e.getLong(key)),R.drawable.ic_wallet) } }
                                        val sid=state.cash.getString("id")
                                        val cashRight="cash.use" in repository.actor.permissions && "cash.read" in repository.actor.permissions
                                        val availableCash=state.expected?.optLong("CASH") ?: 0L
                                        val dailyTotal=DailyCashExpenseCard(commerce,sid,availableCash,cashRight)
                                        var closeReview by remember(sid){mutableStateOf(false)}
                                        if("cash.close" in repository.actor.permissions && "cash.read" in repository.actor.permissions) {
                                            Button(enabled=!busy && state.expected!=null,onClick={closeReview=true}) {Text("Clôturer la caisse")}
                                            if(closeReview)state.expected?.let { expected ->
                                                CashCloseReview(sid,expected,busy,onDismiss={closeReview=false},dailyExpenses=dailyTotal) {op,c,reason ->
                                                    act({repository.closeCash(op,sid,c[0],c[1],c[2],reason,c[3])},{
                                                        closeReview=false;message="Clôture enregistrée. Les écarts éventuels restent dans le journal."
                                                    })
                                                }
                                            }
                                        }
                                    }
                                    if(repository.actor.role in setOf("OWNER","MANAGER") && setOf("cash.read","cash.close").all {it in repository.actor.permissions}) {
                                        SupervisedCashPanel(commerce)
                                    }
                                }
                                4 -> {
                                    OpalinePageHeader("Mes factures","Originaux conservés, situation actuelle distincte.")
                                    // Refonte, Chantier 9 (Charte N2/N3/E6) : la liste
                                    // s'affiche à l'arrivée, les plus récentes
                                    // d'abord — la recherche devient un affinement,
                                    // pas un préalable. La branche se recompose à
                                    // chaque venue (key(page) du viewport) : un seul
                                    // essai automatique par arrivée, et un échec
                                    // laisse le bouton « Rechercher » en recours.
                                    // Après une commande, le résultat se rafraîchit
                                    // comme sur la page « À traiter ».
                                    var invoiceLoadTried by remember { mutableStateOf(false) }
                                    LaunchedEffect(busy) {
                                        if(!busy && invoicePage==null && !invoiceLoadTried) {
                                            invoiceLoadTried=true
                                            read(CommerceQuery.Invoices(invoiceSearch.trim(),invoiceStart,invoiceEnd,invoiceFilter)) {result -> invoicePage=result}
                                        }
                                    }
                                    LaunchedEffect(refreshNeeded) {
                                        invoicePage?.let { applied ->
                                            read(CommerceQuery.Invoices(applied.getString("query"),applied.getString("start"),applied.getString("end"),applied.getString("status"))) {result -> invoicePage=result}
                                        }
                                    }
                                    OpalineField(invoiceSearch,{invoiceSearch=it.take(200)},"Référence de facture ou de vente")
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                        listOf("ALL" to "Toutes","DUE" to "À régler","PAID" to "Réglées").forEach { (key,title) ->
                                            OpalineFilterChip(selected=invoiceFilter==key,onClick={if(!busy)read(CommerceQuery.Invoices(invoicePage?.optString("query").orEmpty(),invoiceStart,invoiceEnd,key)) {result -> invoiceFilter=key;invoicePage=result}},label={Text(title)},modifier=Modifier.weight(1f))
                                        }
                                    }
                                    TextButton(enabled=!busy,onClick={dialog=FormSpec("Période des factures",listOf("Début · facultatif","Fin · facultative"),listOf(invoiceStart,invoiceEnd),kinds=listOf(FieldKind.DATE,FieldKind.DATE)) { v ->
                                        val start=v[0].trim();val end=v[1].trim();
                                        read(CommerceQuery.Invoices(invoicePage?.optString("query").orEmpty(),start,end,invoiceFilter)) {result -> invoiceStart=start;invoiceEnd=end;invoicePage=result}
                                    }}){Text("Période : ${DateEntry.displayText(invoiceStart).ifBlank { "début" }} → ${DateEntry.displayText(invoiceEnd).ifBlank { "pas de fin" }}")}
                                    Button(enabled=!busy,onClick={read(CommerceQuery.Invoices(invoiceSearch.trim(),invoiceStart,invoiceEnd,invoiceFilter)) {result -> invoicePage=result}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_733d1c742675))}
                                    if(invoiceSearch.isNotBlank() || invoiceStart.isNotBlank() || invoiceEnd.isNotBlank() || invoiceFilter!="ALL") {
                                        TextButton(enabled=!busy,onClick={
                                            read(CommerceQuery.Invoices("","","","ALL")) { fresh ->
                                                invoiceSearch="";invoiceStart="";invoiceEnd="";invoiceFilter="ALL";invoicePage=fresh
                                            }
                                        }) { Text("Réinitialiser la recherche et les filtres") }
                                    }
                                    val result=invoicePage
                                    if(result==null)Text(if(busy || !invoiceLoadTried)"Chargement des factures…" else "Les factures ne se sont pas chargées. Touchez « Rechercher » pour réessayer.")
                                    else {
                                        val entries=result.getJSONArray("entries").objects()
                                        if(invoiceSearch.trim()!=result.optString("query")) {
                                            Text("La recherche saisie n’est pas encore appliquée. Touchez « Rechercher » pour actualiser la liste.",style=MaterialTheme.typography.bodySmall)
                                        }
                                        // Compteur et contexte en mots du commerçant
                                        // (Charte E5/M5) : jamais le code de statut
                                        // brut. Le résumé décrit le résultat CHARGÉ
                                        // (ses propres paramètres), pas les champs
                                        // en cours de frappe.
                                        val statusLabel=listOf("ALL" to "Toutes","DUE" to "À régler","PAID" to "Réglées").firstOrNull {it.first==result.getString("status")}?.second ?: result.getString("status")
                                        Text(buildString {
                                            append(if(entries.size==1)"1 facture affichée" else "${entries.size} factures affichées")
                                            append(" · ");append(statusLabel)
                                            result.getString("query").takeIf {it.isNotBlank()}?.let {append(" · « $it »")}
                                            if(result.getString("start").isNotBlank() || result.getString("end").isNotBlank())
                                                append(" · ${DateEntry.displayText(result.getString("start")).ifBlank { "début" }} → ${DateEntry.displayText(result.getString("end")).ifBlank { "pas de fin" }}")
                                        },style=MaterialTheme.typography.bodySmall)
                                        if(entries.isEmpty())InfoCard("Aucune facture correspondante","Modifiez la recherche, la période ou le statut, ou réinitialisez les filtres.",R.drawable.ic_invoice)
                                        // Groupées par jour, les plus récentes
                                        // d'abord (l'ordre du moteur est conservé).
                                        val invoiceMode=tabletWorkbenchMode()
                                        var previewSale by rememberSaveable {mutableStateOf("")}
                                        val previewEntry=entries.firstOrNull {it.getJSONObject("invoice").optString("sale")==previewSale}
                                        val browseInvoices: @Composable ()->Unit = {
                                        val today=java.time.LocalDate.now()
                                        entries.groupBy { entry -> entry.getJSONObject("invoice").optString("at").take(10) }.forEach { (day,dayEntries) ->
                                            val date=DateEntry.parse(day)
                                            Text(when {
                                                date==today -> "Aujourd’hui"
                                                date==today.minusDays(1) -> "Hier"
                                                date!=null -> DateEntry.formatFrLong(date)
                                                else -> day
                                            },fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                                            OpalineGrid(dayEntries) { entry ->
                                                val i=entry.getJSONObject("invoice")
                                                // La carte entière ouvre la facture
                                                // (Charte N3/N5) : un toucher, avec
                                                // son chevron ; le partage reste un
                                                // bouton distinct, au même intitulé
                                                // partout.
                                                OpalineCard(Modifier.fillMaxWidth(),onClick={if(invoiceMode==2)previewSale=i.getString("sale") else read(CommerceQuery.InvoiceStatus(i.getString("sale"))) {live -> invoiceLive=live;invoice=i}}) {
                                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                                        Box(Modifier.weight(1f)) {
                                                            OpalineRecordHeading(i.getString("invoice"),"${moneyText(i.getLong("total"))} · ${instantLabel(i.optString("at"))}\nPayé : ${moneyText(entry.getLong("paid"))} · Reste : ${moneyText(entry.getLong("due"))}",R.drawable.ic_invoice)
                                                        }
                                                        Text(androidx.compose.ui.res.stringResource(R.string.ui_7bb37df5cb36),fontSize=22.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    TextButton(onClick={shareInvoicePdf(appContext,InvoiceDocument.compose(i,invoiceShop),invoiceTemplate,invoicePdfColors(opalinePalette(appearance,false)))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_75b9a2f2d02f))}
                                                }
                                            }
                                        }
                                        }
                                        if(invoiceMode==2)TabletListDetail(invoiceMode,previewEntry!=null,"Sélectionnez une facture pour en voir le récapitulatif.",browseInvoices,{
                                            previewEntry?.let {entry ->
                                                val i=entry.getJSONObject("invoice")
                                                OpalineCard(Modifier.fillMaxWidth()) {
                                                    OpalineRecordHeading(i.getString("invoice"),instantLabel(i.optString("at")),R.drawable.ic_invoice)
                                                    OpalineFact("Total",moneyText(i.getLong("total")))
                                                    OpalineFact("Payé",moneyText(entry.getLong("paid")))
                                                    OpalineFact("Reste",moneyText(entry.getLong("due")))
                                                    Button(enabled=!busy,onClick={read(CommerceQuery.InvoiceStatus(i.getString("sale"))) {live -> invoiceLive=live;invoice=i}},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Ouvrir la facture et ses actions")}
                                                }
                                            }
                                        }) else browseInvoices()
                                        if(result.getLong("next")>0)OutlinedButton(enabled=!busy,onClick={read(CommerceQuery.Invoices(result.getString("query"),result.getString("start"),result.getString("end"),result.getString("status"),result.getLong("next"))) {older ->
                                            // Défilement continu (Charte E6) : les
                                            // factures plus anciennes S'AJOUTENT sous
                                            // la liste au lieu de la remplacer.
                                            val all=JSONArray()
                                            result.getJSONArray("entries").objects().forEach { all.put(it) }
                                            older.getJSONArray("entries").objects().forEach { all.put(it) }
                                            invoicePage=JSONObject().put("entries",all).put("next",older.getLong("next"))
                                                .put("query",result.getString("query")).put("start",result.getString("start"))
                                                .put("end",result.getString("end")).put("status",result.getString("status"))
                                        }},modifier=Modifier.fillMaxWidth()){Text(androidx.compose.ui.res.stringResource(R.string.ui_bc2c4a87ea28))}
                                    }
                                }
                                5 -> {
                                    OpalinePageHeader("Historique","Le journal permanent des opérations : consultable, jamais réécrit.")
                                    Text(androidx.compose.ui.res.stringResource(R.string.ui_b169b72d1230),style=MaterialTheme.typography.bodySmall)
                                    OpalineField(auditSearch,{auditSearch=it.take(200)},"Rechercher dans le journal")
                                    TextButton(enabled=!busy,onClick={dialog=FormSpec("Période du journal",listOf("Début · facultatif","Fin · facultative"),listOf(auditStart,auditEnd),kinds=listOf(FieldKind.DATE,FieldKind.DATE)) { v ->
                                        val start=v[0].trim();val end=v[1].trim();
                                        read(CommerceQuery.Audit(auditSearch.trim(),start,end)) {result -> auditStart=start;auditEnd=end;auditPage=result}
                                    }}){Text("Période : ${DateEntry.displayText(auditStart).ifBlank { "début" }} → ${DateEntry.displayText(auditEnd).ifBlank { "sans borne" }}")}
                                    Button(enabled=!busy,onClick={read(CommerceQuery.Audit(auditSearch.trim(),auditStart,auditEnd)) {result -> auditPage=result}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_b503ddc279fb))}
                                    auditPage?.let { result ->
                                        Text("Résultats chargés : ${result.getString("query").ifBlank { "tous événements" }} · ${result.getString("start").ifBlank { "début" }} → ${result.getString("end").ifBlank { "sans borne" }}",style=MaterialTheme.typography.bodySmall)
                                        val entries=result.getJSONArray("entries").objects()
                                        if(entries.isEmpty())InfoCard("Aucune opération correspondante","Changez la recherche ou la période.",R.drawable.ic_history)
                                        OpalineGrid(entries) { a -> OpalineAuditCard(a) }

                                        if(result.getLong("next")>0)TextButton(enabled=!busy,onClick={read(CommerceQuery.Audit(result.getString("query"),result.getString("start"),result.getString("end"),result.getLong("next"))) {older -> auditPage=older}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_16a3a7723b50))}
                                        TextButton(enabled=!busy,onClick={read(CommerceQuery.Audit(result.getString("query"),result.getString("start"),result.getString("end"))) {latest -> auditPage=latest}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_34284c1fe8c2))}
                                    } ?: Text(androidx.compose.ui.res.stringResource(R.string.ui_4dbbbbc47867))
                                }
                                6 -> CommercialScreen(commerce)
                                7 -> {
                                    OpalinePageHeader("Rapports")
                                    // Refonte, Chantier 9 : le rapport se calcule à
                                    // l'arrivée (même patron que les factures), et
                                    // la page ne propose que la famille réellement
                                    // produite — l'activité commerciale, partageable
                                    // en texte et exportable en PDF et en CSV
                                    // tableur, chaque export inscrit au journal.
                                    var reportLoadTried by remember { mutableStateOf(false) }
                                    LaunchedEffect(busy) {
                                        if(!busy && activity==null && !reportLoadTried) {
                                            reportLoadTried=true
                                            read(CommerceQuery.Activity(reportStart,reportEnd)) {result -> activity=result}
                                        }
                                    }
                                    fun loadReportPeriod(from: String,to: String) {
                                        if(busy)return
                                        read(CommerceQuery.Activity(from,to)) {result ->
                                            reportStart=result.getString("start");reportEnd=result.getString("end");activity=result
                                        }
                                    }
                                    OpalineCard(Modifier.fillMaxWidth()) {
                                        val loaded=activity
                                        val from=loaded?.optString("start").orEmpty()
                                        val to=loaded?.optString("end").orEmpty()
                                        JourneyCompactRow("Période du rapport",when {
                                            loaded==null -> "Aucun rapport chargé"
                                            from.isBlank() && to.isBlank() -> "Tout l’historique"
                                            else -> "${DateEntry.displayText(from).ifBlank {"Début"}} au ${DateEntry.displayText(to).ifBlank {"Sans fin"}}"
                                        })
                                        Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(enabled=!busy,onClick={val day=java.time.LocalDate.now().toString();loadReportPeriod(day,day)},modifier=Modifier.weight(1f)){Text("Aujourd’hui")}
                                                OutlinedButton(enabled=!busy,onClick={val day=java.time.LocalDate.now();loadReportPeriod(day.withDayOfMonth(1).toString(),day.toString())},modifier=Modifier.weight(1f)){Text("Ce mois-ci")}
                                            }
                                            TextButton(enabled=!busy,onClick={loadReportPeriod("","")}){Text("Tout l’historique")}
                                        }
                                                                        OutlinedButton(enabled=!busy,onClick={
                                                                            dialog=FormSpec("Période du rapport",listOf("Début · facultatif","Fin · facultative"),listOf(reportStart,reportEnd),kinds=listOf(FieldKind.DATE,FieldKind.DATE)) { v ->
                                                                                val from=v[0].trim();val to=v[1].trim()
                                                                                loadReportPeriod(from,to)
                                                                            }
                                                                        }){Text(androidx.compose.ui.res.stringResource(R.string.ui_aeb1b786809b))}
                                                                        Button(enabled=!busy,onClick={read(CommerceQuery.Activity(reportStart,reportEnd)) {result -> activity=result}}){Text(if(activity==null)"Calculer" else "Actualiser")}
                                    }
                                    OpalineCard(Modifier.fillMaxWidth()) {
                                      Text(androidx.compose.ui.res.stringResource(R.string.ui_0ff20666475f),fontSize=21.sp,fontWeight=FontWeight.Bold)
                                      activity?.let { report ->
                                       val payments=report.getJSONArray("payments").objects()
                                       val reportData=ReportData(session.store.name,session.store.code,report.optString("start"),report.optString("end"),report.getString("generatedAt"),report.getLong("salesCount"),report.getLong("salesTotal"),payments.map {it.getString("method") to it.getLong("amount")},report.getLong("dueNow"),
                                           operatingActual=if(report.isNull("operatingActual"))null else report.getLong("operatingActual"),
                                           operatingPartialPeriods=report.optLong("operatingPartialPeriods"))
                                       OpalineFact("Ventes de la période",moneyText(reportData.salesTotal))
                                       reportData.operatingActual?.let {
                                           OpalineFact(ReportDocument.OPERATING_LABEL,moneyText(it))
                                           Text(ReportDocument.OPERATING_SCOPE,style=MaterialTheme.typography.bodySmall)
                                       }
                                       ReportDocument.operatingWarning(reportData)?.let {Text(it,style=MaterialTheme.typography.bodySmall)}
                                       OpalineFact("Nombre de ventes",reportData.salesCount.toString())
                                       reportData.payments.forEach { (method,amount) -> OpalineFact(ReportDocument.methodLabel(method),moneyText(amount)) }
                                       OpalineFact("Créances actuelles · toutes périodes",moneyText(reportData.dueNow))
                                       Text("Calculé le ${instantLabel(report.getString("generatedAt"))}",style=MaterialTheme.typography.bodySmall)
                                       OpalineHelp(text="Les encaissements suivent la date de paiement. Les créances sont le solde actuel, pas un solde historique de fin de période. Chaque export (PDF ou CSV) est inscrit au journal, avec son auteur, sa période et son format. Le CSV s’ouvre dans Excel ou LibreOffice.")
                                                                            TextButton(onClick={
                                                                                // Le texte partagé EST le document du
                                                                                // rapport (même source que le PDF et le
                                                                                // CSV) : mêmes lignes, mêmes mots.

                                                                                val text=ReportDocument.lines(reportData).joinToString("\n")
                                                                                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type="text/plain";putExtra(Intent.EXTRA_TEXT,text) },"Partager le rapport"))
                                                                            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_153f04f63385))}
                                       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                           OutlinedButton(enabled=!busy,onClick={

                                               act({repository.recordExport(newId(),"ACTIVITY","PDF",reportData.start,reportData.end,reportData.payments.size)},{
                                                   val file=ExportFiles.writePdf(appContext,"rapport-activite.pdf",reportData)
                                                   ExportFiles.share(appContext,file,"application/pdf","Rapport d’activité")
                                               })
                                           }){Text(androidx.compose.ui.res.stringResource(R.string.ui_8a1c9556bfa6))}
                                           OutlinedButton(enabled=!busy,onClick={

                                               act({repository.recordExport(newId(),"ACTIVITY","CSV",reportData.start,reportData.end,reportData.payments.size)},{
                                                   val file=ExportFiles.writeText(appContext,"rapport-activite.csv",ReportDocument.csv(reportData))
                                                   ExportFiles.share(appContext,file,"text/csv","Rapport d’activité (tableur)")
                                               })
                                           }){Text(androidx.compose.ui.res.stringResource(R.string.ui_7fe35f19bddb))}
                                       }
                                      } ?: Text(androidx.compose.ui.res.stringResource(R.string.ui_680f1c1f00c0))
                                    }
                                }
                                8 -> CatalogScreen(commerce,session.store.sector)
                                9 -> {
                                    OpalinePageHeader("À traiter","Consulter ne clôt jamais une alerte : prenez-la en charge, puis marquez-la traitée.")
                                    LaunchedEffect(refreshNeeded) { read(CommerceQuery.Alerts) {result -> commerce.workspace.alertsView.value=result} }
                                    val alertsRoot=commerce.workspace.alertsView.value
                                    val allAlerts=alertsRoot?.let { parseAlertViews(it) } ?: emptyList()
                                    var levelFilter by commerce.workspace.alertsLevel
                                    val canManage="alerts.manage" in session.rights
                                    fun reloadAlerts() { read(CommerceQuery.Alerts) {result -> commerce.workspace.alertsView.value=result} }
                                    fun transition(alert: AlertView,target: AlertStatus,reason: String) {
                                        act({repository.setAlertStatus(newId(),alert.key,target.name,reason)},{reloadAlerts()})
                                    }
                                    fun openAlert(alert: AlertView) {
                                        // Land on the screen that can act on this alert,
                                        // focused on the right tab/filter (R1).
                                        when(alert.kind) {
                                            AlertPolicy.KIND_CASH_CLOSED -> commerce.workspace.navigateTo(3)
                                            AlertPolicy.KIND_PENDING_RECEIPT -> {commerce.workspace.stockOps.tab=1;commerce.workspace.stockOps.focus="";commerce.workspace.navigateTo(2)}
                                            AlertPolicy.KIND_EXPIRED -> {commerce.workspace.stockOps.tab=0;commerce.workspace.stockOps.focus="EXPIRED";commerce.workspace.navigateTo(2)}
                                            AlertPolicy.KIND_QUARANTINE -> {commerce.workspace.stockOps.tab=0;commerce.workspace.stockOps.focus="QUARANTINE";commerce.workspace.navigateTo(2)}
                                            AlertPolicy.KIND_RECEIVABLES -> commerce.workspace.navigateTo(6)
                                            AlertPolicy.KIND_LICENSE -> commerce.workspace.navigateTo(10)
                                            else -> Unit
                                        }
                                    }
                                    val levelLabels=listOf("Toutes","Action immédiate","À traiter","À surveiller","Opportunité")
                                    val levelValues=listOf<String?>(null,"IMMEDIATE","HANDLE","WATCH","OPPORTUNITY")
                                    OpalineTabs(levelLabels,levelValues.indexOf(levelFilter).coerceAtLeast(0)) { levelFilter=levelValues[it] }
                                    val visibleAlerts=allAlerts.filter { levelFilter==null || it.level.name==levelFilter }
                                    val openAlerts=visibleAlerts.filter { it.status!=AlertStatus.DONE }
                                    val doneAlerts=visibleAlerts.filter { it.status==AlertStatus.DONE }
                                    if(alertsRoot==null)Text(androidx.compose.ui.res.stringResource(R.string.ui_e47032e9c518))
                                    else if(allAlerts.isEmpty())OpalineEmpty("Aucune priorité détectée","Aucune alerte issue des contrôles disponibles.",R.drawable.ic_alerts)
                                    else {
                                        if(visibleAlerts.isEmpty())OpalineEmpty("Rien à ce niveau","Aucune alerte ne correspond à ce niveau pour le moment.",R.drawable.ic_alerts)
                                        openAlerts.forEach { alert ->
                                            OpalineAlertCard(alert,canManage,busy,
                                                onTake={transition(alert,AlertStatus.IN_PROGRESS,"Prise en charge")},
                                                onResolve={transition(alert,AlertStatus.DONE,"Marquée traitée")},
                                                onRelease={transition(alert,AlertStatus.ACTIVE,"Prise en charge relâchée")},
                                                onReopen={transition(alert,AlertStatus.ACTIVE,"Alerte rouverte")},
                                                onOpen={openAlert(alert)})
                                        }
                                        if(doneAlerts.isNotEmpty()) {
                                            Text(androidx.compose.ui.res.stringResource(R.string.ui_d81fe650edea),fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                                            doneAlerts.forEach { alert ->
                                                OpalineAlertCard(alert,canManage,busy,
                                                    onTake={transition(alert,AlertStatus.IN_PROGRESS,"Prise en charge")},
                                                    onResolve={transition(alert,AlertStatus.DONE,"Marquée traitée")},
                                                    onRelease={transition(alert,AlertStatus.ACTIVE,"Prise en charge relâchée")},
                                                    onReopen={transition(alert,AlertStatus.ACTIVE,"Alerte rouverte")},
                                                    onOpen={openAlert(alert)})
                                            }
                                        }
                                    }
                                    OpalineHelp(text="Une alerte traitée reste consultable ici, avec son historique dans le journal. Elle ne redevient active que si la situation repart sur de nouvelles bases.")
                                }
                                14 -> {
                                    var fundingOpen by remember(session.store.id){mutableStateOf(false)}
                                    if(fundingOpen)StoreFundingDialog(commerce,{fundingOpen=false})
                                    val openFunding: ((String)->Unit)? = if("supplier.accounts" in commerce.repository.actor.permissions) ({ storeId ->
                                        if(storeId==session.store.id)fundingOpen=true
                                        else {security.switchStore(storeId);message="Boutique changée. Ouvrez la trésorerie depuis sa fiche."}
                                    }) else null
                                    var referenceCopy by remember(session.store.id){mutableStateOf(false)}
                                    val targets=accessState.overview?.stores.orEmpty().filter {it.id!=session.store.id}.map {it.id to it.name}
                                    if(session.role=="OWNER" && targets.isNotEmpty()) {
                                        TextButton(onClick={referenceCopy=true}){Text("Copier une fiche vers une autre boutique")}
                                        if(referenceCopy)ReferenceCopyDialog(commerce,targets){referenceCopy=false}
                                    }
                                    SecurityScreen(security,createStoreSector,createStoreNonce,onStoreFunding=openFunding,onOperatingCosts={storeId ->
                                    if(storeId==session.store.id){commerce.workspace.costs.tab=3;commerce.workspace.navigateTo(15)}
                                    else {security.switchStore(storeId);message="Boutique changée. Ouvrez ses charges d’exploitation depuis sa fiche."}
                                    })
                                }
                                10 -> OpalineSettings(
                                    shop=session.store.name,storeId=session.store.id,canManageFx=session.role=="OWNER",
                                    sector=session.store.sector,appearance=appearance,dark=dark,
                                    onAppearance={index -> appearance=index;prefs.edit().putInt("opaline_appearance",index).apply()},
                                    onOrganization={commerce.workspace.navigateTo(14)},
                                    themeMode=themeMode,
                                    onThemeMode={mode -> themeModeName=mode.name;prefs.edit().putString("opaline_theme_mode",mode.name).apply()},
                                    notificationsEnabled=notifEnabled,
                                    onNotifications={enabled ->
                                        notifEnabled=enabled
                                        prefs.edit().putBoolean("alerts_notifications",enabled).remove("alerts_notified_signature").apply()
                                        if(enabled && !notificationsGranted)requestNotificationsPermission()
                                        if(!enabled)AlertNotifications.cancel(appContext)
                                    },
                                    notificationsIncludeHandle=notifIncludeHandle,
                                    onNotificationsIncludeHandle={include ->
                                        notifIncludeHandle=include
                                        prefs.edit().putBoolean("alerts_notifications_handle",include).remove("alerts_notified_signature").apply()
                                    },
                                    notificationsGranted=notificationsGranted,
                                    backupPanel={ BackupPanel(security,commerce,session) },
                                    modePanel={ ModeSettingsPanel(commerce,session,modeConfig) {updated -> modeConfig=updated} },
                                    licensePanel={ LicenseSettingsPanel(security,session) {sectors -> coveredSectors=sectors} },
                                    changeLogPanel=if(session.role=="OWNER")({ LifecycleJournalSection(commerce,session.name) }) else null,
                                    invoicePanel={InvoiceGovernancePanel(commerce,invoiceShop,appearance){selected ->invoiceTemplateName=selected}},
                                    localePanel={
                                        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                                            var settingsCountry by remember {mutableStateOf(LocaleSettingsHolder.countryIso)}
                                            var settingsCurrency by remember {mutableStateOf(LocaleSettingsHolder.currencyCode)}
                                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                                Box(Modifier.weight(1f)) {
                                                    AccessChoice("Pays",CountryPresets.countries.map {it.iso to "${it.name} (${it.dial})"},settingsCountry,{iso ->
                                                        security.updateCountry(iso,settingsCurrency) {settingsCountry=iso}
                                                    })
                                                }
                                            }
                                            Text("Monnaie comptable : ${LocaleSettingsHolder.currencyCode}",style=MaterialTheme.typography.bodyMedium)
                                            OpalineHelp(text=androidx.compose.ui.res.stringResource(R.string.ui_72bbb88d80c3))
                                        }
                                    })
                                15 -> CostScreen(commerce,security.state.overview?.stores ?: emptyList())
                                16 -> PurchasesScreen(commerce,session.store.sector)
                                17 -> SuppliersScreen(commerce)
                                13 -> {
                                    SectorScreen(commerce,sector=session.store.sector,onPage={commerce.workspace.navigateTo(it)})
                                }

                            }
                        }
                    }
                    if(chooseCustomer && data!=null)OpalineDialog(onDismissRequest={chooseCustomer=false},icon=R.drawable.ic_clients,title={Text(androidx.compose.ui.res.stringResource(R.string.ui_e0f9f2a97d1a))},text={
                        Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick={chooseCustomer=false;saveCart(cart,null)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_751a521b786a))}
                            OpalineField(customerQuery,{customerQuery=it},"Nom ou téléphone du client")
                            val customerNeedle=customerQuery.trim()
                            val matchingCustomers=data!!.customers.filter { c -> c["active"]!="0" && (customerNeedle.isBlank() || c.getValue("name")!!.contains(customerNeedle,ignoreCase=true) || c["phone"]?.contains(customerNeedle)==true) }
                            if(matchingCustomers.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_a47723e33a81),style=MaterialTheme.typography.bodySmall)
                            // Refonte, Chantier 2 : les homonymes se distinguent —
                            // chaque ligne porte, sous le nom, le téléphone quand
                            // la fiche en porte un, et le solde actuel.
                            matchingCustomers.forEach { c -> TextButton(onClick={chooseCustomer=false;saveCart(cart,c.getValue("id"))}) {
                                Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                                    Text(c.getValue("name")!!,fontWeight=FontWeight.SemiBold)
                                    Text(listOfNotNull(c["phone"]?.takeIf { it.isNotBlank() },"Solde : ${moneyText(c.getValue("balance")!!.toLong())}").joinToString(" · "),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } }
                            // Refonte, Chantier 3 (Charte §4 ter, connexions
                            // contextuelles) : le client absent se crée SUR
                            // PLACE, sans quitter la vente, et revient
                            // sélectionné — le choix passe par saveCart, comme
                            // toute sélection du panier. Même commande
                            // (addCustomer, plafond 0) et même droit
                            // (customers.write) que « Nouveau client » de
                            // l'écran Clients ; sans le droit, pas d'entrée.
                            if("customers.write" in session.rights)TextButton(enabled=!busy,onClick={
                                createInternationalCustomer=true
                            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_fbd2c42c1acb))}
                        }
                    },confirmButton={TextButton(onClick={chooseCustomer=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})
                    if(createInternationalCustomer)InternationalCustomerDialog(busy,onDismiss={createInternationalCustomer=false}) {name,phone,country,currency ->
                        val op=newId();val id=newId()
                        act({repository.addInternationalCustomer(op,id,name,phone,country,currency);Unit},{createInternationalCustomer=false;chooseCustomer=false;saveCart(cart,id)})
                    }
                    dialog?.let {spec -> EntryDialog(spec,enabled=!busy,onDismiss={if(!busy)dialog=null},onSave={values ->
                        if(!commerce.state.busy) {
                            spec.save(values)
                            if(!spec.pending && dialog===spec)dialog=null
                        }
                    })}
                    invoice?.let { i -> OpalineDialog(onDismissRequest={invoice=null},icon=R.drawable.ic_invoice,title={Text("Facture ${i.getString("invoice")}")},text={Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        val invoiceDoc=InvoiceDocument.compose(i,invoiceShop)
                        // Refonte, Chantier 9 (Charte N2/N7/E7) : la situation
                        // actuelle et les actions passent AVANT le document —
                        // visibles sans défiler sur téléphone. Le document
                        // d'origine, figé, se consulte en dessous ; la
                        // distinction entre les deux reste dite explicitement.
                        invoiceLive?.let { live -> Text("Situation actuelle, distincte du document : payé ${moneyText(live.getLong("paid"))} · reste ${moneyText(live.getLong("due"))}") }
                        Button(onClick={shareInvoicePdf(appContext,invoiceDoc,invoiceTemplate,invoicePdfColors(opalinePalette(appearance,false)))},modifier=Modifier.fillMaxWidth()){Text(androidx.compose.ui.res.stringResource(R.string.ui_75b9a2f2d02f))}
                        // After-sales on the invoice sheet (R1): settle and advance
                        // application happen here; returns, credit notes and refunds
                        // open the same sale preselected in Clients / À recevoir,
                        // where the full after-sales card lives.
                        var invoiceSale by commerce.workspace.invoiceSale
                        LaunchedEffect(i.getString("sale")) {
                            val v=commerce.workspace.commercial.view
                            if(v==null)read(CommerceQuery.Commercial) {result -> commerce.workspace.commercial.view=result;invoiceSale=result.catalogRows("sales").firstOrNull {s -> s.getString("id")==i.getString("sale")}}
                            else invoiceSale=v.catalogRows("sales").firstOrNull {s -> s.getString("id")==i.getString("sale")}
                        }
                        invoiceSale?.let { sale ->
                            val saleId=sale.getString("id");val dueNow=invoiceLive?.optLong("due") ?: sale.getLong("due")
                            if(dueNow>0 && "payment.receive" in session.rights)TextButton(enabled=!busy,onClick={
                                invoice=null;invoiceLive=null
                                dialog=FormSpec("Encaisser le solde · ${i.getString("invoice")}",listOf("Montant","Moyen","Motif ou référence"),listOf(dueNow.toString(),"CASH",""),kinds=listOf(FieldKind.MONEY,FieldKind.TEXT,FieldKind.TEXT),
                                    // Refonte, Chantier 0 (Charte M3) : le moyen de
                                    // paiement est un sélecteur — la valeur
                                    // enregistrée reste le code du moteur.
                                    choices=listOf(emptyList(),listOf("CASH" to "Espèces","MOBILE_MONEY" to "Mobile Money","CARD" to "Carte","BANK" to "Virement"),emptyList())) { v ->
                                    val amount=parseMoney(v[0]);val method=v[1].trim().uppercase(java.util.Locale.ROOT)
                                    checkRule(FinancialIntegrity.paymentMethod(method),"PAYMENT_METHOD_INVALID");nonblank(v[2])
                                    val op=newId()
                                    act({repository.settle(op,saleId,method,amount,v[2])},{message="Règlement enregistré. La facture d’origine est inchangée."})
                                }
                            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_8cd1ab7c1278))}
                            if(dueNow>0 && !sale.isNull("customer") && "customer.advance" in session.rights)TextButton(enabled=!busy,onClick={
                                invoice=null;invoiceLive=null
                                dialog=FormSpec("Utiliser l’avance du client · ${i.getString("invoice")}",listOf("Montant","Motif ou référence"),listOf("",""),kinds=listOf(FieldKind.MONEY,FieldKind.TEXT)) { v ->
                                    val amount=parseMoney(v[0]);nonblank(v[1])
                                    val op=newId();val id=newId()
                                    act({repository.applyCustomerAdvance(op,id,saleId,amount,v[1])},{message="Avance utilisée sur cette facture. Aucun nouvel encaissement créé."})
                                }
                            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_a9c7d410e03b))}
                            TextButton(enabled=!busy,onClick={invoice=null;invoiceLive=null;commerce.workspace.commercial.tab=1;commerce.workspace.commercial.selected=saleId;commerce.workspace.navigateTo(6)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_8e13f86fbfd7))}
                        }
                        HorizontalDivider()
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_52830e0750a0),fontWeight=FontWeight.Bold)
                        InvoiceDocumentView(invoiceDoc,invoiceTemplate,appearance,Modifier.fillMaxWidth())
                    }},confirmButton={TextButton(onClick={invoice=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}}) }
                    // Single host for the merged checkout dialog (Refonte,
                    // Chantier 3): opened from "Vendre" (« Encaisser ») and
                    // from Clients / Réservations (pickup). Its submit mirrors
                    // the sale command exactly, and a validated sale chains
                    // automatically onto its invoice sheet below
                    // (showCreatedInvoice) — the invoice is displayed and
                    // shareable as PDF with no further gesture (facture
                    // automatique, exigence de Steve du 22 nov. ~09 h 30).
                    commerce.workspace.commercial.checkout?.let { checkout ->
                        CommercialCheckoutDialog(checkout,commerce.workspace.commercial.view ?: JSONObject(),busy,session.rights,{checkout.clear();commerce.workspace.commercial.checkout=null}) {lines,totals,payments,advance,approval,reason ->
                            if(!commerce.state.busy) {
                                val operation=checkout.operation;val customer=checkout.customer;val reservation=checkout.reservation
                                var createdSale: JSONObject? = null
                                commerce.execute({createdSale=repository.sale(operation,lines,payments,customerId=customer,lineTotals=totals,advance=advance,approval=approval,reservationId=reservation,reason=reason)}) {result ->
                                    if(result.commandSucceeded) {
                                        if(reservation==null){cart=emptyList();selectedCustomer=null;draftOp=newId()}
                                        checkout.clear();commerce.workspace.commercial.checkout=null
                                        message="Vente validée. Facture créée et compte client mis à jour."
                                        read(CommerceQuery.Commercial) {value -> commerce.workspace.commercial.view=value}
                                        showCreatedInvoice(createdSale?.optString("sale").orEmpty())
                                    } else {
                                        val failure=result.commandError
                                        if(failure?.message?.startsWith("SESSION_")==true)security.lock()
                                        else {
                                            // The repository answers a bare PERMISSION_DENIED: name the
                                            // owner-only lever this sale actually used, from the draft.
                                            val paidTotal=payments.fold(0L){a,p->Math.addExact(a,p.second)}
                                            val grandTotal=totals.values.fold(0L){a,v->Math.addExact(a,v)}
                                            val negotiated=totals.any { (supply,value) -> lines.firstOrNull {it.supply==supply}?.let {value!=lineAmount(it.qty,it.price)} ?: false }
                                            checkout.error=when {
                                                failure?.message!="PERMISSION_DENIED" -> commercialError(failure ?: IllegalStateException("COMMERCIAL_FAILED"))
                                                negotiated && "sale.negotiate" !in session.rights -> "La négociation est réservée au propriétaire. La vente n’a pas été validée."
                                                advance>0 && "customer.advance" !in session.rights -> "L’utilisation d’une avance client est réservée au propriétaire. La vente n’a pas été validée."
                                                grandTotal-paidTotal-advance>0 && "credit.allow" !in session.rights -> "Le reste à payer est un crédit client, réservé au propriétaire. La vente n’a pas été validée."
                                                else -> commercialError(failure)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // Refonte, Chantier 2 bis (Charte §4 ter) : la fiche du
                    // produit ouverte depuis la vente — le composant de
                    // lecture partagé avec le Catalogue (ProductSheetContent),
                    // en lecture seule : aucune édition depuis la vente. La
                    // quantité et « Ajouter au panier » vivent dans la fiche
                    // (l'ancien dialogue d'ajout séparé a disparu) ; le
                    // panier et l'état de la vente sont intacts au retour.
                    // Les coûts ne sont préparés que sous le droit cost.read.
                    saleSheetItem?.let { item ->
                        val sheetView=saleSheetCatalog
                        val enabledPacks=sheetView?.catalogRows("referenceChoices").orEmpty().filter {it.catalogText("parent")=="@SALE_PACK"}.map {it.catalogText("value")}.toSet()
                        val salePacks=sheetView?.catalogRows("packaging").orEmpty().filter {it.catalogText("product")==item.product && it.catalogText("id") in enabledPacks && it.catalogText("kind")=="DETERMINISTIC" && it.optInt("archived")==0}
                        val salePack=salePacks.firstOrNull {it.catalogText("id")==saleSheetPack}
                        val saleTariff=salePack?.let {packageTariff(sheetView?.catalogRows("referenceChoices").orEmpty(),it.getString("id"))}
                        val stockSources=(data?.stock.orEmpty().filter {it.product==item.product && it.unit==item.unit && it.price==item.price && it.available>0 && (it.expiry==null || it.expiry>=java.time.LocalDate.now().toString())} + item)
                            .distinctBy {it.id}.sortedWith(compareBy<StockItem> {it.expiry ?: "9999-12-31"}.thenBy {it.id})
                        fun remaining(source: StockItem): Long = (source.available-cart.filter {it.supply==source.id}.sumOf {it.qty}).coerceAtLeast(0)
                        val stockRemaining=stockSources.sumOf(::remaining)
                        val sheetRow=sheetView?.catalogRows("items")?.firstOrNull {it.getString("product")==item.product}
                        val sheetAvailableByProduct=(state?.stock?.let {stock -> filterStock(stock,"",StockFilter.AVAILABLE)} ?: emptyList())
                            .groupBy {it.product}.mapValues {(_,ls) -> ls.fold(0L) {a,l -> a+l.available}}
                        // Chantier 2 ter : préparation partagée
                        // (prepareProductSheet) quand la vue catalogue
                        // est là — la fiche de la vente est LA fiche,
                        // identique à celle du Catalogue et du stock.
                        // Sans la vue (chargement impossible), la fiche
                        // dégradée du Chantier 2 bis reste : les seules
                        // données du snapshot, miniature comprise.
                        val sheetData=if(sheetView!=null && sheetRow!=null)
                            prepareProductSheet(sheetView,sheetRow,sheetAvailableByProduct,{code -> code},item.price) else null
                        val sheetVariants=sheetData?.variants
                            ?: listOf(ProductSheetVariant(item.name,item.price,sheetAvailableByProduct[item.product],true))
                        OpalineDialog(onDismissRequest={saleSheetItem=null},title={Text(item.name)},text={
                            Column(Modifier.heightIn(max=520.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                ProductSheetContent(
                                    name=item.name,
                                    brand=sheetData?.brand ?: "",model=sheetData?.model ?: "",segment=sheetData?.segment ?: "",
                                    photoPaths=sheetData?.photoPaths?.ifEmpty {listOfNotNull(item.photoPath.ifBlank {null})} ?: listOfNotNull(item.photoPath.ifBlank {null}),
                                    price=item.price,
                                    unit=item.unit,
                                    categoryName=sheetData?.categoryName,
                                    thumbSlug=sheetData?.thumbSlug ?: item.thumbSlug.ifBlank {null},
                                    aliases=sheetData?.aliases ?: emptyList(),
                                    variants=sheetVariants,
                                    available=sheetAvailableByProduct[item.product],
                                    packagingLines=sheetData?.packagingLines ?: emptyList(),
                                    archived=sheetData?.archived ?: false,
                                    costLines=if("cost.read" in session.rights && sheetView!=null)productSheetCostLines(sheetView,item.product) else emptyList(),
                                    canSeeCosts="cost.read" in session.rights)
                                if(salePacks.isNotEmpty())SearchCreateChoice("Conditionnement de vente",listOf("" to item.unit)+salePacks.map {it.getString("id") to it.getString("label")},saleSheetPack,{saleSheetPack=it})
                                OpalineField(saleSheetQty,{saleSheetQty=it},"Quantité (${salePack?.catalogText("label") ?: item.unit}) · ${qtyText(stockRemaining)} ${item.unit} disponibles",keyboard=KeyboardType.Decimal)
                                val converted=runCatching {salePack?.let {packQuantity(saleSheetQty,it,item.product)} ?: parseQty(saleSheetQty)}.getOrNull()
                                if(converted!=null)JourneyCompactRow("${qtyText(converted)} ${item.unit}",if(converted>stockRemaining)"Stock insuffisant" else "Équivalent prélevé en stock")
                                if(saleTariff!=null)runCatching {packagePrice(saleSheetQty,saleTariff)}.getOrNull()?.let {amount ->
                                    JourneyCompactRow(moneyText(amount),"Tarif du conditionnement sélectionné")
                                }
                                OpalineError(saleSheetError)
                            }
                        },confirmButton={
                            Button(enabled=!busy,onClick={
                                runCatching {
                                    val q=salePack?.let {packQuantity(saleSheetQty,it,item.product)} ?: parseQty(saleSheetQty)
                                    checkRule(saleSheetPack.isBlank() || salePack!=null,"PACKAGING_NOT_DETERMINISTIC")
                                    checkRule(q<=stockRemaining,"INSUFFICIENT_STOCK")
                                    val packGroup=if(salePack!=null)newId() else ""
                                    var toTake=q
                                    val additions=stockSources.mapNotNull {source ->
                                        val take=minOf(remaining(source),toTake);toTake-=take
                                        if(take==0L)null else CartLine(source.id,source.name,source.unit,take,source.price,salePack?.let {listOf(SalePackSlice(packGroup,it.getString("id"),it.getString("label"),saleSheetQty.trim().replace(',','.'),take,q))} ?: emptyList())
                                    }
                                    checkRule(toTake==0L,"INSUFFICIENT_STOCK")
                                    val priced=if(saleTariff==null)additions else {
                                        val bills=tariffShares(packagePrice(saleSheetQty,saleTariff),additions.map {it.supply to it.qty})
                                        additions.map {line ->line.copy(packs=line.packs.map {it.copy(tariff=saleTariff,billed=bills.getValue(line.supply))})}
                                    }
                                    val next=mergeSaleCart(cart+priced)
                                    checkRule(next.size<=200,"CART_TOO_LARGE")
                                    saveCart(next);saleSheetItem=null
                                }.onFailure {saleSheetError=friendly(it)}
                            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_d18abced4ca2))}
                        },dismissButton={TextButton(onClick={saleSheetItem=null}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}},wide=true)
                    }
                    if(searchOpen)GlobalSearchDialog(commerce,session.rights,onOpen={kind,id,label ->
                        searchOpen=false
                        when(kind) {
                            // Chantier 2 ter (§4 ter) : le résultat
                            // « produit » ouvre directement LA FICHE du
                            // produit au Catalogue (selected = le produit
                            // trouvé), pas seulement la liste filtrée.
                            "product" -> {val c=commerce.workspace.catalog;c.tab=0;c.selected=id;c.query="";commerce.workspace.navigateTo(8)}
                            "customer" -> {val cm=commerce.workspace.commercial;cm.tab=0;cm.query=label;cm.selected=id;commerce.workspace.navigateTo(6)}
                            "supplier" -> {val sp=commerce.workspace.suppliers;sp.tab=1;sp.accountSelected=id;sp.ficheSelected=id;commerce.workspace.navigateTo(17)}
                            "invoice" -> {invoiceSearch=label;invoiceStart="";invoiceEnd="";invoiceFilter="ALL";commerce.workspace.navigateTo(4);read(CommerceQuery.Invoices(label,"","","ALL")) {result -> invoicePage=result}}
                        }
                    },onDismiss={searchOpen=false})
                }
            }
        }
    }
}
fun parseQtyZero(s: String): Long {
    checkRule(s.length<=64,"INPUT_TOO_LONG")
    checkRule(!s.contains('e',ignoreCase=true),"INVALID_QUANTITY")
    return bounded(java.math.BigDecimal(s.trim().replace(',','.')).movePointRight(3).longValueExact())
}
/**
 * Refonte, Chantier 9 (Charte E5) : un instant ISO du moteur devient une
 * date en français long, avec l'heure quand elle est présente
 * (« 22 novembre 2026 · 14:32 ») — jamais la chaîne brute à l'écran.
 */
fun instantLabel(at: String): String {
    val date=DateEntry.parse(at.take(10))
    val time=at.drop(11).take(5).takeIf { it.length==5 && it[2]==':' }
    return when {
        date!=null && time!=null -> "${DateEntry.formatFrLong(date)} · $time"
        date!=null -> DateEntry.formatFrLong(date)
        else -> at.take(10)
    }
}
fun formIcon(title: String): Int = when {
    title.contains("facture",ignoreCase=true) -> R.drawable.ic_invoice
    title.contains("client",ignoreCase=true) -> R.drawable.ic_clients
    title.contains("caisse",ignoreCase=true) || title.contains("Encaisser",ignoreCase=true) || title.contains("règlement",ignoreCase=true) -> R.drawable.ic_cash
    title.contains("Réception",ignoreCase=true) || title.contains("produit",ignoreCase=true) -> R.drawable.ic_stock
    title.contains("approvisionnement",ignoreCase=true) -> R.drawable.ic_buy
    else -> R.drawable.boutik_logo
}
@Composable fun EntryDialog(spec: FormSpec,enabled: Boolean=true,onDismiss: ()->Unit,onSave: (List<String>)->Unit) {
    val values=spec.values
    OpalineDialog(onDismissRequest=onDismiss,icon=formIcon(spec.title),title={Text(spec.title)},text={
        Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            StructuredFields(spec.title,spec.labels) {index ->
                val label=spec.labels[index]
                val fieldChoices=spec.choices.getOrElse(index){emptyList()}
                val fieldExample=spec.examples.getOrNull(index)
                if(fieldChoices.isNotEmpty()) {
                    // Refonte, Chantier 0 (Charte M3) : un champ
                    // énumérable est un SÉLECTEUR, jamais un texte
                    // libre — la valeur échangée reste le code du
                    // moteur, l'affichage porte le mot du commerçant.
                    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text(label,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            fieldChoices.forEach { (code,choiceLabel) ->
                                OpalineFilterChip(selected=values[index]==code,enabled=enabled && !spec.pending,
                                    onClick={if(enabled && !spec.pending) {values[index]=code;spec.error=""}},
                                    label={Text(choiceLabel)})
                            }
                        }
                    }
                } else when(spec.kinds.getOrElse(index){FieldKind.TEXT}) {
                    FieldKind.DATE -> OpalineDateField(values[index],{if(enabled && !spec.pending) {values[index]=it;spec.error=""}},label,enabled=enabled && !spec.pending,example=fieldExample)
                    FieldKind.MONEY -> OpalineMoneyField(values[index],{if(enabled && !spec.pending) {values[index]=it;spec.error=""}},label,enabled=enabled && !spec.pending,example=fieldExample)
                    FieldKind.PHONE -> OpalinePhoneField(values[index],{if(enabled && !spec.pending) {values[index]=it;spec.error=""}},label,enabled=enabled && !spec.pending,example=fieldExample)
                    else -> OpalineField(values[index],{if(enabled && !spec.pending) {values[index]=it;spec.error=""}},label,keyboard=spec.keyboards.getOrElse(index){KeyboardType.Text},example=fieldExample)
                }
            }
            OpalineError(spec.error)
        }
    },confirmButton={Button(enabled=enabled && !spec.pending,onClick={runCatching { onSave(values.toList()) }.onFailure { spec.error=friendly(it) }},shape=RoundedCornerShape(13.dp)){Text(androidx.compose.ui.res.stringResource(R.string.ui_626ba7a89fc2))}},
        dismissButton={TextButton(enabled=enabled && !spec.pending,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
}
@Composable fun InfoCard(title: String,body: String,icon: Int) {
    OpalineCard(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            Image(painterResource(icon),contentDescription=null,modifier=Modifier.size(30.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text(title,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                Text(body,fontSize=12.sp,lineHeight=18.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

fun friendly(e: Throwable): String=when {
    e.message=="SALE_PACK_TARIFF_CHANGED" -> "Le tarif a changé. Retirez ce conditionnement du panier, puis ajoutez-le de nouveau."
    e.message?.contains("INVALID_DATE_RANGE")==true -> "La date de fin doit suivre la date de début."
    e.message?.contains("SEARCH_TOO_LONG")==true -> "Limitez la recherche à 200 caractères."
    e.message?.contains("INVALID_PAGE")==true -> "La page demandée n’est pas valide. Relancez la recherche."

    e.message?.contains("INVENTORY_STOCK_CHANGED")==true -> "Un mouvement est intervenu depuis le relevé. Actualisez les lignes concernées et recomptez avant validation."
    e.message?.contains("INVENTORY_DRAFT_CHANGED")==true -> "Le dossier a été modifié. Rechargez-le avant de poursuivre."
    e.message?.contains("INVENTORY_INCOMPLETE")==true -> "Toutes les lignes doivent être comptées avant validation."
    e.message?.contains("INVENTORY_CONFIRM_REQUIRED")==true -> "Saisissez le mot de confirmation demandé."
    e.message?.contains("INVENTORY_CLOSED")==true -> "Cet inventaire est clôturé et ne peut plus être modifié."

    e.message?.contains("INSUFFICIENT_SOURCE_STOCK")==true -> "La quantité dépasse le stock encore disponible dans ce compartiment."

    e.message?.contains("INVALID_DATE_RANGE")==true || e is java.time.format.DateTimeParseException -> "Vérifiez les dates (jour-mois-année, par exemple 18-10-2026) et leur ordre."

    e.message?.contains("STOCK_CHANGED_RECOUNT_REQUIRED")==true -> "Le stock a changé pendant le comptage. Vérifiez la quantité et recommencez."

    e.message?.contains("PENDING_QUANTITY_EXCEEDED")==true -> "La décision dépasse la quantité encore en attente. Actualisez le stock."
    e.message?.contains("PENDING_EMPTY_DECISION")==true -> "Indiquez une quantité à accepter ou à refuser."

    e.message?.contains("CASH_SESSION_REQUIRED")==true -> "Ouvrez une session de caisse avant de vendre."
    e.message?.contains("INSUFFICIENT_AVAILABLE_STOCK")==true -> "Stock disponible insuffisant. Le panier est conservé."
    e.message?.contains("EXPIRED_NOT_SELLABLE")==true -> "Cette marchandise est expirée et ne peut pas être vendue."
    e.message?.contains("CREDIT_REQUIRES_IDENTIFIED_CUSTOMER")==true -> "Choisissez un client identifié pour laisser un reste à payer."
    e.message?.contains("SALE_CREDIT_OWNER_ONLY")==true -> "Le reste à payer est un crédit client, réservé au propriétaire. Réglez le total complet ou faites valider la vente par le propriétaire."
    e.message?.contains("CREDIT_LIMIT_EXCEEDED")==true -> "Le solde client dépasserait son plafond. Augmentez le paiement ou annulez."
    e.message?.contains("CUSTOMER_UNKNOWN_OR_FORBIDDEN")==true -> "Ce client n’est pas accessible dans ce magasin."
    e.message?.contains("OVERPAYMENT")==true -> "Le paiement dépasse le montant restant à régler."
    e.message?.contains("PAYMENT_METHOD_INVALID")==true -> "Choisissez un moyen de paiement : Espèces, Mobile Money, Carte ou Virement."
    e.message?.contains("EXACT_PAYMENT_REQUIRED")==true -> "La somme des paiements doit être égale au total de cette vente."
    e.message?.contains("RECEIPT_PARTITION")==true -> "Reçu doit être égal à accepté + refusé + à décider."
    e.message?.contains("OVER_RECEIPT")==true -> "Cette réception dépasse la quantité commandée restante."
    e.message?.contains("CASH_ALREADY_OPEN")==true -> "Une session de caisse est déjà ouverte."
    e.message?.contains("LICENSE_EXPIRED")==true -> "Licence expirée pour ce métier : la consultation reste possible, renouvelez pour reprendre les opérations."
    e.message?.contains("PERMISSION_DENIED")==true -> "Cette opération n’est pas autorisée."
    e.message?.contains("IDEMPOTENCY")==true -> "Cette référence correspond déjà à une autre opération. Rien n’a été modifié."
    e is NumberFormatException || e is ArithmeticException -> "Saisissez un montant entier positif ou nul et une quantité positive avec au plus trois décimales."
    e.message?.contains("INVALID_")==true -> "Vérifiez les champs obligatoires, les quantités et les montants."
    else -> "Opération non terminée. Les données validées sont conservées. Détail : ${e.message?.take(160) ?: "erreur locale"}"
}
