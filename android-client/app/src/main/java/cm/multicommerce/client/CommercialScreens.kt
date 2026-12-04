package cm.multicommerce.client

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.LocalDate

class CommercialWorkspace {
    var view by mutableStateOf<JSONObject?>(null)
    var attempted by mutableStateOf(false)
    var tab by mutableIntStateOf(0)
    var query by mutableStateOf("")
    var selected by mutableStateOf<String?>(null)
    var form by mutableStateOf<CatalogEditor?>(null)
    var checkout by mutableStateOf<CommercialCheckout?>(null)
    var result by mutableStateOf<JSONObject?>(null)
    var message by mutableStateOf("")
    var consumeCart by mutableStateOf(false)
    /** Fiche client (patron « fiche visiteur ») : formulaire dédié, distinct de l'éditeur générique. */
    var customerForm by mutableStateOf<JSONObject?>(null)
    fun clear(){form?.clear();checkout?.clear();form=null;checkout=null;view=null;result=null;query="";selected=null;message="";attempted=false;consumeCart=false;tab=0;customerForm=null}
}
class SuppliersWorkspace {
    var catalogView by mutableStateOf<JSONObject?>(null)
    var commercialView by mutableStateOf<JSONObject?>(null)
    var attempted by mutableStateOf(false)
    var tab by mutableIntStateOf(0)
    var ficheSelected by mutableStateOf<String?>(null)
    var accountSelected by mutableStateOf<String?>(null)
    var form by mutableStateOf<CatalogEditor?>(null)
    var result by mutableStateOf<JSONObject?>(null)
    var message by mutableStateOf("")
    /** Fiche fournisseur en deux niveaux (spec §5) : dialogue dédié, distinct des éditeurs génériques. */
    var supplierFormOpen by mutableStateOf(false)
    var supplierFormInitial by mutableStateOf<JSONObject?>(null)
    fun clear(){form?.clear();form=null;catalogView=null;commercialView=null;result=null;ficheSelected=null;accountSelected=null;message="";attempted=false;tab=0;supplierFormOpen=false;supplierFormInitial=null}
}

/** Résultat du formulaire fournisseur : champs de base, plus la fiche internationale (§19) quand le formulaire étendu est utilisé. Les champs de profil sont des chaînes brutes : vide = champ effacé à l'enregistrement. */
data class SupplierFormResult(val name: String,val phone: String,val address: String,val notes: String,
    val country: String="",val kind: String="",val currency: String="",val contact: String="",val city: String="",val leadDays: String="",val terms: String="",
    /** Raccord modif 8 : courriel facultatif, chaîne brute comme les autres champs de profil (vide = effacé à l'enregistrement). */
    val email: String="")

/**
 * Fiche fournisseur (spec §5 + Master §19) : champs de base toujours
 * visibles (nom, téléphone — au moins un contact), « Plus d'informations »
 * repliée (adresse, note). En mode étendu (écran Fournisseurs), la fiche
 * internationale s'ajoute : pays, type et devise en listes pré-chargées,
 * personne-ressource, ville, délai habituel et conditions. Réutilisée par
 * l'écran Fournisseurs et par les assistants d'achat (mode léger), sans
 * quitter le parcours en cours.
 */
@Composable fun SupplierFormDialog(title: String,initial: JSONObject?,extended: Boolean=false,onDismiss: ()->Unit,extraTypes: List<String> = emptyList(),onNewType: ((String,()->Unit)->Unit)?=null,onSave: (SupplierFormResult)->Unit) {
    var name by remember {mutableStateOf(initial?.catalogText("name").orEmpty())}
    var phone by remember {mutableStateOf(initial?.catalogText("phone").orEmpty())}
    var address by remember {mutableStateOf(initial?.catalogText("address").orEmpty())}
    var email by remember {mutableStateOf(initial?.catalogText("email").orEmpty())}
    var notes by remember {mutableStateOf(initial?.catalogText("notes").orEmpty())}
    var country by remember {mutableStateOf(initial?.catalogText("country").orEmpty())}
    var kind by remember {mutableStateOf(initial?.catalogText("kind").orEmpty())}
    var currency by remember {mutableStateOf(initial?.catalogText("currency").orEmpty())}
    var contact by remember {mutableStateOf(initial?.catalogText("contact").orEmpty())}
    var city by remember {mutableStateOf(initial?.catalogText("city").orEmpty())}
    var leadDays by remember {mutableStateOf(initial?.catalogText("lead_days").orEmpty())}
    var terms by remember {mutableStateOf(initial?.catalogText("terms").orEmpty())}
    var more by remember {mutableStateOf(extended || (initial!=null && (initial.catalogText("address").isNotBlank() || initial.catalogText("email").isNotBlank() || initial.catalogText("notes").isNotBlank())))}
    var error by remember {mutableStateOf("")}
    OpalineDialog(onDismissRequest=onDismiss,title={Text(title)},text={
        Column(Modifier.heightIn(max=if(extended)540.dp else 430.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            FormSubsection(title,"Identité du fournisseur",1)
            OpalineField(name,{name=it},"Nom / raison sociale *")
            FormSubsection(title,"Pays, téléphone et monnaie",2)
            InternationalFields(country,currency,phone,{country=it},{currency=it},{phone=it},currencyEditable=initial!=null)
            if(!more)TextButton(onClick={more=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_bb2be639f215))}
            if(more) {
                FormSubsection(title,"Adresse et informations complémentaires",3)
                OpalineField(address,{address=it},"Adresse complète · facultative")
                // Raccord modif 8 : courriel facultatif, validé à l'enregistrement
                // (AccessPolicy.optionalEmail) ; vide = effacé.
                OpalineField(email,{email=it},"Courriel · facultatif",keyboard=KeyboardType.Email)
                OpalineField(notes,{notes=it},"Note · facultative")
            }
            if(more) {
                FormSubsection(title,"Profil et conditions commerciales",4)
                var createType by remember {mutableStateOf(false)}
                var typeLabel by remember {mutableStateOf("")}
                SearchCreateChoice("Type de fournisseur",listOf("" to "Non renseigné")+CatalogPresets.supplierKinds+
                    (extraTypes+kind).filter {it.isNotBlank() && CatalogPresets.supplierKinds.none {p ->p.first==it}}.distinct().map {it to it},
                    kind,{kind=it},onCreate=if(onNewType!=null)({createType=true}) else null)
                if(createType && onNewType!=null) {
                    OpalineField(typeLabel,{typeLabel=it},"Nouveau type de fournisseur")
                    Row {
                        TextButton(onClick={createType=false}){Text("Annuler")}
                        TextButton(enabled=runCatching {GovernancePolicy.label(typeLabel)}.isSuccess,onClick={
                            val value=GovernancePolicy.label(typeLabel)
                            onNewType(value){kind=value;createType=false;typeLabel=""}
                        }){Text("Enregistrer le type")}
                    }
                }
                OpalineField(contact,{contact=it},"Personne-ressource · facultative")
                OpalineField(city,{city=it},"Ville · facultative")
                OpalineField(leadDays,{leadDays=it},"Délai habituel · jours (ex. 45 pour la Chine)")
                OpalineField(terms,{terms=it},"Conditions habituelles · facultatif")
            }
            OpalineError(error)
        }
    },confirmButton={Button(enabled=runCatching {CatalogPolicy.label(name);CatalogPolicy.label(phone);checkRule(phone.count {it.isDigit()}> (CountryPresets.countries.firstOrNull {it.name==country || it.iso==country}?.dial?.count {it.isDigit()} ?: 0),"PHONE_REQUIRED");checkRule(country.isNotBlank() && currency.isNotBlank(),"COUNTRY_CURRENCY_REQUIRED")}.isSuccess &&
        (leadDays.isBlank() || leadDays.trim().toIntOrNull()?.let {it in 0..3650}==true),onClick={
        runCatching {
            CatalogPolicy.label(name);CatalogPolicy.label(phone);checkRule(phone.count {it.isDigit()}> (CountryPresets.countries.firstOrNull {it.name==country || it.iso==country}?.dial?.count {it.isDigit()} ?: 0),"PHONE_REQUIRED");checkRule(country.isNotBlank() && currency.isNotBlank(),"COUNTRY_CURRENCY_REQUIRED")
            if(leadDays.isNotBlank())checkRule(leadDays.trim().toIntOrNull()?.let {it in 0..3650}==true,"SUPPLIER_LEAD_DAYS_INVALID")
            // Le courriel n'est PAS dans le garde du bouton : un format
            // invalide doit afficher ce message précis, pas désactiver
            // « Enregistrer » sans explication (catalogError ne connaît
            // pas EMAIL_FORMAT).
            AccessPolicy.optionalEmail(email)
            onSave(SupplierFormResult(name.trim(),phone.trim(),address.trim(),notes.trim(),country,kind,currency,contact.trim(),city.trim(),leadDays.trim(),terms.trim(),email.trim()))
        }.onFailure {error=if(it.message=="EMAIL_FORMAT")"Cette adresse courriel n’est pas valable : vérifiez-la (exemple : boutique@exemple.com)." else catalogError(it)}
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_71dc74873e23))}},dismissButton={TextButton(onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}},wide=extended)
}

/**
 * Fiche client — formulaire dédié, harmonisé avec SupplierFormDialog :
 * même OpalineDialog, mêmes FormSubsection numérotées, mêmes composants
 * (InternationalFields, OpalineField, OpalineMoneyField, AccessChoice).
 * Mêmes champs et mêmes validations que l'ancien éditeur générique :
 * nom et motif obligatoires, type Particulier/Entreprise, pays et monnaie
 * obligatoires, courriel validé, plafond numérique. L'enregistrement passe
 * par saveCustomerProfile, inchangé (révision et statut actif conservés
 * par l'appelant).
 */
@Composable fun CustomerFormDialog(c: JSONObject,onDismiss: ()->Unit,
    onSave: (name: String,kind: String,phone: String,address: String,notes: String,limit: Long,reason: String,country: String,currency: String,email: String)->Unit) {
    val title="Modifier le client"
    var name by remember {mutableStateOf(c.getString("name"))}
    var kind by remember {mutableStateOf(c.catalogText("kind").ifBlank {"INDIVIDUAL"})}
    var phone by remember {mutableStateOf(c.catalogText("phone"))}
    var address by remember {mutableStateOf(c.catalogText("address"))}
    var notes by remember {mutableStateOf(c.catalogText("notes"))}
    var limit by remember {mutableStateOf(c.getLong("credit_limit").toString())}
    var reason by remember {mutableStateOf("")}
    var country by remember {mutableStateOf(c.catalogText("country"))}
    var currency by remember {mutableStateOf(c.catalogText("currency"))}
    var email by remember {mutableStateOf(c.catalogText("email"))}
    var error by remember {mutableStateOf("")}
    OpalineDialog(onDismissRequest=onDismiss,title={Text(title)},text={
        Column(Modifier.heightIn(max=540.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            FormSubsection(title,"Identité du client",1)
            OpalineField(name,{name=it},"Nom *")
            AccessChoice("Type",listOf("INDIVIDUAL" to "Particulier","BUSINESS" to "Entreprise"),kind,{kind=it})
            FormSubsection(title,"Pays, téléphone et monnaie",2)
            InternationalFields(country,currency,phone,{country=it},{currency=it},{phone=it},currencyEditable=true)
            FormSubsection(title,"Adresse et informations complémentaires",3)
            OpalineField(address,{address=it},"Adresse complète · facultative")
            OpalineField(email,{email=it},"Courriel · facultatif",keyboard=KeyboardType.Email)
            OpalineField(notes,{notes=it},"Note · facultative")
            FormSubsection(title,"Profil et conditions commerciales",4)
            OpalineMoneyField(limit,{limit=it},"Plafond de crédit · droit propriétaire requis")
            OpalineField(reason,{reason=it},"Motif / référence du constat *")
            OpalineError(error)
        }
    },confirmButton={Button(enabled=runCatching {CatalogPolicy.label(name);nonblank(reason);checkRule(kind in setOf("INDIVIDUAL","BUSINESS"),"COMMERCIAL_CUSTOMER_KIND");if(limit.isNotBlank())parseMoney(limit);checkRule(country.isNotBlank() && currency.isNotBlank(),"COUNTRY_CURRENCY_REQUIRED");AccessPolicy.optionalEmail(email)}.isSuccess,onClick={
        runCatching {
            CatalogPolicy.label(name);nonblank(reason);checkRule(kind in setOf("INDIVIDUAL","BUSINESS"),"COMMERCIAL_CUSTOMER_KIND")
            val parsedLimit=if(limit.isBlank())0L else parseMoney(limit)
            checkRule(country.isNotBlank() && currency.isNotBlank(),"COUNTRY_CURRENCY_REQUIRED")
            AccessPolicy.optionalEmail(email)
            onSave(name.trim(),kind,phone.trim(),address.trim(),notes.trim(),parsedLimit,reason.trim(),country,currency,email.trim())
        }.onFailure {error=if(it.message=="EMAIL_FORMAT")"Cette adresse courriel n’est pas valable : vérifiez-la (exemple : boutique@exemple.com)." else catalogError(it)}
    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_71dc74873e23))}},dismissButton={TextButton(onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}},wide=true)
}
class CommercialCheckout(inputLines: List<CartLine>,val customer: String?,val reservation: String?=null,val minimumAdvance: Long=0,val operation: String=newId()) {
    val lines=inputLines.groupBy {it.supply}.values.map {group->group.first().copy(qty=group.fold(0L){sum,line->bounded(Math.addExact(sum,line.qty),true)},packs=group.flatMap {it.packs})}
    val totals=mutableStateMapOf<String,Long>().apply {inputLines.groupBy {it.supply}.forEach {(supply,group)->put(supply,group.fold(0L){sum,line->bounded(Math.addExact(sum,line.billAmount()))})}}
    var editor by mutableStateOf<CatalogEditor?>(null)
    var phase by mutableIntStateOf(0)
    var cash by mutableStateOf("0")
    var mobile by mutableStateOf("0")
    var card by mutableStateOf("0")
    var bank by mutableStateOf("0")
    var advance by mutableStateOf(minimumAdvance.toString())
    var approval by mutableStateOf("")
    var reason by mutableStateOf("Vente validée")
    var error by mutableStateOf("")
    fun clear(){editor?.clear();editor=null;totals.clear();cash="0";mobile="0";card="0";bank="0";advance="0";approval="";reason="";error=""}
}
fun commercialError(error: Throwable): String=when {
    error.message=="CAPITAL_INSUFFICIENT" -> fundingError(error)
    error.message=="SALE_PACK_TARIFF_CHANGED" -> "Le tarif a changé. Retirez ce conditionnement du panier, puis ajoutez-le de nouveau."
    error.message=="CASH_SESSION_REQUIRED" -> "Ouvrez votre caisse avant d’enregistrer ce paiement."
    error.message=="COMMERCIAL_CASH_INSUFFICIENT" -> "Le solde suivi pour ce moyen de paiement est insuffisant. Vérifiez la caisse et le moyen choisi."
    error.message=="SUPPLY_PAYMENT_ALREADY_LINKED" -> "Ce paiement est déjà relié à la caisse. Actualisez la fiche."
    error.message?.startsWith("SUPPLY_PAYMENT_PROOF")==true -> "La preuve du paiement ancien est insuffisante. Aucune écriture n’a été créée. Faites vérifier le journal."
    error.message=="SALE_CREDIT_OWNER_ONLY" -> "Le reste à payer est un crédit client, réservé au propriétaire. Réglez le total complet ou faites valider la vente par le propriétaire."
    error.message=="CREDIT_REQUIRES_IDENTIFIED_CUSTOMER" -> "Choisissez un client identifié pour laisser un reste à payer."
    error.message=="OVERPAYMENT" -> "Le paiement dépasse le montant restant à régler."
    error.message=="COMMERCIAL_RESERVATION_DEPOSIT_REQUIRED" -> "L’acompte de la réservation doit être imputé en totalité."
    error.message=="COMMERCIAL_WALLET_INSUFFICIENT" || error.message=="COMMERCIAL_WALLET_RESERVED" -> "L’avance disponible est insuffisante ou déjà affectée à une réservation."
    error.message=="COMMERCIAL_REFUND_EXCEEDED" -> "Le remboursement dépasse le montant réellement remboursable après avoirs et règlements."
    error.message=="COMMERCIAL_RETURN_EXCEEDED" -> "Cette quantité dépasse le solde de la ligne vendue."
    error.message=="COMMERCIAL_CREDIT_EXCEEDED" -> "L’avoir dépasse le montant net encore créditable."
    error.message=="COMMERCIAL_CASH_INSUFFICIENT" -> "La caisse de ce moyen de paiement ne couvre pas cette sortie."
    error.message=="COMMERCIAL_CUSTOMER_INACTIVE" -> "Ce client est archivé. Réactivez sa fiche avant une nouvelle vente."
    error.message=="COMMERCIAL_APPROVAL_EXPIRED_OR_USED" -> "Cette autorisation exceptionnelle est expirée ou déjà utilisée."
    error.message=="CREDIT_LIMIT_EXCEEDED" -> "Le plafond de crédit est dépassé. Demandez une autorisation exceptionnelle au propriétaire."
    error.message=="COMMERCIAL_RESERVATION_CHANGED" -> "La réservation a changé ou n’autorise pas cette transition. Actualisez le dossier."
    error.message?.startsWith("COMMERCIAL_")==true -> "Opération refusée : vérifiez les montants, les droits et l’état du dossier. Rien n’est validé partiellement."
    else -> stockError(error)
}

/**
 * After-sales card for one sale (R1): share the original invoice, settle the
 * balance, apply an advance, returns, credit notes and refunds. Shown for
 * ANY selected sale — VF-4 removed the receivables-only filter that made
 * returns unreachable for fully paid (cash) sales: the invoice sheet's
 * "Retour, avoir ou remboursement" button lands here with its sale
 * preselected, whatever its balance. All commands already exist in the
 * repository.
 */
@Composable fun SaleAftercareCard(commerce: CommerceViewModel,sale: JSONObject) {
    val ui=commerce.workspace.commercial;val repo=commerce.repository;val busy=commerce.state.busy;val rights=repo.actor.permissions;val context=LocalContext.current
    val view=ui.view ?: JSONObject()
    val sid=sale.getString("id")
    fun field(label: String,value: String="")=CatalogField(label,value,required=true)
    fun reason()=field("Motif / référence du constat")
    fun method(wallet: Boolean=false)=CatalogField("Moyen","CASH",listOf("CASH" to "Espèces","MOBILE_MONEY" to "Mobile Money · constat manuel","CARD" to "Carte · constat manuel","BANK" to "Virement · constat manuel")+if(wallet)listOf("WALLET" to "Conserver en avance client") else emptyList())
    // Refonte, Chantier 9 : l'intitulé de partage de la facture est le
    // même aux trois points d'entrée (« Partager la facture (PDF) ») —
    // ce repli texte ne sert que lorsque le contexte PDF n'est pas alimenté.
    fun share(title: String,text: String){val intent=Intent(Intent.ACTION_SEND).apply {type="text/plain";putExtra(Intent.EXTRA_SUBJECT,title);putExtra(Intent.EXTRA_TEXT,text)};context.startActivity(Intent.createChooser(intent,"Partager la facture (PDF)"))}
    val returnable=sale.catalogRows("lines").filter {it.getLong("qty")>it.getLong("returned")}
    fun openReturn() {val op=newId();val id=newId();val lines=returnable;ui.form=CatalogEditor("Retour client",listOf(CatalogField("Ligne d’origine",choices=lines.map {it.getString("id") to "${it.getString("name")} · reste ${qtyText(it.getLong("qty")-it.getLong("returned"))} ${it.getString("unit")}"},required=true),field("Quantité retournée · unité d’origine"),CatalogField("Contrôle","TO_DECIDE",listOf("TO_DECIDE" to "À statuer · recommandé","QUARANTINE" to "Quarantaine","AVAILABLE" to "Bon état, non expiré · réintégrer")),reason()),"L’avoir est calculé sur le montant enregistré sur la ligne de vente, pas sur le catalogue actuel. Aucun remboursement n’est automatique."){v->val qty=parseQty(v[1]);val work: ()->Unit={repo.returnSaleLine(op,id,v[0],qty,v[2],v[3]);Unit};work}}
    fun openCredit() {val op=newId();val id=newId();ui.form=CatalogEditor("Avoir commercial sans retour",listOf(moneyField("Montant"),reason()),"La facture d’origine reste intacte. Aucun stock n’est ajouté."){v->val amount=parseMoney(v[0]);val work: ()->Unit={repo.creditSale(op,id,sid,amount,v[1]);Unit};work}}
    fun openRefund() {val op=newId();val id=newId();ui.form=CatalogEditor("Rembourser après avoir",listOf(moneyField("Montant",sale.getLong("refundable").toString()),method(!sale.isNull("customer") && "customer.advance" in rights),reason()),"Le montant est pré-rempli avec le remboursable actuel — après un retour, c’est le montant de l’avoir. Ajustez-le si le client ne reprend qu’une partie. Le plafond tient compte des paiements, avances et remboursements précédents."){v->val amount=parseMoney(v[0]);val work: ()->Unit={repo.refundSale(op,id,sid,amount,v[1],v[2]);Unit};work}}
    OpalineCard(Modifier.fillMaxWidth()) {
        JourneyCompactRow(sale.getString("invoice"),"Vente d’origine · ${moneyText(sale.getLong("total"))}") {
            JourneyActions(enabled=!busy,extra=buildList<Pair<String,()->Unit>> {
                if("sale.return" in rights && returnable.isNotEmpty())add("Enregistrer un retour" to {openReturn()})
                if("sale.refund" in rights)add("Émettre un avoir sans retour" to {openCredit()})
                if("sale.refund" in rights && sale.getLong("refundable")>0)add("Rembourser après avoir" to {openRefund()})
            })
        }
        JourneyCompactRow("Avoirs : ${moneyText(sale.getLong("credits"))}","Reste à payer : ${moneyText(sale.getLong("due"))} · Remboursable : ${moneyText(sale.getLong("refundable"))}")
        TextButton(enabled=!busy,onClick={commerce.read(CommerceQuery.Invoice(sid),{invoice->
            // VF-6 — le partage envoie le PDF du modèle choisi par la
            // boutique ; le texte enrichi ne reste qu'un repli si le
            // contexte de présentation n'est pas encore alimenté.
            val shop=commerce.workspace.invoiceShop.value;val colors=commerce.workspace.invoiceColors.value
            if(shop!=null && colors!=null)shareInvoicePdf(context,InvoiceDocument.compose(invoice,shop),commerce.workspace.invoiceTemplate.value,colors)
            else share(sale.getString("invoice"),commercialInvoiceText(invoice))
        },{ui.message=commercialError(it)})}){Text(androidx.compose.ui.res.stringResource(R.string.ui_75b9a2f2d02f))}
        if(sale.getLong("due")>0 && "payment.receive" in rights)TextButton(enabled=!busy,onClick={val op=newId();ui.form=CatalogEditor("Recevoir un règlement",listOf(moneyField("Montant"),method(),reason())){v->val amount=parseMoney(v[0]);val work: ()->Unit={repo.settle(op,sid,v[1],amount,v[2]);Unit};work}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_8cd1ab7c1278))}
        if(sale.getLong("due")>0 && !sale.isNull("customer") && "customer.advance" in rights)TextButton(enabled=!busy,onClick={val op=newId();val id=newId();ui.form=CatalogEditor("Utiliser l’avance disponible",listOf(moneyField("Montant"),reason()),"Aucun nouvel encaissement n’est créé."){v->val amount=parseMoney(v[0]);val work: ()->Unit={repo.applyCustomerAdvance(op,id,sid,amount,v[1]);Unit};work}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_a9c7d410e03b))}
        TextButton(onClick={ui.result=json("notes" to org.json.JSONArray(view.catalogRows("notes").filter {it.getString("sale")==sid}),"refunds" to org.json.JSONArray(view.catalogRows("refunds").filter {it.getString("sale")==sid}))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_b996a4672c71))}
    }
}


@Composable fun CommercialScreen(commerce: CommerceViewModel) {
    var newInternationalCustomer by remember {mutableStateOf(false)}
    val ui=commerce.workspace.commercial;val repo=commerce.repository;val busy=commerce.state.busy;val rights=repo.actor.permissions;val context=LocalContext.current
    fun refresh(){ui.attempted=true;if(!commerce.state.busy)commerce.read(CommerceQuery.Commercial,{ui.view=it},{ui.message=commercialError(it)})}
    fun submit(work: ()->Unit){if(commerce.state.busy)return;commerce.execute(work){outcome->
        if(outcome.commandSucceeded){if(ui.consumeCart){commerce.workspace.cart.value=emptyList();commerce.workspace.selectedCustomer.value=null;commerce.workspace.draftOp.value=newId();ui.consumeCart=false};ui.form?.clear();ui.form=null;ui.checkout?.clear();ui.checkout=null;ui.message="Opération enregistrée et tracée.";refresh()}
        else {ui.consumeCart=false;val text=commercialError(outcome.commandError ?: IllegalStateException("COMMERCIAL_FAILED"));ui.message=text;ui.form?.error=text;ui.checkout?.error=text}
    }}
    LaunchedEffect(busy){if(ui.view==null && !ui.attempted && !busy)refresh()}
    if(newInternationalCustomer)InternationalCustomerDialog(busy,onDismiss={newInternationalCustomer=false}) {name,phone,country,currency ->
        val op=newId();val id=newId();submit {repo.addInternationalCustomer(op,id,name,phone,country,currency);newInternationalCustomer=false;Unit}
    }
    val view=ui.view ?: JSONObject();val customers=view.catalogRows("customers");val sales=view.catalogRows("sales");val reservations=view.catalogRows("reservations");val today=LocalDate.now().toString()
    fun field(label: String,value: String="")=CatalogField(label,value,required=true)
    fun reason()=field("Motif / référence du constat")
    fun method(wallet: Boolean=false)=CatalogField("Moyen","CASH",listOf("CASH" to "Espèces","MOBILE_MONEY" to "Mobile Money · constat manuel","CARD" to "Carte · constat manuel","BANK" to "Virement · constat manuel")+if(wallet)listOf("WALLET" to "Conserver en avance client") else emptyList())
    fun share(title: String,text: String){val intent=Intent(Intent.ACTION_SEND).apply {type="text/plain";putExtra(Intent.EXTRA_SUBJECT,title);putExtra(Intent.EXTRA_TEXT,text)};context.startActivity(Intent.createChooser(intent,"Partager le document interne"))}
    fun advanceForm(c: JSONObject) {
        val cid=c.getString("id");val op=newId();val id=newId()
        ui.form=CatalogEditor("Avance client",listOf(moneyField("Montant"),method(),CatalogField("Action","DEPOSIT",listOf("DEPOSIT" to "Recevoir une avance","REFUND" to "Rembourser l’avance disponible")),reason()),"Une avance reçue entre en caisse une seule fois. Son utilisation ultérieure sur facture n’est pas un nouvel encaissement."){v->val amount=parseMoney(v[0]);val work: ()->Unit={repo.customerAdvance(op,id,cid,amount,v[1],v[2]=="REFUND",v[3]);Unit};work}
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        OpalinePageHeader("Clients","Soldes, avances et réservations : tout est calculé depuis les mouvements tracés, jamais saisi directement.")
        JourneyTiles(listOf("Clients","À recevoir","Avances","Réservations"),ui.tab.coerceIn(0,3),{ui.tab=it;ui.selected=null;ui.result=null})
        TextButton(enabled=!busy,onClick={refresh()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d7d646faaecb))}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(ui.message.isNotBlank())Text(ui.message,fontSize=12.sp)
        when(ui.tab.coerceIn(0,3)) {
            0 -> {
                OpalineField(ui.query,{ui.query=it},"Nom ou téléphone")
                if("customers.write" in rights)JourneyAdd("Ajouter un client",!busy){newInternationalCustomer=true}
                val currentClient=customers.firstOrNull {it.getString("id")==ui.selected}
                val clientList: @Composable ()->Unit = {
                StockRows(customers.filter {("${it.getString("name")} ${it.catalogText("phone")}").contains(ui.query,true)},{it.getString("id")},{"${it.getString("name")} · dette ${moneyText(it.getLong("debt"))}\nAvance disponible ${moneyText(it.getLong("walletAvailable"))}"}){ui.selected=it.getString("id")}
                }
                val clientDetails: @Composable ()->Unit = {
                customers.firstOrNull {it.getString("id")==ui.selected}?.let {c->
                    // Fiche client — patron « fiche visiteur » (même structure
                    // que la fiche fournisseur) : identité, actions rapides,
                    // synthèse Dette / Avance, coordonnées, dernières
                    // opérations (ventes + mouvements d'avance, triés par
                    // date décroissante), boutons Modifier + Nouvelle vente.
                    // Données : customers (debt, walletAvailable,
                    // credit_limit), sales (invoice, at, net_total, due,
                    // credits) et walletEntries (kind, amount, at, reason).
                    val cid=c.getString("id")
                    val active=c.optInt("active",1)!=0
                    val phone=c.catalogText("phone")
                    val address=c.catalogText("address")
                    val country=c.catalogText("country")
                    val currencyCode=c.catalogText("currency")
                    val currencyBadge=currencyBadgeLabel(currencyCode)
                    val kindLabel=if(c.catalogText("kind")=="BUSINESS")"Entreprise" else "Particulier"
                    val badges=buildList {
                        if(currencyBadge.isNotBlank())add(Triple(currencyBadge,Color(0xFFF59E0B),Color(0xFF111827)))
                        add(Triple(kindLabel,Color(0xFFDBEAFE),Color(0xFF1E40AF)))
                        add(Triple(if(active)"Actif" else "Archivé",if(active)Color(0xFF22C55E) else Color(0xFFEF4444),Color(0xFF111827)))
                    }
                    var operationDetail by remember(cid) {mutableStateOf<FicheOperation?>(null)}
                    val salePairs=sales.filter {it.optString("customer")==cid}.map {sale ->
                        sale.catalogText("at") to FicheOperation(
                            label="${shortDateFr(sale.catalogText("at").take(10))} · Vente ${sale.getString("invoice")}",
                            amount=sale.getLong("net_total"),
                            detailTitle="Vente ${sale.getString("invoice")}",
                            detailLines=listOfNotNull(
                                "Date : ${formatDateFr(sale.catalogText("at").take(10))}",
                                "Total net : ${moneyText(sale.getLong("net_total"))}",
                                "Reste à payer : ${moneyText(sale.getLong("due"))}",
                                "Avoirs : ${moneyText(sale.getLong("credits"))}"
                            ),
                            primaryActionLabel="Voir la vente",
                            onPrimaryAction={ui.tab=1;ui.selected=sale.getString("id")})
                    }
                    val walletPairs=view.catalogRows("walletEntries").filter {it.getString("customer")==cid}.map {entry ->
                        val kind=entry.getString("kind")
                        entry.catalogText("at") to FicheOperation(
                            label="${shortDateFr(entry.catalogText("at").take(10))} · ${customerWalletLabel(kind)}",
                            amount=entry.getLong("amount"),
                            detailTitle=customerWalletLabel(kind),
                            detailLines=listOfNotNull(
                                "Date : ${formatDateFr(entry.catalogText("at").take(10))}",
                                "Montant : ${moneyText(entry.getLong("amount"))}",
                                entry.catalogText("reason").takeIf {it.isNotBlank()}?.let {"Motif : $it"}
                            ))
                    }
                    val operations=(salePairs+walletPairs).sortedByDescending {it.first}.take(8).map {it.second}
                    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        // 1. En-tête : titre + crayon Modifier. Pas de flèche
                        // retour ici : la fiche client s'affiche dans la
                        // liste (ou à côté sur tablette), on la quitte en
                        // choisissant un autre client.
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            Text("Fiche client",Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.Bold)
                            if("customers.write" in rights)IconButton(enabled=!busy,onClick={ui.customerForm=c}){Icon(Icons.Filled.Edit,"Modifier le client")}
                        }
                        // 2. Carte identité.
                        FicheIdentityCard(
                            avatar={
                                Box(Modifier.size(64.dp).clip(CircleShape).background(ficheAvatarColor(cid)),contentAlignment=Alignment.Center) {
                                    Text(supplierInitials(c.getString("name")),color=Color.White,fontWeight=FontWeight.Bold,fontSize=20.sp)
                                }
                            },
                            name=c.getString("name"),location=country,badges=badges)
                        // 3. Actions rapides.
                        FicheQuickActions(phone,address)
                        // 4. Synthèse : Dette / Avance disponible (montants réels, devise boutique).
                        FicheSummaryCards("Dette",c.getLong("debt"),"Avance",c.getLong("walletAvailable"))
                        Text("Plafond : ${moneyText(c.getLong("credit_limit"))}",fontSize=12.sp)
                        // 5. Coordonnées.
                        FicheSectionTitle("Coordonnées")
                        FicheCoordCard(buildList {
                            if(phone.isNotBlank())add(FicheCoord(R.drawable.ic_phone,phone))
                            if(address.isNotBlank())add(FicheCoord(R.drawable.ic_pin,address))
                            if(currencyCode.isNotBlank())add(FicheCoord(R.drawable.ic_cash,"Monnaie de travail : ${currencyLongLabel(currencyCode)}"))
                            if(c.catalogText("email").isNotBlank())add(FicheCoord(R.drawable.ic_mail,c.catalogText("email")))
                        })
                        if(c.catalogText("notes").isNotBlank())OpalineCard(Modifier.fillMaxWidth(),density=OpalineCardDensity.COMPACT) {
                            Text("Notes",fontSize=12.sp,fontWeight=FontWeight.Bold)
                            Text(c.catalogText("notes"),fontSize=13.sp)
                        }
                        // 6. Dernières opérations.
                        FicheSectionTitle("Dernières opérations")
                        if(operations.isEmpty())Text("Aucune opération enregistrée.",style=MaterialTheme.typography.bodySmall)
                        else Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            operations.forEach {op -> FicheOperationRow(op) {operationDetail=op} }
                        }
                        // 7. Boutons en bas : Modifier + Nouvelle vente.
                        if("sale.validate" in rights || "customers.write" in rights)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            if("customers.write" in rights)OutlinedButton(enabled=!busy,onClick={ui.customerForm=c},modifier=Modifier.weight(1f)){Text(androidx.compose.ui.res.stringResource(R.string.ui_87a19d69d8ea))}
                            if("sale.validate" in rights)Button(enabled=!busy,onClick={
                                if(commerce.workspace.cart.value.isNotEmpty() && commerce.workspace.selectedCustomer.value!=cid)
                                    ui.message="Un panier existe pour un autre client. Terminez-le ou videz-le avant de changer de client."
                                else {commerce.workspace.selectedCustomer.value=cid;commerce.workspace.navigateTo(1)}
                            },modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=JourneyGreen,contentColor=Color.White)){Text("Nouvelle vente")}
                        }
                        // Actions secondaires (conservées) : avance, dépassement, relevé, mouvements, archivage.
                        if("customer.advance" in rights)TextButton(enabled=!busy,onClick={advanceForm(c)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_7616d56fb116))}
                        if("customers.write" in rights)TextButton(enabled=!busy,onClick={val op=newId();val id=newId();ui.form=CatalogEditor("Demander un dépassement exceptionnel",listOf(moneyField("Plafond supplémentaire"),dateField("Valable jusqu’au",today),reason()),"Une demande n’autorise rien tant qu’elle n’est pas approuvée. L’autorisation sera utilisable sur une seule vente."){v->val extra=parseMoney(v[0]);val work: ()->Unit={repo.creditRequest(op,id,cid,extra,v[1],v[2]);Unit};work}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_495eda212258))}
                        TextButton(enabled=!busy,onClick={if(!commerce.state.busy)commerce.read(CommerceQuery.Statement(cid),{ui.result=it},{ui.message=commercialError(it)})}){Text(androidx.compose.ui.res.stringResource(R.string.ui_223655732948))}
                        TextButton(onClick={ui.result=json("customer" to c.getString("name"),"walletEntries" to org.json.JSONArray(view.catalogRows("walletEntries").filter {it.getString("customer")==cid}))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_13742ba927fe))}
                        if("customers.write" in rights) {
                            val action=if(active) "Archiver le client" else "Réactiver le client"
                            JourneyActions(enabled=!busy,extra=listOf(action to {
                                val op=newId()
                                val detail=if(active) "Ce client ne sera plus proposé pour les nouvelles opérations. Les factures, réservations et soldes existants restent consultables." else "Ce client sera de nouveau proposé pour les nouvelles opérations."
                                ui.form=CatalogEditor(action,listOf(reason()),"${c.catalogText("name")} · $detail") { v -> {
                                    repo.saveCustomerProfile(op,cid,c.optLong("revision",0),c.catalogText("name"),c.catalogText("kind").ifBlank {"INDIVIDUAL"},
                                        c.catalogText("phone"),c.catalogText("address"),c.catalogText("notes"),c.getLong("credit_limit"),!active,v[0],email=c.catalogText("email"));Unit
                                }}
                            }))
                        }
                    }
                    operationDetail?.let {op -> FicheOperationDialog(op) {operationDetail=null} }
                }
                }
                val clientMode=tabletWorkbenchMode()
                if(clientMode==2)TabletListDetail(clientMode,currentClient!=null,"Sélectionnez un client pour consulter son dossier.",clientList,clientDetails)
                else {clientList();clientDetails()}
                if("credit.approve" in rights) {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_8705b163627f),fontWeight=FontWeight.Bold)
                    StockRows(view.catalogRows("requests").filter {it.getString("status")=="REQUESTED"},{it.getString("id")},{"${it.getString("name")} · +${moneyText(it.getLong("extra_limit"))}"}){request->val op=newId();ui.form=CatalogEditor("Décision du propriétaire",listOf(CatalogField("Décision","APPROVE",listOf("APPROVE" to "Approuver","REJECT" to "Refuser")),reason())){v->{repo.decideCreditRequest(op,request.getString("id"),request.getLong("revision"),v[0]=="APPROVE",v[1]);Unit}}}
                }
            }
            1 -> {
                val due=sales.filter {it.getLong("due")>0}
                Text("Reste à recevoir au total : ${moneyText(due.sumOf {it.getLong("due")})}",fontWeight=FontWeight.Bold)
                if(due.isEmpty())OpalineHelp(text="Aucun client ne doit rien pour le moment. Les ventes à crédit et les soldes partiels apparaîtront ici.")
                StockRows(due,{it.getString("id")},{"${it.getString("invoice")} · ${it.getString("customer_name")}\nNet ${moneyText(it.getLong("net_total"))} · dû ${moneyText(it.getLong("due"))}"}){ui.selected=it.getString("id")}
                // VF-4: the after-sales card follows the SELECTED sale, not the
                // receivables list — a fully paid sale arriving from its
                // invoice sheet (retour, avoir, remboursement) shows its card
                // here even though it owes nothing.
                sales.firstOrNull {it.getString("id")==ui.selected}?.let {sale->SaleAftercareCard(commerce,sale)}
            }
            2 -> {
                val holders=customers.filter {it.getLong("wallet")>0}
                if(holders.isEmpty())OpalineHelp(text="Aucune avance client en cours. Recevez une avance depuis la fiche d’un client, onglet « Clients ».")
                StockRows(holders,{it.getString("id")},{"${it.getString("name")}\nAvance ${moneyText(it.getLong("wallet"))} · disponible ${moneyText(it.getLong("walletAvailable"))}"}){ui.selected=it.getString("id")}
                holders.firstOrNull {it.getString("id")==ui.selected}?.let {c->
                    val cid=c.getString("id")
                    OpalineCard(Modifier.fillMaxWidth()) {
                        Text(c.getString("name"),fontWeight=FontWeight.Bold)
                        Text("Avance reçue : ${moneyText(c.getLong("wallet"))} · encore disponible : ${moneyText(c.getLong("walletAvailable"))}")
                        if("customer.advance" in rights)TextButton(enabled=!busy,onClick={advanceForm(c)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_7616d56fb116))}
                        TextButton(onClick={ui.result=json("customer" to c.getString("name"),"walletEntries" to org.json.JSONArray(view.catalogRows("walletEntries").filter {it.getString("customer")==cid}))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_13742ba927fe))}
                    }
                }
            }
            3 -> {
                if("customer.reserve" in rights && commerce.workspace.cart.value.isNotEmpty())Button(enabled=!busy,onClick={
                    val lines=commerce.workspace.cart.value.map {it.copy()};val draftId=commerce.workspace.draftOp.value;val op=newId();val id=newId()
                    ui.form=CatalogEditor("Réserver le panier",listOf(CatalogField("Client",choices=customers.filter {it.optInt("active",1)==1}.map {it.getString("id") to it.getString("name")},required=true),dateField("Retrait prévu",today),moneyField("Acompte reçu maintenant","0"),method(),reason()),"Le stock devient réservé, pas vendu. L’acompte est affecté à cette réservation. L’expiration ne libère rien sans décision."){v->val deposit=parseMoney(v[2]);ui.consumeCart=true;val work: ()->Unit={repo.reserveCustomerStock(op,id,v[0],v[1],lines,deposit,v[3],v[4],draftId);Unit};work}
                }){Text(androidx.compose.ui.res.stringResource(R.string.ui_dfb8da850ccc))}
                fun changeStatus(reservation: JSONObject,cancel: Boolean) {
                    val status=reservation.getString("status")
                    val choices=listOf("CONFIRMED" to "Confirmer","READY" to "Prête à retirer","EXPIRED" to "Déclarer expirée et libérer").filter {(next,_) ->
                        ReservationLifecycle.allows(status,next) && (next!="EXPIRED" || reservation.getString("pickup")<today)
                    }
                    if(!cancel && choices.isEmpty())return
                    val op=newId();val id=reservation.getString("id");val revision=reservation.getLong("revision")
                    val fields=if(cancel)listOf(reason()) else listOf(CatalogField("Décision",choices.first().first,choices,required=true),reason())
                    ui.form=CatalogEditor(if(cancel)"Annuler la réservation" else "État de la réservation",fields,
                        if(cancel)"Le stock réservé sera libéré selon son état. L’acompte n’est pas remboursé automatiquement." else "La décision sera inscrite au journal."){v ->
                        {repo.changeReservation(op,id,revision,if(cancel)"CANCELLED" else v[0],v.last());Unit}
                    }
                }
                reservations.forEach {reservation ->key(reservation.getString("id")) {
                    val id=reservation.getString("id");val status=reservation.getString("status")
                    val open={ui.selected=id}
                    JourneyCompactRow(reservation.getString("name"),"${reservationLabel(status)} · Retrait ${reservation.getString("pickup")} · Acompte ${moneyText(reservation.getLong("deposit"))}",onOpen=open) {
                        JourneyInfo(onClick=open)
                        if("customer.reserve" in rights && ReservationLifecycle.open(status))JourneyActions(enabled=!busy,
                            onEdit=if(status!="READY" || reservation.getString("pickup")<today)({changeStatus(reservation,false)}) else null,
                            onRemove={changeStatus(reservation,true)},removeLabel="Annuler",editLabel="Changer l’état")
                    }
                }}
                reservations.firstOrNull {it.getString("id")==ui.selected}?.let {reservation ->
                    val id=reservation.getString("id");val status=reservation.getString("status")
                    if("customer.reserve" in rights) {
                        if(ReservationLifecycle.open(status)) {
                            Button(enabled=!busy && "sale.validate" in rights,onClick={val lines=reservation.catalogRows("lines").map {CartLine(it.getString("supply"),it.getString("name"),it.getString("unit"),it.getLong("quantity"),it.getLong("unit_price"),it.catalogRows("packs").map {pack ->SalePackSlice.read(pack)})};ui.checkout=CommercialCheckout(lines,reservation.getString("customer"),id,reservation.getLong("deposit"))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_0173abe268c0))}
                        }
                        if(ReservationLifecycle.allows(status,"REFUNDED") && "sale.refund" in rights && "customer.advance" in rights && reservation.getLong("deposit")>0)TextButton(enabled=!busy,onClick={val op=newId();ui.form=CatalogEditor("Rembourser l’acompte en espèces",listOf(reason()),"Le remboursement utilise l’avance encore disponible et la caisse ouverte. Il n’est pas automatique à l’annulation."){v->{repo.changeReservation(op,id,reservation.getLong("revision"),"REFUNDED",v[0]);Unit}}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_05d8ea16cf6e))}
                    }
                    val storedLines=reservation.catalogRows("lines")
                    val formats=storedLines.flatMap {it.catalogRows("packs")}.distinctBy {it.getString("group")}
                    if(formats.isNotEmpty())JourneyCompactRow("Conditionnements réservés",formats.joinToString(" · "){"${it.getString("entered")} ${it.getString("label")}"})
                    OpalineHelp(label="Contenu réservé",text=storedLines.joinToString("\n"){"${it.getString("name")} · ${qtyText(it.getLong("quantity"))} ${it.getString("unit")}"})
                }
            }
        }
        ui.result?.let {result->OpalineHelp(label="Détails du document et historique",text=result.toString(2));TextButton(onClick={share("Document interne",result.toString(2))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d28df0ff7649))}}
    }
    ui.form?.let {form->CatalogEditorDialog(form,busy,{if(ui.form===form){form.clear();ui.form=null}},{submit(it)})}
    ui.customerForm?.let {customer ->
        CustomerFormDialog(customer,onDismiss={ui.customerForm=null}) {name,kind,phone,address,notes,limit,reason,country,currency,email ->
            val cid=customer.getString("id");val op=newId()
            ui.customerForm=null
            submit {repo.saveCustomerProfile(op,cid,customer.optLong("revision",0),name,kind,phone,address,notes,limit,customer.optInt("active",1)!=0,reason,country,currency,email);Unit}
        }
    }
    // The advanced checkout dialog is hosted once by MainActivity: it is
    // opened from "Vendre" (finalization) and from here (reservation pickup).
}

/**
 * Fournisseurs, volet « après » (maquette fournisseurs-comptes) : les
 * cartes de synthèse, le regroupement par pays, les avatars à initiales
 * et les badges de solde vivent ici, branchés sur les soldes réels.
 *
 * Devises : le grand livre est mono-devise — les achats sont en XAF
 * (CHECK purchase_supply_details.currency='XAF') et les écritures du
 * compte fournisseur ne portent aucune devise. Les deux totaux et les
 * badges s'affichent donc dans la devise de la boutique
 * (LocaleSettingsHolder.currencySymbol, FCFA par défaut), jamais dans
 * une devise de démonstration ; la « devise habituelle » de la fiche
 * reste une information de travail, pas la devise du solde.
 * Solde : achats + écritures signées (PAYMENT/CREDIT négatifs,
 * INVOICE/REFUND/ADJUSTMENT positifs — FinancialIntegrity
 * .supplierSigned). Positif = dette, négatif = avance versée.
 * Suppression : aucun DELETE n'existe pour les fournisseurs (trigger
 * supplier_no_delete, CATALOG_ARCHIVE_REQUIRED) — « Supprimer » ouvre
 * l'archivage traçable avec motif ; l'historique est conservé.
 */
internal fun supplierInitials(name: String): String {
    val words=name.trim().split(Regex("\\s+")).filter {it.isNotBlank()}
    return when {
        words.size>=2 -> "${words[0].first()}${words[1].first()}".uppercase(java.util.Locale.FRENCH)
        words.size==1 -> words[0].take(2).uppercase(java.util.Locale.FRENCH)
        else -> "?"
    }
}

/** Couleur d'avatar stable par fournisseur, dérivée de l'identifiant (jamais du solde ni du nom affiché). */
internal fun supplierAvatarColor(id: String): Color {
    val palette=listOf(Color(0xFF2563EB),Color(0xFF7C3AED),Color(0xFF4F46E5),Color(0xFF0D9488),Color(0xFFDB2777),Color(0xFFEA580C),Color(0xFF0891B2),Color(0xFF15803D))
    return palette[Math.floorMod(id.hashCode(),palette.size)]
}

/** Montant compact façon maquette (« 1,2 M FCFA ») ; sous un million, le format exact habituel. */
internal fun compactMoneyText(n: Long): String {
    val abs=Math.abs(n)
    if(abs<1_000_000L)return moneyText(n)
    val formatted=String.format(java.util.Locale.FRANCE,"%.1f",abs/1_000_000.0).removeSuffix(",0")
    return "$formatted M ${LocaleSettingsHolder.currencySymbol}"
}

/** Cartes de synthèse (maquette « après ») : totaux calculés depuis les soldes réels, en devise de la boutique. */
@Composable internal fun SupplierSummaryCards(totalDue: Long,totalAdvances: Long) {
    FicheSummaryCards("Total dû",totalDue,"Avances",totalAdvances)
}

// ---------------------------------------------------------------------------
// Patron « fiche visiteur » (fiche fournisseur, fiche client, fiche employé…)
// ---------------------------------------------------------------------------
//
// Structure commune, adaptée aux vraies données de chaque fiche (maquette
// fiche-fournisseur-reference.png) :
//   1. en-tête : flèche retour + titre + crayon Modifier ;
//   2. carte identité : visuel (avatar à initiales ou photo), nom, ligne
//      « ville · pays », badges (devise de travail, statut) ;
//   3. actions rapides : Appeler / WhatsApp / Itinéraire, selon les données ;
//   4. deux cartes de synthèse côte à côte (montants réels, devise boutique) ;
//   5. section « Coordonnées » ;
//   6. section « Dernières opérations » (chevron > = détail de l'opération) ;
//   7. boutons en bas : « Modifier » (contour) + action principale (plein).
// Les écrans gardent leurs décisions propres (ex. employés : Bento & tiroirs)
// : le patron ne porte que l'organisation, jamais le contenu décidé ailleurs.
// Les montants sont toujours en devise de la boutique (grand livre
// mono-devise) — jamais en devise de démonstration.

/** Couleur d'avatar stable par fiche, dérivée de l'identifiant. */
internal fun ficheAvatarColor(id: String): Color = supplierAvatarColor(id)

/** Badge devise court façon maquette (« XAF · FCFA ») ; le symbole vient de
 * CountryPresets (XAF → FCFA). Vide quand la devise n'est pas renseignée. */
internal fun currencyBadgeLabel(code: String): String {
    if(code.isBlank())return ""
    val symbol=CountryPresets.currencies.firstOrNull {it.code==code}?.symbol.orEmpty()
    return if(symbol.isBlank())code else "$code · $symbol"
}

/** Libellé long façon maquette (« XAF · Franc CFA (FCFA) »). */
internal fun currencyLongLabel(code: String): String {
    if(code.isBlank())return "Non renseignée"
    val label=CountryPresets.currencies.firstOrNull {it.code==code}?.label.orEmpty()
    return if(label.isBlank())code else "$code · $label"
}

/** Date courte façon maquette (« 28 nov. ») depuis une date ISO (AAAA-MM-JJ). */
internal fun shortDateFr(isoDate: String): String {
    if(isoDate.isBlank())return "—"
    return runCatching {
        java.time.LocalDate.parse(isoDate).format(java.time.format.DateTimeFormatter.ofPattern("d MMM",java.util.Locale.FRANCE))
    }.getOrDefault(isoDate)
}

/** Libellé d'une écriture du compte fournisseur (supplier_account_entries.kind). */
internal fun supplierEntryLabel(kind: String): String = when(kind) {
    "PAYMENT" -> "Paiement"
    "CREDIT" -> "Avoir"
    "REFUND" -> "Remboursement"
    "INVOICE" -> "Dette antérieure"
    "ADJUSTMENT" -> "Ajustement"
    else -> kind
}

/** Libellé d'un mouvement d'avance client (customer_wallet.kind). */
internal fun customerWalletLabel(kind: String): String = when(kind) {
    "DEPOSIT" -> "Avance reçue"
    "APPLY" -> "Avance utilisée"
    "REFUND" -> "Avance remboursée"
    "RETURN_CREDIT" -> "Avoir retour"
    else -> kind
}

internal fun ficheDial(context: android.content.Context,phone: String) {
    val number=phone.trim()
    if(number.isBlank())return
    runCatching {context.startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:$number")))}
}

/**
 * WhatsApp : wa.me exige le numéro international en chiffres, sans « + »
 * ni espaces. Les numéros de l'app sont internationaux (les formulaires
 * fournisseur et client imposent l'indicatif du pays) ; un numéro sans
 * indicatif ouvrirait un chat vers un numéro incomplet — WhatsApp le
 * signale avant tout envoi, rien ne part sans confirmation.
 */
internal fun ficheWhatsApp(context: android.content.Context,phone: String) {
    val digits=phone.filter {it.isDigit()}
    if(digits.isBlank())return
    runCatching {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://wa.me/$digits")))}
}

/** Itinéraire : recherche d'adresse (geo:0,0?q=…) — l'app de cartes choisie par l'utilisateur s'ouvre. */
internal fun ficheItinerary(context: android.content.Context,address: String) {
    val query=address.trim()
    if(query.isBlank())return
    runCatching {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q=${Uri.encode(query)}")))}
}

private data class FicheQuickAction(val label: String,val icon: Int,val onClick: ()->Unit)

/**
 * Actions rapides du patron : boutons circulaires avec libellé, affichés
 * selon les données disponibles — Appeler et WhatsApp exigent un téléphone,
 * Itinéraire exige une adresse. Aucune action n'est affichée sans donnée.
 */
@Composable internal fun FicheQuickActions(phone: String,address: String) {
    val context=LocalContext.current
    val c=MaterialTheme.colorScheme
    val actions=buildList {
        if(phone.isNotBlank()) {
            add(FicheQuickAction("Appeler",R.drawable.ic_phone) {ficheDial(context,phone)})
            add(FicheQuickAction("WhatsApp",R.drawable.ic_whatsapp) {ficheWhatsApp(context,phone)})
        }
        if(address.isNotBlank())add(FicheQuickAction("Itinéraire",R.drawable.ic_navigation) {ficheItinerary(context,address)})
    }
    if(actions.isEmpty())return
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
        actions.forEach {action ->
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(c.primaryContainer)
                    .semantics {contentDescription=action.label}
                    .clickable(onClick=action.onClick),contentAlignment=Alignment.Center) {
                    Icon(painterResource(action.icon),action.label,Modifier.size(26.dp),tint=c.onPrimaryContainer)
                }
                Text(action.label,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Carte identité du patron : visuel fourni par l'appelant (avatar à
 * initiales ou photo), nom en gras, ligne « ville · pays » avec icône lieu,
 * badges (triplets libellé / fond / texte, style maquette).
 */
@Composable internal fun FicheIdentityCard(avatar: @Composable ()->Unit,name: String,location: String,
    badges: List<Triple<String,Color,Color>>) {
    val c=MaterialTheme.colorScheme
    OpalineCard(Modifier.fillMaxWidth(),density=OpalineCardDensity.COMPACT) {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            avatar()
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(name,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
                if(location.isNotBlank())Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    Icon(painterResource(R.drawable.ic_pin),null,Modifier.size(14.dp),tint=c.onSurfaceVariant)
                    Text(location,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(badges.isNotEmpty())FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    badges.forEach {badge ->
                        Surface(shape=RoundedCornerShape(50),color=badge.second) {
                            Text(badge.first,Modifier.padding(horizontal=10.dp,vertical=4.dp),color=badge.third,fontWeight=FontWeight.Bold,fontSize=12.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cartes de synthèse du patron (maquette) : à gauche le montant dû
 * (orange/brun, portefeuille), à droite les avances (vert, pièces),
 * toujours dans la devise de la boutique.
 */
@Composable internal fun FicheSummaryCards(leftLabel: String,leftAmount: Long,rightLabel: String,rightAmount: Long) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Surface(Modifier.weight(1f),shape=RoundedCornerShape(16.dp),color=Color(0xFFB45309)) {
            Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_wallet),null,Modifier.size(28.dp),tint=Color.White)
                Column(Modifier.weight(1f)) {
                    Text(leftLabel,color=Color.White,fontSize=13.sp)
                    Text(moneyText(leftAmount),color=Color.White,fontWeight=FontWeight.Bold,fontSize=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        Surface(Modifier.weight(1f),shape=RoundedCornerShape(16.dp),color=Color(0xFF15803D)) {
            Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_cash),null,Modifier.size(28.dp),tint=Color.White)
                Column(Modifier.weight(1f)) {
                    Text(rightLabel,color=Color.White,fontSize=13.sp)
                    Text(moneyText(rightAmount),color=Color.White,fontWeight=FontWeight.Bold,fontSize=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable internal fun FicheSectionTitle(text: String) {
    Text(text,fontSize=20.sp,fontWeight=FontWeight.Bold)
}

internal data class FicheCoord(val icon: Int,val text: String)

/** Section « Coordonnées » du patron : une carte, une ligne par donnée, séparées par un filet. */
@Composable internal fun FicheCoordCard(rows: List<FicheCoord>) {
    if(rows.isEmpty())return
    val c=MaterialTheme.colorScheme
    OpalineCard(Modifier.fillMaxWidth(),density=OpalineCardDensity.COMPACT) {
        rows.forEachIndexed {index,row ->
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(painterResource(row.icon),null,Modifier.size(20.dp),tint=c.onSurfaceVariant)
                Text(row.text,Modifier.weight(1f),fontSize=14.sp)
            }
            if(index<rows.lastIndex)HorizontalDivider(color=c.outlineVariant)
        }
    }
}

/**
 * Une ligne de « Dernières opérations » : libellé déjà composé
 * (« 28 nov. · Paiement » ou « Achat · FAC-12 »), montant signé en devise
 * boutique, et le détail complet ouvert par le chevron.
 */
internal data class FicheOperation(val label: String,val amount: Long,val detailTitle: String,
    val detailLines: List<String>,val primaryActionLabel: String?=null,val onPrimaryAction: (()->Unit)?=null)

@Composable internal fun FicheOperationRow(operation: FicheOperation,onOpen: ()->Unit) {
    val c=MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().clickable(onClickLabel="Ouvrir ${operation.detailTitle}",onClick=onOpen),
        shape=RoundedCornerShape(10.dp),color=c.surfaceVariant) {
        Row(Modifier.padding(horizontal=10.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(c.primaryContainer),contentAlignment=Alignment.Center) {
                Icon(painterResource(R.drawable.ic_calendar),null,Modifier.size(20.dp),tint=c.onPrimaryContainer)
            }
            Text(operation.label,Modifier.weight(1f),fontSize=14.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(moneyText(operation.amount),fontWeight=FontWeight.SemiBold,fontSize=14.sp,maxLines=1)
            Text("›",fontSize=20.sp,color=c.onSurfaceVariant)
        }
    }
}

/** Détail d'une opération (chevron >) : date, type, montant, référence et motif — jamais de montant inventé. */
@Composable internal fun FicheOperationDialog(operation: FicheOperation,onClose: ()->Unit) {
    val primaryAction=operation.onPrimaryAction
    val primaryLabel=operation.primaryActionLabel
    OpalineDialog(onDismissRequest=onClose,title={Text(operation.detailTitle)},
        text={Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            operation.detailLines.forEach {Text(it,fontSize=13.sp)}
        }},
        confirmButton={if(primaryAction!=null && primaryLabel!=null)Button(onClick={primaryAction();onClose()}){Text(primaryLabel)} else TextButton(onClick=onClose){Text("Fermer")}},
        dismissButton=if(primaryAction!=null)({TextButton(onClick=onClose){Text("Fermer")}}) else null)
}

// ---------------------------------------------------------------------------

/**
 * Carte fournisseur compacte (maquette « après ») : avatar à initiales,
 * nom, « ville · téléphone », badge de solde, menu ⋮ (Appeler, Modifier,
 * Supprimer / Réactiver). Toucher la carte ouvre la fiche ; le ⋮ et le
 * badge ne propagent pas le toucher à la carte. Toucher le badge
 * bascule entre montant compact et montant exact.
 */
@Composable internal fun SupplierDirectoryCard(supplier: JSONObject,balance: Long?,exactShown: Boolean,onToggleExact: ()->Unit,
    onOpen: ()->Unit,canCall: Boolean,onCall: ()->Unit,canEdit: Boolean,onEdit: ()->Unit,canRemove: Boolean,onRemove: ()->Unit,removeLabel: String,busy: Boolean) {
    val c=MaterialTheme.colorScheme
    val hasMenu=canCall || canEdit || canRemove
    Surface(Modifier.fillMaxWidth().clickable(onClickLabel="Ouvrir ${supplier.getString("name")}",onClick=onOpen),shape=RoundedCornerShape(16.dp),color=c.surfaceVariant) {
        Row(Modifier.padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(supplierAvatarColor(supplier.getString("id"))),contentAlignment=Alignment.Center) {
                Text(supplierInitials(supplier.getString("name")),color=Color.White,fontWeight=FontWeight.Bold,fontSize=20.sp)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(supplier.getString("name"),style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    Icon(painterResource(R.drawable.ic_pin),null,Modifier.size(14.dp),tint=c.onSurfaceVariant)
                    Text((listOf(supplier.catalogText("city"),supplier.catalogText("phone")).filter {it.isNotBlank()} +
                        if(supplier.optInt("archived")==1)listOf("Archivé") else emptyList()).joinToString(" · "),
                        style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(balance!=null && balance!=0L) {
                    val due=balance>0
                    val label=if(exactShown) {
                        if(due)"Dû ${moneyText(balance)}" else "Avance ${moneyText(-balance)}"
                    } else {
                        if(due)"Dû ${compactMoneyText(balance)}" else "Avance ${compactMoneyText(-balance)}"
                    }
                    Surface(onClick=onToggleExact,shape=RoundedCornerShape(50),color=if(due)Color(0xFFF59E0B) else Color(0xFF22C55E)) {
                        Text(label,Modifier.padding(horizontal=10.dp,vertical=4.dp),color=Color(0xFF111827),fontWeight=FontWeight.Bold,fontSize=12.sp)
                    }
                }
            }
            if(hasMenu) {
                VerticalDivider(Modifier.height(48.dp),color=c.outlineVariant)
                JourneyActions(enabled=!busy,
                    onEdit=if(canEdit)onEdit else null,
                    onRemove=if(canRemove)onRemove else null,
                    removeLabel=removeLabel,
                    extra=if(canCall)listOf("Appeler" to onCall) else emptyList())
            }
        }
    }
}

/** Filtre de la liste fournisseurs : pays, statut de solde, archivés. Appliqué en direct ; « Réinitialiser » efface tout. */
@Composable internal fun SupplierFilterDialog(countries: List<String>,country: String,onCountry: (String)->Unit,
    showBalance: Boolean,balanceFilter: Int,onBalanceFilter: (Int)->Unit,
    showArchived: Boolean,onShowArchived: (Boolean)->Unit,onReset: ()->Unit,onDismiss: ()->Unit) {
    OpalineDialog(onDismissRequest=onDismiss,title={Text("Filtrer les fournisseurs")},text={
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            AccessChoice("Pays",listOf("" to "Tous les pays")+countries.map {it to it},country,onCountry)
            if(showBalance) {
                Text("Solde",fontWeight=FontWeight.SemiBold)
                listOf(0 to "Tous les soldes",1 to "Avec une dette",2 to "Avec une avance",3 to "Soldés").forEach {(value,label) ->
                    Row(Modifier.fillMaxWidth().clickable {onBalanceFilter(value)},verticalAlignment=Alignment.CenterVertically) {
                        RadioButton(selected=balanceFilter==value,onClick={onBalanceFilter(value)})
                        Text(label)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("Afficher les fournisseurs archivés",Modifier.weight(1f))
                Switch(showArchived,{onShowArchived(it)})
            }
        }
    },confirmButton={Button(onClick=onDismiss){Text("Appliquer")}},
    dismissButton={TextButton(onClick=onReset){Text("Réinitialiser")}})
}

/**
 * Fournisseurs (R1, page 17): the supplier sheet is a commercial current
 * account (SUP-001) — identity, products, invoices, lots, payments, advances
 * and balance in one destination, instead of split between the catalogue
 * (sheets) and the old Clients & ventes (accounts).
 */
@Composable fun SuppliersScreen(commerce: CommerceViewModel) {
    val ui=commerce.workspace.suppliers;val repo=commerce.repository;val busy=commerce.state.busy;val rights=repo.actor.permissions;val context=LocalContext.current
    fun refresh(){if(!commerce.state.busy)commerce.read(CommerceQuery.SupplierWorkspace,{(catalog,commercial) -> ui.catalogView=catalog;ui.commercialView=commercial;ui.message=""},{ui.message=commercialError(it)})}
    fun submit(work: ()->Unit){if(commerce.state.busy)return;commerce.execute(work){outcome->
        if(outcome.commandSucceeded){ui.form?.clear();ui.form=null;ui.message="Opération enregistrée et tracée.";refresh()}
        else {val text=commercialError(outcome.commandError ?: IllegalStateException("COMMERCIAL_FAILED"));ui.message=text;ui.form?.error=text}
    }}
    LaunchedEffect(busy){if(!ui.attempted && !busy){ui.attempted=true;refresh()}}
    val catalog=ui.catalogView ?: JSONObject();val commercial=ui.commercialView ?: JSONObject()
    fun field(label: String,value: String="")=CatalogField(label,value,required=true)
    fun reason()=field("Motif / référence du constat")
    fun method()=CatalogField("Moyen","CASH",listOf("CASH" to "Espèces","MOBILE_MONEY" to "Mobile Money · constat manuel","CARD" to "Carte · constat manuel","BANK" to "Virement · constat manuel"))
    fun share(title: String,text: String){val intent=Intent(Intent.ACTION_SEND).apply {type="text/plain";putExtra(Intent.EXTRA_SUBJECT,title);putExtra(Intent.EXTRA_TEXT,text)};context.startActivity(Intent.createChooser(intent,"Partager le document interne"))}
    var supplierSearch by remember {mutableStateOf("")}
    var showArchived by remember {mutableStateOf(false)}
    var filterOpen by remember {mutableStateOf(false)}
    var filterCountry by remember {mutableStateOf("")}
    var filterBalance by remember {mutableStateOf(0)}
    var infoSupplier by remember {mutableStateOf<JSONObject?>(null)}
    var exactAmountId by remember {mutableStateOf<String?>(null)}
    // Soldes réels par fournisseur (vue commerciale) : le solde est un
    // montant unique en devise de la boutique. Positif = dette,
    // négatif = avance versée. Sans « supplier.accounts », la vue
    // commerciale ne porte aucun fournisseur : synthèse et badges sont
    // alors masqués, la liste reste consultable.
    val canSeeAccounts="supplier.accounts" in rights
    val accountsById=commercial.catalogRows("suppliers").associateBy {it.getString("id")}
    val totalDue=accountsById.values.filter {it.getLong("balance")>0}.fold(0L){sum,row -> Math.addExact(sum,row.getLong("balance"))}
    val totalAdvances=accountsById.values.filter {it.getLong("balance")<0}.fold(0L){sum,row -> Math.addExact(sum,-row.getLong("balance"))}
    val filterCountries=catalog.catalogRows("suppliers").map {it.catalogText("country")}.filter {it.isNotBlank()}.distinct().sorted()
    fun callSupplier(phone: String) {
        val number=phone.trim()
        if(number.isBlank())return
        runCatching {context.startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:$number")))}
    }
    fun archiveSupplier(s: JSONObject) {
        val op=newId();val id=s.getString("id");val old=s.optInt("archived")==1
        ui.form=CatalogEditor(if(old)"Réactiver le fournisseur" else "Supprimer le fournisseur",listOf(field("Motif")),"L’historique et les quantités existantes sont conservés."){v->{repo.archiveCatalog(op,"SUPPLIER",id,!old,v[0]);Unit}}
    }
    fun supplierForm(s: JSONObject?=null) {
        ui.supplierFormInitial=s;ui.supplierFormOpen=true
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        // En-tête (maquette « après ») : titre + icône Actualiser (↻) en
        // haut à droite — l'icône remplace le lien texte « Actualiser ».
        val c=MaterialTheme.colorScheme
        val phoneWidth=LocalOpalineWindowWidth.current<600.dp
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text("Fournisseurs",Modifier.weight(1f),fontSize=if(phoneWidth)28.sp else 32.sp,lineHeight=37.sp,fontWeight=FontWeight.Bold)
            IconButton(enabled=!busy,onClick={refresh()}){Icon(Icons.Filled.Refresh,"Actualiser")}
        }
        Text("Fiches, comptes et avances au même endroit : le solde est calculé par les mouvements, jamais saisi.",fontSize=12.sp,lineHeight=19.sp,
            color=c.onSurfaceVariant,maxLines=if(phoneWidth)1 else Int.MAX_VALUE,
            overflow=if(phoneWidth)TextOverflow.Ellipsis else TextOverflow.Clip)
        JourneyTiles(listOf("Fiches","Comptes & avances"),ui.tab.coerceIn(0,1),{ui.tab=it;ui.result=null})
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(ui.message.isNotBlank())Text(ui.message,fontSize=12.sp)
        when(ui.tab.coerceIn(0,1)) {
            0 -> {
                val suppliers=catalog.catalogRows("suppliers")
                val selected=suppliers.firstOrNull {it.getString("id")==ui.ficheSelected}
                if(selected==null) {
                    // Recherche + filtre (maquette « après ») : la loupe
                    // cherche nom / téléphone / ville ; l'entonnoir ouvre
                    // pays, statut de solde et archivés.
                    OutlinedTextField(value=supplierSearch,onValueChange={supplierSearch=it},
                        modifier=Modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(10.dp),
                        placeholder={Text("Nom, téléphone ou ville")},
                        leadingIcon={Icon(Icons.Filled.Search,"Rechercher")},
                        trailingIcon={Row(verticalAlignment=Alignment.CenterVertically) {
                            VerticalDivider(Modifier.height(24.dp),color=c.outlineVariant)
                            IconButton(onClick={filterOpen=true}){Icon(painterResource(R.drawable.ic_sliders),"Filtrer les fournisseurs")}
                        }},
                        colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=c.primary,unfocusedBorderColor=c.outline,
                            focusedContainerColor=c.surface,unfocusedContainerColor=c.surfaceVariant.copy(alpha=0.28f)))
                    if(filterCountry.isNotBlank() || filterBalance!=0 || showArchived)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text("Filtres actifs",Modifier.weight(1f),fontSize=12.sp,color=c.onSurfaceVariant)
                        TextButton(onClick={filterCountry="";filterBalance=0;showArchived=false}){Text("Effacer les filtres")}
                    }
                    // Synthèse (maquette « après ») : dettes positives
                    // d'un côté, avances (soldes négatifs) de l'autre.
                    if(canSeeAccounts)SupplierSummaryCards(totalDue,totalAdvances)
                    val effectiveBalanceFilter=if(canSeeAccounts)filterBalance else 0
                    val matches=suppliers.filter {supplier ->
                        val balance=accountsById[supplier.getString("id")]?.getLong("balance")
                        (showArchived || supplier.optInt("archived")==0) &&
                        (supplierSearch.trim().isBlank() || listOf("name","phone","city").any {supplier.catalogText(it).contains(supplierSearch.trim(),ignoreCase=true)}) &&
                        (filterCountry.isBlank() || supplier.catalogText("country")==filterCountry) &&
                        when(effectiveBalanceFilter) {
                            1 -> balance!=null && balance>0
                            2 -> balance!=null && balance<0
                            3 -> balance!=null && balance==0L
                            else -> true
                        }
                    }
                    if(matches.isEmpty())Text("Aucun fournisseur correspondant.",style=MaterialTheme.typography.bodySmall)
                    // Regroupement par pays (maquette « après ») : pays
                    // alphabétiques, « Pays non renseigné » en dernier ;
                    // dans un pays, les plus grosses dettes d'abord, puis
                    // le nom. Le pays vient de supplier_profiles.country
                    // (nom français stocké, ex. « Cameroun », « Chine »).
                    val grouped=matches.groupBy {it.catalogText("country").ifBlank {"Pays non renseigné"}}
                    grouped.keys.sortedWith(compareBy({it=="Pays non renseigné"},{it.lowercase(java.util.Locale.FRENCH)})).forEach {country ->
                        Text(country,fontSize=20.sp,fontWeight=FontWeight.Bold)
                        grouped.getValue(country).sortedWith(compareByDescending<JSONObject> {accountsById[it.getString("id")]?.getLong("balance") ?: Long.MIN_VALUE}.thenBy {it.getString("name").lowercase(java.util.Locale.FRENCH)}).forEach {supplier ->key(supplier.getString("id")) {
                            val id=supplier.getString("id")
                            val phone=supplier.catalogText("phone")
                            SupplierDirectoryCard(supplier,accountsById[id]?.getLong("balance"),exactAmountId==id,{exactAmountId=if(exactAmountId==id)null else id},
                                onOpen={ui.ficheSelected=id},
                                canCall=phone.isNotBlank(),onCall={callSupplier(phone)},
                                canEdit="buy.write" in rights,onEdit={supplierForm(supplier)},
                                // archiveCatalog SUPPLIER exige « buy.write »
                                // (command() refuse sinon) : l'ancien menu,
                                // branché sur « catalog.write », affichait
                                // une action vouée à échouer sans ce droit.
                                canRemove="buy.write" in rights,onRemove={archiveSupplier(supplier)},
                                removeLabel=if(supplier.optInt("archived")==1)"Réactiver" else "Supprimer",
                                busy=busy)
                        }}
                    }
                    // FAB vert « + » (maquette « après ») : le gros bouton
                    // « + Ajouter un fournisseur » disparaît. La page
                    // défile dans le conteneur du shell (OpalineViewport,
                    // page 17 non bornée) : le cercle se place en bas à
                    // droite du contenu, visible dès que la liste tient à
                    // l'écran — voir rapport pour le vrai flottement.
                    if("buy.write" in rights)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                        Box(Modifier.size(56.dp).clip(CircleShape).background(JourneyGreen)
                            .semantics {contentDescription="Ajouter un fournisseur"}
                            .clickable(enabled=!busy){supplierForm()},contentAlignment=Alignment.Center) {
                            Text("+",color=Color.White,fontSize=28.sp,fontWeight=FontWeight.Bold)
                        }
                    }
                } else {
                    // Fiche fournisseur — patron « fiche visiteur » (maquette
                    // fiche-fournisseur-reference.png) branché sur les vraies
                    // données : solde du compte (commercial.suppliers),
                    // écritures (commercial.supplierEntries) et achats
                    // (catalog.supplies). Les achats n'ont pas de date en
                    // base (purchase_supply_details n'en porte pas) : leurs
                    // lignes montrent la facture au lieu d'une date — aucune
                    // date n'est inventée.
                    val sid=selected.getString("id")
                    val archived=selected.optInt("archived")==1
                    val account=commercial.catalogRows("suppliers").firstOrNull {it.getString("id")==sid}
                    val balance=account?.getLong("balance") ?: 0L
                    val phone=selected.catalogText("phone")
                    val location=listOf(selected.catalogText("city"),selected.catalogText("country")).filter {it.isNotBlank()}.joinToString(" · ")
                    val addressLine=listOf(selected.catalogText("address"),selected.catalogText("city"),selected.catalogText("country")).filter {it.isNotBlank()}.joinToString(", ")
                    val currencyCode=selected.catalogText("currency")
                    val currencyBadge=currencyBadgeLabel(currencyCode)
                    val badges=buildList {
                        if(currencyBadge.isNotBlank())add(Triple(currencyBadge,Color(0xFFF59E0B),Color(0xFF111827)))
                        add(Triple(if(archived)"Archivé" else "Actif",if(archived)Color(0xFFEF4444) else Color(0xFF22C55E),Color(0xFF111827)))
                    }
                    var operationDetail by remember(sid) {mutableStateOf<FicheOperation?>(null)}
                    // Écritures du compte (datées, les plus récentes d'abord
                    // — supplierEntries est déjà trié par rowid DESC) puis
                    // achats (sans date, les plus récents d'abord).
                    val entryOps=commercial.catalogRows("supplierEntries").filter {it.getString("supplier")==sid}.map {entry ->
                        val kind=entry.getString("kind")
                        FicheOperation(
                            label="${shortDateFr(entry.catalogText("at").take(10))} · ${supplierEntryLabel(kind)}",
                            amount=entry.getLong("amount"),
                            detailTitle=supplierEntryLabel(kind),
                            detailLines=listOfNotNull(
                                "Date : ${formatDateFr(entry.catalogText("at").take(10))}",
                                "Montant : ${moneyText(entry.getLong("amount"))}",
                                entry.catalogText("reference").takeIf {it.isNotBlank()}?.let {"Référence : $it"},
                                entry.catalogText("reason").takeIf {it.isNotBlank()}?.let {"Motif : $it"},
                                entry.catalogText("order_id").takeIf {it.isNotBlank()}?.let {"Commande liée : $it"}
                            ))
                    }
                    val purchaseOps=catalog.catalogRows("supplies").filter {it.catalogText("supplier_id")==sid && !it.isNull("purchase_amount")}.map {supply ->
                        FicheOperation(
                            label="Achat · ${supply.catalogText("supplier_invoice").ifBlank {"sans facture"}}",
                            amount=supply.getLong("purchase_amount"),
                            detailTitle="Achat",
                            detailLines=listOfNotNull(
                                "Produit : ${supply.getString("name")}",
                                "Montant : ${moneyText(supply.getLong("purchase_amount"))}",
                                supply.catalogText("supplier_invoice").takeIf {it.isNotBlank()}?.let {"Facture : $it"},
                                "Date : non enregistrée pour cet achat."
                            ))
                    }
                    val operations=(entryOps+purchaseOps).take(8)
                    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        // 1. En-tête : retour + titre + crayon Modifier.
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            IconButton(onClick={ui.ficheSelected=null}){Icon(Icons.Filled.ArrowBack,"Retour aux fournisseurs")}
                            Text("Fiche fournisseur",Modifier.weight(1f),fontSize=28.sp,lineHeight=37.sp,fontWeight=FontWeight.Bold)
                            if("buy.write" in rights)IconButton(enabled=!busy,onClick={supplierForm(selected)}){Icon(Icons.Filled.Edit,"Modifier le fournisseur")}
                        }
                        // 2. Carte identité.
                        FicheIdentityCard(
                            avatar={
                                Box(Modifier.size(64.dp).clip(CircleShape).background(supplierAvatarColor(sid)),contentAlignment=Alignment.Center) {
                                    Text(supplierInitials(selected.getString("name")),color=Color.White,fontWeight=FontWeight.Bold,fontSize=20.sp)
                                }
                            },
                            name=selected.getString("name"),location=location,badges=badges)
                        // 3. Actions rapides.
                        FicheQuickActions(phone,addressLine)
                        // 4. Synthèse : Dû / Avances (solde réel, devise boutique).
                        if(canSeeAccounts && account!=null) {
                            FicheSummaryCards("Dû",if(balance>0)balance else 0L,"Avances",if(balance<0)-balance else 0L)
                            Text(when {
                                balance<0 -> "Il vous doit ${moneyText(-balance)} de marchandises (avances versées)."
                                balance>0 -> "Vous lui devez ${moneyText(balance)}."
                                else -> "Compte à jour."
                            },fontWeight=FontWeight.SemiBold)
                        }
                        // 5. Coordonnées.
                        FicheSectionTitle("Coordonnées")
                        FicheCoordCard(buildList {
                            if(phone.isNotBlank())add(FicheCoord(R.drawable.ic_phone,phone))
                            if(selected.catalogText("address").isNotBlank())add(FicheCoord(R.drawable.ic_pin,selected.catalogText("address")))
                            if(currencyCode.isNotBlank())add(FicheCoord(R.drawable.ic_cash,"Monnaie de travail : ${currencyLongLabel(currencyCode)}"))
                            if(selected.catalogText("email").isNotBlank())add(FicheCoord(R.drawable.ic_mail,selected.catalogText("email")))
                        })
                        // Profil commercial (§19) : ce qui est renseigné s'affiche, en clair.
                        listOfNotNull(
                            CatalogPresets.supplierKinds.firstOrNull {it.first==selected.catalogText("kind")}?.second,
                            selected.catalogText("contact").takeIf {it.isNotBlank()}?.let {"Personne-ressource : $it"},
                            selected.catalogText("lead_days").takeIf {it.isNotBlank()}?.let {"Délai habituel : $it jour(s)"},
                            selected.catalogText("terms").takeIf {it.isNotBlank()}?.let {"Conditions : $it"},
                            selected.catalogText("notes").takeIf {it.isNotBlank()}
                        ).takeIf {it.isNotEmpty()}?.let {lines ->
                            OpalineCard(Modifier.fillMaxWidth(),density=OpalineCardDensity.COMPACT) {
                                lines.forEach {Text(it,fontSize=13.sp)}
                            }
                        }
                        // 6. Dernières opérations.
                        FicheSectionTitle("Dernières opérations")
                        if(operations.isEmpty())Text("Aucune opération enregistrée.",style=MaterialTheme.typography.bodySmall)
                        else Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            operations.forEach {op -> FicheOperationRow(op) {operationDetail=op} }
                        }
                        // 7. Boutons en bas : Modifier + Nouvelle opération.
                        if("buy.write" in rights && !archived)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(enabled=!busy,onClick={supplierForm(selected)},modifier=Modifier.weight(1f)){Text(androidx.compose.ui.res.stringResource(R.string.ui_87a19d69d8ea))}
                            Button(enabled=!busy,onClick={commerce.workspace.openSupply(false,supplier=sid)},modifier=Modifier.weight(1f),
                                colors=ButtonDefaults.buttonColors(containerColor=JourneyGreen,contentColor=Color.White)){Text("Nouvelle opération")}
                        }
                        // Actions secondaires (conservées) : réception, avance, archivage.
                        if("buy.write" in rights && "receive.validate" in rights && !archived)TextButton(enabled=!busy,onClick={commerce.workspace.openSupply(true,supplier=sid)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_48c44716690a))}
                        if(canSeeAccounts && account!=null && "supplier.accounts" in rights)TextButton(enabled=!busy,onClick={val op=newId();val receipt=newId();val id=sid;ui.form=CatalogEditor("Verser une avance au fournisseur",listOf(moneyField("Montant"),field("Référence unique du document"),method(),reason(),CatalogField("Origine du paiement","CAPITAL",fundingSourceOptions,required=true)),"L’avance est un paiement versé avant la livraison. Le solde du fournisseur devient négatif — il vous doit des marchandises — et se résorbe par le calcul au fil des achats."){v->val amount=parseMoney(v[0]);val work: ()->Unit={repo.supplierAccountMove(op,receipt,id,"PAYMENT",amount,v[1],v[2],v[3],fundingSource=v[4]);Unit};work}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_06f94da9664f))}
                        if("buy.write" in rights)TextButton(enabled=!busy,onClick={archiveSupplier(selected)}){Text(if(archived)"Réactiver" else "Supprimer")}
                    }
                    // VF-5 (d): documents du fournisseur — inchangés.
                    AttachmentsSection(commerce,catalog.catalogRows("attachments"),"SUPPLIER",sid,null,
                        "Documents du fournisseur","Document fournisseur · facture, pro forma, catalogue…","buy.write" in rights,busy,1200,false) {refresh()}
                    OpalineHelp(text="Les anciens noms libres ne sont pas fusionnés automatiquement. Le détail des mouvements est dans l’onglet « Comptes & avances ».")
                    operationDetail?.let {op -> FicheOperationDialog(op) {operationDetail=null} }
                }
            }
            1 -> if("supplier.accounts" in rights) {
                val accounts=commercial.catalogRows("suppliers")
                StockRows(accounts,{it.getString("id")},{"${it.getString("name")} · solde connu ${moneyText(it.getLong("balance"))}\nAchats sans montant connu : ${it.getLong("unknownPurchaseCount")}"}){ui.accountSelected=it.getString("id")}
                accounts.firstOrNull {it.getString("id")==ui.accountSelected}?.let {supplier->
                    val id=supplier.getString("id");val balance=supplier.getLong("balance")
                    OpalineCard(Modifier.fillMaxWidth()) {
                        Text(supplier.getString("name"),fontWeight=FontWeight.Bold)
                        if(balance<0)Text("Avance versée : ce fournisseur vous doit ${moneyText(-balance)} de marchandises. Elle se résorbe au fil des achats, par le calcul du solde.")
                        else Text("Solde à payer au fournisseur : ${moneyText(balance)} (achats connus moins paiements et avoirs).")
                        TextButton(enabled=!busy,onClick={val op=newId();val receipt=newId();ui.form=CatalogEditor("Compte fournisseur",listOf(CatalogField("Mouvement","PAYMENT",listOf("PAYMENT" to "Paiement sortant · aussi pour verser une avance","CREDIT" to "Avoir fournisseur reçu","REFUND" to "Remboursement reçu","INVOICE" to "Dette antérieure non déjà saisie","ADJUSTMENT" to "Ajustement débiteur justifié")),moneyField("Montant"),field("Référence unique du document"),method(),reason(),CatalogField("Origine du paiement","CAPITAL",fundingSourceOptions,required=true)),"Les achats avec montant connu sont déjà comptés. Ne ressaisissez pas leur facture. Un paiement versé avant la livraison devient une avance : le solde devient négatif et se résorbe aux achats suivants. Les dettes antérieures et ajustements exigent le droit propriétaire."){v->val amount=parseMoney(v[1]);val work: ()->Unit={repo.supplierAccountMove(op,receipt,id,v[0],amount,v[2],v[3],v[4],fundingSource=v[5]);Unit};work}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_e715903e859b))}
                        TextButton(enabled=!busy,onClick={val op=newId();val receipt=newId();ui.form=CatalogEditor("Verser une avance au fournisseur",listOf(moneyField("Montant"),field("Référence unique du document"),method(),reason(),CatalogField("Origine du paiement","CAPITAL",fundingSourceOptions,required=true)),"L’avance est un paiement versé avant la livraison. Le solde du fournisseur devient négatif — il vous doit des marchandises — et se résorbe par le calcul au fil des achats."){v->val amount=parseMoney(v[0]);val work: ()->Unit={repo.supplierAccountMove(op,receipt,id,"PAYMENT",amount,v[1],v[2],v[3],fundingSource=v[4]);Unit};work}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_06f94da9664f))}
                        TextButton(onClick={ui.result=json("supplier" to supplier,"entries" to org.json.JSONArray(commercial.catalogRows("supplierEntries").filter {it.getString("supplier")==id}))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_96bc87e8d5ba))}
                        if("credit.approve" in rights && "cash.use" in rights && "cash.read" in rights) {
                            commercial.catalogRows("supplierEntries").filter {it.getString("supplier")==id && it.getString("id").startsWith("pay:") && it.getString("kind")=="PAYMENT" && it.optInt("cash_linked")==0 && it.optInt("funding_linked")==0}.forEach {entry ->
                                TextButton(enabled=!busy,onClick={
                                    val op=newId();val paymentId=entry.getString("id")
                                    ui.form=CatalogEditor("Rapprocher ce paiement avec la caisse actuelle",listOf(reason()),"Après contrôle uniquement : ce paiement fournisseur ancien n’a pas de mouvement de caisse lié. La sortie sera inscrite dans votre caisse ouverte, sans modifier la dette fournisseur ni une caisse clôturée. Si une correction manuelle existe déjà, annulez et faites-la vérifier."){v ->
                                        val work: ()->Unit={repo.reconcileSupplyPayment(op,paymentId,v[0]);Unit};work
                                    }
                                }){Text("Rapprocher le paiement de ${moneyText(-entry.getLong("amount"))} · ${entry.catalogText("at")}")}
                            }
                        }
                    }
                }
            } else OpalineHelp(text="Votre profil ne permet pas la consultation des comptes fournisseurs. Les fiches restent dans l’onglet « Fiches ».")
        }
        ui.result?.let {result->OpalineHelp(label="Détails du document et historique",text=result.toString(2));TextButton(onClick={share("Document interne",result.toString(2))}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d28df0ff7649))}}
    }
    if(filterOpen)SupplierFilterDialog(filterCountries,filterCountry,{filterCountry=it},
        canSeeAccounts,filterBalance,{filterBalance=it},
        showArchived,{showArchived=it},
        onReset={filterCountry="";filterBalance=0;showArchived=false;filterOpen=false},
        onDismiss={filterOpen=false})
    // ⓘ : informations du fournisseur AVEC Modifier et Supprimer — les
    // deux actions sont aussi dans le menu ⋮ de la liste et dans la fiche.
    infoSupplier?.let {info ->
        val archived=info.optInt("archived")==1
        val balance=accountsById[info.getString("id")]?.getLong("balance")
        OpalineDialog(onDismissRequest={infoSupplier=null},title={Text(info.getString("name"))},text={
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                listOfNotNull(
                    info.catalogText("phone").takeIf {it.isNotBlank()},
                    info.catalogText("address").takeIf {it.isNotBlank()},
                    listOf(info.catalogText("country"),info.catalogText("city")).filter {it.isNotBlank()}.joinToString(" · ").takeIf {it.isNotBlank()},
                    info.catalogText("email").takeIf {it.isNotBlank()},
                    CatalogPresets.supplierKinds.firstOrNull {it.first==info.catalogText("kind")}?.second,
                    CatalogPresets.supplierCurrencies.firstOrNull {it.first==info.catalogText("currency")}?.second?.let {"Devise habituelle : $it"},
                    info.catalogText("contact").takeIf {it.isNotBlank()}?.let {"Personne-ressource : $it"},
                    info.catalogText("lead_days").takeIf {it.isNotBlank()}?.let {"Délai habituel : $it jour(s)"},
                    info.catalogText("terms").takeIf {it.isNotBlank()}?.let {"Conditions : $it"},
                    when {
                        !canSeeAccounts -> "Solde : non visible avec ce profil."
                        balance==null -> "Solde : aucun compte trouvé."
                        balance<0 -> "Avance versée : ${moneyText(-balance)} de marchandises à recevoir."
                        balance>0 -> "Dette : ${moneyText(balance)} à payer."
                        else -> "Compte à jour."
                    }
                ).forEach {Text(it,fontSize=13.sp)}
            }
        },confirmButton={if("buy.write" in rights)Button(enabled=!busy,onClick={infoSupplier=null;supplierForm(info)}){Text("Modifier")} else TextButton(onClick={infoSupplier=null}){Text("Fermer")}},
        dismissButton=if("buy.write" in rights)({TextButton(enabled=!busy,onClick={infoSupplier=null;archiveSupplier(info)}){Text(if(archived)"Réactiver" else "Supprimer",color=MaterialTheme.colorScheme.error)}}) else null)
    }
    ui.form?.let {form->CatalogEditorDialog(form,busy,{if(ui.form===form){form.clear();ui.form=null}},{submit(it)})}
    if(ui.supplierFormOpen)SupplierFormDialog(
        title=if(ui.supplierFormInitial==null)"Nouveau fournisseur" else "Modifier le fournisseur",
        initial=ui.supplierFormInitial,
        extended=true,
        onDismiss={ui.supplierFormOpen=false;ui.supplierFormInitial=null}
    ) {result ->
        val initial=ui.supplierFormInitial;val op=newId();val id=initial?.getString("id") ?: newId()
        ui.supplierFormOpen=false;ui.supplierFormInitial=null
        submit {repo.saveSupplier(op,id,result.name,result.phone.ifBlank {null},result.address.ifBlank {null},result.notes.ifBlank {null},"Fiche fournisseur",
            result.country,result.kind,result.currency,result.contact,result.city,result.leadDays,result.terms,result.email);Unit}
    }
}

fun commercialInvoiceText(invoice: JSONObject): String=buildString {
    appendLine("BOUTIK · FACTURE INTERNE NON FISCALE")
    appendLine(invoice.optString("invoice"));appendLine("Date : ${invoice.optString("at")}")
    appendLine("Magasin : ${invoice.optString("store")}")
    val customer=invoice.opt("customer")
    val customerName=when(customer) {
        is JSONObject -> customer.optString("name").ifBlank { "Client identifié" }
        is String -> customer.ifBlank { "Anonyme · ${invoice.optString("sale")}" }
        else -> "Anonyme · ${invoice.optString("sale")}"
    }
    appendLine("Client : $customerName")
    appendLine()
    invoice.catalogRows("lines").forEach {line->
        appendLine("${line.optString("name")} · ${qtyText(if(line.has("qty")) line.getLong("qty") else line.optLong("qtyMilli"))} ${line.optString("unit")}")
        appendLine("  Montant : ${moneyText(line.optLong("amount"))}")
    }
    appendLine();appendLine("TOTAL : ${moneyText(invoice.optLong("total"))}")
    appendLine("Réglé à l’émission : ${moneyText(invoice.optLong("paid"))}")
    appendLine("Dont avance : ${moneyText(invoice.optLong("advanceApplied"))}")
    appendLine("Reste à l’émission : ${moneyText(invoice.optLong("due"))}")
    appendLine("Document d’origine conservé. Les règlements et avoirs ultérieurs sont des pièces liées distinctes.")
}

internal fun reservationLabel(status: String): String = when(status) {
    "CREATED" -> "Créée"
    "CONFIRMED" -> "Confirmée"
    "READY" -> "Prête à retirer"
    "CANCELLED" -> "Annulée"
    "EXPIRED" -> "Expirée"
    "COLLECTED" -> "Retirée"
    "REFUNDED" -> "Remboursée"
    else -> status
}
