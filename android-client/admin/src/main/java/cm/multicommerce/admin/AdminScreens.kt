package cm.multicommerce.admin

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ----------------------------------------------------------------------
// Shared bits
// ----------------------------------------------------------------------

@Composable private fun PasswordField(label: String, value: String, onChange: (String) -> Unit, enabled: Boolean = true) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) },
        visualTransformation = PasswordVisualTransformation(), singleLine = true,
        enabled = enabled, modifier = Modifier.fillMaxWidth())
}

@Composable private fun AppTitle(subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Multi-Commerce", fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
        Text("Administration — $subtitle", fontSize = 14.sp, lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Key-file import: pick the document, then confirm with the operator
 * password (the key is sealed under it). Used at setup, and from the
 * account tab to replace the key.
 */
@Composable private fun KeyImportButton(controller: AdminController, label: String, onDone: () -> Unit = {}) {
    val context = LocalContext.current
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingBytes = try {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (e: Exception) { null }
            if (pendingBytes == null) error = "Le fichier n'a pas pu être lu."
        }
    }
    OutlinedButton(onClick = { error = null; launcher.launch(arrayOf("*/*")) }, enabled = !controller.busy) {
        Icon(painterResource(R.drawable.ic_license), null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
    AdminErrorText(error)
    if (pendingBytes != null) {
        AlertDialog(
            onDismissRequest = { pendingBytes = null; password = "" },
            title = { Text("Importer la clé de signature") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("La clé sera vérifiée (elle doit correspondre à la clé publique du Client), " +
                        "puis conservée chiffrée sous votre mot de passe opérateur.")
                    PasswordField("Mot de passe opérateur", password, { password = it })
                    AdminErrorText(error)
                }
            },
            confirmButton = {
                Button(enabled = password.isNotEmpty() && !controller.busy, onClick = {
                    val bytes = pendingBytes ?: return@Button
                    controller.importKey(bytes, password.toCharArray(),
                        fail = { error = friendlyError(it) },
                        done = { pendingBytes = null; password = ""; error = null; onDone() })
                }) { Text("Importer") }
            },
            dismissButton = { TextButton(onClick = { pendingBytes = null; password = "" }) { Text("Annuler") } })
    }
}

@Composable private fun CopyShareButtons(code: String) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = { clipboard.setText(AnnotatedString(code)) }) { Text("Copier le code") }
        OutlinedButton(onClick = {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, code)
            context.startActivity(Intent.createChooser(send, "Partager le code d'activation"))
        }) { Text("Partager") }
    }
}

@Composable private fun CodeCard(code: String) {
    AdminCard(Modifier.fillMaxWidth()) {
        AdminSectionTitle("Code d'activation")
        SelectionContainer {
            Text(code, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)
        }
        CopyShareButtons(code)
    }
}

// ----------------------------------------------------------------------
// First run: operator account creation
// ----------------------------------------------------------------------

@Composable fun SetupScreen(controller: AdminController) {
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AppTitle("première configuration")
        AdminCard(Modifier.fillMaxWidth()) {
            AdminSectionTitle("Compte opérateur")
            Text("Ce compte unique protège la génération des licences. L'application n'est liée à aucun appareil : " +
                "le mot de passe est la seule clé.")
            OutlinedTextField(value = login, onValueChange = { login = it }, label = { Text("Identifiant") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            PasswordField("Mot de passe (6 caractères minimum)", password, { password = it })
            PasswordField("Confirmer le mot de passe", confirm, { confirm = it })
            AdminErrorText(error)
            Button(enabled = !controller.busy, onClick = {
                error = when {
                    login.trim().length < 3 -> "Choisissez un identifiant d'au moins 3 caractères."
                    password.length < 6 -> "Le mot de passe doit compter au moins 6 caractères."
                    password != confirm -> "Les deux mots de passe ne correspondent pas."
                    else -> null
                }
                if (error == null) controller.createOperator(login.trim(), password.toCharArray(),
                    fail = { error = friendlyError(it) }, done = {})
            }) { Text("Créer le compte opérateur") }
            if (controller.busy) CircularProgressIndicator()
        }
    }
}

// ----------------------------------------------------------------------
// Sign-in
// ----------------------------------------------------------------------

@Composable fun LoginScreen(controller: AdminController) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val login = controller.operator?.login ?: ""
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AppTitle("connexion opérateur")
        AdminCard(Modifier.fillMaxWidth()) {
            AdminSectionTitle("Opérateur : $login")
            PasswordField("Mot de passe", password, { password = it }, enabled = !controller.busy)
            AdminErrorText(error)
            Button(enabled = password.isNotEmpty() && !controller.busy, onClick = {
                controller.login(password.toCharArray(),
                    fail = { error = "Mot de passe incorrect." }, done = { password = "" })
            }) { Text("Se connecter") }
            if (controller.busy) CircularProgressIndicator()
        }
    }
}

// ----------------------------------------------------------------------
// Home: Générer / Historique / Compte
// ----------------------------------------------------------------------

private data class AdminTab(val title: String, val icon: Int)

private val adminTabs = listOf(
    AdminTab("Générer", R.drawable.ic_license),
    AdminTab("Historique", R.drawable.ic_history),
    AdminTab("Compte", R.drawable.ic_settings))

@Composable fun HomeScreen(controller: AdminController) {
    var tab by remember { mutableStateOf(0) }
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    if (wide) {
        Row(Modifier.fillMaxSize()) {
            NavigationRail {
                adminTabs.forEachIndexed { index, item ->
                    NavigationRailItem(selected = tab == index, onClick = { tab = index },
                        icon = { Icon(painterResource(item.icon), item.title) }, label = { Text(item.title) })
                }
            }
            AdminTabContent(controller, tab, Modifier.weight(1f))
        }
    } else {
        Scaffold(bottomBar = {
            NavigationBar {
                adminTabs.forEachIndexed { index, item ->
                    NavigationBarItem(selected = tab == index, onClick = { tab = index },
                        icon = { Icon(painterResource(item.icon), item.title) }, label = { Text(item.title) })
                }
            }
        }) { padding ->
            AdminTabContent(controller, tab, Modifier.padding(padding))
        }
    }
}

@Composable private fun AdminTabContent(controller: AdminController, tab: Int, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        when (tab) {
            0 -> GenerateTab(controller)
            1 -> JournalTab(controller)
            else -> AccountTab(controller)
        }
    }
}

// ----------------------------------------------------------------------
// Générer
// ----------------------------------------------------------------------

@Composable private fun GenerateTab(controller: AdminController) {
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppTitle("génération de licence")
        when {
            !controller.hasKey -> AdminCard(Modifier.fillMaxWidth()) {
                AdminSectionTitle("Clé de signature")
                Text("Aucune licence ne peut être générée tant que la clé de signature du projet n'a pas été importée. " +
                    "Importez le fichier de clé fourni avec l'application.")
                KeyImportButton(controller, "Importer la clé de signature")
            }
            !controller.signingUnlocked -> UnlockSigningCard(controller)
            else -> {
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        GenerateForm(controller, Modifier.weight(1.1f))
                        GenerateSide(controller, Modifier.weight(0.9f))
                    }
                } else {
                    GenerateForm(controller, Modifier.fillMaxWidth())
                    GenerateSide(controller, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable private fun UnlockSigningCard(controller: AdminController) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AdminCard(Modifier.fillMaxWidth()) {
        AdminSectionTitle("Session de signature verrouillée")
        Text("La clé de signature est présente, chiffrée. Saisissez le mot de passe opérateur pour ouvrir la session de signature. " +
            "Elle se referme à la fermeture de l'application, ou manuellement depuis l'onglet Compte.")
        PasswordField("Mot de passe opérateur", password, { password = it }, enabled = !controller.busy)
        AdminErrorText(error)
        Button(enabled = password.isNotEmpty() && !controller.busy, onClick = {
            controller.unlockSigning(password.toCharArray(),
                fail = { error = "Mot de passe incorrect, ou clé illisible." },
                done = { password = ""; error = null })
        }) { Text("Déverrouiller la signature") }
        if (controller.busy) CircularProgressIndicator()
    }
}

@Composable private fun GenerateForm(controller: AdminController, modifier: Modifier = Modifier) {
    var holder by remember { mutableStateOf("") }
    var sectors by remember { mutableStateOf(setOf<Int>()) }
    var preset by remember { mutableStateOf(365L) }
    var customDays by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var issued by remember { mutableStateOf<IssuedLicense?>(null) }
    val days = if (preset == -1L) customDays.toLongOrNull() ?: 0L else preset
    val now = remember(issued) { System.currentTimeMillis() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
    AdminCard(Modifier.fillMaxWidth()) {
        AdminSectionTitle("Nouvelle licence")
        OutlinedTextField(value = holder, onValueChange = { holder = it }, label = { Text("Titulaire (nom libre)") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Métiers déverrouillés", fontWeight = FontWeight.Medium)
        LicenseIssuer.SECTOR_NAMES.forEachIndexed { index, name ->
            Row(Modifier.fillMaxWidth().clickable {
                sectors = if (index in sectors) sectors - index else sectors + index
            }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = index in sectors, onCheckedChange = { checked ->
                    sectors = if (checked) sectors + index else sectors - index
                })
                Text(name)
            }
        }
        Text("Durée", fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = preset == 30L, onClick = { preset = 30L }, label = { Text("Essai 30 jours") })
            FilterChip(selected = preset == 365L, onClick = { preset = 365L }, label = { Text("1 an") })
            FilterChip(selected = preset == -1L, onClick = { preset = -1L }, label = { Text("Personnalisée") })
        }
        if (preset == -1L) {
            OutlinedTextField(value = customDays, onValueChange = { customDays = it.filter { ch -> ch.isDigit() }.take(4) },
                label = { Text("Durée en jours (1 à 3650)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        }
        AdminSectionTitle("Aperçu avant signature")
        Text("Titulaire : ${holder.trim().ifBlank { "—" }}")
        Text("Métiers : ${if (sectors.isEmpty()) "—" else sectors.sorted().joinToString(", ") { LicenseIssuer.SECTOR_NAMES[it] }}")
        Text("Émission : ${formatDate(now)}")
        Text("Expiration : ${if (days in 1..3650) formatDate(now + days * 24L * 3_600_000L) else "—"}")
        AdminErrorText(error)
        Button(enabled = !controller.busy, onClick = {
            error = when {
                holder.trim().length !in 1..120 -> "Indiquez le titulaire (1 à 120 caractères)."
                sectors.isEmpty() -> "Cochez au moins un métier."
                days !in 1..3650 -> "La durée doit être entre 1 et 3650 jours."
                else -> null
            }
            if (error == null) controller.generate(holder, sectors, days,
                fail = { error = friendlyError(it) }, done = { issued = it })
        }) { Text("Signer et générer") }
        if (controller.busy) CircularProgressIndicator()
    }
    issued?.let { result ->
        CodeCard(result.code)
        Text("Licence ${result.id} — conservée dans l'historique.", fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    }
}

@Composable private fun GenerateSide(controller: AdminController, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AdminCard(Modifier.fillMaxWidth()) {
            AdminSectionTitle("Session de signature ouverte")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("La clé est déchiffrée en mémoire, pour cette session seulement.")
            }
            OutlinedButton(onClick = { controller.lockSigning() }) {
                Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Verrouiller la signature")
            }
        }
        val last = controller.state.journal.firstOrNull()
        if (last != null) {
            AdminCard(Modifier.fillMaxWidth()) {
                AdminSectionTitle("Dernière licence émise")
                Text("${last.holder} — ${last.id}", fontWeight = FontWeight.Medium)
                Text("Expire le ${formatDate(last.expiresAtMs)}")
            }
        }
    }
}

// ----------------------------------------------------------------------
// Historique
// ----------------------------------------------------------------------

@Composable private fun JournalTab(controller: AdminController) {
    var expandedId by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppTitle("licences émises")
        if (controller.state.journal.isEmpty()) {
            AdminCard(Modifier.fillMaxWidth()) {
                Text("Aucune licence n'a encore été émise depuis cette application.")
            }
        }
        controller.state.journal.forEach { entry ->
            AdminCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().clickable {
                    expandedId = if (expandedId == entry.id) null else entry.id
                }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(entry.holder, fontWeight = FontWeight.Bold)
                    Text(entry.id, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(entry.sectors.sorted().joinToString(", ") { LicenseIssuer.SECTOR_NAMES[it] })
                    Text("Émise le ${formatDateTime(entry.issuedAtMs)} — expire le ${formatDate(entry.expiresAtMs)}",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (expandedId == entry.id) {
                    val code = remember(entry.id) { runCatching { controller.journalCode(entry) }.getOrNull() }
                    if (code != null) {
                        SelectionContainer {
                            Text(code, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)
                        }
                        CopyShareButtons(code)
                    } else {
                        AdminErrorText("Le code de cette licence est illisible.")
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------
// Compte
// ----------------------------------------------------------------------

@Composable private fun AccountTab(controller: AdminController) {
    val state = controller.state
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppTitle("compte et réglages")
        AdminCard(Modifier.fillMaxWidth()) {
            AdminSectionTitle("Compte opérateur")
            Text("Identifiant : ${state.operator?.login ?: "—"}")
            PasswordField("Mot de passe actuel", oldPassword, { oldPassword = it }, enabled = !controller.busy)
            PasswordField("Nouveau mot de passe (6 caractères minimum)", newPassword, { newPassword = it }, enabled = !controller.busy)
            PasswordField("Confirmer le nouveau mot de passe", confirm, { confirm = it }, enabled = !controller.busy)
            AdminErrorText(error)
            if (notice != null) Text(notice!!, fontSize = 13.sp)
            Button(enabled = !controller.busy, onClick = {
                error = when {
                    newPassword.length < 6 -> "Le nouveau mot de passe doit compter au moins 6 caractères."
                    newPassword != confirm -> "Les deux mots de passe ne correspondent pas."
                    else -> null
                }
                if (error == null) controller.changePassword(oldPassword.toCharArray(), newPassword.toCharArray(),
                    fail = { error = friendlyError(it) },
                    done = {
                        oldPassword = ""; newPassword = ""; confirm = ""
                        notice = "Mot de passe modifié. La clé de signature a été re-scellée sous le nouveau mot de passe."
                    })
            }) { Text("Changer le mot de passe") }
            if (controller.busy) CircularProgressIndicator()
        }
        AdminCard(Modifier.fillMaxWidth()) {
            AdminSectionTitle("Clé de signature")
            Text(if (state.signingKey != null)
                "Importée le ${formatDateTime(state.signingKey!!.importedAtMs)}, chiffrée sous le mot de passe opérateur."
            else "Non importée : aucune licence ne peut être générée.")
            Text(if (controller.signingUnlocked) "Session de signature : ouverte." else "Session de signature : verrouillée.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            KeyImportButton(controller, if (state.signingKey != null) "Remplacer la clé" else "Importer la clé")
            if (controller.signingUnlocked) {
                OutlinedButton(onClick = { controller.lockSigning() }) { Text("Verrouiller la signature") }
            }
        }
        AdminCard(Modifier.fillMaxWidth()) {
            AdminSectionTitle("Apparence")
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                opalineNames.forEachIndexed { index, name ->
                    FilterChip(selected = state.appearance == index,
                        onClick = { controller.saveAppearance(index, state.themeMode) }, label = { Text(name) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("SYSTEM" to "Système", "LIGHT" to "Clair", "DARK" to "Sombre").forEach { (mode, label) ->
                    FilterChip(selected = state.themeMode == mode,
                        onClick = { controller.saveAppearance(state.appearance, mode) }, label = { Text(label) })
                }
            }
        }
        OutlinedButton(onClick = { controller.logout() }, enabled = !controller.busy) {
            Text("Se déconnecter")
        }
    }
}
