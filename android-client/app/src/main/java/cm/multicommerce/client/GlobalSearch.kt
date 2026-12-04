package cm.multicommerce.client

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject

/**
 * Global search opened from the shell header (magnifier).
 * Owner's two-level rule: a result the profile may not consult still APPEARS,
 * marked "Accès restreint" and not openable, with its minimal label only
 * (name / invoice number — the repository never returns amounts or details).
 * A consultable result opens the matching destination.
 */
@Composable fun GlobalSearchDialog(commerce: CommerceViewModel, rights: Set<String>,
    onOpen: (kind: String,id: String,label: String)->Unit, onDismiss: ()->Unit) {
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<JSONObject?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        val q=query.trim()
        if(q.length<2) { result=null; failed=false; return@LaunchedEffect }
        delay(300)
        if(commerce.state.busy) return@LaunchedEffect
        commerce.read(CommerceQuery.GlobalSearch(q),
            { value -> if(query.trim()==q) { result=value; failed=false } },
            { if(query.trim()==q) failed=true })
    }
    // Consultation rights mirror the destination pages (AccessPolicy.pageAllowed).
    val consultable=mapOf(
        "product" to AccessPolicy.pageAllowed(8,rights),
        "customer" to AccessPolicy.pageAllowed(6,rights),
        "supplier" to AccessPolicy.pageAllowed(17,rights),
        "invoice" to AccessPolicy.pageAllowed(4,rights))
    val groups=listOf(
        Triple("product","Produits",R.drawable.ic_tag),
        Triple("customer","Clients",R.drawable.ic_clients),
        Triple("supplier","Fournisseurs",R.drawable.ic_supplier),
        Triple("invoice","Factures",R.drawable.ic_invoice))
    OpalineDialog(onDismissRequest=onDismiss,icon=R.drawable.ic_search,
        title={Text(androidx.compose.ui.res.stringResource(R.string.ui_3b4c2bcb8c87))},
        text={
            Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(10.dp)) {
                OpalineField(query,{query=it.take(200)},"Produit, client, fournisseur, n° de facture")
                val current=result
                when {
                    query.trim().length<2 -> Text(androidx.compose.ui.res.stringResource(R.string.ui_31d6343a8b5b),
                        style=MaterialTheme.typography.bodySmall)
                    failed -> OpalineError("Recherche interrompue. Vérifiez la saisie puis réessayez.")
                    current==null -> Text(androidx.compose.ui.res.stringResource(R.string.ui_bc73d93550aa),style=MaterialTheme.typography.bodySmall)
                    else -> {
                        var any=false
                        groups.forEach { (kind,title,icon) ->
                            val hits=current.catalogRows(kind+"s")
                            if(hits.isNotEmpty()) {
                                any=true
                                Text(title,fontSize=13.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                                hits.forEach { hit ->
                                    val open=consultable[kind] == true
                                    Row(Modifier.fillMaxWidth()
                                        .clickable(enabled=open) { onOpen(kind,hit.getString("id"),hit.getString("label")) }
                                        .padding(vertical=6.dp,horizontal=4.dp),
                                        verticalAlignment=Alignment.CenterVertically,
                                        horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                        Image(painterResource(icon),null,Modifier.size(22.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(hit.getString("label"),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                                            Text(if(open) hit.optString("detail").ifBlank { "Consulter →" }
                                                else "Accès restreint · votre profil ne permet pas la consultation",
                                                fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                        if(!any) Text("Aucun résultat pour « ${query.trim()} » dans ce magasin.",style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton={TextButton(onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}})
}
