package cm.multicommerce.client

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** Résultat d'application d'un import, écrit par le fil d'exécution puis lu à la fin. */
class ImportOutcome {
    @Volatile var created = 0
    @Volatile var updated = 0
    @Volatile var refused = 0
}

fun existingProducts(view: JSONObject): List<ExistingProduct> = view.catalogRows("families").map {
    ExistingProduct(it.getString("id"), it.getString("name"), it.getString("base_unit"),
        it.optLong("default_price"), it.catalogText("category").ifBlank { null }, it.optInt("archived") == 1)
}

fun existingSuppliers(view: JSONObject): List<ExistingSupplier> = view.catalogRows("suppliers").map {
    ExistingSupplier(it.getString("id"), it.getString("name"), it.catalogText("phone").ifBlank { null },
        it.catalogText("address").ifBlank { null }, it.catalogText("notes").ifBlank { null }, it.optInt("archived") == 1)
}

fun existingCategories(view: JSONObject): List<ExistingCategory> = view.catalogRows("categories").map {
    ExistingCategory(it.getString("id"), it.getString("name"), it.catalogText("parent").ifBlank { null }, it.optInt("archived") == 1)
}

/**
 * Application d'un plan confirmé (EXP-001) : chaque ligne passe par la
 * commande du dépôt correspondante — mêmes validations, mêmes droits,
 * même journalisation que les écrans. Aucun événement validé n'est touché.
 */
fun applyImport(repository: LocalCommerce, plan: ImportPlan, view: JSONObject, source: String, outcome: ImportOutcome) {
    val categoriesByKey = existingCategories(view).filter { !it.archived }
        .associate { exchangeKey(it.name) to it.id }.toMutableMap()
    val familiesById = view.catalogRows("families").associateBy { it.getString("id") }
    var created = 0; var updated = 0; var refused = plan.errors
    plan.applicable.forEach { line ->
        val ok = runCatching {
            when (plan.kind) {
                ImportKind.PRODUCTS -> {
                    val categoryId = line.categoryName?.let { categoriesByKey[exchangeKey(it)] }
                    if (line.action == ImportAction.CREATE) {
                        repository.createFamily(newId(), newId(), newId(), line.name, line.unit!!, line.price ?: 0L,
                            categoryId, null, null, null)
                    } else {
                        val family = familiesById.getValue(line.existingId!!)
                        repository.editFamily(newId(), line.existingId!!, line.name, line.price ?: family.getLong("default_price"),
                            categoryId ?: family.catalogText("category").ifBlank { null },
                            family.catalogText("brand").ifBlank { null }, family.catalogText("model").ifBlank { null },
                            "Import de référentiel", family.catalogText("segment").ifBlank { null })
                    }
                }
                ImportKind.SUPPLIERS ->
                    repository.saveSupplier(newId(), line.existingId ?: newId(), line.name, line.phone, line.address, line.note,
                        "Import de référentiel")
                ImportKind.CATEGORIES -> {
                    val parentId = line.parentName?.let { categoriesByKey[exchangeKey(it)] }
                    if (line.action == ImportAction.CREATE) {
                        val id = newId()
                        repository.saveCategory(newId(), id, line.name, parentId, "Import de référentiel")
                        categoriesByKey[exchangeKey(line.name)] = id
                    } else repository.saveCategory(newId(), line.existingId!!, line.name, parentId, "Import de référentiel")
                }
            }
        }.isSuccess
        if (ok) { if (line.action == ImportAction.CREATE) created++ else updated++ } else refused++
    }
    outcome.created = created; outcome.updated = updated; outcome.refused = refused
    repository.recordImport(newId(), plan.kind.name, source, created, updated, refused)
}

/** Export aller-retour du catalogue actuel, au format d'import (EXP-001/002). */
fun catalogExportRows(view: JSONObject): List<ReferenceImport.CatalogRow> {
    val categoryNames = existingCategories(view).associate { it.id to it.name }
    return view.catalogRows("families").filter { it.optInt("archived") == 0 }.map {
        ReferenceImport.CatalogRow(it.getString("name"),
            it.catalogText("category").let { id -> categoryNames[id] ?: "" },
            it.getString("base_unit"), it.optLong("default_price"))
    }
}

/**
 * Hôte des échanges du catalogue : choix de la nature du fichier, sélection,
 * APERÇU obligatoire, puis confirmation explicite (EXP-001). Tant que
 * l'aperçu n'est pas confirmé, rien n'est écrit.
 */
@Composable fun CatalogExchangeHost(commerce: CommerceViewModel, onImported: () -> Unit) {
    val ui = commerce.workspace.catalog
    val repository = commerce.repository
    val busy = commerce.state.busy
    val context = LocalContext.current
    val canWrite = "catalog.write" in repository.actor.permissions
    val canBuy = "buy.write" in repository.actor.permissions
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val kind = ui.importKind
        if (uri != null && kind != null) {
            commerce.read(CommerceQuery.Catalog, { view ->
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (text == null) ui.message = "Fichier illisible : réessayez avec un autre fichier."
                else runCatching {
                    val plan = ReferenceImport.plan(kind, CsvCodec.parse(text),
                        existingProducts(view), existingSuppliers(view), existingCategories(view),
                        (CatalogPresets.units + view.catalogRows("customUnits").map {it.getString("code") to it.getString("label")} + ui.extraUnits).distinctBy {it.first})
                    ui.importView = view
                    ui.importFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "import.csv"
                    ui.importPlan = plan
                }.onFailure {
                    ui.message = if (it.message == "IMPORT_FILE_TOO_LARGE")
                        "Fichier trop grand : 1 Mo et 5 000 lignes au maximum."
                    else "Fichier illisible : vérifiez qu'il s'agit bien d'un fichier CSV."
                }
            }, { ui.message = catalogError(it) })
        }
        ui.importKind = null
    }
    if (ui.chooseImportKind) {
        OpalineDialog(onDismissRequest = { ui.chooseImportKind = false }, title = { Text(androidx.compose.ui.res.stringResource(R.string.ui_3bf502e3d281)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_b4bfebe52389), fontSize = 13.sp)
                    if (canWrite) OutlinedButton(enabled = !busy, onClick = {
                        ui.chooseImportKind = false; ui.importKind = ImportKind.PRODUCTS; picker.launch(arrayOf("text/*", "application/csv"))
                    }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(R.string.ui_40d6f0c02bae)) }
                    if (canBuy) OutlinedButton(enabled = !busy, onClick = {
                        ui.chooseImportKind = false; ui.importKind = ImportKind.SUPPLIERS; picker.launch(arrayOf("text/*", "application/csv"))
                    }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(R.string.ui_257f06610d77)) }
                    if (canWrite) OutlinedButton(enabled = !busy, onClick = {
                        ui.chooseImportKind = false; ui.importKind = ImportKind.CATEGORIES; picker.launch(arrayOf("text/*", "application/csv"))
                    }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(R.string.ui_ac6609f39cb9)) }
                }
            },
            confirmButton = { TextButton(onClick = { ui.chooseImportKind = false }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0)) } })
    }
    ui.importPlan?.let { plan ->
        OpalineDialog(onDismissRequest = { if (!busy) { ui.importPlan = null; ui.importView = null } },
            title = { Text("Aperçu de l'import — ${plan.kind.title}") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${plan.lines.size} lignes lues dans ${ui.importFileName}", fontWeight = FontWeight.SemiBold)
                    Text("Créations : ${plan.creates} · Mises à jour : ${plan.updates} · À corriger : ${plan.errors}")
                    plan.lines.filter { it.action == ImportAction.ERROR }.take(30).forEach {
                        Text("Ligne ${it.number} — ${it.message}", fontSize = 12.sp)
                    }
                    if (plan.errors > 30) Text("… et ${plan.errors - 30} autres lignes à corriger.", fontSize = 12.sp)
                    plan.applicable.take(30).forEach {
                        Text("Ligne ${it.number} — ${if (it.action == ImportAction.CREATE) "Créer" else "Mettre à jour"} : ${it.name}", fontSize = 12.sp)
                    }
                    if (plan.applicable.size > 30) Text("… et ${plan.applicable.size - 30} autres lignes prêtes.", fontSize = 12.sp)
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_c980e921d74b), fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(enabled = !busy && plan.applicable.isNotEmpty(), onClick = {
                    val view = ui.importView ?: return@Button
                    val outcome = ImportOutcome(); ui.importOutcome = outcome
                    commerce.execute({ applyImport(repository, plan, view, ui.importFileName, outcome) }) { result ->
                        ui.importPlan = null; ui.importView = null
                        ui.message = if (result.commandSucceeded)
                            "Import terminé : ${outcome.created} créés, ${outcome.updated} mis à jour, ${outcome.refused} refusés. Le détail est dans le journal."
                        else catalogError(result.commandError ?: IllegalStateException("IMPORT_FAILED"))
                        if (result.commandSucceeded) onImported()
                    }
                }) { Text("Importer ${plan.applicable.size} lignes") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { ui.importPlan = null; ui.importView = null }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0)) } })
    }
}
