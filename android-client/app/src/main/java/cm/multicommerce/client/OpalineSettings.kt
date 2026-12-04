package cm.multicommerce.client

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// T6 — Réglages reorganized by usage logic for a non-expert merchant.
// One hub, six sections in the order a shop owner actually looks for them:
// his establishment first (team, stores, profiles, password, PIN, recovery
// code — all managed on the "Mon équipe & mes boutiques" destination), then
// the appearance he can change himself, then the product-level information
// (backup, licence, Standard/Expert modes) and finally help & legal, which
// is where explanations live in this product. Every setting that existed
// before keeps the exact same wiring (preferences, callbacks, destination);
// only the presentation moved. BKP-001 (section 2), LIC-001/002/003
// (section 3) and MOD-001/002 (section 4) are real: their interactive
// panels are supplied by the host, like the backup panel.
@Composable private fun SettingsSectionHead(icon: Int, title: String) {
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        OpalineHaloIcon(icon,26.dp)
        Text(title,fontSize=19.sp,lineHeight=24.sp,fontWeight=FontWeight.Bold)
    }
}

@Composable fun OpalineSettings(shop: String, sector: Int, appearance: Int, dark: Boolean,
    onAppearance: (Int)->Unit, onDark: (Boolean)->Unit={},onOrganization: ()->Unit={},
    themeMode: OpalineThemeMode=if(dark)OpalineThemeMode.DARK else OpalineThemeMode.LIGHT,
    onThemeMode: ((OpalineThemeMode)->Unit)?=null,
    notificationsEnabled: Boolean=true,onNotifications: (Boolean)->Unit={},
    notificationsIncludeHandle: Boolean=false,onNotificationsIncludeHandle: (Boolean)->Unit={},
    notificationsGranted: Boolean=true,
    backupPanel: (@Composable ()->Unit)?=null,
    modePanel: (@Composable ()->Unit)?=null,
    licensePanel: (@Composable ()->Unit)?=null,
    invoicePanel: (@Composable ()->Unit)?=null,
    localePanel: (@Composable ()->Unit)?=null,storeId: String="",canManageFx: Boolean=false,changeLogPanel: (@Composable ()->Unit)?=null) {
    val c=MaterialTheme.colorScheme
    val windowWidth=LocalOpalineWindowWidth.current
    val wide=windowWidth>=900.dp
    // T11 — three presentations of the same eight sections, same wiring:
    // phone keeps its single scrolling column; tablet portrait deploys the
    // sections two by two; tablet landscape becomes master-detail — the
    // section list stays on the left, the chosen section opens on the
    // right at once, each side scrolling on its own (page 10 owns its
    // scroll in the viewport). Host panels (backup, licence, mode) render
    // inside the detail, exactly as they did inside the stacked cards.
    val workbench=tabletWorkbenchMode()
    val layout=opalineSettingsLayout(if(!isWorkbenchTablet())windowWidth.value.toInt() else when(workbench) {
        2 -> windowWidth.value.toInt()
        1 -> windowWidth.value.toInt().coerceIn(600,899)
        else -> windowWidth.value.toInt().coerceAtMost(599)
    },LocalDensity.current.fontScale)
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    val sectionHeads=listOf(
        R.drawable.ic_store to "Mon établissement",
        R.drawable.ic_palette to "Apparence",
        R.drawable.ic_backup to "Sauvegarde & restauration",
        R.drawable.ic_license to "Licence & Administrateur",
        R.drawable.ic_sliders to "Standard & Expert",
        R.drawable.ic_help to "Aide & mentions légales",
        R.drawable.ic_alerts to "Notifications",
        R.drawable.ic_invoice to "Modèle de facture") + if(changeLogPanel!=null)listOf(R.drawable.ic_help to "Journal des modifications") else emptyList()
    Column(Modifier.fillMaxSize().testTag("settings-screen"),verticalArrangement=Arrangement.spacedBy(15.dp)) {
        OpalinePageHeader("Réglages","Votre établissement, l’apparence, la sauvegarde, la licence et l’aide — tout au même endroit.")
        val sections: List<@Composable (Modifier)->Unit> = listOf<@Composable (Modifier) -> Unit>(
            { modifier ->
                // 0 — Mon établissement: the entry point to the team, the
                // stores, the profiles & rights, and the personal security
                // settings (password, PIN, recovery code) of page 14.
                OpalineCard(modifier.testTag("settings-section-0")) {
                    SettingsSectionHead(R.drawable.ic_store,"Mon établissement")
                    Text("$shop · ${sectorNames[sector.coerceIn(0,4)]}",fontSize=12.sp,color=c.onSurfaceVariant)
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_68a507a9c35f),fontSize=12.sp,lineHeight=18.sp,color=c.onSurfaceVariant)
                    TextButton(onClick=onOrganization){Text(androidx.compose.ui.res.stringResource(R.string.ui_23269c77fb11))}
                    // Modification n° 2 : le pays et la monnaie de travail se
                    // changent ici, avec le même effet en cascade qu'à la
                    // première configuration (devise partout, indicatif).
                    localePanel?.let { panel ->
                        HorizontalDivider(color=c.outlineVariant)
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_5fca5340978a),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                        panel()
                    }
                    FxSettingsPanel(storeId,canManageFx)
                }
            },
            { modifier ->
                // 1 — Apparence: the T1 appearance preferences, unchanged
                // wiring (opaline_appearance + theme mode preferences).
                OpalineCard(modifier.testTag("settings-section-1")) {
                    SettingsSectionHead(R.drawable.ic_palette,"Apparence")
                    Text("${opalineNames[appearance.coerceIn(0,5)]} · ${when(themeMode) {
                        OpalineThemeMode.SYSTEM->if(dark)"automatique · sombre" else "automatique · clair"
                        OpalineThemeMode.LIGHT->"clair"; OpalineThemeMode.DARK->"sombre" }}",color=c.onSurfaceVariant)
                    val chipCols=if(wide)3 else 2
                    opalineNames.chunked(chipCols).forEachIndexed { row,names ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            names.forEachIndexed { col,name ->
                                val index=row*chipCols+col
                                OpalineFilterChip(selected=appearance==index,onClick={onAppearance(index)},label={Text(name)},modifier=Modifier.weight(1f))
                            }
                            if(names.size<chipCols)Spacer(Modifier.weight(1f))
                        }
                    }
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_18b23488e966),fontWeight=FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        listOf(OpalineThemeMode.SYSTEM to "Automatique",OpalineThemeMode.LIGHT to "Clair",
                            OpalineThemeMode.DARK to "Sombre").forEach { (mode,label) ->
                            OpalineFilterChip(selected=themeMode==mode,onClick={
                                if(onThemeMode!=null)onThemeMode(mode)
                                else if(mode!=OpalineThemeMode.SYSTEM)onDark(mode==OpalineThemeMode.DARK)
                            },label={Text(label)},modifier=Modifier.weight(1f))
                        }
                    }
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_a852ecf4b2b1),fontSize=11.sp,color=c.onSurfaceVariant)
                }
            },
            { modifier ->
                // 2 — Sauvegarde & restauration (BKP-001): points de
                // restauration sur l'appareil, archive portable chiffrée par
                // un mot de passe du propriétaire, restauration vérifiée
                // avant tout remplacement puis appliquée au redémarrage.
                // The interactive panel is supplied by the host (it needs the
                // repositories); without a session it simply stays absent.
                OpalineCard(modifier.testTag("settings-section-2")) {
                    SettingsSectionHead(R.drawable.ic_backup,"Sauvegarde & restauration")
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_3acc344690a6),fontSize=12.sp,lineHeight=18.sp,color=c.onSurfaceVariant)
                    backupPanel?.invoke()
                    OpalineHelp(label="Détails",text="Un point de restauration copie vos deux bases chiffrées sur cet appareil. L’archive portable les re-chiffre avec un mot de passe que vous choisissez : elle peut être restaurée sur un autre téléphone avec ce seul mot de passe, qui n’est conservé nulle part. Toute restauration est vérifiée entièrement avant le moindre remplacement, crée d’abord un point automatique de vos données actuelles, puis redémarre l’application. Réservé au propriétaire.")
                }
            },
            { modifier ->
                // 3 — Licence & Administrateur (LIC-001/002/003): 30-day
                // trial from the first configuration, then signed licences
                // issued by the separate Administrateur application and
                // verified locally (public key only — the signing key is
                // never in this application). The interactive panel is
                // supplied by the host, like the backup and mode panels.
                OpalineCard(modifier.testTag("settings-section-3")) {
                    SettingsSectionHead(R.drawable.ic_license,"Licence & Administrateur")
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_064ffcdd79fe),fontSize=12.sp,lineHeight=18.sp,color=c.onSurfaceVariant)
                    licensePanel?.invoke()
                    OpalineHelp(label="Détails",text="Cette application vérifie la signature de la licence avec sa clé publique ; la clé de signature n’existe que dans l’application Administrateur. Les licences se cumulent : plusieurs licences actives additionnent leurs métiers. À l’expiration d’un métier, aucune donnée n’est supprimée : consultation, exports et sauvegarde restent possibles, et les opérations reprennent dès le renouvellement.")
                }
            },
            { modifier ->
                // 4 — Standard & Expert (MOD-001/002): the owner switches
                // the display mode, carves Expert capabilities into the
                // permanent Standard selection and locks the whole
                // configuration. The interactive panel is supplied by the
                // host (it needs the repository); without a session it
                // simply stays absent and the honest summary remains.
                OpalineCard(modifier.testTag("settings-section-4")) {
                    SettingsSectionHead(R.drawable.ic_sliders,"Standard & Expert")
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_6c18c2642c39),fontSize=12.sp,lineHeight=18.sp,color=c.onSurfaceVariant)
                    modePanel?.invoke()
                    OpalineHelp(label="Détails",text="Même moteur, mêmes données : le mode ne change que ce que l’écran montre, jamais les droits d’accès. La configuration ciselée garde certaines capacités Expert visibles en mode Standard ; une fois verrouillée, seul le propriétaire peut la déverrouiller. Chaque changement est inscrit à l’historique.")
                }
            },
            { modifier ->
                // 5 — Aide & mentions légales: explanations live here, not
                // on the work screens (owner's rule).
                OpalineCard(modifier.testTag("settings-section-5")) {
                    SettingsSectionHead(R.drawable.ic_help,"Aide & mentions légales")
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_f64d01443ff9),fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_bbeddc7028f3),fontSize=12.sp,lineHeight=18.sp,color=c.onSurfaceVariant)
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_7bebc6c847e9),fontSize=11.sp,color=c.onSurfaceVariant)
                }
            },
            { modifier ->
                // 6 — Notifications (ALT-002): system notifications reserved
                // to important alerts, grouped into a single summary. The
                // wiring (preferences, permission request) lives in the host;
                // this section only presents the two sober switches.
                OpalineCard(modifier.testTag("settings-section-6")) {
                    SettingsSectionHead(R.drawable.ic_alerts,"Notifications")
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_c560da4068a3),fontSize=12.sp,lineHeight=18.sp,color=c.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_535ebb5e5961),Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                        Switch(checked=notificationsEnabled,onCheckedChange=onNotifications)
                    }
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_79359ce59ff3),Modifier.weight(1f),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                        Switch(checked=notificationsIncludeHandle,onCheckedChange=onNotificationsIncludeHandle,enabled=notificationsEnabled)
                    }
                    if(notificationsEnabled && !notificationsGranted)
                        Text(androidx.compose.ui.res.stringResource(R.string.ui_e8b9a5a4d012),fontSize=11.sp,lineHeight=16.sp,color=c.onSurfaceVariant)
                    OpalineHelp(label="Détails",text="Les niveaux « À surveiller » et « Opportunité » ne déclenchent jamais de notification : ils se consultent dans « À traiter ». Les notifications sont évaluées quand l’application actualise ses données, au moment où vous l’utilisez.")
                }
            },
            { modifier ->
                // 7 — Modèle de facture (VF-6): the store picks how its
                // invoices look — Classique, Colorée or Ticket. A display
                // preference of the store (like the appearance), not an
                // access right; the panel is supplied by the host, which
                // owns the preference and shows a live preview with the
                // store's real identity before the choice is made.
                OpalineCard(modifier.testTag("settings-section-7")) {
                    SettingsSectionHead(R.drawable.ic_invoice,"Modèle de facture")
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_b2f9207c1378),fontSize=12.sp,lineHeight=18.sp,color=c.onSurfaceVariant)
                    invoicePanel?.invoke()
                }
            }
        ) + if(changeLogPanel!=null)listOf<@Composable (Modifier)->Unit>({ modifier ->
            OpalineCard(modifier) {
                SettingsSectionHead(R.drawable.ic_help,"Journal des modifications")
                changeLogPanel.invoke()
            }
        }) else emptyList()
        when(layout) {
            OpalineSettingsLayout.MASTER_DETAIL -> {
                // Landscape tablet: permanent section list on the left, the
                // chosen section's full content on the right — no drilling
                // down, no chained screens.
                val current=selectedSection.coerceIn(sections.indices)
                Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.testTag("settings-nav").width(288.dp).fillMaxHeight()
                        .verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        sections.indices.forEach { i ->
                            val active=i==current
                            val shape=RoundedCornerShape(18.dp)
                            val entry=Modifier.fillMaxWidth().clip(shape)
                                .background(if(active)c.primaryContainer else c.surfaceVariant.copy(alpha=0.45f))
                                .border(1.dp,if(active)c.primary else c.outline,shape)
                            Row(entry.testTag("settings-nav-$i").clickable { selectedSection=i }
                                .padding(horizontal=12.dp,vertical=11.dp),
                                verticalAlignment=Alignment.CenterVertically,
                                horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                OpalineHaloIcon(sectionHeads[i].first,24.dp)
                                Text(sectionHeads[i].second,fontSize=13.sp,lineHeight=17.sp,
                                    fontWeight=if(active)FontWeight.Bold else FontWeight.Medium,
                                    color=if(active)c.onPrimaryContainer else c.onSurface)
                            }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement=Arrangement.spacedBy(15.dp)) {
                        sections[current](Modifier.fillMaxWidth())
                    }
                }
            }
            else -> {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    sectionHeads.forEachIndexed {index,head ->
                        OpalineActionRow(head.first,head.second,if(selectedSection==index)"Réduire" else "Ouvrir") {
                            selectedSection=if(selectedSection==index)-1 else index
                        }
                        if(selectedSection==index)sections[index](Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
