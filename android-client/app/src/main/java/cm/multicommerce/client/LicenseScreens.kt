package cm.multicommerce.client

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun licenseDate(epochMs: Long): String =
    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE)
        .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

private fun licenseError(error: Throwable?): String = when {
    error == null -> ""
    error.message == "LICENSE_FORMAT_INVALID" -> "Ce code n’est pas reconnu comme un code de licence. Copiez le code complet, sans le modifier."
    error.message == "LICENSE_SIGNATURE_INVALID" -> "Ce code n’est pas authentique : sa signature ne correspond pas. Vérifiez le code reçu ou contactez l’émetteur de la licence."
    error.message == "LICENSE_ALREADY_ACTIVE" -> "Cette licence est déjà activée sur cet espace."
    error.message == "LICENSE_ALREADY_EXPIRED" -> "Cette licence est déjà expirée : demandez un code de renouvellement à l’Administrateur."
    error.message == "LOGIN_INVALID" -> "Mot de passe propriétaire incorrect."
    error.message?.startsWith("SESSION_") == true -> "Session verrouillée. Reconnectez-vous."
    else -> "L’activation n’a pas pu être terminée. Vérifiez le code et réessayez."
}

/**
 * LIC-001/002/003 settings panel (Réglages, section « Licence &
 * Administrateur »): the state of the 30-day trial and of every activated
 * licence, and — for the owner only — activation by pasted code or by
 * imported text file. Verification is entirely local: the Client checks
 * the Administrateur's ECDSA signature with its embedded public key; the
 * signing key itself is never in this application.
 */
@Composable
fun LicenseSettingsPanel(security: SecurityViewModel, session: AccessSession,
    onCoverageChanged: (Set<Int>) -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val isOwner = session.role == "OWNER"
    var state by remember { mutableStateOf<LicenseState?>(null) }
    var loadError by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var ownerPassword by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    fun reload() {
        security.loadLicenseState { loaded, failure ->
            if (loaded != null) { state = loaded; loadError = ""; onCoverageChanged(loaded.coveredSectors) }
            else if (failure != null) loadError = "L’état des licences n’a pas pu être lu."
        }
    }
    LaunchedEffect(session.token) { reload() }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (text.isNullOrBlank()) error = "Ce fichier ne contient pas de code de licence lisible."
        else { code = text.trim(); error = ""; status = "Code chargé depuis le fichier. Confirmez avec votre mot de passe." }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val current = state
        if (current == null) {
            Text(if (loadError.isBlank()) "Lecture de l’état des licences…" else loadError,
                fontSize = 12.sp, color = c.onSurfaceVariant)
        } else {
            if (current.trialActive) {
                Text("Essai en cours : plus que ${current.trialDaysRemaining} jour(s), jusqu’au ${licenseDate(current.trialExpiresAtMs ?: 0)}.",
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(androidx.compose.ui.res.stringResource(R.string.ui_7064563d2262), fontSize = 12.sp, color = c.onSurfaceVariant)
            } else if (current.trialStartedAtMs != null) {
                Text("Essai terminé le ${licenseDate(current.trialExpiresAtMs ?: 0)}.", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            if (current.licenses.isEmpty()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_9f17b96eca20), fontSize = 12.sp, color = c.onSurfaceVariant)
            } else {
                current.licenses.forEach { licence ->
                    val active = licence.activeAt(System.currentTimeMillis())
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(licence.holder, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(licence.sectors.sorted().joinToString(", ") { sectorNames[it.coerceIn(0, 4)] },
                            fontSize = 12.sp, color = c.onSurfaceVariant)
                        Text(
                            if (active) "Valable jusqu’au ${licenseDate(licence.expiresAtMs)}."
                            else "Expirée le ${licenseDate(licence.expiresAtMs)}.",
                            fontSize = 12.sp, color = if (active) c.onSurfaceVariant else c.error)
                    }
                }
            }
            Text(
                if (current.currentSectorCovered) "Le métier de cet établissement est couvert : les opérations sont ouvertes."
                else "Le métier de cet établissement n’est plus couvert : consultation, exports et sauvegarde restent possibles ; les opérations reprendront dès le renouvellement.",
                fontSize = 12.sp, lineHeight = 18.sp, color = c.onSurfaceVariant)
        }
        if (isOwner) {
            OutlinedTextField(
                value = code, onValueChange = { code = it.take(16384) },
                label = { Text(androidx.compose.ui.res.stringResource(R.string.ui_bb48b4d9d841)) }, minLines = 2, maxLines = 4,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = ownerPassword, onValueChange = { ownerPassword = it.take(128) },
                label = { Text(androidx.compose.ui.res.stringResource(R.string.ui_07f2f42494bf)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && code.isNotBlank() && ownerPassword.isNotBlank(), onClick = {
                    busy = true; status = ""; error = ""
                    security.activateLicense(code, ownerPassword.toCharArray()) { activated, failure ->
                        busy = false; ownerPassword = ""
                        if (activated != null) {
                            state = activated; code = ""
                            onCoverageChanged(activated.coveredSectors)
                            status = "Licence activée. Les métiers couverts sont ouverts."
                        } else error = licenseError(failure)
                    }
                }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_a5a848f6e6f0)) }
                OutlinedButton(enabled = !busy, onClick = { fileLauncher.launch(arrayOf("text/plain", "*/*")) }) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_8664f2edded3))
                }
            }
        } else {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_5062a3e8ccb7), fontSize = 12.sp, color = c.onSurfaceVariant)
        }
        if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = c.primary)
        if (error.isNotBlank()) Text(error, fontSize = 12.sp, color = c.error)
    }
}
