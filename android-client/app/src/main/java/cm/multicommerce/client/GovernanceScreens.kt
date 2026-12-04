package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.LocalDate

class InvoiceProfileDraft {
    val template=mutableStateOf(InvoiceTemplate.entries.first().name)
    val name=mutableStateOf("");val company=mutableStateOf("");val address=mutableStateOf("");val city=mutableStateOf("");val phone=mutableStateOf("");val reason=mutableStateOf("")
    var loaded=false;var revision=-1L;var dirty by mutableStateOf(false)
    fun clear(){template.value=InvoiceTemplate.entries.first().name;name.value="";company.value="";address.value="";city.value="";phone.value="";reason.value="";loaded=false;revision=-1;dirty=false}
}
class GovernanceWorkspace {
    val invoiceDraft=InvoiceProfileDraft()
    var operating by mutableStateOf<JSONObject?>(null)
    var invoice by mutableStateOf<JSONObject?>(null)
    var references by mutableStateOf<JSONObject?>(null)
    var form by mutableStateOf<CatalogEditor?>(null)
    var tab by mutableIntStateOf(0)
    var selected by mutableStateOf<String?>(null)
    var message by mutableStateOf("")
    fun clear(){invoiceDraft.clear();operating=null;invoice=null;references=null;form?.clear();form=null;tab=0;selected=null;message=""}
}
fun governanceError(e: Throwable): String=when(e.message) {
    "INVOICE_PROFILE_LOCKED" -> "Ce profil est verrouillé. Le propriétaire doit le déverrouiller avec un motif."
    "INVOICE_PROFILE_REVISION","EXPENSE_REVISION","REFERENCE_REVISION" -> "Cette fiche a changé. Actualisez avant de réessayer."
    "INVOICE_PROFILE_NAME" -> "Renseignez le nom commercial avant de verrouiller."
    "EXPENSE_USE_DEDICATED_VOID" -> "Annulez cette dépense depuis Dépenses réelles afin de traiter aussi ses paiements."
    "EXPENSE_VOID" -> "Cette dépense a déjà été annulée."
    "EXPENSE_DUE_INVALID" -> "Cette date ne correspond pas à une échéance de la règle."
    "EXPENSE_SALARY_AUTOMATIC" -> "La ligne « Salaires » est calculée automatiquement depuis les fiches employés : modifiez les salaires dans la fiche de chaque employé, jamais ici."
    "EXPENSE_PAYMENT_FUTURE" -> "Un paiement constaté ne peut pas être daté dans le futur."
    "DOCUMENT_SIZE" -> "Choisissez un fichier non vide de 8 Mio maximum."
    "DOCUMENT_TYPE" -> "Formats acceptés : PDF, texte UTF-8 et CSV UTF-8."
    "DOCUMENT_SIGNATURE","DOCUMENT_UTF8" -> "Le contenu du fichier ne correspond pas au format accepté."
    "DOCUMENT_HASH_MISMATCH" -> "L’intégrité de ce document n’est pas confirmée. Il ne sera pas ouvert."
    "OWNER_REQUIRED" -> "Seul le propriétaire peut déverrouiller ce profil."
    else -> commercialError(e)
}

@Composable fun OperatingPanel(commerce: CommerceViewModel) {
    val ui=commerce.workspace.governance;val repo=commerce.repository;val busy=commerce.state.busy;val rights=repo.actor.permissions
    val canWrite="cost.write" in rights
    fun refresh(){commerce.read(CommerceQuery.Operating,{ui.operating=it},{ui.message=governanceError(it)})}
    fun submit(work: ()->Unit){commerce.execute(work){result ->
        if(result.commandSucceeded){ui.form?.clear();ui.form=null;ui.message="Opération enregistrée et journalisée.";refresh()}
        else {val text=governanceError(result.commandError ?: IllegalStateException("OPERATION_FAILED"));ui.message=text;ui.form?.error=text}
    }}
    fun field(label: String,value: String="",required: Boolean=true)=CatalogField(label,value,required=required)
    fun money(label: String,value: String="")=CatalogField(label,value,kind=FieldKind.MONEY,required=true)
    fun date(label: String,value: String)=CatalogField(label,value,kind=FieldKind.DATE,required=true)
    fun method()=CatalogField("Moyen de paiement","CASH",listOf("CASH" to "Espèces","MOBILE_MONEY" to "Mobile Money","CARD" to "Carte","BANK" to "Virement"),required=true)
    fun ruleForm(old: JSONObject?=null) {
        val id=old?.getString("id") ?: newId();val op=newId();val rev=old?.getLong("revision") ?: -1
        ui.form=CatalogEditor(if(old==null)"Configurer une charge" else "Modifier la charge prévue",listOf(
            field("Libellé · ex. loyer",old?.optString("label").orEmpty()),
            CatalogField("Catégorie",old?.optString("category") ?: "Loyer",listOf("Loyer","Électricité","Eau","Internet","Transport","Entretien","Autre").map {it to it},required=true),
            money("Montant prévu",old?.optString("amount") ?: "0"),
            CatalogField("Périodicité",old?.optString("cadence") ?: "MONTHLY",listOf("ONCE" to "Une fois","MONTHLY" to "Chaque mois","QUARTERLY" to "Chaque trimestre","YEARLY" to "Chaque année"),required=true),
            date("Première échéance",old?.optString("first_due") ?: LocalDate.now().toString()),
            CatalogField("Périmètre",old?.optString("scope") ?: "STORE",listOf("STORE" to "Cette boutique")+if("cost.company.write" in rights)listOf("COMPANY" to "Charge commune payée par cette boutique") else emptyList(),required=true),
            CatalogField("État",if(old?.optInt("active",1)==0)"NO" else "YES",listOf("YES" to "Active","NO" to "Archivée"),required=true),field("Motif",if(old==null)"Configuration initiale" else "")
        ),"Une prévision ne crée ni dépense réelle ni sortie d’argent. Les échéances sont calculées depuis la première date, sans décalage après février. Une charge commune reste comptée une seule fois dans la boutique qui la paie ; la ventilation entre boutiques reste une opération explicite. La catégorie « Salaires » ne se configure plus ici : elle est calculée automatiquement depuis les fiches employés."){v ->
            val amount=parseMoney(v[2]);val work: ()->Unit={repo.saveOperatingRule(op,id,rev,v[0],v[1],amount,v[3],v[4],v[5],v[6]=="YES",v[7]);Unit};work
        }
    }
    fun expenseForm(occurrence: JSONObject?=null) {
        val id=newId();val op=newId();val due=occurrence?.getString("due") ?: LocalDate.now().toString();val day=LocalDate.parse(due)
        val rule=occurrence?.getString("rule")
        ui.form=CatalogEditor("Enregistrer une dépense réelle",listOf(
            field("Libellé",occurrence?.optString("label").orEmpty()),money("Montant réel",occurrence?.optString("amount").orEmpty()),
            date("Échéance",due),date("Période couverte · début",day.withDayOfMonth(1).toString()),date("Période couverte · fin",day.withDayOfMonth(day.lengthOfMonth()).toString()),
            field("Référence du justificatif","",false),money("Payé maintenant · 0 si non payé","0"),method(),date("Date du paiement",LocalDate.now().toString()),field("Motif","Dépense d’exploitation")
        ),"Le montant réel entre une seule fois dans les charges réelles. Seul le montant payé crée une sortie de caisse. Les justificatifs peuvent être ajoutés ensuite depuis la dépense. Une période clôturée ne peut pas être modifiée. La ligne « Salaires & charges de personnel » ne se saisit pas ici : elle est calculée depuis les fiches employés."){v ->
            val amount=parseMoney(v[1]);val paid=parseMoney(v[6]);val work: ()->Unit={repo.recordOperatingExpense(op,id,rule,v[2],v[0],amount,v[3],v[4],v[5],paid,v[7],v[8],v[9]);Unit};work
        }
    }
    LaunchedEffect(repo.actor.store){refresh()}
    val view=ui.operating ?: JSONObject()
    var dailyExpanded by remember {mutableStateOf(false)}
    var otherExpanded by remember {mutableStateOf(true)}
    /** Volet « Employés Bento & Salaires » : boîte ⓘ du détail des
     * salaires de la ligne automatique. */
    var salaryDialog by remember {mutableStateOf(false)}
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_f81193bd87f5),style=MaterialTheme.typography.titleLarge)
        Text(androidx.compose.ui.res.stringResource(R.string.ui_9f355787d7ad))
        Row {TextButton(enabled=!busy,onClick={refresh()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_d7d646faaecb))};if(canWrite)TextButton(enabled=!busy,onClick={expenseForm()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3fbd98bf1948))}}
        OpalineTabs(listOf("Configuration","Échéances","Dépenses réelles"),ui.tab,{ui.tab=it;ui.selected=null})
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        OpalineError(ui.message)
        when(ui.tab) {
            0 -> {
                if(canWrite)Button(enabled=!busy,onClick={ruleForm()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_8156559774c1))}
                // Modification n° 4 — salaires : ligne automatique visible
                // ici, et anciennes règles manuelles rappelées comme
                // historique (non comptées, sans échéance).
                // Volet « Employés Bento & Salaires » : ⓘ ouvre le détail
                // par salarié ; alerte non bloquante quand aucun salaire
                // n'est défini nulle part.
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("Salaires & charges de personnel (calculé) : ${moneyText(view.optLong("salaryMonthlyTotal"))} / mois",fontSize=12.sp,modifier=Modifier.weight(1f))
                    JourneyInfo {salaryDialog=true}
                }
                if(salaryDialog)SalaryBreakdownDialog(view.optJSONArray("salaryBreakdown") ?: org.json.JSONArray(),view.optLong("salaryMonthlyTotal")) {salaryDialog=false}
                if(!view.optBoolean("hasAnySalary",true))NoSalaryAlert()
                Text("Calculé depuis les fiches employés. Les autres lignes de salaire que vous créez manuellement s'ajoutent au coefficient — vérifiez dans la boîte ⓘ que vous ne comptez pas deux fois les mêmes personnes.",fontSize=12.sp)
                view.catalogRows("legacySalaryRules").forEach {legacy ->
                    Text("Ancienne charge « Salaires » (historique, non comptée) : ${legacy.getString("label")} · ${moneyText(legacy.getLong("amount"))} · ${legacy.getString("cadence")}",fontSize=12.sp)
                }
                StockRows(view.catalogRows("rules"),{it.getString("id")},{"${it.getString("label")} · ${moneyText(it.getLong("amount"))} · ${it.getString("cadence")}"}){ui.selected=it.getString("id")}
                view.catalogRows("rules").firstOrNull {it.getString("id")==ui.selected}?.let {rule ->
                    Text("${rule.getString("category")} · première échéance ${rule.getString("first_due")} · ${if(rule.getInt("active")==1)"active" else "archivée"}")
                    if(rule.getString("category")==CatalogPresets.salaryRuleCategory || rule.getString("category")==CatalogPresets.salaryOperatingLabel)Text("Ancienne règle « Salaires » : historique uniquement, non comptée — la ligne est désormais calculée depuis les fiches employés.",fontSize=12.sp)
                    else if(canWrite)OutlinedButton(enabled=!busy,onClick={ruleForm(rule)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_a8707ac2d9e7))}
                }
            }
            1 -> {
                val due=view.catalogRows("occurrences").sortedBy {it.getString("due")}
                if(due.isEmpty())Text(androidx.compose.ui.res.stringResource(R.string.ui_32e45b3005ac))
                Text(androidx.compose.ui.res.stringResource(R.string.ui_02f653229afd))
                StockRows(due,{it.getString("rule")+it.getString("due")},{"${it.getString("due")} · ${it.getString("label")} · ${moneyText(it.getLong("amount"))}${if(it.optBoolean("late"))" · en retard" else ""}"}){if(canWrite)expenseForm(it)}
            }
            2 -> {
                val expenses=view.catalogRows("expenses")
                val daily=expenses.filter {it.getString("id").startsWith("daily:")}
                val other=expenses.filterNot {it.getString("id").startsWith("daily:")}
                listOf(Triple("Dépenses courantes",daily,dailyExpanded),Triple("Autres charges d’exploitation",other,otherExpanded)).forEachIndexed {index,(title,items,expanded) ->
                    OpalineCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                            Text(moneyText(items.filter {it.optInt("voided")==0}.sumOf {it.getLong("amount")}),color=MaterialTheme.colorScheme.primary)
                        }
                        TextButton(onClick={if(index==0)dailyExpanded=!expanded else otherExpanded=!expanded;ui.selected=null}){Text(if(expanded)"Réduire" else "Afficher")}
                        if(expanded)StockRows(items,{it.getString("id")},{"${it.getString("label")} · ${moneyText(it.getLong("amount"))}\n${if(it.optInt("voided")==1)"Annulée" else "Reste à payer : "+moneyText(it.getLong("amount")-it.getLong("paid"))}"}){ui.selected=it.getString("id")}
                    }
                }
                expenses.firstOrNull {it.getString("id")==ui.selected}?.let {expense ->
                    val id=expense.getString("id");val remaining=expense.getLong("amount")-expense.getLong("paid")
                    Text("Période ${expense.getString("period_from")} au ${expense.getString("period_to")} · référence ${expense.optString("document_ref")}")
                    if(canWrite && expense.optInt("voided")==0 && remaining>0)Button(enabled=!busy,onClick={
                        val op=newId();ui.form=CatalogEditor("Payer cette dépense",listOf(money("Montant",remaining.toString()),method(),date("Date du paiement",LocalDate.now().toString()),field("Motif","Règlement de dépense")),"La dépense ne sera pas comptée une seconde fois dans les charges. Seul le paiement crée la sortie de trésorerie."){v ->val amount=parseMoney(v[0]);val work: ()->Unit={repo.payOperatingExpense(op,id,amount,v[1],v[2],v[3]);Unit};work}
                    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_601818970236))}
                    if(canWrite && "credit.approve" in rights && expense.optInt("voided")==0)TextButton(enabled=!busy,onClick={
                        val op=newId();ui.form=CatalogEditor("Annuler et constater le remboursement",listOf(field("Motif obligatoire")),"À utiliser uniquement si les paiements sont réellement remboursés. La charge est annulée et les sommes reviennent dans la caisse actuelle, sur leurs moyens d’origine. Une période clôturée reste protégée."){v ->val work: ()->Unit={repo.voidOperatingExpense(op,id,v[0]);Unit};work}
                    }){Text(androidx.compose.ui.res.stringResource(R.string.ui_ec31a26d89b5))}
                    view.catalogRows("payments").filter {it.getString("expense")==id}.forEach {pay ->Text("${pay.getString("paid_on")} · ${moneyText(pay.getLong("amount"))} · ${pay.getString("method")}")}
                    DocumentAttachmentsPanel(commerce,"EXPENSE",id,null,canWrite)
                }
            }
        }
    }
    ui.form?.let {form -> CatalogEditorDialog(form,busy,{if(!busy){form.clear();ui.form=null}},{submit(it)})}
}

@Composable fun InvoiceGovernancePanel(commerce: CommerceViewModel,shop: InvoiceShop,appearance: Int,onSelected: (String)->Unit) {
    val ui=commerce.workspace.governance;val repo=commerce.repository;val busy=commerce.state.busy
    val canWrite="mode.manage" in repo.actor.permissions
    val draft=ui.invoiceDraft
    var template by draft.template;var name by draft.name;var company by draft.company
    var address by draft.address;var city by draft.city;var phone by draft.phone;var reason by draft.reason
    var unlock by remember {mutableStateOf(false)};var discard by remember {mutableStateOf(false)}
    fun refresh(force: Boolean=false){commerce.read(CommerceQuery.InvoiceProfile,{row ->
        ui.invoice=row
        if(!draft.loaded || force || (!draft.dirty && draft.revision!=row.getLong("revision"))) {
            template=row.getString("template");val profile=JSONObject(row.optString("profile","{}"))
            name=profile.optString("name").ifBlank {shop.name};company=profile.optString("company").ifBlank {shop.company};address=profile.optString("address").ifBlank {shop.address};city=profile.optString("city").ifBlank {shop.city};phone=profile.optString("phone").ifBlank {shop.phone}
            draft.revision=row.getLong("revision");draft.loaded=true;draft.dirty=false;reason=""
        }
        onSelected(row.getString("template"))
    },{ui.message=governanceError(it)})}
    LaunchedEffect(repo.actor.store){refresh()}
    val row=ui.invoice;val locked=row?.optInt("locked")==1;val editable=canWrite && !locked && !busy && row!=null
    fun save(lock: Boolean) {
        val op=newId();val rev=draft.revision;if(!draft.loaded)return
        val model=template;val profile=json("name" to name,"company" to company,"address" to address,"city" to city,"phone" to phone,"code" to shop.code).toString();val why=reason
        commerce.execute({repo.saveInvoiceProfile(op,rev,model,profile,lock,why);Unit}){result ->
            if(result.commandSucceeded){ui.message="Profil enregistré. Les factures déjà émises restent inchangées.";refresh(true)}
            else ui.message=governanceError(result.commandError ?: IllegalStateException("SAVE_FAILED"))
        }
    }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_29d620ec4f6a),style=MaterialTheme.typography.titleLarge)
        Text(if(locked)"Verrouillé : les nouvelles factures utilisent ce profil." else "Configuration en cours. Vérifiez l’aperçu puis enregistrez et verrouillez.")
        InvoiceTemplate.values().toList().chunked(3).forEach {models -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            models.forEach {model -> FilterChip(selected=template==model.name,enabled=editable,onClick={template=model.name;draft.dirty=true},label={Text(model.label)},modifier=Modifier.weight(1f))}
        }}
        OpalineField(name,{name=it;draft.dirty=true},"Nom commercial",enabled=editable);OpalineField(company,{company=it;draft.dirty=true},"Entreprise",enabled=editable)
        OpalineField(address,{address=it;draft.dirty=true},"Adresse",enabled=editable);OpalineField(city,{city=it;draft.dirty=true},"Ville",enabled=editable);OpalineField(phone,{phone=it;draft.dirty=true},"Téléphone",enabled=editable)
        InvoiceDocumentView(InvoiceDocument.sample(shop.copy(name=name,company=company,address=address,city=city,phone=phone)),InvoiceTemplate.fromName(template),appearance,Modifier.fillMaxWidth())
        if(canWrite && !locked){OpalineField(reason,{reason=it;draft.dirty=true},"Motif de configuration");Row {TextButton(enabled=editable && reason.isNotBlank(),onClick={save(false)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_33440c6513d2))};Button(enabled=editable && name.isNotBlank() && reason.isNotBlank(),onClick={save(true)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_9be39c879194))}}}
        if(locked && repo.actor.role=="OWNER")OutlinedButton(enabled=!busy,onClick={reason="";unlock=true}){Text(androidx.compose.ui.res.stringResource(R.string.ui_839405e1c040))}
        TextButton(enabled=!busy,onClick={if(draft.dirty)discard=true else refresh(true)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_78508dfd8199))};OpalineError(ui.message)
    }
    if(unlock)AlertDialog(onDismissRequest={if(!busy)unlock=false},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_755025785566))},text={Column {Text(androidx.compose.ui.res.stringResource(R.string.ui_4f9a0fb4d96b));OpalineField(reason,{reason=it;draft.dirty=true},"Motif obligatoire")}},confirmButton={TextButton(enabled=!busy && reason.isNotBlank(),onClick={val op=newId();val rev=row!!.getLong("revision");val why=reason;commerce.execute({repo.unlockInvoiceProfile(op,rev,why);Unit}){result ->if(result.commandSucceeded){unlock=false;refresh(true)}else ui.message=governanceError(result.commandError ?: IllegalStateException("SAVE_FAILED"))}}){Text(androidx.compose.ui.res.stringResource(R.string.ui_3e1eafe5296a))}},dismissButton={TextButton(enabled=!busy,onClick={unlock=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c92d829d3fc1))}})
    if(discard)AlertDialog(onDismissRequest={discard=false},title={Text(androidx.compose.ui.res.stringResource(R.string.b56_discard_title))},text={Text(androidx.compose.ui.res.stringResource(R.string.b56_discard_help))},confirmButton={TextButton(onClick={discard=false;refresh(true)}){Text(androidx.compose.ui.res.stringResource(R.string.b56_reload))}},dismissButton={TextButton(onClick={discard=false}){Text(androidx.compose.ui.res.stringResource(R.string.b56_keep))}})

}
