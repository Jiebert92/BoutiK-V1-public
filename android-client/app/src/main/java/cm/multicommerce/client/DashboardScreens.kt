package cm.multicommerce.client

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Parses the repository alerts view (LocalCommerce.alertsView) for the UI. */
fun parseAlertViews(root: JSONObject): List<AlertView> {
    val entries = root.optJSONArray("alerts") ?: return emptyList()
    return (0 until entries.length()).map { i ->
        val a = entries.getJSONObject(i)
        AlertView(
            key = a.getString("key"), kind = a.getString("kind"),
            title = a.getString("title"), body = a.getString("body"),
            status = runCatching { AlertStatus.valueOf(a.getString("status")) }.getOrDefault(AlertStatus.ACTIVE),
            level = runCatching { AlertLevel.valueOf(a.getString("level")) }.getOrDefault(AlertLevel.WATCH),
            baseLevel = runCatching { AlertLevel.valueOf(a.getString("baseLevel")) }.getOrDefault(AlertLevel.WATCH),
            firstSeen = a.optString("firstSeen"), updatedAt = a.optString("updatedAt"), updatedBy = a.optString("updatedBy"))
    }
}

fun alertKindIcon(kind: String): Int = when (kind) {
    AlertPolicy.KIND_CASH_CLOSED -> R.drawable.ic_cash
    AlertPolicy.KIND_PENDING_RECEIPT -> R.drawable.ic_pending
    AlertPolicy.KIND_EXPIRED -> R.drawable.ic_alerts
    AlertPolicy.KIND_QUARANTINE -> R.drawable.ic_stock
    AlertPolicy.KIND_RECEIVABLES -> R.drawable.ic_clients
    else -> R.drawable.ic_alerts
}

private val alertDateFormat = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.FRANCE)

/** Refonte, Chantier 1 (Charte M5) : le pluriel s'accorde au nombre réel — jamais de « (s) » de développeur à l'écran. */
private fun ventesText(n: Long): String = if (n == 1L) "1 vente" else "$n ventes"
private fun immediatesText(n: Long): String = if (n == 1L) "1 immédiate" else "$n immédiates"

/** "2026-11-21T14:32:00Z" -> "21 nov. 2026 · 09:32" (device zone); raw text if unparsable. */
fun alertDateText(iso: String): String = runCatching {
    alertDateFormat.format(Instant.parse(iso).atZone(ZoneId.systemDefault()))
}.getOrDefault(iso)

@Composable fun OpalineAlertLevelChip(level: AlertLevel) {
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (level) {
        AlertLevel.IMMEDIATE -> c.errorContainer to c.onErrorContainer
        AlertLevel.HANDLE -> c.primaryContainer to c.onPrimaryContainer
        AlertLevel.WATCH -> c.surfaceVariant to c.onSurfaceVariant
        AlertLevel.OPPORTUNITY -> c.secondaryContainer to c.onSecondaryContainer
    }
    Surface(shape = RoundedCornerShape(50), color = bg, contentColor = fg) {
        Text(level.label, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
    }
}

/**
 * One alert with its lifecycle (ALT-001): level, status and age are always
 * visible; the transition buttons exist only for alerts.manage holders and
 * only where AlertPolicy allows the transition. Consulting stays separate.
 */
@Composable fun OpalineAlertCard(alert: AlertView, canManage: Boolean, busy: Boolean,
    onTake: () -> Unit, onResolve: () -> Unit, onRelease: () -> Unit, onReopen: () -> Unit, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    OpalineCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(39.dp).clip(RoundedCornerShape(13.dp))
                .border(1.dp, c.outline, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                Image(painterResource(alertKindIcon(alert.kind)), null, Modifier.size(25.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(alert.title, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                Text(alert.body, fontSize = 11.sp, lineHeight = 18.sp, color = c.onSurfaceVariant)
            }
            OpalineAlertLevelChip(alert.level)
        }
        Text(when (alert.status) {
            AlertStatus.ACTIVE -> "Active depuis le ${alertDateText(alert.firstSeen)}"
            AlertStatus.IN_PROGRESS -> "En traitement depuis le ${alertDateText(alert.firstSeen)} · prise en charge le ${alertDateText(alert.updatedAt)}"
            AlertStatus.DONE -> "Traitée le ${alertDateText(alert.updatedAt)}"
        }, fontSize = 11.sp, color = c.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(enabled = !busy, onClick = onOpen) { Text(androidx.compose.ui.res.stringResource(R.string.ui_0ee0b1645aa5)) }
            Spacer(Modifier.weight(1f))
            if (canManage) when (alert.status) {
                AlertStatus.ACTIVE -> {
                    TextButton(enabled = !busy, onClick = onTake) { Text(androidx.compose.ui.res.stringResource(R.string.ui_ffeeb9b3b02f)) }
                    Button(enabled = !busy, onClick = onResolve) { Text(androidx.compose.ui.res.stringResource(R.string.ui_6bb3a57dd99f)) }
                }
                AlertStatus.IN_PROGRESS -> {
                    TextButton(enabled = !busy, onClick = onRelease) { Text(androidx.compose.ui.res.stringResource(R.string.ui_57b5f2826805)) }
                    Button(enabled = !busy, onClick = onResolve) { Text(androidx.compose.ui.res.stringResource(R.string.ui_6bb3a57dd99f)) }
                }
                AlertStatus.DONE -> TextButton(enabled = !busy, onClick = onReopen) { Text(androidx.compose.ui.res.stringResource(R.string.ui_a2715f4aeec9)) }
            }
        }
    }
}

private data class DashboardStoreRow(
    val access: StoreAccess, val salesCount: Long, val salesTotal: Long, val paymentsTotal: Long,
    val dueCount: Long, val dueTotal: Long, val cashOpen: Boolean, val alertsActive: Int,
    val byLevel: Map<String, Int>, val top: List<AlertView>,
    /** VF-8 (DSH-001.1) : marge du jour, présente seulement si tous les coûts vendus sont connus. */
    val margin: Long? = null,val recordedCharges:Long=0,val trackedResult:Long?=null,val funding:Long?=null,val credits:Long=0)

private fun parseDashboardStores(data: JSONObject, stores: List<StoreAccess>): List<DashboardStoreRow> {
    val entries = data.optJSONArray("stores") ?: return emptyList()
    val byId = stores.associateBy { it.id }
    return (0 until entries.length()).mapNotNull { i ->
        val s = entries.getJSONObject(i)
        val access = byId[s.getString("store")] ?: return@mapNotNull null
        val topEntries = s.optJSONArray("top")
        val top = if (topEntries == null) emptyList() else (0 until topEntries.length()).map { j ->
            val a = topEntries.getJSONObject(j)
            AlertView(a.getString("key"), a.getString("kind"), a.getString("title"), a.getString("body"),
                runCatching { AlertStatus.valueOf(a.getString("status")) }.getOrDefault(AlertStatus.ACTIVE),
                runCatching { AlertLevel.valueOf(a.getString("level")) }.getOrDefault(AlertLevel.WATCH),
                runCatching { AlertLevel.valueOf(a.getString("level")) }.getOrDefault(AlertLevel.WATCH),
                a.optString("firstSeen"), "", "")
        }
        DashboardStoreRow(access, s.getLong("salesCount"), s.getLong("salesTotal"), s.getLong("paymentsTotal"),
            s.getLong("dueCount"), s.getLong("dueTotal"), s.getBoolean("cashOpen"), s.getInt("alertsActive"),
            mapOf("IMMEDIATE" to s.optInt("immediate"), "HANDLE" to s.optInt("handle"),
                "WATCH" to s.optInt("watch"), "OPPORTUNITY" to s.optInt("opportunity")), top,
            if (s.isNull("margin")) null else s.getLong("margin"),s.optLong("recordedCharges"),if(s.isNull("trackedResult"))null else s.getLong("trackedResult"),if(s.isNull("funding"))null else s.getLong("funding"),s.optLong("credits"))
    }
}

@Composable private fun DashboardMetric(value: String, label: String, icon: Int, modifier: Modifier = Modifier) {
    OpalineCard(modifier.heightIn(min = 104.dp), padding = 14.dp) {
        Image(painterResource(icon), null, Modifier.size(24.dp))
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Owner dashboard, global view (DSH-001): the spec's zones — "Aujourd'hui"
 * consolidated over every store, "Mon attention" with the most urgent alerts
 * of all stores (contextualized: each names its store and leads there), and
 * "Mon activité" with one actionable card per store. No permanent animation.
 */
@Composable fun OpalineOwnerDashboard(data: JSONObject?, stores: List<StoreAccess>, currentStoreId: String,
    onOpenStore: (StoreAccess) -> Unit, onAttention: (StoreAccess) -> Unit) {
    val c = MaterialTheme.colorScheme
    val width=LocalOpalineWindowWidth.current.value.toDouble()
    val font=androidx.compose.ui.platform.LocalDensity.current.fontScale.toDouble()
    val wide=isWorkbenchTablet() && ViewportPolicy.twoPanels(width,LocalOpalineWindowHeight.current.value.toDouble(),font)
    val columns=ViewportPolicy.metricColumns(width,font,if(wide)4 else 2)
    if (data == null) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_d70d7e074207), fontSize = 13.sp, color = c.onSurfaceVariant)
        return
    }
    val totals = data.getJSONObject("totals")
    val rows = parseDashboardStores(data, stores)
    Text(androidx.compose.ui.res.stringResource(R.string.ui_e6c87b1a60af), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    // VF-8 (DSH-001.1) : la marge du jour n'apparaît que si le moteur la
    // connaît entièrement (tous les coûts des produits vendus connus).
    val metrics = listOf(
        Triple(moneyText(totals.getLong("salesTotal")), "CA net du jour · ${ventesText(totals.getLong("salesCount"))}", R.drawable.ic_sale),
        Triple(moneyText(totals.getLong("paymentsTotal")), "Encaissements du jour", R.drawable.ic_cash)) +
        (if (totals.isNull("margin")) emptyList() else listOf(
            Triple(moneyText(totals.getLong("margin")), "Marge brute · coûts figés", R.drawable.ic_costs))) + listOf(
        Triple(moneyText(totals.getLong("dueTotal")), "Créances · ${ventesText(totals.getLong("dueCount"))} à régler", R.drawable.ic_clients),
        Triple(totals.getLong("alertsActive").toString(), "Alertes actives · ${immediatesText(totals.getLong("alertsImmediate"))}", R.drawable.ic_alerts))
    metrics.chunked(columns).forEach { group ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            group.forEach { (value, label, icon) -> DashboardMetric(value, label, icon, Modifier.weight(1f).fillMaxHeight()) }
            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    // Mon attention: the most urgent alerts of every store, worst first.
    val attention = rows.flatMap { row -> row.top.map { row.access to it } }
        .sortedWith(compareBy({ it.second.level.rank }, { it.second.firstSeen }))
    if (attention.isNotEmpty()) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_b335850643c8), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        attention.take(6).forEach { (store, alert) ->
            OpalineCard(Modifier.fillMaxWidth().clickable { onAttention(store) }, padding = 14.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(painterResource(alertKindIcon(alert.kind)), null, Modifier.size(24.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(alert.title, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("${store.name} · ${alert.body}", fontSize = 11.sp, color = c.onSurfaceVariant)
                    }
                    OpalineAlertLevelChip(alert.level)
                }
            }
        }
    }
    Text(androidx.compose.ui.res.stringResource(R.string.ui_04b03992d3ed), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    rows.chunked(if (wide) 2 else 1).forEach { group ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            group.forEach { row ->
                OpalineCard(Modifier.weight(1f).clickable { onOpenStore(row.access) }, padding = 16.dp) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(painterResource(sectorIcons[row.access.sector.coerceIn(0, 4)]), null, Modifier.size(26.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(row.access.name, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Code ${row.access.code} · ${sectorNames[row.access.sector.coerceIn(0, 4)]}", fontSize = 10.sp, color = c.onSurfaceVariant)
                        }
                        if (row.access.id == currentStoreId)
                            Text(androidx.compose.ui.res.stringResource(R.string.ui_7b50ddedeaf7), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.primary)
                    }
                    OpalineFact("Ventes aujourd’hui", "${moneyText(row.salesTotal)} · ${ventesText(row.salesCount)}")
                    OpalineFact("Encaissements", moneyText(row.paymentsTotal))
                    if (row.margin != null) OpalineFact("Marge du jour", moneyText(row.margin))
                    OpalineFact("Créances", if (row.dueTotal > 0) "${moneyText(row.dueTotal)} · ${ventesText(row.dueCount)}" else "Aucune")
                    OpalineFact("Avoirs du jour",moneyText(row.credits))
                    OpalineFact("Charges saisies · échéance du jour",moneyText(row.recordedCharges))
                    OpalineFact("Résultat suivi · avant autres charges et impôts",row.trackedResult?.let(::moneyText) ?: "Non calculable · coût manquant")
                    row.funding?.let {OpalineFact("Trésorerie suivie · hors caisse",moneyText(it))}
                    OpalineFact("Caisse", if (row.cashOpen) "Ouverte" else "Fermée")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Alertes : ${row.alertsActive}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        AlertLevel.values().forEach { level ->
                            val n = row.byLevel[level.name] ?: 0
                            if (n > 0) {
                                Surface(shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Text("${level.label} · $n", fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                                }
                            }
                        }
                    }
                    Text(if (row.access.id == currentStoreId) "Vous êtes dans ce magasin" else "Ouvrir ce magasin →",
                        fontSize = 11.sp, color = c.primary, fontWeight = FontWeight.Bold)
                }
            }
            if (group.size < (if (wide) 2 else 1)) Spacer(Modifier.weight(1f))
        }
    }
}
