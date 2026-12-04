package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** Parse the repository's modeConfig() JSON into the pure policy model. */
internal fun parseStoreModeConfig(json: JSONObject): ModePolicy.StoreModeConfig {
    val carved = json.optJSONArray("carved")?.let { array ->
        (0 until array.length()).map { array.getString(it) }.filter { it in ModePolicy.capabilityIds }.toSet()
    } ?: emptySet()
    return ModePolicy.StoreModeConfig(
        mode = runCatching { ModePolicy.DisplayMode.valueOf(json.optString("mode")) }
            .getOrDefault(ModePolicy.DisplayMode.STANDARD),
        carved = carved,
        locked = json.optBoolean("locked"))
}

private fun modeEventLabel(event: String): String = when (event) {
    "MODE_SWITCHED" -> "Bascule de mode"
    "MODE_CARVED_UPDATED" -> "Sélection toujours visible modifiée"
    "MODE_LOCKED" -> "Configuration verrouillée"
    "MODE_UNLOCKED" -> "Configuration déverrouillée"
    else -> event
}

/**
 * MOD-001/002 settings panel (Réglages, section « Standard & Expert »).
 *
 * The owner — and only the owner (mode.manage) — switches this store between
 * Standard and Expert, carves Expert capabilities into the permanent
 * Standard selection, and locks the whole configuration. Unlocking is a
 * plain owner action with confirmation: the owner session is the
 * authentication, the lock stays reversible, and every change is journaled
 * by the repository. Other users only see the current mode.
 */
@Composable
fun ModeSettingsPanel(commerce: CommerceViewModel, session: AccessSession,
    config: ModePolicy.StoreModeConfig?, onConfigChanged: (ModePolicy.StoreModeConfig) -> Unit) {
    val c = MaterialTheme.colorScheme
    val isOwner = session.role == "OWNER"
    var status by remember { mutableStateOf("") }
    var history by remember { mutableStateOf<List<String>>(emptyList()) }
    var confirmLock by remember { mutableStateOf<Boolean?>(null) }
    var carvedDraft by remember(config) { mutableStateOf(config?.carved ?: emptySet()) }

    fun reloadHistory() {
        commerce.read(CommerceQuery.ModeConfig, { json ->
            val entries = json.optJSONArray("history")
            history = if (entries == null) emptyList() else (0 until entries.length()).map { i ->
                val entry = entries.getJSONObject(i)
                val at = entry.optString("at")
                "${at.take(10)} · ${modeEventLabel(entry.optString("event"))}"
            }
        }, {})
    }
    LaunchedEffect(config) { reloadHistory() }

    fun run(work: () -> Unit, done: String) {
        commerce.execute(work) { outcome ->
            if (outcome.commandSucceeded) {
                status = done
                commerce.read(CommerceQuery.ModeConfig, { onConfigChanged(parseStoreModeConfig(it)) }, {})
            } else {
                val code = outcome.commandError?.message ?: ""
                status = when {
                    code.contains("MODE_CONFIG_LOCKED") -> "Configuration verrouillée : déverrouillez-la pour changer le mode ou la sélection."
                    code.contains("PERMISSION_DENIED") || code.contains("mode.manage") -> "Réservé au propriétaire."
                    else -> "Le changement n'a pas pu être enregistré."
                }
            }
        }
    }

    if (config == null) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_0c6ae4730801), fontSize = 12.sp, color = c.onSurfaceVariant)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Mode actuel : ${if (config.mode == ModePolicy.DisplayMode.EXPERT) "Expert" else "Standard"}",
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        if (config.mode == ModePolicy.DisplayMode.EXPERT) ExpertBadge()
        if (config.locked) Text(androidx.compose.ui.res.stringResource(R.string.ui_2b340cc7e9be), fontSize = 12.sp, color = c.onSurfaceVariant)
    }
    if (!isOwner) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_6743cd4638bf), fontSize = 12.sp, color = c.onSurfaceVariant)
        return
    }
    val expert = config.mode == ModePolicy.DisplayMode.EXPERT
    TextButton(enabled = !config.locked, onClick = {
        val target = if (expert) ModePolicy.DisplayMode.STANDARD else ModePolicy.DisplayMode.EXPERT
        run({ commerce.repository.setDisplayMode(newId(), target.name,
            if (expert) "Retour au mode Standard" else "Passage en mode Expert") },
            if (expert) "Mode Standard actif." else "Mode Expert actif.")
    }) { Text(if (expert) "Revenir au mode Standard" else "Passer en mode Expert") }
    if (config.locked) Text(androidx.compose.ui.res.stringResource(R.string.ui_fa611def0c58),
        fontSize = 11.sp, lineHeight = 16.sp, color = c.onSurfaceVariant)

    Text(androidx.compose.ui.res.stringResource(R.string.ui_16bf4b5e9526), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    ModePolicy.capabilities.forEach { capability ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = capability.id in carvedDraft, enabled = !config.locked,
                onCheckedChange = { checked ->
                    carvedDraft = if (checked) carvedDraft + capability.id else carvedDraft - capability.id
                })
            Column(Modifier.weight(1f)) {
                Text(capability.label, fontSize = 13.sp)
                Text(capability.note, fontSize = 11.sp, lineHeight = 15.sp, color = c.onSurfaceVariant)
            }
        }
    }
    if (carvedDraft != config.carved) {
        Button(enabled = !config.locked, onClick = {
            run({ commerce.repository.setCarvedCapabilities(newId(), carvedDraft.toList(),
                "Sélection toujours visible mise à jour") }, "Sélection enregistrée.")
        }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_7c085ea12c69)) }
    }
    OutlinedButton(onClick = { confirmLock = !config.locked }) {
        Text(if (config.locked) "Déverrouiller la configuration" else "Verrouiller la configuration")
    }
    if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = c.primary)
    if (history.isNotEmpty()) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_011b0b134b6e), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        history.take(3).forEach { Text(it, fontSize = 11.sp, color = c.onSurfaceVariant) }
    }
    confirmLock?.let { locking ->
        OpalineDialog(onDismissRequest = { confirmLock = null },
            title = { Text(if (locking) "Verrouiller la configuration ?" else "Déverrouiller la configuration ?") },
            text = { Text(if (locking)
                "Le mode et la sélection ne pourront plus changer tant que la configuration est verrouillée. Vous pourrez la déverrouiller ici à tout moment."
                else "Le mode et la sélection redeviennent modifiables par le propriétaire.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLock = null
                    run({ commerce.repository.setModeLock(newId(), locking,
                        if (locking) "Configuration verrouillée" else "Configuration déverrouillée") },
                        if (locking) "Configuration verrouillée." else "Configuration déverrouillée.")
                }) { Text(if (locking) "Verrouiller" else "Déverrouiller") }
            },
            dismissButton = { TextButton(onClick = { confirmLock = null }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0)) } })
    }
}
