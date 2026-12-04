package cm.multicommerce.client

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.Locale
import kotlin.coroutines.resume

/**
 * BKP-001 — panneau « Sauvegarde & restauration » des Paramètres.
 *
 * Orchestration : les copies des bases sont toujours produites par les
 * dépôts eux-mêmes, sur leurs propres files d'exécution (commerce via
 * CommerceViewModel.execute, accès via SecurityViewModel.executeBackup) ;
 * le travail fichier/chiffrement pur part en arrière-plan. Une restauration
 * ne remplace jamais un fichier en direct : elle prépare les bases
 * restaurées (BackupService.stageRestore), crée un point automatique des
 * données actuelles, puis redémarre l'application, qui applique l'échange
 * avant tout accès aux données (MainActivity).
 */
@Composable
fun BackupPanel(security: SecurityViewModel, commerce: CommerceViewModel, session: AccessSession) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val token = session.token
    val isOwner = session.role == "OWNER"
    var points by remember { mutableStateOf<List<BackupService.RestorePoint>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var exportOpen by remember { mutableStateOf(false) }
    var importFile by remember { mutableStateOf<File?>(null) }
    var verified by remember { mutableStateOf<BackupService.VerifiedArchive?>(null) }
    var pointToRestore by remember { mutableStateOf<BackupService.RestorePoint?>(null) }
    var pointToDelete by remember { mutableStateOf<BackupService.RestorePoint?>(null) }

    fun refreshPoints() {
        points = runCatching { BackupService.listPoints(appContext) }.getOrDefault(emptyList())
    }
    LaunchedEffect(Unit) { refreshPoints() }

    fun logCommerce(event: String, reason: String) {
        commerce.execute({ commerce.repository.logBackupEvent(newId(), event, reason) }) {}
    }
    fun logSecurity(action: String, reason: String) {
        security.executeBackup({ security.repository.logBackupEvent(token, action, reason) }) {}
    }

    /** Crée un point (copies des deux bases par les dépôts, métadonnées, liste rafraîchie). */
    fun createPoint(kind: String, label: String, done: (Throwable?) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val result = runCatching {
                val commercePass = BackupService.devicePassphrase(appContext, BackupService.COMMERCE_DB_NAME)
                val accessPass = BackupService.devicePassphrase(appContext, BackupService.ACCESS_DB_NAME)
                try {
                    val (id, dir) = BackupService.newPointDir(appContext)
                    try {
                        val commerceFile = BackupService.pointCommerceFile(dir)
                        val accessFile = BackupService.pointAccessFile(dir)
                        val commerceError = withTimeout(180_000) {
                            commerceExport(commerce, commerceFile, commercePass.toString(Charsets.US_ASCII))
                        }
                        if (commerceError != null) throw commerceError
                        val accessError = securityCall(security) { repo ->
                            repo.exportCopy(token, accessFile, accessPass.toString(Charsets.US_ASCII))
                        }
                        if (accessError != null) throw accessError
                        val commerceVersion = EncryptedStorage.verifyFile(commerceFile, commercePass)
                        val accessVersion = EncryptedStorage.verifyFile(accessFile, accessPass)
                        BackupService.writePointMetadata(
                            appContext, BackupService.RestorePoint(
                                id, Instant.now().toString(), label, kind,
                                commerceFile.length(), accessFile.length(), commerceVersion, accessVersion
                            )
                        )
                    } catch (failure: Throwable) {
                        dir.deleteRecursively()
                        throw failure
                    }
                } finally {
                    commercePass.fill(0)
                    accessPass.fill(0)
                }
            }
            withContext(Dispatchers.Main) {
                refreshPoints()
                done(result.exceptionOrNull())
            }
        }
    }

    /** Chaîne commune des restaurations : journal, point automatique, mise en attente, redémarrage. */
    fun runRestore(label: String, stage: () -> Unit) {
        busy = true
        error = ""
        status = ""
        commerce.execute({ commerce.repository.logBackupEvent(newId(), "BACKUP_RESTORE_REQUESTED", "Restauration demandée : $label") }) {
            logSecurity("BACKUP_RESTORE_REQUESTED", "Restauration demandée : $label")
            createPoint(BackupService.RestorePoint.KIND_AUTO, "Avant restauration — $label") { pointError ->
                if (pointError != null) {
                    busy = false
                    error = "Le point de sécurité n'a pas pu être créé : restauration annulée. Vos données actuelles sont intactes."
                    logCommerce("BACKUP_RESTORE_ABORTED", "Point de sécurité impossible avant : $label")
                } else {
                    scope.launch(Dispatchers.IO) {
                        val staged = runCatching { stage() }
                        withContext(Dispatchers.Main) {
                            staged.fold(
                                onSuccess = {
                                    status = "Restauration prête. L'application redémarre…"
                                    restartApplication(context)
                                },
                                onFailure = { failure ->
                                    busy = false
                                    error = backupError(failure)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    fun exportArchive(password: CharArray) {
        busy = true
        error = ""
        status = ""
        scope.launch(Dispatchers.IO) {
            var workDir: File? = null
            try {
                val company = arrayOfNulls<String>(1)
                val labelError = securityCall(security) { repo -> company[0] = repo.companyLabel(token) }
                if (labelError != null) throw labelError
                val salt = BackupCrypto.randomSalt()
                val key = BackupCrypto.deriveKey(password, salt, BackupCrypto.KDF_ITERATIONS)
                val passphrase = BackupCrypto.passphrase(key)
                key.fill(0)
                val passBytes = passphrase.toByteArray(Charsets.US_ASCII)
                try {
                    workDir = File(appContext.cacheDir, "backup-export-${newId()}").apply { mkdirs() }
                    val commerceFile = File(workDir, BackupManifest.COMMERCE_ENTRY)
                    val accessFile = File(workDir, BackupManifest.ACCESS_ENTRY)
                    val commerceError = withTimeout(180_000) { commerceExport(commerce, commerceFile, passphrase) }
                    if (commerceError != null) throw commerceError
                    val accessError = securityCall(security) { repo -> repo.exportCopy(token, accessFile, passphrase) }
                    if (accessError != null) throw accessError
                    val commerceVersion = EncryptedStorage.verifyFile(commerceFile, passBytes)
                    val accessVersion = EncryptedStorage.verifyFile(accessFile, passBytes)
                    val manifest = BackupManifest(
                        createdAt = Instant.now().toString(),
                        appVersionName = appVersionName(appContext),
                        appVersionCode = appVersionCode(appContext),
                        company = company[0] ?: "",
                        shop = session.store.name,
                        kdfSaltBase64 = Base64.getEncoder().encodeToString(salt),
                        kdfIterations = BackupCrypto.KDF_ITERATIONS,
                        databases = listOf(
                            BackupDatabaseEntry(
                                BackupManifest.COMMERCE_ID, BackupManifest.COMMERCE_ENTRY, commerceVersion,
                                commerceFile.length(), BackupCrypto.sha256Hex(commerceFile)
                            ),
                            BackupDatabaseEntry(
                                BackupManifest.ACCESS_ID, BackupManifest.ACCESS_ENTRY, accessVersion,
                                accessFile.length(), BackupCrypto.sha256Hex(accessFile)
                            )
                        )
                    )
                    val exportsDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
                    val archiveFile = File(exportsDir, "Sauvegarde-MultiCommerce-${LocalDate.now()}.zip")
                    BackupContainer.write(
                        archiveFile, manifest,
                        mapOf(BackupManifest.COMMERCE_ENTRY to commerceFile, BackupManifest.ACCESS_ENTRY to accessFile)
                    )
                    logCommerce("BACKUP_ARCHIVE_EXPORTED", "Archive portable chiffrée exportée")
                    logSecurity("BACKUP_ARCHIVE_EXPORTED", "Archive portable chiffrée exportée")
                    withContext(Dispatchers.Main) {
                        busy = false
                        status = "Archive créée. Choisissez où l'envoyer ou l'enregistrer."
                        ExportFiles.share(context, archiveFile, "application/zip", "Sauvegarde Multi-Commerce")
                    }
                } finally {
                    passBytes.fill(0)
                }
            } catch (failure: Throwable) {
                withContext(Dispatchers.Main) {
                    busy = false
                    error = backupError(failure)
                }
            } finally {
                password.fill('\u0000')
                workDir?.deleteRecursively()
            }
        }
    }

    fun verifyImport(password: CharArray) {
        val file = importFile ?: return
        busy = true
        error = ""
        status = ""
        scope.launch(Dispatchers.IO) {
            val result = runCatching { BackupService.verifyArchive(appContext, file, password) }
            password.fill('\u0000')
            withContext(Dispatchers.Main) {
                busy = false
                importFile = null
                result.fold(
                    onSuccess = { verified = it },
                    onFailure = { failure ->
                        error = backupError(failure)
                        logCommerce("BACKUP_RESTORE_REFUSED", "Archive refusée : ${failure.message}")
                        logSecurity("BACKUP_RESTORE_REFUSED", "Archive refusée : ${failure.message}")
                    }
                )
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch(Dispatchers.IO) {
                val copy = runCatching {
                    val target = File(appContext.cacheDir, "backup-import-${newId()}.zip")
                    val input = appContext.contentResolver.openInputStream(uri)
                        ?: throw BackupException("BACKUP_IMPORT_UNREADABLE")
                    input.use { stream -> target.outputStream().use { stream.copyTo(it) } }
                    target
                }
                withContext(Dispatchers.Main) {
                    busy = false
                    copy.fold(onSuccess = { importFile = it }, onFailure = { error = backupError(it) })
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isOwner) {
            Text(
                "La sauvegarde et la restauration sont réservées au propriétaire de l'entreprise.",
                fontSize = 12.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            OpalineError(error)
            if (status.isNotBlank())
                Text(status, fontSize = 12.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.primary)
            Button(
                enabled = !busy,
                onClick = {
                    busy = true
                    error = ""
                    status = ""
                    val label = "Point du ${backupDateText(Instant.now().toString())}"
                    createPoint(BackupService.RestorePoint.KIND_MANUAL, label) { failure ->
                        busy = false
                        if (failure != null) error = backupError(failure)
                        else {
                            status = "Point de restauration créé."
                            logCommerce("BACKUP_POINT_CREATED", label)
                            logSecurity("BACKUP_POINT_CREATED", label)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(androidx.compose.ui.res.stringResource(R.string.ui_52d1d68ec167)) }
            OutlinedButton(enabled = !busy, onClick = { exportOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_0fc6230af667))
            }
            // MOD-001: restoring replaces the current data — an Expert
            // capability. Creating points and exporting an archive stay in
            // the Standard daily view (they protect, they never replace).
            val restoreExpert = ModePolicy.isExpertVisible(ModePolicy.BACKUP_RESTORE, LocalOpalineModeConfig.current)
            if (restoreExpert) OutlinedButton(enabled = !busy, onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_63acd67afdab))
            }
            if (points.isNotEmpty()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_c461dbe41569), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                points.forEach { point ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(point.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(
                            "${backupDateText(point.at)} · ${backupSizeText(point.totalBytes)}" +
                                if (point.kind == BackupService.RestorePoint.KIND_AUTO) " · créé automatiquement" else "",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (restoreExpert) TextButton(enabled = !busy, onClick = { pointToRestore = point }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_dc8219c4ff0f)) }
                            TextButton(enabled = !busy, onClick = { pointToDelete = point }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_5e5d0216ce0b)) }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (exportOpen) BackupPasswordDialog(
        title = "Mot de passe de l'archive",
        intro = "Ce mot de passe protège l'archive. Sans lui, l'archive est illisible — il n'existe aucun moyen de le retrouver.",
        confirm = true,
        onDismiss = { exportOpen = false },
        onValidate = { password ->
            exportOpen = false
            exportArchive(password)
        }
    )
    importFile?.let {
        BackupPasswordDialog(
            title = "Mot de passe de l'archive",
            intro = "Saisissez le mot de passe choisi lors de l'export de cette archive. Elle sera vérifiée entièrement avant quoi que ce soit.",
            confirm = false,
            onDismiss = { importFile = null },
            onValidate = { password -> verifyImport(password) }
        )
    }
    verified?.let { archive ->
        OpalineDialog(
            onDismissRequest = { archive.discard(); verified = null },
            icon = R.drawable.ic_backup,
            title = { Text(androidx.compose.ui.res.stringResource(R.string.ui_a8d73f542e04)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Entreprise : ${archive.company}", fontSize = 13.sp)
                    Text("Boutique : ${archive.shop}", fontSize = 13.sp)
                    Text("Sauvegarde du ${backupDateText(archive.manifest.createdAt)}", fontSize = 13.sp)
                    Text(
                        "Vos données actuelles seront remplacées par cette sauvegarde. Un point de restauration de vos données actuelles sera créé automatiquement avant, et l'application redémarrera. Vous vous reconnecterez avec les identifiants de la sauvegarde.",
                        fontSize = 12.sp, lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    verified = null
                    runRestore("Archive du ${backupDateText(archive.manifest.createdAt)} · ${archive.company}") {
                        BackupService.stageRestore(
                            appContext,
                            archive.commerceFile, archive.archivePassphrase.copyOf(),
                            archive.accessFile, archive.archivePassphrase.copyOf(),
                            "ARCHIVE", "Archive du ${backupDateText(archive.manifest.createdAt)} · ${archive.company}"
                        )
                        archive.discard()
                    }
                }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_dc8219c4ff0f)) }
            },
            dismissButton = {
                TextButton(onClick = { archive.discard(); verified = null }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0)) }
            }
        )
    }
    pointToRestore?.let { point ->
        OpalineDialog(
            onDismissRequest = { pointToRestore = null },
            icon = R.drawable.ic_backup,
            title = { Text(androidx.compose.ui.res.stringResource(R.string.ui_30c00b192ce9)) },
            text = {
                Text(
                    "« ${point.label} » (${backupDateText(point.at)}). Vos données actuelles seront remplacées ; un point de restauration automatique de vos données actuelles sera créé avant, et l'application redémarrera.",
                    fontSize = 12.sp, lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(onClick = {
                    pointToRestore = null
                    val dir = BackupService.pointDir(appContext, point.id)
                    runRestore(point.label) {
                        BackupService.stageRestore(
                            appContext,
                            BackupService.pointCommerceFile(dir),
                            BackupService.devicePassphrase(appContext, BackupService.COMMERCE_DB_NAME),
                            BackupService.pointAccessFile(dir),
                            BackupService.devicePassphrase(appContext, BackupService.ACCESS_DB_NAME),
                            "POINT", point.label
                        )
                    }
                }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_dc8219c4ff0f)) }
            },
            dismissButton = { TextButton(onClick = { pointToRestore = null }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0)) } }
        )
    }
    pointToDelete?.let { point ->
        OpalineDialog(
            onDismissRequest = { pointToDelete = null },
            icon = R.drawable.ic_backup,
            title = { Text(androidx.compose.ui.res.stringResource(R.string.ui_c8a135378024)) },
            text = { Text("« ${point.label} » (${backupDateText(point.at)}) sera définitivement supprimé de cet appareil.", fontSize = 12.sp, lineHeight = 18.sp) },
            confirmButton = {
                Button(onClick = {
                    pointToDelete = null
                    BackupService.deletePoint(appContext, point.id)
                    refreshPoints()
                    status = "Point supprimé."
                }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_5e5d0216ce0b)) }
            },
            dismissButton = { TextButton(onClick = { pointToDelete = null }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0)) } }
        )
    }
}

/** Pont suspendu vers CommerceViewModel.execute (borné : une session qui meurt ne doit pas bloquer l'écran). */
private suspend fun commerceExport(commerce: CommerceViewModel, target: File, passphrase: String): Throwable? =
    suspendCancellableCoroutine { continuation ->
        commerce.execute({ commerce.repository.exportCopy(target, passphrase) }) { outcome ->
            if (continuation.isActive) continuation.resume(if (outcome.commandSucceeded) null else outcome.commandError)
        }
    }

/** Pont suspendu vers SecurityViewModel.executeBackup. */
private suspend fun securityCall(security: SecurityViewModel, work: (SecurityRepository) -> Unit): Throwable? =
    suspendCancellableCoroutine { continuation ->
        security.executeBackup({ work(security.repository) }) { error ->
            if (continuation.isActive) continuation.resume(error)
        }
    }

private fun restartApplication(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
    if (intent != null) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
    }
    android.os.Process.killProcess(android.os.Process.myPid())
}

private fun appVersionName(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" }.getOrDefault("")

private fun appVersionCode(context: Context): Int = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    // longVersionCode is API 28+. The Int kept here holds only its low
    // 32 bits, which are exactly the legacy versionCode (this app never
    // sets a major version code), so the pre-28 fallback returns the
    // very same value.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode.toInt()
    else @Suppress("DEPRECATION") info.versionCode
}.getOrDefault(0)

fun backupDateText(iso: String): String = runCatching {
    DateTimeFormatter.ofPattern("d MMMM yyyy à HH:mm", Locale.FRANCE)
        .format(Instant.parse(iso).atZone(ZoneId.systemDefault()))
}.getOrDefault(iso)

fun backupSizeText(bytes: Long): String = when {
    bytes >= 1_000_000 -> String.format(Locale.FRANCE, "%.1f Mo", bytes / 1_000_000.0)
    bytes >= 1_000 -> String.format(Locale.FRANCE, "%.0f Ko", bytes / 1_000.0)
    else -> "$bytes o"
}

/** Messages commerçants des refus et échecs de sauvegarde/restauration. */
fun backupError(error: Throwable?): String = when {
    error == null -> "Opération non terminée."
    error.message?.contains("BACKUP_PASSWORD_OR_ARCHIVE_INVALID") == true ->
        "Mot de passe incorrect, ou archive abîmée. Rien n'a été restauré ; vos données actuelles sont intactes."
    error.message?.contains("BACKUP_INTEGRITY_FAILED") == true ->
        "Cette archive est abîmée : son contrôle d'intégrité a échoué. Restauration refusée ; vos données actuelles sont intactes."
    error.message?.contains("BACKUP_VERSION_TOO_RECENT") == true ->
        "Cette archive vient d'une version plus récente de l'application. Mettez l'application à jour, puis réessayez."
    error.message?.contains("BACKUP_FORMAT_INVALID") == true || error.message?.contains("BACKUP_MANIFEST_INVALID") == true ->
        "Ce fichier n'est pas une archive de sauvegarde Multi-Commerce valide."
    error.message?.contains("BACKUP_IMPORT_UNREADABLE") == true ->
        "Ce fichier n'a pas pu être lu. Choisissez-le à nouveau."
    error.message?.contains("BACKUP_DEVICE_KEY_MISSING") == true ->
        "La clé de sauvegarde de cet appareil est introuvable : opération impossible sur cet appareil."
    error.message?.contains("OWNER_REQUIRED") == true || error.message?.contains("PERMISSION_DENIED") == true ->
        "Cette opération est réservée au propriétaire."
    error.message?.contains("SESSION_") == true -> "Session verrouillée. Reconnectez-vous, puis réessayez."
    else -> "Opération non terminée. Vos données validées sont conservées. Détail : ${error.message?.take(140) ?: "erreur locale"}"
}

@Composable
private fun BackupPasswordDialog(
    title: String,
    intro: String,
    confirm: Boolean,
    onDismiss: () -> Unit,
    onValidate: (CharArray) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf("") }
    OpalineDialog(
        onDismissRequest = onDismiss,
        icon = R.drawable.ic_backup,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(intro, fontSize = 12.sp, lineHeight = 18.sp)
                BackupPasswordField(password, { password = it; problem = "" }, "Mot de passe de l'archive")
                if (confirm) BackupPasswordField(confirmation, { confirmation = it; problem = "" }, "Confirmez le mot de passe")
                OpalineError(problem)
            }
        },
        confirmButton = {
            Button(onClick = {
                problem = when {
                    confirm && password.length < 6 -> "Choisissez un mot de passe d'au moins 6 caractères."
                    !confirm && password.isBlank() -> "Saisissez le mot de passe de l'archive."
                    confirm && password != confirmation -> "Les deux mots de passe ne correspondent pas."
                    else -> ""
                }
                if (problem.isEmpty()) onValidate(password.toCharArray())
            }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_626ba7a89fc2)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0)) } }
    )
}

@Composable
private fun BackupPasswordField(value: String, onChange: (String) -> Unit, label: String) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(128)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.primary, unfocusedBorderColor = colors.outline,
            focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.28f)
        )
    )
}
