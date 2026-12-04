package cm.multicommerce.client

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Volet « Employés Bento & Salaires » — APPROCHE 2 « Badges & Tiroirs »
 * du fichier employees-bento-tiroirs-reference.html, et rien d'autre.
 *
 * Répertoire : carrousel horizontal de cartes-badges (photo/initiales,
 * fonction, salaire, date d'embauche, point de validité des pièces) +
 * accès rapide par nom + recherche + compteurs (effectif, masse
 * salariale, alertes pièces). Fiche employé : en-tête identité compact +
 * grille Bento 2×2 de tuiles cliquables qui ouvrent des TIROIRS de détail
 * (ModalBottomSheet). Formulaire : 3 onglets compacts (Profil & Salaire /
 * Contact & Urgence / Pièces), comme dans l'approche 2.
 *
 * Éléments du modèle NON repris, et pourquoi :
 * - Les emojis d'icônes (💰📍🪪🆘…) : la charte de l'app est zéro emoji ;
 *   des libellés texte et des pastilles de couleur les remplacent.
 * - Le thème sombre « tél » du modèle (fonds #071014, accents teal) : les
 *   écrans suivent la charte Opaline actuelle de l'app (Material3).
 * - La capture de la photo DANS le formulaire : l'éditeur de portrait
 *   existant (import + caméra + cadrage) est conservé tel quel et reste
 *   joignable depuis la fiche (bouton « Portrait ») ; le formulaire
 *   affiche le portrait actuel en lecture seule.
 * - Les données de démonstration du modèle (employés de Douala, salaires
 *   en FCFA codés en dur) : les écrans lisent les vraies fiches.
 * - L'assistant en 3 étapes et les onglets de synthèse de l'approche 1,
 *   l'accordéon exclusif et la liste dense de l'approche 3 : exclus,
 *   comme demandé (approche 2 uniquement).
 */

// ---- Aides pures ----

internal fun employeeInitials(name: String): String {
    val parts=name.trim().split(Regex("\\s+")).filter {it.isNotBlank()}
    if(parts.isEmpty())return "EM"
    if(parts.size==1)return parts[0].take(2).uppercase(Locale.ROOT)
    return (parts.first().first().toString()+parts.last().first().toString()).uppercase(Locale.ROOT)
}

internal fun formatDateFr(iso: String): String {
    if(iso.isBlank())return "—"
    return runCatching {
        LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy",Locale.FRANCE))
    }.getOrDefault(iso)
}

internal fun employeeSeniority(hireDate: String): String {
    if(hireDate.isBlank())return "Nouveau"
    val start=runCatching {LocalDate.parse(hireDate)}.getOrNull() ?: return "—"
    val now=LocalDate.now()
    val months=java.time.temporal.ChronoUnit.MONTHS.between(start.withDayOfMonth(1),now.withDayOfMonth(1))
    if(months<1)return "< 1 mois"
    if(months<12)return "$months mois"
    val y=months/12;val m=months%12
    return if(m>0)"$y an${if(y>1)"s" else ""} $m m" else "$y an${if(y>1)"s" else ""}"
}

/** Statut affiché : Inactif = compte désactivé ; En essai = fin d'essai
 * à venir ; Actif sinon. Le statut se déduit du compte et de la fin
 * d'essai — aucune colonne de statut séparée à synchroniser. */
internal fun employeeStatusLabel(enabled: Boolean,trialEnd: String): String = when {
    !enabled -> "Inactif"
    trialEnd.isNotBlank() && runCatching {LocalDate.parse(trialEnd)}.getOrNull()?.let {!it.isBefore(LocalDate.now())}==true -> "En essai"
    else -> "Actif"
}

/** Synthèse globale des pièces : libellé, alerte ou non, pire validité. */
internal data class EmployeeDocSummary(val label: String,val hasAlert: Boolean,val worst: EmployeeIdValidity?)
internal fun employeeDocSummary(docs: List<EmployeeIdDocument>): EmployeeDocSummary {
    if(docs.isEmpty())return EmployeeDocSummary("Aucune pièce",true,null)
    val statuses=docs.map {it.validity()}
    if(EmployeeIdValidity.EXPIRED in statuses)
        return EmployeeDocSummary("${docs.size} pièce(s) • 1 expirée",true,EmployeeIdValidity.EXPIRED)
    if(EmployeeIdValidity.SOON in statuses)
        return EmployeeDocSummary("${docs.size} pièce(s) • À renouveler",true,EmployeeIdValidity.SOON)
    return EmployeeDocSummary("${docs.size} pièce(s) OK",false,EmployeeIdValidity.VALID)
}

internal fun docValidityLabel(doc: EmployeeIdDocument): String = when(doc.validity()) {
    EmployeeIdValidity.VALID -> "Valide"
    EmployeeIdValidity.SOON -> "Expire dans ${doc.daysUntilExpiry()} j"
    EmployeeIdValidity.EXPIRED -> "Expirée"
    EmployeeIdValidity.UNDATED -> "Non datée"
}

@Composable internal fun DocValidityBadge(validity: EmployeeIdValidity,days: Long?=null) {
    val c=MaterialTheme.colorScheme
    val (bg,fg,label)=when(validity) {
        EmployeeIdValidity.VALID -> Triple(c.primaryContainer,c.onPrimaryContainer,"Valide")
        EmployeeIdValidity.SOON -> Triple(c.tertiaryContainer,c.onTertiaryContainer,"Expire dans ${days ?: "?"} j")
        EmployeeIdValidity.EXPIRED -> Triple(c.errorContainer,c.onErrorContainer,"Expirée")
        EmployeeIdValidity.UNDATED -> Triple(c.surfaceVariant,c.onSurfaceVariant,"Non datée")
    }
    Box(Modifier.clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal=8.dp,vertical=3.dp)) {
        Text(label,fontSize=10.sp,fontWeight=FontWeight.Bold,color=fg)
    }
}

@Composable internal fun ValidityDot(validity: EmployeeIdValidity?,hasAlert: Boolean) {
    val c=MaterialTheme.colorScheme
    val color=when(validity) {
        EmployeeIdValidity.VALID -> c.primary
        EmployeeIdValidity.SOON -> c.tertiary
        EmployeeIdValidity.EXPIRED -> c.error
        else -> if(hasAlert)c.error else c.onSurfaceVariant
    }
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(999.dp)).background(color))
}

private fun encodeEmployeeDocImage(bitmap: Bitmap)=ByteArrayOutputStream().use {out ->
    check(bitmap.compress(Bitmap.CompressFormat.JPEG,90,out));out.toByteArray()
}

private fun dialPhone(context: android.content.Context,phone: String) {
    val number=phone.trim()
    if(number.isBlank())return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:$number")))
    }
}

// ---- Répertoire (carrousel de badges) ----

/**
 * Répertoire de l'équipe (onglet « Équipe ») : compteurs, recherche,
 * carrousel horizontal de cartes-badges et accès rapide par nom. Ne
 * liste que les comptes rattachés à l'établissement courant (le
 * propriétaire y figure comme « Propriétaire » : son salaire, s'il s'en
 * verse un, compte dans la masse salariale).
 */
@Composable fun EmployeeDirectory(vm: SecurityViewModel,session: AccessSession,overview: SecurityOverview?,
    onAddUser: ()->Unit,onOpen: (AccountSummary)->Unit) {
    val members=remember(overview,session) {
        val storeMembers=overview?.memberships.orEmpty().filter {it.store==session.store.id}.map {it.user}.toSet()
        overview?.users.orEmpty().filter {it.id in storeMembers}.sortedBy {it.name}
    }
    val profiles=overview?.employeeProfiles.orEmpty()
    val roles=overview?.roles.orEmpty()
    fun roleName(user: AccountSummary): String {
        val membership=overview?.memberships.orEmpty().firstOrNull {it.user==user.id && it.store==session.store.id}
        val role=membership?.role ?: return ""
        return roles.firstOrNull {it.id==role}?.name ?: AccessPolicy.labels[role] ?: role
    }
    fun functionOf(user: AccountSummary): String {
        val job=profiles[user.id]?.jobTitle.orEmpty()
        return job.ifBlank {roleName(user)}
    }
    var query by rememberSaveable {mutableStateOf("")}
    val filtered=remember(members,query) {
        val q=query.trim().lowercase(Locale.ROOT)
        if(q.isBlank())members else members.filter {u ->
            val p=profiles[u.id]
            listOf(u.name,functionOf(u),p?.city.orEmpty(),p?.address.orEmpty())
                .any {it.lowercase(Locale.ROOT).contains(q)}
        }
    }
    val activeMembers=members.filter {it.enabled}
    val payroll=activeMembers.sumOf {profiles[it.id]?.monthlyCost ?: 0L}
    val alerts=members.count {employeeDocSummary(profiles[it.id]?.idDocuments.orEmpty()).hasAlert}
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        // Compteurs : effectif, masse salariale mensuelle, alertes pièces.
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf(
                "Effectif" to "${activeMembers.size} actif(s)",
                "Masse salariale" to moneyText(payroll),
                "Alertes pièces" to "$alerts dossier(s)"
            ).forEach { (label,value) ->
                OpalineCard(Modifier.weight(1f)) {
                    Text(label,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value,fontSize=13.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        OpalineField(query,{query=it},"Rechercher par nom, fonction, quartier…")
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text("Badges de l'équipe · glisser ↔",fontSize=11.sp,fontWeight=FontWeight.Bold,
                color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Toucher un badge pour ouvrir la fiche",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if(filtered.isEmpty()) {
            OpalineCard(Modifier.fillMaxWidth()) {
                Text(if(members.isEmpty())"Aucune personne dans cette boutique." else "Aucun résultat pour cette recherche.",
                    fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(vertical=2.dp)) {
                items(filtered,key={it.id}) {user ->
                    val profile=profiles[user.id]
                    val docs=profile?.idDocuments.orEmpty()
                    val summary=employeeDocSummary(docs)
                    val c=MaterialTheme.colorScheme
                    Surface(Modifier.width(235.dp).clickable {onOpen(user)},
                        shape=RoundedCornerShape(20.dp),color=c.surface,
                        border=androidx.compose.foundation.BorderStroke(1.dp,c.outline)) {
                        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(c.primaryContainer).padding(horizontal=8.dp,vertical=3.dp)) {
                                    Text(functionOf(user).ifBlank {"—"},fontSize=10.sp,fontWeight=FontWeight.Bold,
                                        color=c.onPrimaryContainer,maxLines=1,overflow=TextOverflow.Ellipsis)
                                }
                                ValidityDot(summary.worst,summary.hasAlert)
                            }
                            val photo=rememberPhotoBitmap(profile?.photoPath)
                            Box(Modifier.size(64.dp).align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(16.dp)).background(c.surfaceVariant),
                                contentAlignment=Alignment.Center) {
                                if(photo!=null)Image(photo.asImageBitmap(),"Photo de ${user.name}",
                                    Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                                else Text(employeeInitials(user.name),fontSize=20.sp,fontWeight=FontWeight.Bold,color=c.primary)
                            }
                            Text(user.name,fontSize=14.sp,fontWeight=FontWeight.Bold,maxLines=1,
                                overflow=TextOverflow.Ellipsis,modifier=Modifier.align(Alignment.CenterHorizontally))
                            Text(listOf(profile?.city.orEmpty(),profile?.address.orEmpty()).filter {it.isNotBlank()}.joinToString(" · ").ifBlank {"—"},
                                fontSize=11.sp,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis,
                                modifier=Modifier.align(Alignment.CenterHorizontally))
                            HorizontalDivider(color=c.outlineVariant)
                            Column(Modifier.align(Alignment.CenterHorizontally),horizontalAlignment=Alignment.CenterHorizontally) {
                                Text(moneyText(profile?.monthlyCost ?: 0L)+" / mois",fontSize=12.sp,fontWeight=FontWeight.Bold,color=c.primary)
                                Text("Embauché le ${formatDateFr(profile?.hireDate.orEmpty())}",fontSize=10.sp,color=c.onSurfaceVariant)
                                Text(summary.label,fontSize=10.sp,fontWeight=FontWeight.SemiBold,
                                    color=if(summary.hasAlert)c.error else c.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        // Accès rapide par nom.
        OpalineCard(Modifier.fillMaxWidth()) {
            Text("Accès direct par nom",fontSize=12.sp,fontWeight=FontWeight.Bold)
            Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                filtered.forEach {user ->
                    val summary=employeeDocSummary(profiles[user.id]?.idDocuments.orEmpty())
                    OutlinedButton(onClick={onOpen(user)},contentPadding=PaddingValues(horizontal=10.dp,vertical=6.dp)) {
                        ValidityDot(summary.worst,summary.hasAlert)
                        Spacer(Modifier.width(6.dp))
                        Text(user.name.substringBefore(" "),fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Button(onClick=onAddUser,modifier=Modifier.fillMaxWidth()) {Text("Ajouter une personne")}
    }
}

// ---- Fiche employé (grille Bento 2×2 + tiroirs) ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun EmployeeBottomSheet(onClose: ()->Unit,title: String,content: @Composable ColumnScope.()->Unit) {
    ModalBottomSheet(onDismissRequest=onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
            .padding(horizontal=16.dp).padding(bottom=24.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(title,fontSize=16.sp,fontWeight=FontWeight.Bold)
            content()
        }
    }
}

/**
 * Fiche employé (approche 2) : en-tête identité compact + grille Bento
 * 2×2 (Rémunération & Embauche / Coordonnées & Résidence / Pièces
 * d'identité / Contacts d'urgence) ; les tuiles 2, 3 et 4 ouvrent des
 * tiroirs de détail. Actions rapides : Appeler / Éditer ; gestion du
 * compte (accès, activation, réinitialisation, portrait) en dessous.
 *
 * Patron « fiche visiteur » appliqué à la fiche (sans toucher au contenu
 * Bento & tiroirs) : en-tête retour + titre + crayon Modifier, ligne
 * « ville · adresse » avec icône lieu dans la carte identité, actions
 * rapides Appeler / WhatsApp / Itinéraire selon les données, boutons en
 * bas Modifier + Accès. Pas de cartes de synthèse monétaires : la tuile
 * Bento « Rémunération » porte déjà cette synthèse — la dupliquer serait
 * du bruit.
 */
@Composable fun EmployeeDetail(vm: SecurityViewModel,session: AccessSession,user: AccountSummary,
    profile: EmployeeProfile,roleName: String,
    onBack: ()->Unit,onEdit: ()->Unit,
    onManageAccess: ()->Unit,onToggleStatus: ()->Unit,onResetPassword: ()->Unit,onEditPhoto: ()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val c=MaterialTheme.colorScheme
    val function=profile.jobTitle.ifBlank {roleName}
    val status=employeeStatusLabel(user.enabled,profile.trialEnd)
    val docs=profile.idDocuments
    val summary=employeeDocSummary(docs)
    val contacts=profile.emergencyContacts
    var drawer by remember {mutableStateOf<String?>(null)}
    var docToView by remember {mutableStateOf<EmployeeIdDocument?>(null)}
    var docPassword by remember {mutableStateOf("")}
    var docViewError by remember {mutableStateOf("")}
    var viewedImage by remember {mutableStateOf<Bitmap?>(null)}
    fun openDocPdf(doc: EmployeeIdDocument,bytes: ByteArray) {
        scope.launch {
            val file=withContext(Dispatchers.IO) {
                runCatching {
                    val dir=File(context.cacheDir,"exports/employee-docs").apply {mkdirs()}
                    dir.listFiles()?.filter {System.currentTimeMillis()-it.lastModified()>3600000L}?.forEach {it.delete()}
                    val f=File(dir,doc.id+".pdf")
                    try {f.writeBytes(bytes)} finally {bytes.fill(0)};f
                }
            }
            file.fold(onSuccess={f ->
                runCatching {
                    val uri=FileProvider.getUriForFile(context,context.packageName+".files",f)
                    val intent=Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/pdf")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(intent)
                }.onFailure {docViewError="Aucune application ne peut ouvrir ce PDF. Le document reste enregistré."}
            },onFailure={docViewError="Impossible de préparer le document."})
        }
    }
    fun viewDoc(doc: EmployeeIdDocument,password: String) {
        docViewError=""
        val secret=password.toCharArray()
        vm.readEmployeeData({repo,t ->
            try {repo.reauthenticateOwner(t,secret);repo.viewEmployeeDocument(t,user.id,doc.documentId)}
            finally {secret.fill('\u0000')}
        }) {res ->
            res.onSuccess {bytes ->
                docToView=null;docPassword=""
                if(doc.mime=="application/pdf")openDocPdf(doc,bytes)
                else {
                    val bmp=runCatching {BitmapFactory.decodeByteArray(bytes,0,bytes.size)}.getOrNull()
                    bytes.fill(0)
                    if(bmp!=null)viewedImage=bmp else docViewError="Image illisible."
                }
            }.onFailure {docViewError=accessError(it)}
        }
    }
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        // En-tête du patron « fiche visiteur » : retour + titre + crayon Modifier.
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack){Icon(Icons.Filled.ArrowBack,"Retour à l'équipe")}
            Text("Fiche employé",Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.Bold)
            IconButton(onClick=onEdit){Icon(Icons.Filled.Edit,"Modifier la fiche")}
        }
        // En-tête identité compact.
        OpalineCard(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                val photo=rememberPhotoBitmap(profile.photoPath)
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(c.surfaceVariant),
                    contentAlignment=Alignment.Center) {
                    if(photo!=null)Image(photo.asImageBitmap(),"Photo de ${user.name}",
                        Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                    else Text(employeeInitials(user.name),fontSize=20.sp,fontWeight=FontWeight.Bold,color=c.primary)
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.clip(RoundedCornerShape(999.dp)).background(c.primaryContainer).padding(horizontal=8.dp,vertical=3.dp)) {
                            Text(function.ifBlank {"—"},fontSize=10.sp,fontWeight=FontWeight.Bold,color=c.onPrimaryContainer)
                        }
                        val (statusBg,statusFg)=when(status) {
                            "En essai" -> c.tertiaryContainer to c.onTertiaryContainer
                            "Inactif" -> c.errorContainer to c.onErrorContainer
                            else -> c.primaryContainer to c.onPrimaryContainer
                        }
                        Box(Modifier.clip(RoundedCornerShape(999.dp)).background(statusBg).padding(horizontal=8.dp,vertical=3.dp)) {
                            Text(status,fontSize=10.sp,fontWeight=FontWeight.Bold,color=statusFg)
                        }
                    }
                    Text(user.name,fontSize=17.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    // Ligne « ville · adresse » du patron (pas de pays en base accès) : ville / adresse de la fiche.
                    val place=listOf(profile.city,profile.address).filter {it.isNotBlank()}.joinToString(" · ")
                    if(place.isNotBlank())Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        Icon(painterResource(R.drawable.ic_pin),null,Modifier.size(14.dp),tint=c.onSurfaceVariant)
                        Text(place,fontSize=12.sp,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    Text(profile.phone.ifBlank {"—"},fontSize=12.sp,color=c.onSurfaceVariant)
                }
            }
        }
        // Grille Bento 2×2.
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            // Tuile 1 : Rémunération & Embauche (informative, pas de tiroir).
            Surface(Modifier.weight(1f).heightIn(min=125.dp),shape=RoundedCornerShape(16.dp),
                color=c.primaryContainer.copy(alpha=0.45f),border=androidx.compose.foundation.BorderStroke(1.dp,c.outline)) {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        Text("Rémunération",fontSize=11.sp,fontWeight=FontWeight.Bold,color=c.primary)
                        Text("Contrat",fontSize=10.sp,fontWeight=FontWeight.Bold,color=c.primary)
                    }
                    Text(moneyText(profile.monthlyCost)+" / mois",fontSize=13.sp,fontWeight=FontWeight.Bold)
                    Text("Brut ${moneyText(profile.grossMonthly)} + charges ${moneyText(profile.chargesMonthly)}",
                        fontSize=11.sp,color=c.onSurfaceVariant)
                    Text("Embauché : ${formatDateFr(profile.hireDate)}",fontSize=11.sp)
                    Text("Ancienneté : ${employeeSeniority(profile.hireDate)}",fontSize=11.sp,color=c.primary)
                    Text("Contrat : ${profile.contractType.ifBlank {"Non renseigné"}}",fontSize=11.sp)
                    if(profile.trialEnd.isNotBlank())Text("Fin d'essai : ${formatDateFr(profile.trialEnd)}",fontSize=11.sp)
                }
            }
            // Tuile 2 : Coordonnées & Résidence (tiroir).
            Surface(Modifier.weight(1f).heightIn(min=125.dp).clickable {drawer="coords"},
                shape=RoundedCornerShape(16.dp),color=c.surface,
                border=androidx.compose.foundation.BorderStroke(1.dp,c.outline)) {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        Text("Coordonnées",fontSize=11.sp,fontWeight=FontWeight.Bold,color=c.primary)
                        Text("Détails ›",fontSize=10.sp,fontWeight=FontWeight.Bold,color=c.primary)
                    }
                    Text(listOf(profile.address,profile.city).filter {it.isNotBlank()}.joinToString(", ").ifBlank {"Résidence non définie"},
                        fontSize=12.sp,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(profile.email.ifBlank {"Aucun courriel"},fontSize=11.sp,color=c.onSurfaceVariant,
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(profile.phone.ifBlank {"Aucun téléphone"},fontSize=11.sp,color=c.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            // Tuile 3 : Pièces d'identité (tiroir).
            Surface(Modifier.weight(1f).heightIn(min=125.dp).clickable {drawer="pieces"},
                shape=RoundedCornerShape(16.dp),color=c.surface,
                border=androidx.compose.foundation.BorderStroke(1.dp,c.outline)) {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        Text("Pièces d'identité",fontSize=11.sp,fontWeight=FontWeight.Bold,color=c.primary)
                        Text("Ouvrir ›",fontSize=10.sp,fontWeight=FontWeight.Bold,color=c.primary)
                    }
                    Text("${docs.size} pièce(s)",fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                    if(docs.isEmpty())Text("Aucune pièce — alerte",fontSize=11.sp,fontWeight=FontWeight.Bold,color=c.error)
                    else summary.worst?.let {DocValidityBadge(it,docs.minOfOrNull {d -> d.daysUntilExpiry() ?: Long.MAX_VALUE }?.takeIf {it!=Long.MAX_VALUE})}
                }
            }
            // Tuile 4 : Contacts d'urgence (tiroir).
            Surface(Modifier.weight(1f).heightIn(min=125.dp).clickable {drawer="urgence"},
                shape=RoundedCornerShape(16.dp),color=c.surface,
                border=androidx.compose.foundation.BorderStroke(1.dp,c.outline)) {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        Text("Contacts d'urgence",fontSize=11.sp,fontWeight=FontWeight.Bold,color=c.primary)
                        Text("${contacts.size} contact(s) ›",fontSize=10.sp,fontWeight=FontWeight.Bold,color=c.primary)
                    }
                    val first=contacts.firstOrNull()
                    if(first==null)Text("Aucun contact",fontSize=12.sp,fontWeight=FontWeight.SemiBold)
                    else {
                        Text(first.name,fontSize=12.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(first.relation.ifBlank {"Contact d'urgence"},fontSize=11.sp,color=c.primary)
                        Text(first.phone,fontSize=11.sp,color=c.onSurfaceVariant)
                    }
                }
            }
        }
        // Actions rapides du patron : Appeler / WhatsApp / Itinéraire, selon
        // les données de la fiche (téléphone, adresse). L'édition passe par
        // le crayon de l'en-tête et le bouton « Modifier » ci-dessous.
        FicheQuickActions(profile.phone,listOf(profile.address,profile.city).filter {it.isNotBlank()}.joinToString(", "))
        // Boutons en bas du patron : Modifier + action principale (Accès).
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick=onEdit,modifier=Modifier.weight(1f)) {Text("Modifier")}
            if(user.id!=session.user)Button(onClick=onManageAccess,modifier=Modifier.weight(1f),
                colors=ButtonDefaults.buttonColors(containerColor=JourneyGreen,contentColor=Color.White)) {Text("Accès")}
        }
        // Gestion du compte (mêmes actions que l'ancien menu ⋮).
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            TextButton(onClick=onEditPhoto) {Text("Portrait")}
            if(user.id!=session.user) {
                TextButton(onClick=onToggleStatus) {Text(if(user.enabled)"Désactiver" else "Réactiver")}
                TextButton(onClick=onResetPassword) {Text("Réinitialiser le mot de passe")}
            }
        }
        if(profile.notes.isNotBlank()) {
            OpalineCard(Modifier.fillMaxWidth()) {
                Text("Notes",fontSize=12.sp,fontWeight=FontWeight.Bold)
                Text(profile.notes,fontSize=13.sp)
            }
        }
        if(docViewError.isNotBlank())OpalineError(docViewError)
    }
    // ---- Tiroirs de détail ----
    when(drawer) {
        "coords" -> EmployeeBottomSheet(onClose={drawer=null},title="Coordonnées & Résidence") {
            OpalineCard(Modifier.fillMaxWidth()) {
                Text("Téléphone",fontSize=11.sp,color=c.onSurfaceVariant)
                Text(profile.phone.ifBlank {"Non renseigné"},fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                Text("Courriel",fontSize=11.sp,color=c.onSurfaceVariant)
                Text(profile.email.ifBlank {"Non renseigné"},fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                Text("Lieu de résidence",fontSize=11.sp,color=c.onSurfaceVariant)
                Text(listOf(profile.address,profile.city).filter {it.isNotBlank()}.joinToString(", ").ifBlank {"Non renseigné"},
                    fontSize=14.sp,fontWeight=FontWeight.SemiBold)
            }
            if(profile.phone.isNotBlank())Button(onClick={dialPhone(context,profile.phone)},modifier=Modifier.fillMaxWidth()) {Text("Appeler")}
        }
        "pieces" -> EmployeeBottomSheet(onClose={drawer=null},title="Pièces d'identité (${docs.size})") {
            if(docs.isEmpty())Text("Aucune pièce enregistrée.",fontSize=13.sp,color=c.onSurfaceVariant)
            docs.forEach {doc ->
                OpalineCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                        Text(doc.typeLabel,fontSize=13.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                        DocValidityBadge(doc.validity(),doc.daysUntilExpiry())
                    }
                    Text("N° ${doc.number}",fontSize=12.sp,color=c.primary)
                    Text("Du ${formatDateFr(doc.issueDate)} au ${formatDateFr(doc.expiryDate)}",fontSize=12.sp,color=c.onSurfaceVariant)
                    if(doc.documentId.isNotBlank()) {
                        TextButton(onClick={docToView=doc;docPassword="";docViewError=""}) {Text(if(doc.mime=="application/pdf")"Ouvrir le PDF" else "Voir le justificatif")}
                    } else Text("Aucun justificatif joint.",fontSize=12.sp,color=c.onSurfaceVariant)
                }
            }
        }
        "urgence" -> EmployeeBottomSheet(onClose={drawer=null},title="Contacts d'urgence (${contacts.size})") {
            if(contacts.isEmpty())Text("Aucun contact d'urgence.",fontSize=13.sp,color=c.onSurfaceVariant)
            contacts.forEach {contact ->
                OpalineCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(contact.name,fontSize=13.sp,fontWeight=FontWeight.Bold)
                            Text(contact.relation.ifBlank {"Contact d'urgence"},fontSize=12.sp,color=c.primary)
                            Text(contact.phone,fontSize=12.sp,color=c.onSurfaceVariant)
                        }
                        if(contact.phone.isNotBlank())Button(onClick={dialPhone(context,contact.phone)}) {Text("Appeler")}
                    }
                }
            }
        }
    }
    // Mot de passe propriétaire pour voir un justificatif, puis aperçu.
    docToView?.let {doc ->
        OpalineDialog(onDismissRequest={docToView=null;docPassword=""},title={Text(doc.typeLabel)},
            text={
                Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("N° ${doc.number}",fontSize=13.sp)
                    SecretField(docPassword,{docPassword=it},"Confirmez votre mot de passe propriétaire")
                    Text("Le justificatif est chiffré : il faut confirmer votre mot de passe pour l'ouvrir.",fontSize=12.sp,color=c.onSurfaceVariant)
                    OpalineError(docViewError)
                }
            },
            confirmButton={Button(enabled=docPassword.isNotBlank(),onClick={viewDoc(doc,docPassword)}) {Text("Ouvrir")}},
            dismissButton={TextButton(onClick={docToView=null;docPassword=""}) {Text("Annuler")}})
    }
    viewedImage?.let {image ->
        OpalineDialog(onDismissRequest={viewedImage=null},title={Text("Justificatif")},
            text={Image(image.asImageBitmap(),"Justificatif",Modifier.fillMaxWidth().heightIn(max=360.dp),contentScale=ContentScale.Fit)},
            confirmButton={TextButton(onClick={viewedImage=null}) {Text("Fermer")}})
    }
}

// ---- Formulaire fiche employé (3 onglets compacts, approche 2) ----

/**
 * Formulaire de la fiche employé (création de la fiche d'un compte
 * existant, ou modification) : 3 onglets compacts — Profil & Salaire /
 * Contact & Urgence / Pièces. Le compte lui-même (nom d'ouverture,
 * identifiant, mot de passe, profil d'accès) se crée dans « Ajouter une
 * personne » ; ce formulaire ne gère que la fiche.
 *
 * Modification n° 3 conservée : le motif obligatoire est en tête du
 * formulaire, juste sous le mot de passe propriétaire et l'erreur ; les
 * messages d'erreur nomment le champ fautif (via accessError) et
 * state.message est affiché ; les dates sont vérifiées (format et
 * cohérence fin d'essai ≥ embauche).
 */
@Composable fun EmployeeFormDialog(vm: SecurityViewModel,session: AccessSession,user: AccountSummary,
    profile: EmployeeProfile,roleName: String,onClose: ()->Unit) {
    val isSelf=user.id==session.user
    var tab by remember {mutableIntStateOf(0)}
    var ownerPassword by remember {mutableStateOf("")}
    var reason by remember {mutableStateOf("")}
    var localError by remember {mutableStateOf("")}
    var submitted by remember {mutableStateOf(false)}
    val busy=vm.state.loading
    LaunchedEffect(busy,submitted) {if(submitted && !busy) {submitted=false;if(vm.state.message.isBlank())onClose()}}
    // Onglet Profil & Salaire.
    var name by remember {mutableStateOf(user.name)}
    var jobTitle by remember {mutableStateOf(profile.jobTitle)}
    var status by remember {mutableStateOf(employeeStatusLabel(user.enabled,profile.trialEnd))}
    var contract by remember {mutableStateOf(profile.contractType)}
    var hireDate by remember {mutableStateOf(profile.hireDate)}
    var trialEnd by remember {mutableStateOf(profile.trialEnd)}
    var gross by remember {mutableStateOf(profile.grossMonthly.takeIf {it>0}?.toString() ?: "")}
    var charges by remember {mutableStateOf(profile.chargesMonthly.takeIf {it>0}?.toString() ?: "")}
    // Onglet Contact & Urgence.
    var phone by remember {mutableStateOf(profile.phone)}
    var email by remember {mutableStateOf(profile.email)}
    var address by remember {mutableStateOf(profile.address)}
    var city by remember {mutableStateOf(profile.city)}
    var notes by remember {mutableStateOf(profile.notes)}
    val contacts=remember {mutableStateListOf<EmployeeEmergencyContact>().also {it.addAll(profile.emergencyContacts)}}
    // Onglet Pièces : la liste vient de la fiche (réactive après chaque
    // opération sur les pièces, via le rafraîchissement d'overview).
    val docs=profile.idDocuments
    var legacyDocs by remember {mutableStateOf<List<String>>(emptyList())}
    LaunchedEffect(user.id,busy) {
        if(!busy)vm.readEmployeeData({repo,t -> repo.employeeLegacyDocuments(t,user.id)}) {it.onSuccess {legacyDocs=it}}
    }
    // Éditeur de pièce (ajout / modification / rattachement d'un ancien fichier).
    var docSheetOpen by remember {mutableStateOf(false)}
    var editingDoc by remember {mutableStateOf<EmployeeIdDocument?>(null)}
    var attachLegacyId by remember {mutableStateOf<String?>(null)}
    fun submit() {
        // Ligne de contact entièrement vide (ajoutée puis laissée telle
        // quelle) : ignorée — elle ne bloque pas l'enregistrement.
        val keptContacts=contacts.filter {it.name.isNotBlank() || it.relation.isNotBlank() || it.phone.isNotBlank()}
        val validation=runCatching {
            require(ownerPassword.isNotBlank()) {"REAUTH_REQUIRED"}
            nonblank(reason)
            if(!isSelf)nonblank(name)
            AccessPolicy.optionalEmail(email)
            if(gross.isNotBlank())parseMoney(gross)
            if(charges.isNotBlank())parseMoney(charges)
            listOf(hireDate,trialEnd).forEach {d ->
                if(d.isNotBlank())try {LocalDate.parse(d)} catch(error: Exception) {throw IllegalArgumentException("EMPLOYEE_DATE_INVALID")}
            }
            if(status=="En essai") {
                require(trialEnd.isNotBlank()) {"EMPLOYEE_TRIAL_INVALID"}
                if(hireDate.isNotBlank())require(!LocalDate.parse(trialEnd).isBefore(LocalDate.parse(hireDate))) {"EMPLOYEE_TRIAL_INVALID"}
            }
            require(jobTitle.length<=100) {"EMPLOYEE_PROFILE_INVALID"}
            require(phone.length<=100) {"EMPLOYEE_PROFILE_INVALID"}
            keptContacts.forEach {require(it.name.isNotBlank()) {"EMPLOYEE_EMERGENCY_INVALID"}}
        }
        if(validation.isFailure) {localError=accessError(validation.exceptionOrNull()!!);return}
        val secret=ownerPassword.toCharArray()
        val why=reason
        val firstDoc=docs.firstOrNull()
        val firstContact=contacts.firstOrNull()
        val finalName=name;val finalJobTitle=jobTitle;val finalStatus=status
        val finalContract=contract;val finalHire=hireDate
        val finalTrial=if(status=="En essai")trialEnd else ""
        val finalGross=gross;val finalCharges=charges
        val finalPhone=phone;val finalEmail=email;val finalAddress=address;val finalCity=city;val finalNotes=notes
        val finalContacts=keptContacts
        ownerPassword="";localError="";submitted=true
        vm.mutate(cleanup={secret.fill('\u0000')}) {repo,token ->
            repo.reauthenticateOwner(token,secret)
            if(!isSelf && finalName.trim()!=user.name)repo.renameUser(token,user.id,finalName.trim(),why)
            repo.updateEmployeeProfile(token,user.id,finalAddress,finalCity,
                firstDoc?.type ?: "",firstDoc?.number ?: "",firstDoc?.expiryDate ?: "",
                finalContract,finalHire,firstContact?.name ?: "",firstContact?.phone ?: "",finalNotes,why,finalEmail,
                grossMonthly=if(finalGross.isBlank())0L else parseMoney(finalGross),
                chargesMonthly=if(finalCharges.isBlank())0L else parseMoney(finalCharges),
                jobTitle=finalJobTitle,trialEnd=finalTrial,phone=finalPhone)
            repo.saveEmployeeEmergencyContacts(token,user.id,finalContacts,why)
            val wantEnabled=finalStatus!="Inactif"
            if(wantEnabled!=user.enabled)repo.setEnabled(token,user.id,wantEnabled,why)
        }
    }
    OpalineDialog(onDismissRequest={if(!busy)onClose()},title={Text("Fiche de ${user.name}")},
        text={
            Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(10.dp)) {
                // Modification n° 3 : motif en tête, erreur visible.
                OpalineError(localError.ifBlank {vm.state.message})
                SecretField(ownerPassword,{ownerPassword=it},"Confirmez votre mot de passe propriétaire")
                Text("Le motif est obligatoire : il est consigné dans le journal de sécurité avec chaque modification de la fiche.",
                    fontSize=12.sp)
                OpalineField(reason,{reason=it},"Motif obligatoire")
                // Onglets compacts (approche 2).
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    listOf("Profil & Salaire","Contact & Urgence","Pièces (${docs.size})").forEachIndexed {i,label ->
                        val active=tab==i
                        val shape=RoundedCornerShape(12.dp)
                        Box(Modifier.weight(1f).clip(shape)
                            .background(if(active)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .border(1.dp,if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,shape)
                            .clickable {tab=i}.padding(vertical=8.dp),
                            contentAlignment=Alignment.Center) {
                            Text(label,fontSize=11.sp,fontWeight=if(active)FontWeight.Bold else FontWeight.Medium,
                                color=if(active)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                when(tab) {
                    0 -> {
                        // Sections numérotées comme les formulaires fournisseur
                        // et client (même langage visuel) ; champs et
                        // validations inchangés.
                        FormSubsection("Fiche de ${user.name}","Identité",1)
                        // Portrait : lecture seule ici — l'éditeur de
                        // portrait (import + caméra + cadrage) se trouve
                        // sur la fiche, bouton « Portrait ».
                        val photo=rememberPhotoBitmap(profile.photoPath)
                        Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                            Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment=Alignment.Center) {
                                if(photo!=null)Image(photo.asImageBitmap(),"Portrait actuel",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                                else Text(employeeInitials(user.name),fontSize=18.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                            }
                            Text("Portrait actuel — il se change depuis la fiche (bouton « Portrait »).",
                                fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.weight(1f))
                        }
                        OpalineField(name,{name=it},"Nom complet *",enabled=!isSelf)
                        if(isSelf)Text("Le compte propriétaire ne se renomme pas ici.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Fonction",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                        AccessPolicy.employeeJobTitles.chunked(3).forEach {row ->
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                row.forEach {preset ->
                                    val active=jobTitle==preset
                                    val shape=RoundedCornerShape(999.dp)
                                    Box(Modifier.weight(1f).clip(shape)
                                        .background(if(active)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                        .border(1.dp,if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,shape)
                                        .clickable {jobTitle=preset}.padding(horizontal=8.dp,vertical=6.dp),
                                        contentAlignment=Alignment.Center) {
                                        Text(preset,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    }
                                }
                                repeat(3-row.size) {Spacer(Modifier.weight(1f))}
                            }
                        }
                        OpalineField(jobTitle,{jobTitle=it},"Fonction · saisie libre possible")
                        if(jobTitle.isBlank() && roleName.isNotBlank())
                            Text("Fonction vide : c'est le titre du profil d'accès (« $roleName ») qui s'affichera.",
                                fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        val statusOptions=if(isSelf)listOf("Actif" to "Actif","En essai" to "En essai")
                            else listOf("Actif" to "Actif","En essai" to "En essai","Inactif" to "Inactif")
                        AccessChoice("Statut",statusOptions,status,{status=it})
                        AccessChoice("Type de contrat",listOf("" to "Non renseigné","CDI" to "CDI","CDD" to "CDD","Stage" to "Stage","Apprentissage" to "Apprentissage","Journalier" to "Journalier","Autre" to "Autre"),contract,{contract=it})
                        OpalineDateField(hireDate,{hireDate=it},"Date d'embauche · facultative")
                        if(status=="En essai")OpalineDateField(trialEnd,{trialEnd=it},"Fin de la période d'essai *")
                        FormSubsection("Fiche de ${user.name}","Rémunération",2)
                        OpalineMoneyField(gross,{gross=it},"Salaire brut mensuel (FCFA) · facultatif")
                        OpalineMoneyField(charges,{charges=it},"Charges patronales mensuelles (FCFA) · facultatives")
                        val salaryTotal=listOf(gross,charges).sumOf {if(it.isBlank())0L else runCatching {parseMoney(it)}.getOrDefault(0L)}
                        Text("Coût mensuel total : ${moneyText(salaryTotal)} — repris automatiquement dans les charges d'exploitation (ligne « Salaires & charges de personnel »).",fontSize=12.sp)
                    }
                    1 -> {
                        FormSubsection("Fiche de ${user.name}","Coordonnées",1)
                        OpalinePhoneField(phone,{phone=it},"Téléphone · facultatif")
                        OpalineField(email,{email=it},"Adresse courriel · facultative",keyboard=KeyboardType.Email)
                        OpalineField(address,{address=it},"Adresse · facultative")
                        OpalineField(city,{city=it},"Ville / quartier · facultatif")
                        OpalineField(notes,{notes=it},"Notes · facultatives")
                        FormSubsection("Fiche de ${user.name}","Contacts d'urgence",2)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            Text("Contacts d'urgence (${contacts.size})",fontSize=13.sp,fontWeight=FontWeight.Bold)
                            TextButton(onClick={contacts.add(EmployeeEmergencyContact("","","","",contacts.size))}) {Text("+ Ajouter")}
                        }
                        contacts.forEachIndexed {index,contact ->
                            OpalineCard(Modifier.fillMaxWidth()) {
                                OpalineField(contact.name,{contacts[index]=contact.copy(name=it)},"Nom du contact *")
                                OpalineField(contact.relation,{contacts[index]=contact.copy(relation=it)},"Lien · ex. Conjoint(e), Parent…")
                                OpalinePhoneField(contact.phone,{contacts[index]=contact.copy(phone=it)},"Téléphone")
                                TextButton(onClick={contacts.removeAt(index)}) {Text("Retirer ce contact")}
                            }
                        }
                        if(contacts.isEmpty())Text("Aucun contact d'urgence : ajoutez-en un avec « + Ajouter ».",
                            fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    2 -> {
                        FormSubsection("Fiche de ${user.name}","Pièces d'identité",1)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            Text("Pièces d'identité (${docs.size})",fontSize=13.sp,fontWeight=FontWeight.Bold)
                            Button(onClick={editingDoc=null;attachLegacyId=null;docSheetOpen=true}) {Text("+ Ajouter une pièce")}
                        }
                        if(docs.isEmpty())Text("Aucune pièce enregistrée.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        docs.forEach {doc ->
                            OpalineCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(doc.typeLabel,fontSize=13.sp,fontWeight=FontWeight.Bold)
                                        Text("N° ${doc.number}",fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
                                        Text("Expire le ${formatDateFr(doc.expiryDate)}",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    DocValidityBadge(doc.validity(),doc.daysUntilExpiry())
                                }
                                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick={editingDoc=doc;attachLegacyId=null;docSheetOpen=true}) {Text("Modifier")}
                                    TextButton(enabled=ownerPassword.isNotBlank(),onClick={
                                        val secret=ownerPassword.toCharArray()
                                        vm.mutate(cleanup={secret.fill('\u0000')}) {repo,token ->
                                            repo.reauthenticateOwner(token,secret)
                                            repo.removeEmployeeIdDocument(token,user.id,doc.id,reason)
                                        }
                                    }) {Text("Retirer")}
                                }
                            }
                        }
                        // Anciens fichiers du coffre, sans détail : à
                        // rattacher à une pièce, ou à retirer.
                        if(legacyDocs.isNotEmpty()) {
                            Text("Pièces importées avant (sans détail)",fontSize=13.sp,fontWeight=FontWeight.Bold)
                            Text("Ces fichiers sont dans le coffre mais sans type ni numéro : complétez-les pour les rattacher à une pièce, ou retirez-les.",
                                fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            legacyDocs.forEachIndexed {index,id ->
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                    Text("Pièce importée ${index+1}",fontSize=12.sp,modifier=Modifier.weight(1f))
                                    TextButton(onClick={editingDoc=null;attachLegacyId=id;docSheetOpen=true}) {Text("Compléter")}
                                    TextButton(enabled=ownerPassword.isNotBlank(),onClick={
                                        val secret=ownerPassword.toCharArray()
                                        vm.mutate(cleanup={secret.fill('\u0000')}) {repo,token ->
                                            repo.reauthenticateOwner(token,secret)
                                            repo.removeEmployeeDocument(token,user.id,id)
                                        }
                                    }) {Text("Retirer")}
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton={Button(enabled=!busy,onClick={submit()}) {Text("Enregistrer la fiche")}},
        dismissButton={TextButton(enabled=!busy,onClick=onClose) {Text("Annuler")}})
    if(docSheetOpen)EmployeeIdDocEditor(vm,user,editingDoc,attachLegacyId,ownerPassword,reason,
        onClose={docSheetOpen=false;editingDoc=null;attachLegacyId=null})
}

// ---- Éditeur de pièce d'identité ----

private fun documentDisplayName(context: android.content.Context,uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use {c ->
            if(c.moveToFirst())c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast("/") ?: "Justificatif"
}

/**
 * Éditeur d'une pièce d'identité : type préchargé (ou « Autre pièce »
 * avec nom libre), numéro, dates et justificatif (import image/PDF ou
 * photo caméra, via le coffre chiffré existant). Quand [attachLegacyId]
 * est renseigné, l'éditeur rattache un ancien fichier du coffre (sans
 * détail) à la nouvelle pièce.
 */
@Composable private fun EmployeeIdDocEditor(vm: SecurityViewModel,user: AccountSummary,
    editingDoc: EmployeeIdDocument?,attachLegacyId: String?,
    ownerPassword: String,reason: String,onClose: ()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val busy=vm.state.loading
    var type by remember {mutableStateOf(editingDoc?.type ?: AccessPolicy.employeeIdDocTypes.first())}
    var customType by remember {mutableStateOf(if(editingDoc?.type=="Autre pièce")editingDoc.typeLabel else "")}
    var number by remember {mutableStateOf(editingDoc?.number ?: "")}
    var issueDate by remember {mutableStateOf(editingDoc?.issueDate ?: "")}
    var expiryDate by remember {mutableStateOf(editingDoc?.expiryDate ?: "")}
    var docBytes by remember {mutableStateOf<ByteArray?>(null)}
    var docMime by remember {mutableStateOf("image/jpeg")}
    var docFileName by remember {mutableStateOf("")}
    var localError by remember {mutableStateOf("")}
    var docSubmitted by remember {mutableStateOf(false)}
    LaunchedEffect(busy,docSubmitted) {if(docSubmitted && !busy) {docSubmitted=false;if(vm.state.message.isBlank())onClose()}}
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        if(uri!=null)scope.launch {
            runCatching {
                val mime=context.contentResolver.getType(uri)
                    ?: if(uri.toString().endsWith(".pdf",true))"application/pdf" else "image/jpeg"
                val bytes=withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use {input ->
                        if(mime=="application/pdf")input.readBytes()
                        else SectorPhotos.normalise(input,1800)
                    }
                } ?: error("INVALID_DOCUMENT")
                docBytes?.fill(0);docBytes=bytes;docMime=mime;docFileName=documentDisplayName(context,uri);localError=""
            }.onFailure {localError="Impossible de lire ce fichier (image JPEG/PNG ou PDF, 2 Mo maximum)."}
        }
    }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) {bitmap ->
        if(bitmap!=null) {
            docBytes?.fill(0);docBytes=encodeEmployeeDocImage(bitmap);docMime="image/jpeg"
            docFileName="Photo.jpg";localError=""
        }
    }
    fun save() {
        val validation=runCatching {
            require(ownerPassword.isNotBlank()) {"REAUTH_REQUIRED"}
            require(number.isNotBlank()) {"EMPLOYEE_ID_DOCUMENT_INVALID"}
            if(type=="Autre pièce")require(customType.isNotBlank()) {"EMPLOYEE_ID_DOCUMENT_INVALID"}
        }
        if(validation.isFailure) {localError=accessError(validation.exceptionOrNull()!!);return}
        val secret=ownerPassword.toCharArray()
        val finalType=type;val finalCustom=customType;val finalNumber=number
        val finalIssue=issueDate;val finalExpiry=expiryDate;val why=reason
        val bytes=docBytes;val mime=docMime;val attach=attachLegacyId;val editing=editingDoc
        localError="";docSubmitted=true
        vm.mutate(cleanup={secret.fill('\u0000');bytes?.fill(0)}) {repo,token ->
            repo.reauthenticateOwner(token,secret)
            if(attach!=null) {
                val legacyBytes=repo.viewEmployeeDocument(token,user.id,attach)
                try {
                    repo.addEmployeeIdDocument(token,user.id,finalType,finalCustom,finalNumber,finalIssue,finalExpiry,
                        legacyBytes,"image/jpeg",why)
                } finally {legacyBytes.fill(0)}
                repo.removeEmployeeDocument(token,user.id,attach)
            } else if(editing==null) {
                repo.addEmployeeIdDocument(token,user.id,finalType,finalCustom,finalNumber,finalIssue,finalExpiry,
                    bytes,mime,why)
            } else {
                repo.updateEmployeeIdDocument(token,user.id,editing.id,finalType,finalCustom,finalNumber,finalIssue,finalExpiry,
                    bytes,mime,why)
            }
        }
    }
    OpalineDialog(onDismissRequest={if(!busy)onClose()},
        title={Text(if(editingDoc==null)"Ajouter une pièce d'identité" else "Modifier la pièce d'identité")},
        text={
            Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(10.dp)) {
                OpalineError(localError.ifBlank {vm.state.message})
                FormSubsection("Pièce d'identité","Type et numéro",1)
                Text("Type de pièce",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                AccessPolicy.employeeIdDocTypes.chunked(2).forEach {row ->
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        row.forEach {preset ->
                            val active=type==preset
                            val shape=RoundedCornerShape(999.dp)
                            Box(Modifier.weight(1f).clip(shape)
                                .background(if(active)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                .border(1.dp,if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,shape)
                                .clickable {type=preset}.padding(horizontal=8.dp,vertical=7.dp),
                                contentAlignment=Alignment.Center) {
                                Text(preset,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                        repeat(2-row.size) {Spacer(Modifier.weight(1f))}
                    }
                }
                if(type=="Autre pièce")OpalineField(customType,{customType=it},"Nom de la pièce · ex. Carte consulaire *")
                OpalineField(number,{number=it},"Numéro de la pièce *")
                FormSubsection("Pièce d'identité","Validité",2)
                OpalineDateField(issueDate,{issueDate=it},"Délivrée le · facultative")
                OpalineDateField(expiryDate,{expiryDate=it},"Expire le · facultative")
                FormSubsection("Pièce d'identité","Justificatif",3)
                Text("Justificatif (importer ou photographier)",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(enabled=!busy,onClick={runCatching {pick.launch(arrayOf("image/*","application/pdf"))}.onFailure {localError="Aucun sélecteur de documents disponible."}},modifier=Modifier.weight(1f)) {Text("Importer un fichier")}
                    OutlinedButton(enabled=!busy,onClick={runCatching {camera.launch(null)}.onFailure {localError="Appareil photo indisponible."}},modifier=Modifier.weight(1f)) {Text("Photographier")}
                }
                when {
                    docBytes!=null -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                        Text("Justificatif : $docFileName",fontSize=12.sp,modifier=Modifier.weight(1f))
                        TextButton(onClick={docBytes?.fill(0);docBytes=null;docFileName=""}) {Text("Retirer")}
                    }
                    editingDoc?.documentId?.isNotBlank()==true -> Text("Justificatif actuel conservé (importer ou photographier pour le remplacer).",
                        fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    attachLegacyId!=null -> Text("L'ancien fichier du coffre sera rattaché à cette pièce.",
                        fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> Text("Aucun justificatif joint (image JPEG/PNG ou PDF, 2 Mo maximum).",
                        fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton={Button(enabled=!busy,onClick={save()}) {Text("Enregistrer la pièce")}},
        dismissButton={TextButton(enabled=!busy,onClick=onClose) {Text("Annuler")}})
}

// ---- Détail des salaires (boîte ⓘ) et alerte « aucun salaire » ----

/**
 * Boîte de dialogue ⓘ de la ligne « Salaires & charges de personnel » :
 * une carte par salarié (nom, fonction, brut + charges, total), comme les
 * cartes de charges affichées lors de la création d'un article. Les
 * cartes viennent de [SecurityRepository.employeeSalaryBreakdown] via la
 * vue des coûts / des charges (clé « salaryBreakdown ») ; le total égale
 * le total mensuel automatique.
 */
@Composable fun SalaryBreakdownDialog(breakdown: JSONArray,monthlyTotal: Long,onClose: ()->Unit) {
    OpalineDialog(onDismissRequest=onClose,title={Text("Salaires du personnel")},
        text={
            Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("Total mensuel calculé depuis les fiches employés. Il entre dans les charges d'exploitation et le coefficient K.",
                    fontSize=12.sp)
                if(breakdown.length()==0) {
                    Text("Aucun salaire défini dans les fiches employés.",fontSize=13.sp)
                } else {
                    for(i in 0 until breakdown.length()) {
                        val row=breakdown.getJSONObject(i)
                        OpalineCard(Modifier.fillMaxWidth()) {
                            Text(row.getString("name"),fontSize=14.sp,fontWeight=FontWeight.Bold)
                            Text(row.optString("function").ifBlank {"—"},fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Salaire brut : ${moneyText(row.getLong("gross"))}",fontSize=13.sp)
                            Text("Charges : ${moneyText(row.getLong("charges"))}",fontSize=13.sp)
                            Text("Total : ${moneyText(row.getLong("total"))}",fontSize=13.sp,fontWeight=FontWeight.Bold)
                        }
                    }
                }
                Text("Total mensuel : ${moneyText(monthlyTotal)}",fontSize=14.sp,fontWeight=FontWeight.Bold)
            }
        },
        confirmButton={TextButton(onClick=onClose) {Text("Fermer")}})
}

/**
 * Alerte « aucun salaire défini » : visible, non bloquante. Elle
 * s'affiche quand aucun salaire n'est défini nulle part — ni dans les
 * fiches employés, ni en ligne manuelle, ni salaire propriétaire (voir
 * LocalCommerce.hasAnySalary).
 */
@Composable fun NoSalaryAlert() {
    Text("Aucun salaire défini : les coûts de revient ne tiennent pas compte des charges de personnel.",
        fontSize=12.sp,color=MaterialTheme.colorScheme.error)
}
