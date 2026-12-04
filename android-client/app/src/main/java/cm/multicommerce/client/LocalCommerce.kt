package cm.multicommerce.client

import android.content.Context
import java.io.File
import net.zetetic.database.sqlcipher.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

// Native commerce adapter. Production entry requires a live authenticated session guard.
const val LIMIT = 1_000_000_000_000L
fun checkRule(ok: Boolean, code: String) { require(ok) { code } }
fun bounded(n: Long, positive: Boolean = false): Long {
    checkRule(n in (if (positive) 1L else 0L)..LIMIT, "INVALID_INTEGER"); return n
}
fun nonblank(s: String): String { checkRule(s.trim().length in 1..500,"INVALID_TEXT"); return s.trim() }
fun newId(): String = UUID.randomUUID().toString()
fun lineAmount(q: Long, price: Long): Long = try { bounded(BigDecimal.valueOf(bounded(q,true))
    .multiply(BigDecimal.valueOf(bounded(price))).divide(BigDecimal.valueOf(1000),0,RoundingMode.HALF_UP).longValueExact()) }
    catch (e: ArithmeticException) { throw IllegalArgumentException("INVALID_INTEGER") }
fun parseQty(s: String): Long {
    checkRule(s.length <= 64, "INPUT_TOO_LONG");checkRule(!s.contains('e', ignoreCase = true), "INVALID_QUANTITY");
    return bounded(BigDecimal(s.trim().replace(',','.')).movePointRight(3).longValueExact(),true)
}
fun parseMoney(s: String): Long {
    checkRule(s.length <= 64, "INPUT_TOO_LONG");
    return bounded(s.trim().toLong())
}
fun qtyText(n: Long): String = BigDecimal.valueOf(n,3).stripTrailingZeros().toPlainString().replace('.',',')
fun moneyText(n: Long): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(n)+" "+LocaleSettingsHolder.currencySymbol
fun json(vararg pairs: Pair<String,Any?>): JSONObject = JSONObject().also { o -> pairs.forEach { o.put(it.first,it.second ?: JSONObject.NULL) } }
fun canonicalJson(value: Any?): String = when(value) {
 null, JSONObject.NULL -> "null"
 is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(",","{","}") { key -> JSONObject.quote(key)+":"+canonicalJson(value.get(key)) }
 is JSONArray -> (0 until value.length()).joinToString(",","[","]") { canonicalJson(value.get(it)) }
 is String -> JSONObject.quote(value)
 else -> value.toString()
}
fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
data class LocalActor(val id: String,val role: String,val device: String,val store: String,val permissions: Set<String>)
data class CartLine(val supply: String,val name: String,val unit: String,val qty: Long,val price: Long,val packs: List<SalePackSlice> = emptyList()) {
    fun toJson()=json("supply" to supply,"name" to name,"unit" to unit,"qty" to qty,"price" to price).apply {if(packs.isNotEmpty())put("packs",JSONArray(packs.map {it.jsonValue()}))}
}
data class StockItem(val id: String,val name: String,val unit: String,val price: Long,val available: Long,val pending: Long,val expiry: String?,val quarantine: Long=0L,val lot: String="",val supplier: String="",val ordered: Long=0L,val received: Long=0L,val accepted: Long=0L,val refused: Long=0L,
    /** VF-4 (§14) : référence produit (SKU) et clés de recherche des appellations (alias), pour chercher à la vente par référence et par alias comme au catalogue. Le nom porte déjà les attributs de variante. */
    val product: String="",val searchKeys: List<String> = emptyList(),
    /** VF-5 : chemin relatif de la première photo du produit (dossier photos/), vide si le produit n'a pas de photo fichier. */
    val photoPath: String="",
    /** Refonte, Chantier 2 ter : slug de la miniature de type résolue pour ce produit (niveau de rangement le plus fin, voir CategoryThumbs), vide si aucun niveau n'en porte — la chaîne de repli des tuiles : photo → miniature → repère BoutiK. */
    val thumbSlug: String="")
data class LocalSnapshot(val products: List<Map<String,String?>>,val stock: List<StockItem>,val invoices: List<JSONObject>,val audit: List<Map<String,String?>>,val cash: JSONObject?,val expected: JSONObject?,val draft: JSONObject?,val customers: List<Map<String,String?>>,val receivables: List<Map<String,String?>>,val paymentReceipts: List<JSONObject>)

class CommerceDb(private val ctx: Context,name: String="commerce-risk-02.db"): EncryptedOpenHelper(ctx,name,29) {
    override fun onConfigure(db: SQLiteDatabase) {super.onConfigure(db)}
    override fun onCreate(db: SQLiteDatabase) {
        // Every schema statement, including each trigger, occupies exactly one line.
        listOf("schema.sql","cash_schema.sql","accounts_schema.sql","inventory_schema.sql","catalog_schema.sql","cost_schema.sql","stock_schema.sql","commercial_schema.sql","sector_schema.sql","alert_schema.sql","floor_schema.sql","mode_schema.sql","order_schema.sql","photo_schema.sql","reference_schema.sql","units_schema.sql","category_thumb_schema.sql","international_schema.sql","floor_zones_schema.sql","floor_service_schema.sql","preparation_schema.sql","integrity_b12_schema.sql","governance_b34_schema.sql","transversal_v23_schema.sql","capital_v24_schema.sql","sale_cost_v25_schema.sql","capital_v26_schema.sql","capital_v28_schema.sql","capital_v29_schema.sql").forEach { file -> ctx.assets.open(file).bufferedReader().useLines { lines ->
            lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("--") && !it.startsWith("PRAGMA") }.forEach { db.execSQL(it) }
        } }
    }
    override fun onUpgrade(db: SQLiteDatabase,oldVersion: Int,newVersion: Int) {
        checkRule(oldVersion in 1..28 && newVersion==29,"MIGRATION_REQUIRED_NO_DESTRUCTIVE_FALLBACK")
        val files=buildList { if(oldVersion<2)add("accounts_schema.sql");if(oldVersion<3)add("inventory_schema.sql");if(oldVersion<4) {add("catalog_schema.sql");add("catalog_backfill.sql")};if(oldVersion<5)add("cost_schema.sql");if(oldVersion<6)add("stock_schema.sql");if(oldVersion<7)add("commercial_schema.sql");if(oldVersion<8)add("sector_schema.sql");if(oldVersion<9)add("alert_schema.sql");if(oldVersion<10)add("floor_schema.sql");if(oldVersion<11)add("mode_schema.sql");if(oldVersion<12)add("order_schema.sql");if(oldVersion<13)add("photo_schema.sql");if(oldVersion<14)add("reference_schema.sql");if(oldVersion<15)add("units_schema.sql");if(oldVersion<16)add("category_thumb_schema.sql");if(oldVersion<17)add("international_schema.sql");if(oldVersion<18)add("floor_zones_schema.sql");if(oldVersion<19)add("floor_service_schema.sql");if(oldVersion<20)add("preparation_schema.sql");if(oldVersion<21)add("integrity_b12_schema.sql");if(oldVersion<22)add("governance_b34_schema.sql");if(oldVersion<23)add("transversal_v23_schema.sql");if(oldVersion<24)add("capital_v24_schema.sql");if(oldVersion<25)add("sale_cost_v25_schema.sql");if(oldVersion<26)add("capital_v26_schema.sql");if(oldVersion<27)add("contacts_v27_schema.sql");if(oldVersion<28)add("capital_v28_schema.sql");if(oldVersion<29)add("capital_v29_schema.sql") }
        if(oldVersion<19)db.execSQL("PRAGMA defer_foreign_keys=ON")
        files.forEach { file -> ctx.assets.open(file).bufferedReader().useLines { lines ->
            lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("--") && !it.startsWith("PRAGMA") }.forEach { db.execSQL(it) }
        } }
        if(oldVersion<19) {
            db.rawQuery("PRAGMA foreign_key_check",emptyArray<String>()).use {check(!it.moveToFirst()) {"DATABASE_FOREIGN_KEY_FAILED"}}
            db.execSQL("PRAGMA defer_foreign_keys=OFF")
        }

    }
}
class LocalCommerce(context: Context,val actor: LocalActor,name: String="commerce-risk-02.db",private val authorizer: ((String)->Unit)?=null,private val transactionBoundary: SessionTransactionBoundary?=null,private val scopeAuthorizer: ((String,String)->Unit)?=null,private val transferAuthorizer: ((String,String)->Unit)?=null,private val dashboardAuthorizer: ((String,String)->Unit)?=null,private val storeCodeProvider: (() -> String?)?=null,private val licenseGate: ((String)->Unit)?=null,private val licenseFactProvider: ((String)->AlertFact?)?=null,
    /** VF-8 (Master §6) : codes lisibles de toutes les boutiques de l'entreprise (références de transfert origine → destination). */
    private val storeCodesProvider: (() -> Map<String,String>)?=null,
    /** VF-8 (USR-002.7) : fait d'alerte « échecs de connexion répétés », fourni par le dépôt des accès. */
    private val authFactProvider: ((String)->AlertFact?)?=null,
    /** Modification n° 4 — salaires : total mensuel des coûts de personnel
     * de la boutique courante (brut + charges des employés actifs), fourni
     * par le dépôt des accès — les salaires vivent dans la base accès,
     * les charges dans la base commerce, les deux bases chiffrées ne se
     * lisent pas entre elles. Branché dans MainActivity :
     * salaryMonthlyTotalProvider={ security.repository.employeeSalaryMonthlyTotal(session.token,session.store.id) }.
     * null = non branché : le total vaut 0 et le comportement antérieur
     * (K sans salaires) est conservé. */
    private val salaryMonthlyTotalProvider: (() -> Long)?=null,
    /** Volet « Employés Bento & Salaires » : détail des salaires par
     * salarié (boîte ⓘ de la ligne automatique), fourni par le dépôt des
     * accès comme le total — branché dans MainActivity :
     * salaryBreakdownProvider={ security.repository.employeeSalaryBreakdown(session.token,session.store.id) }.
     * null = non branché : la boîte ⓘ affiche « aucun salaire défini ». */
    private val salaryBreakdownProvider: (() -> org.json.JSONArray)?=null): AutoCloseable {
    private val contextForReads=context.applicationContext
    private val databaseName=name
    // T7: a closed EncryptedOpenHelper has its secret wiped and can never
    // reopen (see EncryptedStorage). The helper is therefore recreatable:
    // close() drops the instance and the next access builds a fresh one,
    // whose prepare() re-reads the sealed database key from the vault.
    private val helperLock=Any()
    @Volatile private var helperInstance: CommerceDb?=null
    private val helper: CommerceDb get() {
        helperInstance?.let {return it}
        return synchronized(helperLock) {helperInstance ?: CommerceDb(contextForReads,databaseName).also {helperInstance=it}}
    }
    private val db get()=helper.writableDatabase
    init {
        val debug=(context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0
        check((authorizer!=null && transactionBoundary!=null) || (debug && name!="commerce-risk-02.db")) {"AUTHENTICATED_SESSION_REQUIRED"}
    }
    /** ORG-002 : code de l'établissement (3 caractères) pour les références internes ; null = ancien format conservé. */
    private fun currentStoreCode(): String? = storeCodeProvider?.invoke()?.let { runCatching { AccessPolicy.storeCode(it) }.getOrNull() }
    /**
     * VF-8 (Master §6) : références lisibles séquentielles. L'attribution
     * se fait à la création de l'objet, DANS la transaction de la commande
     * métier : la séquence (par boutique, type et année) ne peut ni se
     * dupliquer ni laisser de trou rejoué, et un rejeu idempotent retrouve
     * la référence déjà attribuée sans en consommer une nouvelle. Les
     * objets créés avant cette version restent sans référence (jamais de
     * numéro fabriqué après coup, jamais d'écriture pendant une lecture).
     */
    private fun codeFor(store: String): String? =
        if(store==actor.store)currentStoreCode()
        else storeCodesProvider?.invoke()?.get(store)?.let { runCatching { AccessPolicy.storeCode(it) }.getOrNull() }
    private fun referenceOf(kind: String,objectId: String,store: String): String? =
        one("SELECT reference FROM object_references WHERE store=? AND kind=? AND object_id=?",store,kind,objectId)?.get("reference")
    private fun assignReference(kind: String,objectId: String,store: String,at: String,destinationCode: String?=null): String {
        referenceOf(kind,objectId,store)?.let { return it }
        val year=at.substring(0,4).toInt()
        val sequence=scalar("SELECT COALESCE(MAX(last_seq),0) FROM reference_counters WHERE store=? AND kind=? AND year=?",store,kind,year.toString())+1
        write("INSERT OR REPLACE INTO reference_counters(store,kind,year,last_seq) VALUES(?,?,?,?)",store,kind,year,sequence)
        val reference=if(kind=="TRF")ReferenceNumbers.transfer(codeFor(store),destinationCode,year,sequence)
            else ReferenceNumbers.sequential(codeFor(store),kind,year,sequence)
        write("INSERT INTO object_references(store,kind,object_id,reference) VALUES(?,?,?,?)",store,kind,objectId,reference)
        return reference
    }
    @Synchronized fun reserveDraftLot(lot: String): JSONObject {
        nonblank(lot)
        return command("buy.write","reserve-lot:$lot",json("kind" to "RESERVE_LOT_REFERENCE","id" to lot)) {at ->
            val number=assignReference("LOT",lot,actor.store,at)
            json("reference" to number).also {log("reserve-lot:$lot",at,lot,"LOT_REFERENCE_RESERVED","Création du brouillon",json(),it)}
        }
    }
    @Synchronized fun draftLotReference(lot: String): String {auth("buy.write");return checkNotNull(referenceOf("LOT",lot,actor.store))}
    @Synchronized fun changeLog(beforeRow: Long,category: String="ALL",day: String="",endDay: String?=null,search: String="",authorId: String="",objectId: String=""): JSONObject {
        validateSession();checkRule(actor.role=="OWNER","OWNER_REQUIRED")
        checkRule(category in setOf("ALL","ARCHIVE","TARIFF","RESERVATION","TRANSFER","STOCKTAKE","STOCK_DECISION","AFTERCARE","CASH_SESSION","EXPORT"),"INVALID_FILTER")
        val startDate=day.takeIf {it.isNotBlank()}?.let {LocalDate.parse(it)}
        val endDate=endDay?.takeIf {it.isNotBlank()}?.let {LocalDate.parse(it)}
        checkRule(startDate==null || endDate==null || !endDate.isBefore(startDate),"INVALID_FILTER")
        val eventFilter=when(category){
            "ARCHIVE" -> " AND event IN ('CATALOG_ARCHIVE_CHANGED','REFERENCE_REMOVED','REFERENCE_RESTORED','LOT_CHARGE_WITHDRAWN','SUPPLY_DRAFT_DISCARDED','PHOTO_REMOVED','DOCUMENT_REMOVED')"
            "TARIFF" -> " AND event='SALE_PACKAGE_TARIFF_CHANGED'"
            "RESERVATION" -> " AND event IN ('RESERVATION_STATUS_CHANGED','CUSTOMER_STOCK_RESERVED')"
            "TRANSFER" -> " AND event IN ('TRANSFER_REQUESTED','TRANSFER_RESPONSE','TRANSFER_CANCELLED','TRANSFER_DISPATCHED','TRANSFER_RECEIVED','TRANSFER_RECEIVED_AT_DESTINATION','TRANSFER_INCIDENT_RECORDED')"
            "STOCKTAKE" -> " AND event IN ('STOCKTAKE_STARTED','STOCKTAKE_LINE_SAVED','STOCKTAKE_RECOUNTED','STOCKTAKE_ADJUSTED','STOCKTAKE_CLOSED')"
            "STOCK_DECISION" -> " AND event IN ('STOCK_RISK_OPENED','STOCK_RISK_DECIDED','PENDING_RESOLVED','QUARANTINE_RELEASED','STOCK_QUARANTINED')"
            "AFTERCARE" -> " AND event IN ('CUSTOMER_RETURN_ACCEPTED','COMMERCIAL_CREDIT_ISSUED','SALE_REFUNDED')"
            "CASH_SESSION" -> " AND event IN ('CASH_OPENED','CASH_CLOSED')"
            "EXPORT" -> " AND event='REPORT_EXPORTED'"
            else -> ""
        }
        if(endDay!=null || search.isNotBlank() || authorId.isNotBlank() || objectId.isNotBlank()) {
            val end=endDay ?: day
            val needle=search.trim()
            val author=authorId.trim()
            checkRule(needle.length<=160 && author.length<=160 && objectId.length<=512,"INVALID_FILTER")
            val page=rows("SELECT rowid cursor,id,actor,at,object_id,event,reason,before_state,after_state FROM audit WHERE store=? AND rowid<? AND (?='' OR substr(at,1,10)>=?) AND (?='' OR substr(at,1,10)<=?) AND (?='' OR instr(lower(object_id),lower(?))>0 OR instr(lower(reason),lower(?))>0) AND (?='' OR actor=?) AND (?='' OR object_id=?)$eventFilter ORDER BY rowid DESC LIMIT 51",actor.store,beforeRow.toString(),day,day,end,end,needle,needle,needle,author,author,objectId,objectId)
            return json("entries" to JSONArray(page.take(50).map(::mapJson)),"hasMore" to (page.size>50))
        }
        return json("entries" to JSONArray(rows("SELECT rowid cursor,id,actor,at,object_id,event,reason,before_state,after_state FROM audit WHERE store=? AND rowid<? AND (?='' OR substr(at,1,10)=?)$eventFilter ORDER BY rowid DESC LIMIT 50",actor.store,beforeRow.toString(),day,day).map(::mapJson)))
    }
    private fun validateSession() {authorizer?.invoke("")}
    private fun auth(p: String) { validateSession();nonblank(actor.id);nonblank(actor.device);nonblank(actor.store);checkRule(p in actor.permissions,"PERMISSION_DENIED");authorizer?.invoke(p) }
    private fun allowed(p: String): Boolean {validateSession();return p in actor.permissions && runCatching {authorizer?.invoke(p)}.isSuccess}
    private fun rows(sql: String,vararg args: String): List<Map<String,String?>> = db.rawQuery(sql,args).use { c ->
        buildList { while(c.moveToNext()) add(c.columnNames.indices.associate { c.getColumnName(it) to if(c.isNull(it)) null else c.getString(it) }) }
    }
    private fun one(sql: String,vararg args: String)=rows(sql,*args).firstOrNull()
    private fun scalar(sql: String,vararg args: String): Long=rows(sql,*args).first().values.first()?.toLong() ?: 0L
    private fun write(sql: String,vararg args: Any?)=db.execSQL(sql,args)
    private fun log(op: String,at: String,obj: String,event: String,reason: String,before: JSONObject,after: JSONObject) {
        write("INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",newId(),op,actor.id,actor.role,actor.device,actor.store,at,obj,event,nonblank(reason),before.toString(),after.toString())
    }
    private fun <T> inSessionTransaction(work: ()->T): T =
        if(transactionBoundary!=null)transactionBoundary.execute(java.util.concurrent.Callable {work()}) else work()
    @Synchronized private fun command(permission: String,op: String,payload: Any,work: (String)->JSONObject): JSONObject =
        inSessionTransaction {commandAuthorized(permission,op,payload,work)}
    private fun commandAuthorized(permission: String,op: String,payload: Any,work: (String)->JSONObject): JSONObject {
        auth(permission);nonblank(op)
        val fingerprint=MessageDigest.getInstance("SHA-256").digest((permission+":"+canonicalJson(payload)).toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        db.beginTransaction()
        try {
            val prior=one("SELECT * FROM operations WHERE id=?",op)
            if(prior!=null) {
                checkRule(prior["store"]==actor.store && prior["actor"]==actor.id && prior["device"]==actor.device,"OPERATION_SCOPE_CONFLICT")
                checkRule(prior["fingerprint"]==fingerprint,"IDEMPOTENCY_CONFLICT")
                db.setTransactionSuccessful();return JSONObject(prior.getValue("result")!!)
            }
            // LIC-003 expiry gate: a command that was already executed keeps
            // its stored result above (replay is not a new business event);
            // a NEW gated command in an uncovered trade is refused here,
            // before any write, while reads, exports, backup and the other
            // preserved paths never reach this check.
            if(licenseGate!=null) {
                val kind=(payload as? JSONObject)?.optString("kind")?.takeIf {it.isNotEmpty()}
                if(LicensePolicy.requiresLicense(permission,kind))licenseGate.invoke(permission)
            }
            val at=Instant.now().toString();val result=work(at)
            write("INSERT INTO operations VALUES(?,?,?,?,?,?,?)",op,actor.store,actor.id,actor.device,fingerprint,result.toString(),at)
            db.setTransactionSuccessful();return result
        } finally { db.endTransaction() }
    }
    private fun sectorProduct(id: String) {
        checkRule(one("SELECT p.id FROM products p WHERE p.id=? AND (EXISTS(SELECT 1 FROM catalog_items i WHERE i.product=p.id AND i.store=?) OR EXISTS(SELECT 1 FROM supplies s JOIN lots l ON l.id=s.lot WHERE s.product=p.id AND l.store=?))",id,actor.store,actor.store)!=null,"PRODUCT_UNKNOWN_OR_FORBIDDEN")
    }
    private fun sectorDoc(id: String,kind: String)=one("SELECT * FROM sector_documents WHERE store=? AND id=? AND kind=?",actor.store,id,kind) ?: error("SECTOR_DOCUMENT_UNKNOWN")
    private fun sectorSession(id: String)=one("SELECT * FROM sector_sessions WHERE store=? AND id=? AND status='OPEN'",actor.store,id) ?: error("SECTOR_SESSION_CLOSED")
    // ---- Graphical floor plan: per-seat service state (sector_seats) ----
    // A seat row exists per (session, seat label). The label is the table's
    // label plus the seat number ("A3"). Group orders keep seat "" and never
    // create a row. Seat rows are the seat's service archive: installation,
    // order taken, served and paid instants live here; the money itself is
    // always a real sale created by PAY/sale(), never a parallel billing.
    private fun seatRow(session: String,seat: String)=one("SELECT * FROM sector_seats WHERE session=? AND seat=?",session,seat)
    private fun floorSeatLabel(sessionRow: Map<String,String?>,seat: String): Boolean {
        // True only when the seat text is a real numbered seat of the
        // session's table (label + 1..capacity); free-text places written by
        // older flows ("Terrasse") do not become seat rows.
        val tableId=sessionRow["table_id"] ?: return false
        val doc=one("SELECT * FROM sector_documents WHERE store=? AND id=? AND kind='TABLE'",actor.store,tableId) ?: return false
        val capacity=effectiveFloorCapacity(sessionRow,doc);val label=doc.getValue("label")!!
        return capacity in 1..1000 && (1..capacity).any {seat==label+it}
    }
    private fun syncFloorSession(sessionId: String,at: String) {
        // Floor-managed sessions derive their people count from the seats:
        // active seats + the group remainder recorded when a legacy session
        // was adopted. When nothing and nobody is left unsettled, the table
        // is released: the session closes itself.
        val row=one("SELECT * FROM sector_sessions WHERE store=? AND id=?",actor.store,sessionId) ?: return
        if(row["status"]!="OPEN")return
        val data=JSONObject(row.getValue("data")!!);if(!data.optBoolean("floor"))return
        val active=rows("SELECT * FROM sector_seats WHERE session=? AND status<>'DONE'",sessionId).count {floorSeatHasPerson(it)}
        val group=data.optInt("groupPeople",0)
        val unsettled=scalar("SELECT COUNT(*) FROM sector_orders WHERE session=? AND status NOT IN ('PAID','CANCELLED')",sessionId)
        if(active==0 && group==0 && unsettled==0L && tableGroup(sessionId)==null){write("UPDATE sector_sessions SET status='CLOSED',closed=?,revision=revision+1 WHERE id=?",at,sessionId);return}
        val people=active+group
        if(people!=row.getValue("people")!!.toInt())write("UPDATE sector_sessions SET people=?,revision=revision+1 WHERE id=?",people,sessionId)
    }
    private fun upsertSeatOrdered(session: String,seat: String,at: String) {
        val row=seatRow(session,seat)
        when {
            row==null->write("INSERT INTO sector_seats VALUES(?,?,?,?,?,?,?,?,?,?)",session,seat,"ORDERED",at,at,null,null,null,0,json("source" to "ORDER").toString())
            row["status"]=="DONE"->write("UPDATE sector_seats SET status='ORDERED',installed_at=?,taken_at=?,served_at=NULL,paid_at=NULL,sale=NULL,data=?,revision=revision+1 WHERE session=? AND seat=?",at,at,JSONObject(row.getValue("data")!!).put("personPresent",true).toString(),session,seat)
            row["status"]=="SEATED"->write("UPDATE sector_seats SET status='ORDERED',taken_at=?,revision=revision+1 WHERE session=? AND seat=?",at,session,seat)
            row["status"]=="SERVED"->write("UPDATE sector_seats SET status='ORDERED',revision=revision+1 WHERE session=? AND seat=?",session,seat)
        }
    }
    private fun applyOrderTransition(op: String,at: String,row: Map<String,String?>,status: String,reason: String) {
        // One legal step of an order line, with exactly the side effects the
        // ORDER_STATE command has always applied: cancellation returns the
        // reservation to stock, service consumes it and freezes its cost.
        SectorPolicy.orderTransition(row.getValue("route")!!,row.getValue("status")!!,status)
        if(status=="CANCELLED"){val sid=row.getValue("supply")!!;val qty=row.getValue("quantity")!!.toLong();val expiry=supply(sid)["expiry"];val expired=expiry!=null && LocalDate.parse(expiry).isBefore(LocalDate.now());stockMove(op,actor.store,sid,"RESERVED",-qty,reason);stockMove(op,actor.store,sid,if(expired)"TO_DECIDE" else "AVAILABLE",qty,reason);if(expired)riskInsert(op,at,newId(),actor.store,sid,qty,"EXPIRED","ORDER_CANCEL",row.getValue("id")!!,reason)}
        if(status=="SERVED") {
            val sid=row.getValue("supply")!!;val qty=row.getValue("quantity")!!.toLong();val expiry=supply(sid)["expiry"]
            checkRule(expiry==null || !LocalDate.parse(expiry).isBefore(LocalDate.now()),"EXPIRED_NOT_SELLABLE")
            val cost=stockCost(actor.store,sid,qty)
            stockMove(op,actor.store,sid,"RESERVED",-qty,reason)
            write("INSERT INTO sector_order_consumptions VALUES(?,?,?,?,?)",row.getValue("id")!!,qty,cost.toString(),at,op)
        }
        val data=JSONObject(row.getValue("data")!!).put(status.lowercase()+"At",at)
        write("UPDATE sector_orders SET status=?,revision=revision+1,data=? WHERE store=? AND id=?",status,data.toString(),actor.store,row.getValue("id")!!)
    }
    // ---- Billing groups: a named link between seats, possibly across
    // tables, so they can be billed together. A group owns no money and no
    // stock: billing a group settles each member seat's served lines through
    // the ordinary sale() engine, one real invoice per table session (the
    // engine binds an invoice to one session), in a single command so the
    // gesture is atomic. Links are deleted when the group closes; the
    // member list is snapshotted into the group's data for the archive.
    private fun tableGroup(session: String)=one("SELECT g.* FROM sector_groups g JOIN floor_group_tables t ON t.group_id=g.id WHERE g.store=? AND g.status='OPEN' AND t.session=?",actor.store,session)
    private fun openGroupOfSeat(session: String,seat: String)=tableGroup(session) ?: one("SELECT g.* FROM sector_groups g JOIN sector_group_seats l ON l.group_id=g.id WHERE g.store=? AND g.status='OPEN' AND l.session=? AND l.seat=?",actor.store,session,seat)
    private fun groupMembers(groupId: String): List<Map<String,String?>> {
        val tables=rows("SELECT session,table_id FROM floor_group_tables WHERE group_id=? ORDER BY rowid",groupId)
        if(tables.isEmpty())return rows("SELECT session,seat FROM sector_group_seats WHERE group_id=? ORDER BY rowid",groupId)
        return tables.flatMap {t ->
            val id=t.getValue("session")!!
            val places=rows("SELECT seat FROM sector_seats WHERE session=? UNION SELECT seat FROM sector_orders WHERE session=?",id,id).map {it.getValue("seat")!!}
            (listOf("")+places).distinct().map {seat ->mapOf("session" to id,"seat" to seat)}
        }
    }
    private fun effectiveFloorCapacity(session: Map<String,String?>,doc: Map<String,String?>): Int {
        val layout=one("SELECT capacity FROM floor_session_layout WHERE session=? AND store=?",session.getValue("id")!!,actor.store)
        return FloorServicePolicy.capacity(JSONObject(doc.getValue("data")!!).getInt("capacity"),layout?.get("capacity")?.toInt())
    }
    private fun protectedFloorSeats(session: String,label: String): List<Int> {
        val active=rows("SELECT seat FROM sector_seats WHERE session=? AND status<>'DONE' UNION SELECT seat FROM sector_orders WHERE session=? AND status NOT IN ('PAID','CANCELLED') UNION SELECT l.seat FROM sector_group_seats l JOIN sector_groups g ON g.id=l.group_id WHERE l.session=? AND g.status='OPEN'",session,session,session)
        return active.mapNotNull {val n=FloorServicePolicy.seatNumber(label,it.getValue("seat")!!);if(n>0)n else null}
    }
    private fun floorLayoutWrite(session: Map<String,String?>,doc: Map<String,String?>,next: Int,at: String,reason: String) {
        val id=session.getValue("id")!!;val current=effectiveFloorCapacity(session,doc)
        FloorServicePolicy.resize(current,next,protectedFloorSeats(id,doc.getValue("label")!!))
        val old=one("SELECT * FROM floor_session_layout WHERE session=? AND store=?",id,actor.store)
        val data=json("changedAt" to at,"reason" to reason,"baseCapacity" to JSONObject(doc.getValue("data")!!).getInt("capacity"))
        if(old==null)write("INSERT INTO floor_session_layout VALUES(?,?,?,?,?)",id,actor.store,next,0,data.toString())
        else write("UPDATE floor_session_layout SET capacity=?,revision=revision+1,data=? WHERE session=? AND store=?",next,data.toString(),id,actor.store)
        write("UPDATE sector_sessions SET revision=revision+1 WHERE id=? AND store=?",id,actor.store)
    }

    private fun closeGroup(group: Map<String,String?>,at: String,extra: JSONObject) {
        val members=groupMembers(group.getValue("id")!!)
        val data=JSONObject(group.getValue("data")!!)
        // Snapshot the members before the links go; a group already closed
        // by a nested settlement keeps its first snapshot.
        if(members.isNotEmpty() || !data.has("members"))data.put("members",JSONArray(members.map {json("session" to it["session"],"seat" to it["seat"])}))
        val tables=rows("SELECT session,table_id FROM floor_group_tables WHERE group_id=?",group.getValue("id")!!)
        if(tables.isNotEmpty())data.put("tables",JSONArray(tables.map {mapJson(it)}))
        extra.keys().forEach {data.put(it,extra.get(it))}
        write("UPDATE sector_groups SET status='CLOSED',closed_at=?,data=? WHERE id=?",at,data.toString(),group.getValue("id")!!)
        write("DELETE FROM sector_group_seats WHERE group_id=?",group.getValue("id")!!)
        write("DELETE FROM floor_group_tables WHERE group_id=?",group.getValue("id")!!)
    }
    private fun closeGroupIfEmptied(session: String,seat: String,at: String) {
        val group=openGroupOfSeat(session,seat) ?: return
        if(tableGroup(session)!=null)return
        val members=groupMembers(group.getValue("id")!!)
        val allDone=members.all {seatRow(it.getValue("session")!!,it.getValue("seat")!!)?.get("status")=="DONE"}
        if(allDone)closeGroup(group,at,json("closedBy" to "ALL_SEATS_SETTLED"))
    }
    private fun settleSeatIfComplete(session: String,seat: String,at: String,saleId: String) {
        // After a payment, a seat whose lines are all settled is released:
        // its row closes with the payment instant and the settling sale.
        if(seat.isBlank())return
        val row=seatRow(session,seat) ?: return
        if(row["status"]=="DONE")return
        val remaining=scalar("SELECT COUNT(*) FROM sector_orders WHERE session=? AND seat=? AND status NOT IN ('PAID','CANCELLED')",session,seat)
        if(remaining==0L){write("UPDATE sector_seats SET status='DONE',paid_at=?,sale=?,revision=revision+1 WHERE session=? AND seat=?",at,saleId,session,seat);closeGroupIfEmptied(session,seat,at)}
    }
    private fun sectorChild(op: String,at: String,parent: String,child: String,qty: Long,expiry: String?,kind: String,data: JSONObject,reason: String) {
        val source=supply(parent);checkRule(one("SELECT supply FROM sector_unit_current WHERE supply=?",parent)==null,"SECTOR_UNIT_CANNOT_SPLIT")
        checkRule(one("SELECT supply FROM sector_food WHERE supply=?",parent)==null,"SECTOR_BATCH_ALREADY_IDENTIFIED")
        checkRule(qty<=stock(parent),"INSUFFICIENT_AVAILABLE_STOCK")
        val oldExpiry=source["expiry"]
        if(oldExpiry!=null)checkRule(expiry!=null && !LocalDate.parse(expiry).isAfter(LocalDate.parse(oldExpiry)),"SECTOR_EXPIRY_EXTENSION_FORBIDDEN")
        write("INSERT INTO supplies VALUES(?,?,?,?,?,?,?,?,?)",child,source["lot"],source["product"],source["supplier"],source["supplier_invoice"],qtyText(qty),source["unit"],qty,expiry)
        stockMove(op,actor.store,parent,"AVAILABLE",-qty,reason)
        val expired=expiry!=null && LocalDate.parse(expiry).isBefore(LocalDate.now())
        stockMove(op,actor.store,child,if(expired)"TO_DECIDE" else "AVAILABLE",qty,reason)
        if(expired)riskInsert(op,at,newId(),actor.store,child,qty,"EXPIRED","SECTOR_SPLIT",child,reason)
        write("INSERT INTO sector_splits VALUES(?,?,?,?,?,?,?,?)",newId(),actor.store,parent,child,kind,qty,data.toString(),op)
        val cost=one("SELECT * FROM cost_landed_versions WHERE store=? AND supply=? ORDER BY rowid DESC LIMIT 1",actor.store,parent)
        if(cost!=null) {
            val unit=exact(cost.getValue("unit_numerator")!!,cost.getValue("unit_denominator")!!)
            val amount=unit.multiply(CostEngine.Exact(qty,1000)).roundTo(1,RoundingMode.HALF_UP)
            write("INSERT INTO cost_landed_versions VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",actor.store,newId(),child,amount,0,qty,"ACCEPTED",unit.numerator.toString(),unit.denominator.toString(),json("parent" to parent,"sourceCost" to cost["id"],"displayAmountRounded" to true).toString(),actor.id,at,reason)
        }
    }
    private fun sectorIngredients(data: JSONObject): List<JSONObject> {
        val lines=data.getJSONArray("lines").objects();checkRule(lines.size in 1..100,"SECTOR_LINES")
        checkRule(lines.map {it.getString("product")}.distinct().size==lines.size,"SECTOR_DUPLICATE_COMPONENT")
        lines.forEach {sectorProduct(it.getString("product"));bounded(it.getLong("quantity"),true)}
        return lines
    }
    @Synchronized fun sectorCommand(op: String,action: String,payload: String): JSONObject {
        checkRule(payload.length<=64000,"SECTOR_INPUT_TOO_LARGE");val p=JSONObject(payload);val reason=nonblank(p.getString("reason"))
        val permission=when(action){"DETAILS","DOCUMENT","YIELD_OBSERVE","YIELD_APPLY"->"catalog.write";"SPLIT","CHECK","PRODUCE","CONTAINER","OFFER","BULK_CHECK","TRACK_MANY"->"stock.hold";"OPEN","ORDER","ORDER_STATE","MOVE","CLOSE","PAY","PACK_SALE","SEAT_IN","SEAT_OUT","SEAT_SERVED","GROUP_CREATE","GROUP_DISSOLVE","GROUP_PAY","FLOOR_MOVE"->"sale.validate";else->error("SECTOR_ACTION_UNKNOWN")}
        return command(permission,op,json("sectorAction" to action,"payload" to p)) {at->
            val result=when(action) {
                "DETAILS" -> {
                    val product=p.getString("product");sectorProduct(product);val revision=p.getLong("revision");val data=p.getJSONObject("data")
                    checkRule(data.keys().asSequence().all {it in setOf("collection","material","cut","photo","reference","barcode","technical","localName","sellingStepMilli","observedNumerator","observedDenominator")},"SECTOR_DETAIL_UNKNOWN")
                    checkRule(data.toString().length<=16000,"SECTOR_INPUT_TOO_LARGE")
                    if(data.has("sellingStepMilli"))bounded(data.getLong("sellingStepMilli"),true)
                    if(data.has("observedNumerator")){bounded(data.getLong("observedNumerator"),true);bounded(data.getLong("observedDenominator"),true)}
                    val before=one("SELECT * FROM sector_details WHERE store=? AND product=?",actor.store,product)
                    checkRule((before?.get("revision")?.toLong() ?: -1)==revision,"SECTOR_REVISION")
                    if(before==null)write("INSERT INTO sector_details VALUES(?,?,?,?)",actor.store,product,0,data.toString())
                    else write("UPDATE sector_details SET revision=revision+1,data=? WHERE store=? AND product=?",data.toString(),actor.store,product)
                    json("product" to product,"data" to data,"previous" to before?.get("data"))
                }
                "DOCUMENT" -> {
                    val id=p.getString("id");val kind=p.getString("kind");val label=nonblank(p.getString("label"));val data=p.getJSONObject("data");val revision=p.getLong("revision")
                    checkRule(kind in setOf("RECIPE","PACK","TABLE","CONFIG"),"SECTOR_DOCUMENT_KIND")
                    when(kind){
                        "RECIPE"->{sectorProduct(data.getString("output"));bounded(data.getLong("yield"),true);checkRule(sectorIngredients(data).none {it.getString("product")==data.getString("output")},"SECTOR_RECIPE_CYCLE")}
                        "PACK"->{sectorIngredients(data);bounded(data.getLong("price"),true)}
                        "TABLE"->{checkRule(data.getInt("capacity") in 0..1000,"SECTOR_CAPACITY");nonblank(data.getString("zone"))
                            // Graphical floor plan: fx/fy are the table's position as a
                            // fraction (0..1) of its travel inside the zone plan. When
                            // present they are authoritative and the legacy grid cell
                            // (x in 0..3, y in 0..2) is derived from them, so older
                            // readers keep a consistent approximate position.
                            if(data.has("fx") || data.has("fy")){val fx=data.getDouble("fx");val fy=data.getDouble("fy");checkRule(fx in 0.0..1.0 && fy in 0.0..1.0,"SECTOR_TABLE_POSITION");data.put("x",(fx*4).toInt().coerceIn(0,3));data.put("y",(fy*3).toInt().coerceIn(0,2))}
                            else checkRule(data.getInt("x") in 0..3 && data.getInt("y") in 0..2,"SECTOR_TABLE_POSITION")}
                        "CONFIG"->{checkRule(id=="restaurant","SECTOR_CONFIG_ID");checkRule(data.getString("mode") in setOf("BAR","RESTAURANT","MIXED","SNACK"),"SECTOR_RESTAURANT_MODE");checkRule(data.getString("granularity") in setOf("TABLE","SEAT","HYBRID"),"SECTOR_GRANULARITY")}
                    }
                    val before=one("SELECT * FROM sector_documents WHERE store=? AND id=?",actor.store,id)
                    checkRule((before?.get("revision")?.toLong() ?: -1)==revision,"SECTOR_REVISION")
                    if(kind=="TABLE" && before==null)checkRule(rows("SELECT label FROM sector_documents WHERE store=? AND kind='TABLE'",actor.store).none {it["label"].orEmpty().trim().equals(label.trim(),true)},"FLOOR_DUPLICATE_TABLE_LABEL")
                    if(kind=="TABLE" && before!=null) {
                        val oldData=JSONObject(before.getValue("data")!!)
                        val live=scalar("SELECT COUNT(*) FROM sector_sessions WHERE store=? AND table_id=? AND status='OPEN'",actor.store,id)>0L
                        if(live)checkRule(label==before["label"] && data.getInt("capacity")==oldData.getInt("capacity") && data.getString("zone")==oldData.getString("zone"),"FLOOR_ACTIVE_TABLE_STRUCTURE")
                        checkRule(rows("SELECT id,label FROM sector_documents WHERE store=? AND kind='TABLE' AND id<>?",actor.store,id).none {it["label"].orEmpty().trim().equals(label.trim(),true)},"FLOOR_DUPLICATE_TABLE_LABEL")
                    }
                    if(kind=="TABLE") {
                        if(data.has("rotation"))data.put("rotation",FloorLayoutPolicy.snapRotation(data.getDouble("rotation")))
                        if(data.has("shape"))checkRule(data.getString("shape") in setOf("ROUND","SQUARE","RECTANGLE","LONG"),"FLOOR_SHAPE_INVALID")
                    }
                    if(kind=="TABLE" && data.has("seatPos")) {
                        val positions=data.getJSONArray("seatPos")
                        checkRule(positions.length()<=data.getInt("capacity"),"FLOOR_SEAT_LAYOUT_INVALID")
                        for(i in 0 until positions.length())checkRule(positions.getDouble(i).isFinite() && positions.getDouble(i) in 0.0..4.0,"FLOOR_SEAT_LAYOUT_INVALID")
                    }

                    if(kind=="TABLE")checkFloorPlacement(id,data,before?.get("data")?.let {JSONObject(it)})
                    checkRule(before==null || before["kind"]==kind,"SECTOR_DOCUMENT_KIND")
                    if(kind=="CONFIG")checkRule(before==null,"SECTOR_CONFIG_LOCKED")
                    if(before==null)write("INSERT INTO sector_documents VALUES(?,?,?,?,?,?)",id,actor.store,kind,label,0,data.toString())
                    else write("UPDATE sector_documents SET label=?,revision=revision+1,data=? WHERE store=? AND id=?",label,data.toString(),actor.store,id)
                    json("id" to id,"kind" to kind,"data" to data,"previous" to before?.get("data"))
                }
                "SPLIT" -> {
                    val parent=p.getString("parent");val child=p.getString("child");val kind=p.getString("kind");val qty=bounded(p.getLong("quantity"),true);val data=p.getJSONObject("data");val source=supply(parent)
                    checkRule(kind in setOf("BATCH","UNIT","CUT"),"SECTOR_SPLIT_KIND")
                    var expiry=source["expiry"]
                    when(kind){
                        "BATCH"->{val mode=data.getString("mode");val date=data.optString("date");val next=data.optString("nextCheck");SectorPolicy.conservation(mode,date,next);expiry=date.ifBlank {null};nonblank(data.getString("batch"))}
                        "UNIT"->{checkRule(qty==1000L && source["unit"] in setOf("piece","pièce","unite","unité"),"SECTOR_UNIT_QUANTITY");SectorPolicy.identity(data.getString("mode"),data.optString("imei"),data.optString("serial"));data.put("imei",data.optString("imei").trim());data.put("serial",data.optString("serial").trim().uppercase(java.util.Locale.ROOT));checkRule(data.getString("condition") in setOf("NEW","REFURBISHED","USED","OPEN_BOX","DEMO","OTHER"),"SECTOR_UNIT_CONDITION");checkRule(data.getString("physical") in setOf("EXCELLENT","VERY_GOOD","GOOD","FAIR","DAMAGED"),"SECTOR_PHYSICAL");checkRule(data.getString("warranty") in setOf("STORE","SUPPLIER","MANUFACTURER","NONE","OTHER"),"SECTOR_WARRANTY");SectorPolicy.warrantyEnd(LocalDate.now().toString(),data.getInt("days"));checkRule(data.getString("warranty")!="NONE" || data.getInt("days")==0,"SECTOR_WARRANTY_DURATION");if(data.getString("mode")=="NA")nonblank(data.getString("identityReason"));if(data.has("price")){auth("catalog.write");bounded(data.getLong("price"))}}
                        "CUT"->{val isolated=bounded(data.optLong("isolated"));SectorPolicy.remainder(stock(parent),qty,isolated)}
                    }
                    sectorChild(op,at,parent,child,qty,expiry,kind,data,reason)
                    when(kind){
                        "BATCH"->write("INSERT INTO sector_food VALUES(?,?,?,?,?,?)",child,actor.store,data.getString("batch"),data.getString("mode"),data.optString("nextCheck").ifBlank {null},data.toString())
                        "UNIT"->write("INSERT INTO sector_units VALUES(?,?,?,?,?,?,?,?,?,?,?)",child,actor.store,data.getString("mode"),data.optString("imei").ifBlank {null},data.optString("serial").trim().uppercase(java.util.Locale.ROOT).ifBlank {null},data.getString("condition"),data.getString("physical"),if(data.has("price"))data.getLong("price") else null,data.getString("warranty"),data.getInt("days"),data.toString())
                        "CUT"->{val isolated=data.optLong("isolated");if(isolated>0){stockMove(op,actor.store,parent,"AVAILABLE",-isolated,reason);stockMove(op,actor.store,parent,"TO_DECIDE",isolated,reason);riskInsert(op,at,newId(),actor.store,parent,isolated,"OTHER","SECTOR_CUT",child,reason)}}
                    }
                    json("child" to child,"parent" to parent,"kind" to kind,"quantity" to qty,"data" to data)
                }
                "TRACK_MANY","BULK_CHECK" -> {
                    val ids=p.getJSONArray("supplies");val selected=(0 until ids.length()).map {ids.getString(it)}
                    checkRule(selected.size in 1..100 && selected.distinct().size==selected.size,"SECTOR_LINES")
                    val next=p.optString("nextCheck");if(next.isNotBlank())LocalDate.parse(next)
                    selected.forEach {sid->val source=supply(sid)
                        if(action=="TRACK_MANY") {
                            val mode=p.getString("mode");checkRule(mode in setOf("PHYSICAL","NA"),"SECTOR_CONSERVATION");SectorPolicy.conservation(mode,"",next)
                            checkRule(source["expiry"]==null,"SECTOR_EXPIRY_EXTENSION_FORBIDDEN")
                            checkRule(one("SELECT supply FROM sector_unit_current WHERE supply=?",sid)==null,"SECTOR_UNIT_CANNOT_SPLIT")
                            write("INSERT INTO sector_food VALUES(?,?,?,?,?,?)",sid,actor.store,"N/A",mode,next.ifBlank {null},json("batch" to "N/A","mode" to mode,"nextCheck" to next).toString())
                        } else {
                            checkRule(one("SELECT supply FROM sector_food WHERE store=? AND supply=? AND mode='PHYSICAL'",actor.store,sid)!=null,"SECTOR_PHYSICAL_TRACKING_REQUIRED")
                            write("INSERT INTO sector_checks VALUES(?,?,?,?,?,?,?)",newId(),actor.store,sid,"OK",0,next.ifBlank {null},op)
                        }
                    }
                    json("supplies" to ids,"nextCheck" to next,"mode" to p.optString("mode"),"stockChanged" to false)
                }
                "YIELD_OBSERVE" -> {
                    auth("stock.read");val session=p.getString("session");val sid=p.getString("supply");val source=supply(sid);val pack=one("SELECT * FROM catalog_packaging WHERE store=? AND id=? AND archived=0",actor.store,p.getString("packaging")) ?: error("PACKAGING_UNKNOWN")
                    checkRule(pack["product"]==source["product"],"SECTOR_SCOPE")
                    checkRule(p.getBoolean("conversionConfirmed"),"SECTOR_YIELD_CAUSE_REQUIRED")
                    val count=one("SELECT l.* FROM stocktake_lines l JOIN stocktake_sessions s ON s.id=l.session WHERE s.store=? AND s.id=? AND s.status='VALIDATED' AND l.supply=? AND l.bucket='AVAILABLE' AND l.counted>0 AND l.expected>0",actor.store,session,sid) ?: error("SECTOR_VALIDATED_COUNT_REQUIRED")
                    val expected=count.getValue("expected")!!.toLong();val observed=count.getValue("counted")!!.toLong()
                    val proposed=CostEngine.Exact(pack.getValue("numerator")!!.toLong(),pack.getValue("denominator")!!.toLong()).multiply(CostEngine.Exact(observed,expected))
                    checkRule(proposed.numerator.bitLength()<=63 && proposed.denominator.bitLength()<=63,"INVALID_INTEGER")
                    bounded(proposed.numerator.toLong(),true);bounded(proposed.denominator.toLong(),true)
                    val data=json("oldNumerator" to pack["numerator"],"oldDenominator" to pack["denominator"],"numerator" to proposed.numerator.toString(),"denominator" to proposed.denominator.toString(),"reason" to reason)
                    write("INSERT INTO sector_yield_observations VALUES(?,?,?,?,?,?,?,?,?,?,?)",p.getString("id"),actor.store,source.getValue("product"),p.getString("packaging"),session,sid,expected,observed,pack.getValue("revision"),data.toString(),op)
                    json("observation" to p.getString("id"),"proposal" to data,"applied" to false)
                }
                "YIELD_APPLY" -> {
                    val observation=one("SELECT * FROM sector_yield_observations WHERE store=? AND id=?",actor.store,p.getString("id")) ?: error("SECTOR_OBSERVATION_UNKNOWN")
                    checkRule(one("SELECT observation FROM sector_yield_decisions WHERE observation=?",p.getString("id"))==null,"SECTOR_YIELD_ALREADY_APPLIED")
                    val pack=one("SELECT * FROM catalog_packaging WHERE store=? AND id=? AND archived=0",actor.store,observation.getValue("packaging")!!) ?: error("PACKAGING_UNKNOWN")
                    checkRule(pack["revision"]==observation["pack_revision"],"SECTOR_REVISION")
                    val data=JSONObject(observation.getValue("data")!!)
                    savePackaging(op+"-conversion",pack.getValue("id")!!,pack.getValue("product")!!,pack.getValue("label")!!,pack["format_label"],data.getString("numerator").toLong(),data.getString("denominator").toLong(),"OBSERVED",reason)
                    write("INSERT INTO sector_yield_decisions VALUES(?,?,?,?)",p.getString("id"),actor.store,at,op)
                    json("observation" to p.getString("id"),"applied" to true,"historicalInputsChanged" to false)
                }
                "CHECK" -> {
                    val sid=p.getString("supply");supply(sid);val qty=bounded(p.optLong("quantity"));val outcome=p.getString("outcome");checkRule(outcome in setOf("OK","ISOLATE"),"SECTOR_CHECK_OUTCOME")
                    val next=p.optString("nextCheck");if(next.isNotBlank())LocalDate.parse(next)
                    checkRule(if(outcome=="ISOLATE")qty>0 else qty==0L,"SECTOR_QUANTITY")
                    if(outcome=="ISOLATE"){stockMove(op,actor.store,sid,"AVAILABLE",-qty,reason);stockMove(op,actor.store,sid,"TO_DECIDE",qty,reason);riskInsert(op,at,newId(),actor.store,sid,qty,"OTHER","PHYSICAL_CHECK",sid,reason)}
                    write("INSERT INTO sector_checks VALUES(?,?,?,?,?,?,?)",newId(),actor.store,sid,outcome,qty,next.ifBlank {null},op)
                    json("supply" to sid,"outcome" to outcome,"quantity" to qty,"nextCheck" to next)
                }
                "OPEN" -> {
                    val id=p.getString("id");val table=p.optString("table").ifBlank {null};if(table!=null)sectorDoc(table,"TABLE")
                    checkRule(p.getInt("people") in 1..1000,"SECTOR_PEOPLE");nonblank(p.getString("server"))
                    write("INSERT INTO sector_sessions VALUES(?,?,?,?,?,?,?,?,?,?)",id,actor.store,table,p.getInt("people"),p.getString("server"),"OPEN",0,at,null,json("openedBy" to actor.id).toString())
                    json("session" to id,"table" to table,"people" to p.getInt("people"))
                }
                "ORDER" -> {
                    val session=p.getString("session");sectorSession(session);val sid=p.getString("supply");val source=supply(sid);val qty=bounded(p.getLong("quantity"),true);val price=bounded(p.getLong("price"));val rule=one("SELECT * FROM product_preparation_rules WHERE store=? AND product=?",actor.store,source.getValue("product")!!) ?: error("PREPARATION_RULE_REQUIRED")
                    val station=one("SELECT * FROM preparation_stations WHERE store=? AND id=?",actor.store,rule.getValue("station")!!) ?: error("PREPARATION_STATION_INVALID")
                    val requiresPreparation=rule.getValue("requires_preparation")=="1"
                    val route=PreparationPolicy.route(requiresPreparation,station.getValue("requires_preparation")=="1",station.getValue("active")=="1")
                    if(p.has("ruleRevision"))PreparationPolicy.revision(p.getLong("ruleRevision"),rule.getValue("revision")!!.toLong())
                    if(p.has("stationRevision"))PreparationPolicy.revision(p.getLong("stationRevision"),station.getValue("revision")!!.toLong())
                    if(p.has("route"))checkRule(p.getString("route")==route,"PREPARATION_MANUAL_ROUTE_FORBIDDEN")
                    val preparation=json("requiresPreparation" to requiresPreparation,"stationId" to station.getValue("id")!!,"stationLabel" to station.getValue("label")!!,"stationRevision" to station.getValue("revision")!!.toLong(),"ruleRevision" to rule.getValue("revision")!!.toLong())
                    val config=one("SELECT data FROM sector_documents WHERE store=? AND id='restaurant' AND kind='CONFIG'",actor.store)?.let {JSONObject(it.getValue("data")!!)}
                    if(config?.optString("granularity")=="TABLE")checkRule(p.optString("seat").isBlank(),"SECTOR_TABLE_GRANULARITY")
                    if(config?.optString("granularity")=="SEAT")nonblank(p.optString("seat"))
                    checkRule(source["expiry"]==null || !LocalDate.parse(source["expiry"]).isBefore(LocalDate.now()),"EXPIRED_NOT_SELLABLE")
                    checkRule(one("SELECT supply FROM sector_unit_current WHERE supply=?",sid)==null || qty==1000L,"SECTOR_UNIT_QUANTITY")
                    if(price!=source.getValue("price")!!.toLong())auth("sale.negotiate")
                    rows("SELECT s.id FROM supplies s JOIN lots l ON l.id=s.lot WHERE l.store=? AND s.product=? AND s.expiry>=? AND (?='' OR s.expiry<?)",actor.store,source.getValue("product")!!,LocalDate.now().toString(),source["expiry"].orEmpty(),source["expiry"].orEmpty()).forEach {earlier->checkRule(stock(earlier.getValue("id")!!)==0L,"SECTOR_FEFO_PRIORITY")}
                    stockMove(op,actor.store,sid,"AVAILABLE",-qty,reason);stockMove(op,actor.store,sid,"RESERVED",qty,reason)
                    val commercial=p.optString("salePackaging").takeIf {it.isNotBlank()}?.let {packId ->
                        val sku=source.getValue("product")!!;val pack=activeSalePack(packId,sku)
                        val entered=p.getString("saleQuantity")
                        checkRule(entered.length<=32 && packQuantity(entered,pack,sku)==qty,"SALE_PACK_QUANTITY")
                        val tariff=salePackageTariff(packId)
                        if(p.has("expectedPackTariff"))checkRule((if(p.isNull("expectedPackTariff"))null else p.getLong("expectedPackTariff"))==tariff,"SALE_PACK_TARIFF_CHANGED")
                        SalePackSlice(p.getString("id"),packId,pack.getString("label"),entered,qty,qty,tariff=tariff)
                    }
                    val pieces=if(source["unit"] in setOf("piece","pièce","unite","unité","portion","portions") && qty%1000L==0L && qty<=100000L)(qty/1000).toInt() else 1
                    val orderIds=(0 until pieces).map {index->if(index==0)p.getString("id") else p.getString("id")+"-"+index}
                    val bills=commercial?.let {selection ->selection.tariff?.let {tariff ->tariffShares(packagePrice(selection.entered,tariff),orderIds.map {it to qty/pieces})}}
                    orderIds.forEach {id->write("INSERT INTO sector_orders VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",id,actor.store,session,sid,qty/pieces,price,p.optString("seat"),route,"ORDERED",0,at,null,json("orderedAt" to at,"group" to p.getString("id"),"preparation" to preparation).apply {if(commercial!=null)put("salePack",commercial.copy(stock=qty/pieces,billed=bills?.getValue(id)).jsonValue())}.toString())}
                    // A line for a real numbered seat feeds the seat's own
                    // service record (order taken, possibly reopened after
                    // service when the guest orders more).
                    val orderedSeat=p.optString("seat")
                    if(orderedSeat.isNotBlank()){
                        val sessionRow=one("SELECT * FROM sector_sessions WHERE store=? AND id=?",actor.store,session)
                        if(sessionRow!=null && floorSeatLabel(sessionRow,orderedSeat)){upsertSeatOrdered(session,orderedSeat,at);syncFloorSession(session,at)}
                    }
                    json("order" to p.getString("id"),"orders" to JSONArray(orderIds),"session" to session)
                }
                "ORDER_STATE" -> {
                    val row=one("SELECT * FROM sector_orders WHERE store=? AND id=?",actor.store,p.getString("id")) ?: error("SECTOR_ORDER_UNKNOWN");sectorSession(row.getValue("session")!!)
                    checkRule(row.getValue("revision")!!.toLong()==p.getLong("revision"),"SECTOR_REVISION");val status=p.getString("status")
                    applyOrderTransition(op,at,row,status,reason)
                    json("order" to p.getString("id"),"status" to status,"previous" to mapJson(row))
                }
                "SEAT_IN" -> {
                    // "Il vient d'entrer": the seat becomes occupied and its
                    // clock starts. The table's open session is found or
                    // created (floor-managed); people follows the seats.
                    val tableId=p.getString("table");val doc=sectorDoc(tableId,"TABLE")
                    val existingSession=one("SELECT * FROM sector_sessions WHERE store=? AND table_id=? AND status='OPEN'",actor.store,tableId)
                    val capacity=if(existingSession==null)JSONObject(doc.getValue("data")!!).getInt("capacity") else effectiveFloorCapacity(existingSession,doc)
                    val seatNo=p.getInt("seatNo");checkRule(seatNo in 1..capacity,"SECTOR_SEAT_RANGE")
                    val seat=doc.getValue("label")!!+seatNo
                    var session=one("SELECT * FROM sector_sessions WHERE store=? AND table_id=? AND status='OPEN'",actor.store,tableId)
                    if(session==null){
                        val server=nonblank(p.optString("server").ifBlank {actor.id})
                        write("INSERT INTO sector_sessions VALUES(?,?,?,?,?,?,?,?,?,?)",p.getString("id"),actor.store,tableId,0,server,"OPEN",0,at,null,json("openedBy" to actor.id,"floor" to true).toString())
                        session=one("SELECT * FROM sector_sessions WHERE store=? AND id=?",actor.store,p.getString("id"))!!
                    } else if(!JSONObject(session.getValue("data")!!).optBoolean("floor")){
                        // Adopt a session opened by the older flow: it becomes
                        // floor-managed, its unseated guests stay counted.
                        val d=JSONObject(session.getValue("data")!!);val active=scalar("SELECT COUNT(*) FROM sector_seats WHERE session=? AND status<>'DONE'",session.getValue("id")!!).toInt()
                        d.put("floor",true);d.put("groupPeople",maxOf(0,session.getValue("people")!!.toInt()-active))
                        write("UPDATE sector_sessions SET data=?,revision=revision+1 WHERE id=?",d.toString(),session.getValue("id")!!)
                        session=one("SELECT * FROM sector_sessions WHERE store=? AND id=?",actor.store,session.getValue("id")!!)!!
                    }
                    val sid=session.getValue("id")!!;val existing=seatRow(sid,seat)
                    checkRule(existing==null || existing["status"]=="DONE","SECTOR_SEAT_OCCUPIED")
                    if(existing==null)write("INSERT INTO sector_seats VALUES(?,?,?,?,?,?,?,?,?,?)",sid,seat,"SEATED",at,null,null,null,null,0,json("by" to actor.id).toString())
                    else write("UPDATE sector_seats SET status='SEATED',installed_at=?,taken_at=NULL,served_at=NULL,paid_at=NULL,sale=NULL,data=?,revision=revision+1 WHERE session=? AND seat=?",at,JSONObject(existing.getValue("data")!!).put("personPresent",true).toString(),sid,seat)
                    syncFloorSession(sid,at)
                    json("session" to sid,"seat" to seat,"table" to tableId)
                }
                "SEAT_OUT" -> {
                    // The guest leaves without (more) unsettled lines: the
                    // seat is released. A seat with open lines must first be
                    // settled or moved — never silently dropped.
                    val session=p.getString("session");sectorSession(session);val seat=nonblank(p.getString("seat"))
                    val row=seatRow(session,seat) ?: error("SECTOR_SEAT_UNKNOWN")
                    checkRule(row["status"]!="DONE","SECTOR_SEAT_UNKNOWN")
                    checkRule(scalar("SELECT COUNT(*) FROM sector_orders WHERE session=? AND seat=? AND status NOT IN ('PAID','CANCELLED')",session,seat)==0L,"SECTOR_SEAT_HAS_ORDERS")
                    val d=JSONObject(row.getValue("data")!!).put("leftAt",at)
                    write("UPDATE sector_seats SET status='DONE',data=?,revision=revision+1 WHERE session=? AND seat=?",d.toString(),session,seat)
                    closeGroupIfEmptied(session,seat,at);syncFloorSession(session,at)
                    json("session" to session,"seat" to seat)
                }
                "SEAT_SERVED" -> {
                    // Serving is not a shortcut through preparation: every prep line must already be READY.
                    val session=p.getString("session");sectorSession(session);val seat=nonblank(p.getString("seat"))
                    val pending=rows("SELECT * FROM sector_orders WHERE store=? AND session=? AND seat=? AND status IN ('ORDERED','PREPARING','READY') ORDER BY rowid",actor.store,session,seat)
                    checkRule(pending.isNotEmpty(),"SECTOR_SEAT_NO_ORDERS")
                    checkRule(pending.all {it["route"]=="BAR" && it["status"]=="ORDERED" || it["route"]=="KITCHEN" && it["status"]=="READY"},"PREPARATION_NOT_READY")
                    pending.forEach {row ->applyOrderTransition(op,at,row,"SERVED",reason)}
                    val seatRowNow=seatRow(session,seat)
                    if(seatRowNow!=null && seatRowNow["status"]!="DONE")write("UPDATE sector_seats SET status='SERVED',served_at=?,revision=revision+1 WHERE session=? AND seat=?",at,session,seat)
                    json("session" to session,"seat" to seat,"served" to pending.size)
                }
                "GROUP_CREATE" -> {
                    val id=p.getString("id");val label=nonblank(p.getString("label"));val color=p.getInt("color");checkRule(color in 0..11,"SECTOR_GROUP_COLOR")
                    val members=p.getJSONArray("members").objects().map {it.getString("session") to nonblank(it.getString("seat"))}
                    checkRule(members.size in 2..50 && members.distinct().size==members.size,"SECTOR_GROUP_MEMBERS")
                    members.forEach {(session,seat)->
                        sectorSession(session);val row=seatRow(session,seat) ?: error("SECTOR_SEAT_UNKNOWN")
                        checkRule(row["status"]!="DONE","SECTOR_SEAT_UNKNOWN")
                        checkRule(openGroupOfSeat(session,seat)==null,"SECTOR_GROUP_ALREADY")
                    }
                    write("INSERT INTO sector_groups VALUES(?,?,?,?,?,?,?,?)",id,actor.store,label,color,"OPEN",at,null,json("createdBy" to actor.id).toString())
                    members.forEach {(session,seat)->write("INSERT INTO sector_group_seats VALUES(?,?,?)",id,session,seat)}
                    json("group" to id,"label" to label,"members" to members.size)
                }
                "GROUP_DISSOLVE" -> {
                    val group=one("SELECT * FROM sector_groups WHERE store=? AND id=? AND status='OPEN'",actor.store,p.getString("group")) ?: error("SECTOR_GROUP_UNKNOWN")
                    val linked=groupMembers(group.getValue("id")!!).map {it.getValue("session")!!}.distinct()
                    closeGroup(group,at,json("closedBy" to "DISSOLVED"))
                    linked.forEach {syncFloorSession(it,at)}
                    json("group" to group.getValue("id")!!)
                }
                "GROUP_PAY" -> {
                    val group=one("SELECT * FROM sector_groups WHERE store=? AND id=? AND status='OPEN'",actor.store,p.getString("group")) ?: error("SECTOR_GROUP_UNKNOWN")
                    val gid=group.getValue("id")!!;val members=groupMembers(gid)
                    val lines=members.flatMap {m ->rows("SELECT * FROM sector_orders WHERE store=? AND session=? AND seat=? AND status='SERVED' AND sale IS NULL ORDER BY rowid",actor.store,m.getValue("session")!!,m.getValue("seat")!!)}.distinctBy {it.getValue("id")!!}
                    val ids=lines.map {it.getValue("id")!!}
                    FloorServicePolicy.exactOrders(p.getJSONArray("lines").objects().map {it.getString("id")},ids)
                    val cart=lines.map {row ->val sid=row.getValue("supply")!!;val src=supply(sid);CartLine(sid,src.getValue("name")!!,src.getValue("unit")!!,row.getValue("quantity")!!.toLong(),row.getValue("price")!!.toLong())}
                    val total=serviceBill(lines.map(::mapJson))
                    val payments=p.getJSONArray("payments").objects().map {it.getString("method") to it.getLong("amount")}
                    checkRule(payments.all {it.second>0} && payments.fold(0L){sum,pay ->Math.addExact(sum,pay.second)}==total,"SECTOR_GROUP_PAYMENT_INCOMPLETE")
                    val sold=sale(op+"-group-sale",cart,payments,reason=reason,servedOrders=ids,servedGroup=gid)
                    val saleId=sold.getString("sale")
                    lines.groupBy {it.getValue("session")!!}.forEach {(session,part) ->
                        write("INSERT INTO sector_session_sales VALUES(?,?,?,?)",session,saleId,nonblank(p.optString("payer").ifBlank {group.getValue("label")!!}),JSONArray(part.map {it.getValue("id")!!}).toString())
                        part.map {it.getValue("seat")!!}.distinct().forEach {seat ->settleSeatIfComplete(session,seat,at,saleId)}
                    }
                    val outstanding=members.any {m ->scalar("SELECT COUNT(*) FROM sector_orders WHERE store=? AND session=? AND seat=? AND status NOT IN ('PAID','CANCELLED')",actor.store,m.getValue("session")!!,m.getValue("seat")!!)>0L}
                    val current=one("SELECT * FROM sector_groups WHERE store=? AND id=?",actor.store,gid)!!
                    val stillSeated=members.any {m ->floorSeatHasPerson(seatRow(m.getValue("session")!!,m.getValue("seat")!!))}
                    if(!outstanding && !stillSeated && current["status"]=="OPEN")closeGroup(current,at,json("closedBy" to "GROUP_PAY","sale" to saleId,"invoice" to sold.getString("invoice")))
                    members.map {it.getValue("session")!!}.distinct().forEach {syncFloorSession(it,at)}
                    json("group" to gid,"sale" to saleId,"invoice" to sold.getString("invoice"),"total" to total,"remainingOrders" to outstanding,"remainingPeople" to stillSeated)
                }
                "FLOOR_MOVE" -> moveFloorService(op,p,at,reason)
                "MOVE" -> {
                    val source=sectorSession(p.getString("session"))
                    checkRule(source["table_id"].isNullOrBlank(),"FLOOR_MOVE_USE_PLAN")
                    checkRule(tableGroup(source.getValue("id")!!)==null && tableGroup(p.getString("target"))==null,"FLOOR_TABLE_GROUP_ACTIVE")
                    if(p.has("targetTable")) {
                        val tableId=p.getString("targetTable");val doc=sectorDoc(tableId,"TABLE")
                        val seatNo=p.getInt("targetSeatNo")
                        val existingTarget=one("SELECT * FROM sector_sessions WHERE store=? AND table_id=? AND status='OPEN'",actor.store,tableId)
                        val capacity=if(existingTarget==null)JSONObject(doc.getValue("data")!!).getInt("capacity") else effectiveFloorCapacity(existingTarget,doc)
                        checkRule(seatNo in 1..capacity && p.optString("seat")==doc.getValue("label")!!+seatNo,"SECTOR_SEAT_RANGE")
                        val current=one("SELECT id FROM sector_sessions WHERE store=? AND table_id=? AND status='OPEN'",actor.store,tableId)
                        if(current==null) {
                            write("INSERT INTO sector_sessions VALUES(?,?,?,?,?,?,?,?,?,?)",p.getString("target"),actor.store,tableId,0,actor.id,"OPEN",0,at,null,json("openedBy" to actor.id,"floor" to true).toString())
                        } else checkRule(current["id"]==p.getString("target"),"SECTOR_SESSION_CHANGED")
                    }
                    val target=sectorSession(p.getString("target"))
                    checkRule(target["table_id"].isNullOrBlank(),"FLOOR_MOVE_USE_PLAN");checkRule(source["id"]!=target["id"],"SECTOR_SAME_SESSION")
                    val ids=p.getJSONArray("orders");checkRule(ids.length()<=100,"SECTOR_LINES")
                    for(i in 0 until ids.length()){val id=ids.getString(i);val row=one("SELECT * FROM sector_orders WHERE store=? AND id=? AND session=? AND status NOT IN ('PAID','CANCELLED')",actor.store,id,p.getString("session")) ?: error("SECTOR_ORDER_CHANGED");write("UPDATE sector_orders SET session=?,seat=?,revision=revision+1 WHERE id=?",p.getString("target"),p.optString("seat"),id)}
                    val people=p.optInt("people");val sourcePeople=source.getValue("people")!!.toInt();checkRule(people in 0..sourcePeople && target.getValue("people")!!.toInt()+people<=1000,"SECTOR_PEOPLE")
                    if(people>0){
                        if(people==sourcePeople){checkRule(scalar("SELECT COUNT(*) FROM sector_orders WHERE session=? AND status NOT IN ('PAID','CANCELLED')",p.getString("session"))==0L,"SECTOR_UNSETTLED_ORDERS");write("UPDATE sector_sessions SET status='CLOSED',closed=?,revision=revision+1 WHERE id=?",at,p.getString("session"))}
                        else write("UPDATE sector_sessions SET people=people-?,revision=revision+1 WHERE id=?",people,p.getString("session"))
                        write("UPDATE sector_sessions SET people=people+?,revision=revision+1 WHERE id=?",people,p.getString("target"))
                    }
                    // Moving a person: their seat record follows them. The
                    // source seat closes (marked as moved) once none of its
                    // lines remain behind; the destination seat inherits
                    // the original installation and service instants.
                    val seatFrom=p.optString("seatFrom");val seatTo=p.optString("seat")
                    if(seatFrom.isNotBlank()){
                        val srcRow=seatRow(p.getString("session"),seatFrom)
                        if(srcRow!=null && srcRow["status"]!="DONE"){
                            val remaining=scalar("SELECT COUNT(*) FROM sector_orders WHERE session=? AND seat=? AND status NOT IN ('PAID','CANCELLED')",p.getString("session"),seatFrom)
                            if(remaining==0L){val d=JSONObject(srcRow.getValue("data")!!).put("movedTo",p.getString("target"));write("UPDATE sector_seats SET status='DONE',data=?,revision=revision+1 WHERE session=? AND seat=?",d.toString(),p.getString("session"),seatFrom);closeGroupIfEmptied(p.getString("session"),seatFrom,at)}
                        }
                        if(seatTo.isNotBlank() && (srcRow==null || srcRow["status"]!="DONE")){
                            val tgtRow=seatRow(p.getString("target"),seatTo)
                            checkRule(tgtRow==null || tgtRow["status"]=="DONE","SECTOR_SEAT_OCCUPIED")
                            val movedStatuses=rows("SELECT status FROM sector_orders WHERE session=? AND seat=? AND status NOT IN ('PAID','CANCELLED')",p.getString("target"),seatTo).map {it.getValue("status")!!}
                            val st=when {movedStatuses.isNotEmpty() && movedStatuses.all {it=="SERVED"}->"SERVED";movedStatuses.isNotEmpty()->"ORDERED";else->srcRow?.get("status") ?: "SEATED"}
                            if(tgtRow==null)write("INSERT INTO sector_seats VALUES(?,?,?,?,?,?,?,?,?,?)",p.getString("target"),seatTo,st,srcRow?.get("installed_at") ?: at,srcRow?.get("taken_at"),if(st=="SERVED")srcRow?.get("served_at") else null,null,null,0,json("movedFrom" to p.getString("session")).toString())
                            else write("UPDATE sector_seats SET status=?,installed_at=?,taken_at=?,served_at=?,paid_at=NULL,sale=NULL,revision=revision+1 WHERE session=? AND seat=?",st,srcRow?.get("installed_at") ?: at,srcRow?.get("taken_at"),if(st=="SERVED")srcRow?.get("served_at") else null,p.getString("target"),seatTo)
                        }
                        syncFloorSession(p.getString("session"),at);syncFloorSession(p.getString("target"),at)
                    }
                    json("source" to source["id"],"target" to target["id"],"orders" to ids,"people" to people)
                }
                "PAY" -> {
                    checkRule(tableGroup(p.getString("session"))==null,"FLOOR_TABLE_GROUP_ACTIVE")
                    val session=p.getString("session");sectorSession(session);val ids=p.getJSONArray("orders");checkRule(ids.length() in 1..100,"SECTOR_LINES")
                    val selected=(0 until ids.length()).map {ids.getString(it)};checkRule(selected.distinct().size==selected.size,"SECTOR_DUPLICATE_ORDER")
                    val lines=selected.map {id->one("SELECT * FROM sector_orders WHERE store=? AND session=? AND id=? AND status='SERVED'",actor.store,session,id) ?: error("SECTOR_ORDER_NOT_SERVED")}
                    val cart=lines.map {row->val sid=row.getValue("supply")!!;val source=supply(sid);val qty=row.getValue("quantity")!!.toLong();CartLine(sid,source.getValue("name")!!,source.getValue("unit")!!,qty,row.getValue("price")!!.toLong())}
                    val methods=p.getJSONArray("payments").objects().map {it.getString("method") to it.getLong("amount")}
                    val customer=p.optString("customer").ifBlank {null}
                    val sold=sale(op+"-sale",cart,methods,customerId=customer,reason=reason,servedOrders=selected)
                    val saleId=sold.getString("sale")
                    
                    write("INSERT INTO sector_session_sales VALUES(?,?,?,?)",session,saleId,nonblank(p.getString("payer")),ids.toString())
                    // Seats whose lines are now all settled are released,
                    // with the payment instant and the settling sale kept.
                    lines.map {it.getValue("seat")!!}.distinct().forEach {seat->settleSeatIfComplete(session,seat,at,saleId)}
                    syncFloorSession(session,at)
                    json("session" to session,"sale" to sold,"payer" to p.getString("payer"))
                }
                "CLOSE" -> {
                    val id=p.getString("session");val row=sectorSession(id);checkRule(tableGroup(id)==null,"FLOOR_TABLE_GROUP_ACTIVE");checkRule(scalar("SELECT COUNT(*) FROM sector_orders WHERE session=? AND status NOT IN ('PAID','CANCELLED')",id)==0L,"SECTOR_UNSETTLED_ORDERS")
                    checkRule(scalar("SELECT COUNT(*) FROM sector_seats WHERE session=? AND status<>'DONE'",id)==0L,"FLOOR_SESSION_OCCUPIED")
                    write("UPDATE sector_sessions SET status='CLOSED',closed=?,revision=revision+1 WHERE id=?",at,id)
                    json("session" to id,"closed" to at,"previous" to mapJson(row))
                }
                "PRODUCE" -> {
                    val product=p.getString("product");sectorProduct(product);val outputUnit=one("SELECT unit FROM products WHERE id=?",product)?.get("unit");checkRule(outputUnit in setOf("portion","portions","piece","pièce","unite","unité"),"SECTOR_OUTPUT_UNIT");val qty=bounded(p.getLong("quantity"),true);val recipe=p.optString("recipe").ifBlank {null};val consumed=JSONArray();var total=CostEngine.Exact(0,1);var known=recipe!=null
                    if(recipe!=null){val doc=sectorDoc(recipe,"RECIPE");val data=JSONObject(doc.getValue("data")!!);checkRule(data.getString("output")==product,"SECTOR_RECIPE_OUTPUT")
                        sectorIngredients(data).forEach {ingredient->val needed=SectorPolicy.scaled(ingredient.getLong("quantity"),qty,data.getLong("yield"));var remaining=needed
                            val candidates=rows("SELECT s.id FROM supplies s JOIN lots l ON l.id=s.lot WHERE l.store=? AND s.product=? AND (s.expiry IS NULL OR s.expiry>=?) ORDER BY s.expiry IS NULL,s.expiry,s.rowid",actor.store,ingredient.getString("product"),LocalDate.now().toString())
                            candidates.forEach {candidate->val sid=candidate.getValue("id")!!;val take=minOf(remaining,stock(sid));if(take>0){checkRule(one("SELECT supply FROM sector_unit_current WHERE supply=?",sid)==null,"SECTOR_SERIAL_INGREDIENT");val cost=stockCost(actor.store,sid,take);if(cost.getBoolean("known")){val value=cost.getJSONObject("value");total=total.add(exact(value.getString("n"),value.getString("d")))}else known=false;stockMove(op,actor.store,sid,"AVAILABLE",-take,reason);consumed.put(json("supply" to sid,"quantity" to take,"cost" to cost));remaining-=take}}
                            checkRule(remaining==0L,"INSUFFICIENT_AVAILABLE_STOCK")
                        }
                    }
                    val lot=newId();val sid=p.getString("supply");val expiry=p.optString("expiry").ifBlank {null};if(expiry!=null)checkRule(!LocalDate.parse(expiry).isBefore(LocalDate.now()),"EXPIRED_NOT_SELLABLE")
                    write("INSERT INTO lots VALUES(?,?)",lot,actor.store);assignReference("LOT",lot,actor.store,at);write("INSERT INTO supplies VALUES(?,?,?,?,?,?,?,?,?)",sid,lot,product,"Production interne",op,qtyText(qty),"portion",qty,expiry);stockMove(op,actor.store,sid,"AVAILABLE",qty,reason)
                    val data=json("recipe" to recipe,"consumed" to consumed,"knownCost" to known,"cost" to if(known)exactJson(total) else null)
                    write("INSERT INTO sector_productions VALUES(?,?,?,?,?,?,?)",newId(),actor.store,sid,recipe,qty,data.toString(),op)
                    if(known){val unit=total.multiply(CostEngine.Exact(1000,qty));write("INSERT INTO cost_landed_versions VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",actor.store,newId(),sid,total.roundTo(1,RoundingMode.HALF_UP),0,qty,"ACCEPTED",unit.numerator.toString(),unit.denominator.toString(),data.toString(),actor.id,at,reason)}
                    json("supply" to sid,"quantity" to qty,"production" to if(allowed("cost.read"))data else json("recipe" to recipe,"consumed" to consumed.objects().map {json("supply" to it.getString("supply"),"quantity" to it.getLong("quantity"))}))
                }
                "OFFER" -> {
                    auth("sale.negotiate");val sid=p.getString("supply");supply(sid);val qty=bounded(p.getLong("quantity"),true)
                    checkRule(one("SELECT id FROM sector_productions WHERE store=? AND supply=?",actor.store,sid)!=null,"SECTOR_NOT_PREPARATION")
                    checkRule(!StockPolicy.expired(supply(sid)["expiry"],LocalDate.now()),"EXPIRED_NOT_SELLABLE")
                    stockMove(op,actor.store,sid,"AVAILABLE",-qty,reason)
                    write("INSERT INTO sector_portion_events VALUES(?,?,?,?,?,?,?)",newId(),actor.store,sid,qty,"OFFERED",at,op)
                    json("supply" to sid,"offered" to qty,"noCashMovement" to true)
                }
                "CONTAINER" -> {
                    val container=nonblank(p.getString("container"));val from=p.optString("from");val to=p.optString("to");val qty=bounded(p.getLong("quantity"),true);checkRule(from!=to && (from.isNotBlank() || to.isNotBlank()),"SECTOR_CONTAINER_MOVE")
                    checkRule(from in setOf("","FULL","EMPTY","CRATE","CUSTOMER") && to in setOf("","FULL","EMPTY","CRATE","CUSTOMER"),"SECTOR_CONTAINER_COMPARTMENT")
                    if(from.isBlank())auth("stock.initialize")
                    if(to.isBlank())auth("stock.risk.decide")
                    val reference=nonblank(p.getString("reference"));if(from.isNotBlank())write("INSERT INTO sector_container_moves VALUES(?,?,?,?,?,?,?)",newId(),actor.store,container,from,-qty,reference,op)
                    if(to.isNotBlank())write("INSERT INTO sector_container_moves VALUES(?,?,?,?,?,?,?)",newId(),actor.store,container,to,qty,reference,op)
                    val deposit=p.optLong("deposit");if(deposit!=0L){auth("customer.advance");checkRule(deposit!=Long.MIN_VALUE,"SECTOR_AMOUNT");bounded(kotlin.math.abs(deposit),true);commercialCash(op,at,p.getString("method"),deposit,"CONTAINER_DEPOSIT",reference,reason)}
                    json("container" to container,"from" to from,"to" to to,"quantity" to qty,"deposit" to deposit,"reference" to reference)
                }
                "PACK_SALE" -> {
                    val doc=sectorDoc(p.getString("pack"),"PACK");val data=JSONObject(doc.getValue("data")!!);val count=bounded(p.getLong("count"),true);val cart=mutableListOf<CartLine>();val amounts=linkedMapOf<String,Long>()
                    sectorIngredients(data).forEach {component->var remaining=bounded(Math.multiplyExact(component.getLong("quantity"),count),true)
                        rows("SELECT s.id FROM supplies s JOIN lots l ON l.id=s.lot WHERE l.store=? AND s.product=? AND (s.expiry IS NULL OR s.expiry>=?) ORDER BY s.expiry IS NULL,s.expiry,s.rowid",actor.store,component.getString("product"),LocalDate.now().toString()).forEach {row->val sid=row.getValue("id")!!;val take=minOf(remaining,stock(sid));if(take>0){val source=supply(sid);checkRule(one("SELECT supply FROM sector_unit_current WHERE supply=?",sid)==null || take==1000L,"SECTOR_UNIT_QUANTITY");val price=source.getValue("price")!!.toLong();cart.add(CartLine(sid,source.getValue("name")!!,source.getValue("unit")!!,take,price));amounts[sid]=lineAmount(take,price);remaining-=take}}
                        checkRule(remaining==0L,"INSUFFICIENT_AVAILABLE_STOCK")
                    }
                    auth("sale.negotiate");val total=bounded(Math.multiplyExact(data.getLong("price"),count),true);val allocation=CommercialPolicy.negotiate(amounts,total)
                    val methods=p.getJSONArray("payments").objects().map {it.getString("method") to it.getLong("amount")}
                    sale(op+"-sale",cart,methods,customerId=p.optString("customer").ifBlank {null},lineTotals=allocation,reason=reason).put("pack",doc["id"])
                }
                else -> error("SECTOR_ACTION_UNKNOWN")
            }
            result.also {val before=if(it.has("previous"))json("data" to it.opt("previous")) else json();log(op,at,p.optString("id",p.optString("product",p.optString("supply",op))),"SECTOR_"+action,reason,before,it)}
        }
    }
    // ---- VF-5 : mécanisme unique d'attaches photo ----
    // L'image vit dans un fichier de l'application (photos/<boutique>/<id>.jpg),
    // la base ne garde que la référence (table attachments). Aucune photo
    // n'est incluse dans les archives de sauvegarde T9a : après une
    // restauration, une référence peut pointer vers un fichier absent —
    // les écrans tolèrent ce cas (aucune image affichée, jamais de plantage).
    private fun photoFile(relativePath: String): java.io.File = java.io.File(contextForReads.filesDir,relativePath)
    private fun insertAttachment(op: String,at: String,id: String,entity: String,entityId: String,subId: String?,path: String,caption: String,hash: String): JSONObject {
        write("INSERT INTO attachments VALUES(?,?,?,?,?,?,?,?,?,?,?)",id,actor.store,entity,entityId,subId,path,caption,hash,at,actor.id,op)
        return json("photo" to id,"entity" to entity,"target" to entityId,"supply" to subId,"path" to path,"sha256" to hash)
            .also {log(op,at,id,"PHOTO_ATTACHED",caption.ifBlank {"Photo ajoutée"},json(),it)}
    }
    /** Validation de la cible d'une attache, selon l'entité hôte. */
    private fun attachmentTarget(entity: String,entityId: String,subId: String?) {
        when(entity) {
            "PRODUCT" -> {sectorProduct(entityId);if(subId!=null)checkRule(supply(subId)["product"]==entityId,"SECTOR_SCOPE")}
            "SUPPLY" -> supply(entityId)
            "ORDER" -> checkRule(one("SELECT id FROM purchase_orders WHERE store=? AND id=?",actor.store,entityId)!=null,"ATTACHMENT_TARGET_UNKNOWN")
            "SUPPLIER" -> checkRule(one("SELECT id FROM supplier_directory WHERE store=? AND id=?",actor.store,entityId)!=null,"ATTACHMENT_TARGET_UNKNOWN")
            "CHARGE" -> checkRule(one("SELECT id FROM cost_sources WHERE store=? AND id=?",actor.store,entityId)!=null,"ATTACHMENT_TARGET_UNKNOWN")
            "RISK" -> checkRule(one("SELECT id FROM stock_risks WHERE store=? AND id=?",actor.store,entityId)!=null ||
                one("SELECT d.id FROM stock_risk_decisions d JOIN stock_risks r ON r.id=d.risk WHERE r.store=? AND d.id=?",actor.store,entityId)!=null,"ATTACHMENT_TARGET_UNKNOWN")
            else -> error("ATTACHMENT_ENTITY_UNKNOWN")
        }
    }
    /**
     * Attache générique : le fichier a déjà été écrit par l'écran (le chemin
     * fait partie de la référence) ; cette commande valide la cible, le
     * chemin imposé et l'empreinte, puis enregistre la référence. Le droit
     * exigé suit l'entité hôte (AttachmentPolicy.permissionFor). En cas
     * d'échec de la commande, l'écran supprime le fichier orphelin.
     */
    @Synchronized fun attachPhoto(op: String,id: String,entity: String,entityId: String,subId: String?,caption: String,relativePath: String,sha256: String): JSONObject {
        val permission=AttachmentPolicy.permissionFor(entity)
        val cleanCaption=AttachmentPolicy.cleanCaption(caption)
        checkRule(AttachmentPolicy.isValidRelativePath(relativePath,actor.store),"ATTACHMENT_PATH_INVALID")
        checkRule(AttachmentPolicy.isValidSha256(sha256),"ATTACHMENT_HASH_INVALID")
        return command(permission,op,json("kind" to "ATTACHMENT","id" to id,"entity" to entity,"target" to entityId,"supply" to subId,"caption" to cleanCaption,"path" to relativePath,"hash" to sha256)) {at->
            attachmentTarget(entity,entityId,subId)
            checkRule(scalar("SELECT COUNT(*) FROM attachments WHERE store=? AND entity=? AND entity_id=? AND COALESCE(sub_id,'')=?",actor.store,entity,entityId,subId ?: "")<AttachmentPolicy.MAX_PER_TARGET,"ATTACHMENT_LIMIT")
            insertAttachment(op,at,id,entity,entityId,subId,relativePath,cleanCaption,sha256)
        }
    }
    /** Retrait d'une attache (photo ou document) : même droit que l'ajout
     * (AttachmentPolicy) ; l'écran supprime ensuite le fichier dont le
     * chemin est retourné. Journalisé comme l'ajout. */
    @Synchronized fun detachPhoto(op: String,id: String): JSONObject {
        val row=one("SELECT entity,entity_id,path,caption FROM attachments WHERE store=? AND id=?",actor.store,id) ?: error("ATTACHMENT_UNKNOWN")
        val permission=AttachmentPolicy.permissionFor(row.getValue("entity")!!)
        return command(permission,op,json("kind" to "ATTACHMENT_REMOVE","id" to id,"entity" to row.getValue("entity")!!,"target" to row.getValue("entity_id")!!)) {at->
            write("DELETE FROM attachments WHERE store=? AND id=?",actor.store,id)
            json("photo" to id,"path" to row.getValue("path")!!)
                .also {log(op,at,id,"PHOTO_REMOVED",row.getValue("caption")!!.ifBlank {"Photo retirée"},json(),it)}
        }
    }
    /** Référence d'une attache (chemin + empreinte) pour lecture du fichier par l'écran. */
    @Synchronized fun attachmentPhoto(id: String): Pair<String,String> {
        auth("stock.read");val row=one("SELECT path,sha256 FROM attachments WHERE store=? AND id=?",actor.store,id) ?: error("ATTACHMENT_UNKNOWN")
        return row.getValue("path")!! to row.getValue("sha256")!!
    }
    @Synchronized fun attachSectorPhoto(op: String,id: String,product: String,supplyId: String?,caption: String,image: ByteArray): JSONObject {
        // VF-5: l'ancien point d'entrée sectoriel est RACCORDÉ au mécanisme
        // unique — l'image part dans un fichier et la référence dans la
        // table attachments (entité PRODUCT). Les lignes historiques de
        // sector_photos (base64 en base) restent lisibles, jamais réécrites.
        val frozen=image.copyOf();checkRule(frozen.size in 1..2*1024*1024,"SECTOR_PHOTO_SIZE");val hash=MessageDigest.getInstance("SHA-256").digest(frozen).joinToString(""){"%02x".format(it)}
        val path="photos/${actor.store}/$id.jpg"
        return command("catalog.write",op,json("kind" to "SECTOR_PHOTO","id" to id,"product" to product,"supply" to supplyId,"caption" to caption,"hash" to hash)) {at->
            sectorProduct(product);nonblank(caption);if(supplyId!=null)checkRule(supply(supplyId)["product"]==product,"SECTOR_SCOPE")
            val legacy=scalar("SELECT COUNT(*) FROM sector_photos WHERE store=? AND product=? AND COALESCE(supply,'')=?",actor.store,product,supplyId ?: "")
            val generic=scalar("SELECT COUNT(*) FROM attachments WHERE store=? AND entity='PRODUCT' AND entity_id=? AND COALESCE(sub_id,'')=?",actor.store,product,supplyId ?: "")
            checkRule(legacy+generic<8,"SECTOR_PHOTO_LIMIT")
            val file=photoFile(path);file.parentFile?.mkdirs()
            val tmp=java.io.File(file.parentFile,file.name+".tmp");tmp.writeBytes(frozen);check(tmp.renameTo(file)) {"ATTACHMENT_WRITE_FAILED"}
            frozen.fill(0)
            insertAttachment(op,at,id,"PRODUCT",product,supplyId,path,caption,hash)
        }
    }
    @Synchronized fun sectorPhoto(id: String): ByteArray {
        auth("stock.read")
        // Mécanisme unique d'abord : la photo est un fichier référencé.
        one("SELECT path,sha256 FROM attachments WHERE store=? AND id=?",actor.store,id)?.let {att ->
            val file=photoFile(att.getValue("path")!!)
            checkRule(file.isFile,"ATTACHMENT_FILE_MISSING")
            val image=file.readBytes();val hash=MessageDigest.getInstance("SHA-256").digest(image).joinToString(""){"%02x".format(it)}
            checkRule(hash==att["sha256"],"SECTOR_PHOTO_CORRUPT");return image
        }
        // Repli historique : anciennes photos en base64 dans sector_photos.
        val row=one("SELECT image_base64,sha256 FROM sector_photos WHERE store=? AND id=?",actor.store,id) ?: error("SECTOR_PHOTO_UNKNOWN")
        val image=java.util.Base64.getDecoder().decode(row.getValue("image_base64")!!);val hash=MessageDigest.getInstance("SHA-256").digest(image).joinToString(""){"%02x".format(it)}
        checkRule(hash==row["sha256"],"SECTOR_PHOTO_CORRUPT");return image
    }
    /** Permanent layout only. Live customer movements use the service commands, never these APIs. */
    @Synchronized fun initializePreparationStations(op: String): JSONObject {
        return command("catalog.write",op,json("kind" to "PREPARATION_DEFAULTS")) {at ->
            val defaults=listOf(Triple("DIRECT","Comptoir / service direct",false),Triple("KITCHEN","Cuisine",true),Triple("BAR_PREP","Bar / cocktails",true),Triple("GRILL","Grill",true),Triple("PASTRY","Pâtisserie",true))
            var added=0
            defaults.forEach {(id,label,prep) ->
                if(one("SELECT id FROM preparation_stations WHERE store=? AND id=?",actor.store,id)==null && one("SELECT id FROM preparation_stations WHERE store=? AND lower(trim(label))=lower(?)",actor.store,label)==null) {
                    checkRule(scalar("SELECT COUNT(*) FROM preparation_stations WHERE store=?",actor.store)<32L,"PREPARATION_STATION_LIMIT")
                    write("INSERT INTO preparation_stations VALUES(?,?,?,?,?,?)",actor.store,id,label,if(prep)1 else 0,1,0);added++
                }
            }
            json("added" to added).also {log(op,at,"preparation","PREPARATION_DEFAULTS_CREATED","Initialisation des stations",json(),it)}
        }
    }
    @Synchronized fun savePreparationStation(op: String,id: String,label: String,preparation: Boolean,active: Boolean,revision: Long,reason: String): JSONObject {
        nonblank(id);val clean=PreparationPolicy.label(label);nonblank(reason)
        return command("catalog.write",op,json("kind" to "PREPARATION_STATION","id" to id,"label" to clean,"preparation" to preparation,"active" to active,"revision" to revision,"reason" to reason)) {at ->
            val old=one("SELECT * FROM preparation_stations WHERE store=? AND id=?",actor.store,id)
            checkRule((old?.get("revision")?.toLong() ?: -1L)==revision,"SECTOR_REVISION")
            checkRule(one("SELECT id FROM preparation_stations WHERE store=? AND lower(trim(label))=lower(?) AND id<>?",actor.store,clean,id)==null,"PREPARATION_STATION_DUPLICATE")
            if(old==null)checkRule(scalar("SELECT COUNT(*) FROM preparation_stations WHERE store=?",actor.store)<32L,"PREPARATION_STATION_LIMIT")
            if(old!=null && (!active || (old.getValue("requires_preparation")=="1")!=preparation)) {
                checkRule(scalar("SELECT COUNT(*) FROM product_preparation_rules WHERE store=? AND station=?",actor.store,id)==0L,"PREPARATION_STATION_IN_USE")
                val pending=rows("SELECT data FROM sector_orders WHERE store=? AND status NOT IN ('PAID','CANCELLED')",actor.store)
                checkRule(pending.none {JSONObject(it.getValue("data")!!).optJSONObject("preparation")?.optString("stationId")==id},"PREPARATION_STATION_IN_USE")
            }
            if(old==null)write("INSERT INTO preparation_stations VALUES(?,?,?,?,?,?)",actor.store,id,clean,if(preparation)1 else 0,if(active)1 else 0,0)
            else write("UPDATE preparation_stations SET label=?,requires_preparation=?,active=?,revision=revision+1 WHERE store=? AND id=?",clean,if(preparation)1 else 0,if(active)1 else 0,actor.store,id)
            json("station" to id,"revision" to revision+1).also {log(op,at,id,"PREPARATION_STATION_SAVED",reason,old?.let {mapJson(it)} ?: json(),json("label" to clean,"preparation" to preparation,"active" to active))}
        }
    }
    @Synchronized fun saveProductPreparation(op: String,product: String,preparation: Boolean,station: String,revision: Long,stationRevision: Long,reason: String): JSONObject {
        nonblank(reason)
        return command("catalog.write",op,json("kind" to "PRODUCT_PREPARATION","product" to product,"preparation" to preparation,"station" to station,"revision" to revision,"stationRevision" to stationRevision,"reason" to reason)) {at ->
            sectorProduct(product)
            val old=one("SELECT * FROM product_preparation_rules WHERE store=? AND product=?",actor.store,product)
            checkRule((old?.get("revision")?.toLong() ?: -1L)==revision,"SECTOR_REVISION")
            val target=one("SELECT * FROM preparation_stations WHERE store=? AND id=?",actor.store,station) ?: error("PREPARATION_STATION_INVALID")
            PreparationPolicy.revision(stationRevision,target.getValue("revision")!!.toLong())
            PreparationPolicy.route(preparation,target.getValue("requires_preparation")=="1",target.getValue("active")=="1")
            if(old==null)write("INSERT INTO product_preparation_rules VALUES(?,?,?,?,?)",actor.store,product,if(preparation)1 else 0,station,0)
            else write("UPDATE product_preparation_rules SET requires_preparation=?,station=?,revision=revision+1 WHERE store=? AND product=?",if(preparation)1 else 0,station,actor.store,product)
            json("product" to product,"revision" to revision+1).also {log(op,at,product,"PRODUCT_PREPARATION_SAVED",reason,old?.let {mapJson(it)} ?: json(),json("preparation" to preparation,"station" to station))}
        }
    }

    private fun floorSeatHasPerson(row: Map<String,String?>?): Boolean = row!=null && row["status"]!="DONE" && JSONObject(row.getValue("data")!!).optBoolean("personPresent",true)
    private fun floorMoveOrders(session: String,seat: String)=rows("SELECT * FROM sector_orders WHERE store=? AND session=? AND seat=? AND status NOT IN ('PAID','CANCELLED') ORDER BY rowid",actor.store,session,seat)
    private fun floorMoveExpected(array: JSONArray): Map<String,Long> {
        checkRule(array.length()<=100,"SECTOR_LINES")
        val items=array.objects();checkRule(items.map {it.getString("id")}.distinct().size==items.size,"SECTOR_LINES")
        return items.associate {it.getString("id") to it.getLong("revision")}
    }
    private fun floorMoveSeatWrite(session: String,seat: String,person: Boolean,at: String,op: String,
        installed: String?,source: String,sourceSeat: String,inherit: Map<String,String?>?=null) {
        val old=seatRow(session,seat);val active=floorMoveOrders(session,seat)
        val state=FloorMovePolicy.state(person,active.map {it.getValue("status")!!})
        val data=if(old==null)json() else JSONObject(old.getValue("data")!!)
        data.put("personPresent",person).put("lastMove",json("operation" to op,"at" to at,"sourceSession" to source,"sourceSeat" to sourceSeat))
        val firstOrder=active.mapNotNull {it["at"]}.minOrNull()
        val installedAt=installed ?: old?.get("installed_at") ?: at
        val taken=if(active.isEmpty())null else old?.takeIf {it["status"]!="DONE"}?.get("taken_at") ?: inherit?.get("taken_at") ?: firstOrder ?: at
        val served=if(state=="SERVED")old?.takeIf {it["status"]!="DONE"}?.get("served_at") ?: inherit?.get("served_at") ?: at else null
        if(old==null)write("INSERT INTO sector_seats VALUES(?,?,?,?,?,?,?,?,?,?)",session,seat,state,installedAt,taken,served,null,null,0,data.toString())
        else write("UPDATE sector_seats SET status=?,installed_at=?,taken_at=?,served_at=?,paid_at=NULL,sale=NULL,data=?,revision=revision+1 WHERE session=? AND seat=?",state,installedAt,taken,served,data.toString(),session,seat)
    }
    /** Runs inside sectorCommand's permission-checked, idempotent transaction. */
    private fun moveFloorService(op: String,p: JSONObject,at: String,reason: String): JSONObject {
        checkRule(reason.length<=500,"INVALID_TEXT")
        val mode=p.getString("mode");val movePerson=FloorMovePolicy.person(mode)
        val source=sectorSession(p.getString("session"));val sourceId=source.getValue("id")!!
        checkRule(source.getValue("revision")!!.toLong()==p.getLong("sourceRevision"),"SECTOR_REVISION")
        val sourceDoc=sectorDoc(p.getString("sourceTable"),"TABLE")
        checkRule(source["table_id"]==sourceDoc["id"] && sourceDoc.getValue("revision")!!.toLong()==p.getLong("sourceTableRevision"),"SECTOR_REVISION")
        val from=p.getString("seatFrom");checkRule(floorSeatLabel(source,from),"SECTOR_SEAT_RANGE")
        val sourceSeat=seatRow(sourceId,from)
        checkRule((sourceSeat?.get("revision")?.toLong() ?: -1L)==p.getLong("sourceSeatRevision"),"FLOOR_MOVE_CHANGED")
        val sourceLines=floorMoveOrders(sourceId,from)
        FloorMovePolicy.snapshot(floorMoveExpected(p.getJSONArray("sourceOrders")),sourceLines.associate {it.getValue("id")!! to it.getValue("revision")!!.toLong()})
        val chosenArray=p.getJSONArray("orders");checkRule(chosenArray.length()<=100,"SECTOR_LINES")
        val chosen=List(chosenArray.length()){chosenArray.getString(it)}
        val selected=FloorMovePolicy.select(mode,sourceLines.map {it.getValue("id")!!},chosen,floorSeatHasPerson(sourceSeat))
        val targetDoc=sectorDoc(p.getString("targetTable"),"TABLE")
        checkRule(targetDoc.getValue("revision")!!.toLong()==p.getLong("targetTableRevision"),"SECTOR_REVISION")
        val expectedSession=if(p.isNull("targetSession"))null else p.getString("targetSession")
        val target=checkedFloorSession(targetDoc,expectedSession,p.getLong("targetRevision"),at)
        val targetId=target.getValue("id")!!;val to=p.getString("seat")
        checkRule(sourceId!=targetId || from!=to,"FLOOR_MOVE_SAME_PLACE")
        checkRule(floorSeatLabel(target,to),"SECTOR_SEAT_RANGE")
        val targetSeat=seatRow(targetId,to)
        checkRule((targetSeat?.get("revision")?.toLong() ?: -1L)==p.getLong("targetSeatRevision"),"FLOOR_MOVE_CHANGED")
        val targetLines=floorMoveOrders(targetId,to)
        FloorMovePolicy.snapshot(floorMoveExpected(p.getJSONArray("targetOrders")),targetLines.associate {it.getValue("id")!! to it.getValue("revision")!!.toLong()})
        FloorMovePolicy.destination(movePerson,floorSeatHasPerson(targetSeat),targetLines.isNotEmpty(),p.optBoolean("mergeConfirmed"))
        val sourceGroup=openGroupOfSeat(sourceId,from)?.get("id");val targetGroup=openGroupOfSeat(targetId,to)?.get("id")
        checkRule(sourceGroup==(if(p.isNull("sourceGroup"))null else p.getString("sourceGroup")) && targetGroup==(if(p.isNull("targetGroup"))null else p.getString("targetGroup")),"FLOOR_MOVE_CHANGED")
        FloorMovePolicy.group(sourceGroup,targetGroup)
        val before=json("sourceSeat" to sourceSeat?.let {mapJson(it)},"targetSeat" to targetSeat?.let {mapJson(it)},"orders" to JSONArray(sourceLines.filter {it["id"] in selected}.map {mapJson(it)}))
        // Transfer references only: quantities, status, prices, costs and stock movements stay untouched.
        selected.forEach {id ->
            val row=sourceLines.first {it["id"]==id}
            val data=JSONObject(row.getValue("data")!!)
            val trail=data.optJSONArray("floorMoves") ?: JSONArray()
            trail.put(json("operation" to op,"at" to at,"fromSession" to sourceId,"fromSeat" to from,"toSession" to targetId,"toSeat" to to,"mode" to mode))
            data.put("floorMoves",trail)
            write("UPDATE sector_orders SET session=?,seat=?,data=?,revision=revision+1 WHERE store=? AND id=? AND revision=?",targetId,to,data.toString(),actor.store,id,row.getValue("revision")!!.toLong())
        }
        val sourcePerson=floorSeatHasPerson(sourceSeat) && !movePerson
        val targetPerson=floorSeatHasPerson(targetSeat) || movePerson
        floorMoveSeatWrite(sourceId,from,sourcePerson,at,op,sourceSeat?.get("installed_at"),sourceId,from)
        floorMoveSeatWrite(targetId,to,targetPerson,at,op,if(movePerson)sourceSeat?.get("installed_at") else targetSeat?.get("installed_at"),sourceId,from,if(movePerson && selected.isNotEmpty())sourceSeat else null)
        // Adopt legacy table sessions without double-counting their unassigned people.
        listOf(sourceId,targetId).distinct().forEach {sid ->
            val session=sectorSession(sid);val data=JSONObject(session.getValue("data")!!)
            if(!data.optBoolean("floor")) {
                val active=rows("SELECT * FROM sector_seats WHERE session=?",sid).count {floorSeatHasPerson(it)}
                val delta=(if(sid==sourceId)(if(sourcePerson)1 else 0)-(if(floorSeatHasPerson(sourceSeat))1 else 0) else 0)+(if(sid==targetId)(if(targetPerson)1 else 0)-(if(floorSeatHasPerson(targetSeat))1 else 0) else 0)
                val adjusted=session.getValue("people")!!.toInt()+delta
                data.put("floor",true).put("groupPeople",(adjusted-active).coerceAtLeast(0))
                write("UPDATE sector_sessions SET data=?,revision=revision+1 WHERE id=? AND store=?",data.toString(),sid,actor.store)
            }
        }
        // Force a revision change even when only order references moved and headcounts are unchanged.
        listOf(sourceId,targetId).distinct().forEach {sid ->write("UPDATE sector_sessions SET revision=revision+1 WHERE id=? AND store=?",sid,actor.store)}
        if(!sourcePerson && floorMoveOrders(sourceId,from).isEmpty())closeGroupIfEmptied(sourceId,from,at)
        listOf(sourceId,targetId).distinct().forEach {syncFloorSession(it,at)}
        val result=json("mode" to mode,"personMoved" to movePerson,"ordersMoved" to selected.size,"ordersRemaining" to sourceLines.size-selected.size,"sourceSession" to sourceId,"sourceSeat" to from,"targetSession" to targetId,"targetSeat" to to)
        log(op,at,sourceId,"FLOOR_SERVICE_MOVED",reason,before,result)
        return result
    }

    private fun checkedFloorSession(table: Map<String,String?>,expectedId: String?,expectedRevision: Long,at: String): Map<String,String?> {
        val current=one("SELECT * FROM sector_sessions WHERE store=? AND table_id=? AND status='OPEN'",actor.store,table.getValue("id")!!)
        checkRule(current?.get("id")==expectedId,"SECTOR_SESSION_CHANGED")
        if(current!=null){checkRule(current.getValue("revision")!!.toLong()==expectedRevision,"SECTOR_REVISION");return current}
        val id=newId()
        write("INSERT INTO sector_sessions VALUES(?,?,?,?,?,?,?,?,?,?)",id,actor.store,table.getValue("id")!!,0,actor.id,"OPEN",0,at,null,json("floor" to true,"openedBy" to actor.id).toString())
        return sectorSession(id)
    }
    @Synchronized fun createFloorTableGroup(op: String,id: String,label: String,color: Int,selections: List<FloorTableSelection>,reason: String): JSONObject {
        FloorServicePolicy.tables(selections.map {it.table});nonblank(label);nonblank(reason);checkRule(label.length<=100 && reason.length<=2000,"INVALID_TEXT");checkRule(color in 0..11,"SECTOR_GROUP_COLOR")
        val frozen=selections.toList()
        return command("sale.validate",op,json("kind" to "FLOOR_TABLE_GROUP","id" to id,"label" to label,"color" to color,"tables" to JSONArray(frozen.map {json("table" to it.table,"revision" to it.revision,"session" to it.session,"sessionRevision" to it.sessionRevision)}),"reason" to reason)) {at ->
            val linked=frozen.map {selection ->
                val doc=sectorDoc(selection.table,"TABLE");checkRule(doc.getValue("revision")!!.toLong()==selection.revision,"SECTOR_REVISION")
                val session=checkedFloorSession(doc,selection.session,selection.sessionRevision,at)
                checkRule(tableGroup(session.getValue("id")!!)==null,"SECTOR_GROUP_ALREADY")
                checkRule(scalar("SELECT COUNT(*) FROM sector_group_seats l JOIN sector_groups g ON g.id=l.group_id WHERE l.session=? AND g.status='OPEN'",session.getValue("id")!!)==0L,"SECTOR_GROUP_ALREADY")
                doc to session
            }
            write("INSERT INTO sector_groups VALUES(?,?,?,?,?,?,?,?)",id,actor.store,label.trim(),color,"OPEN",at,null,json("mode" to "TABLES","createdBy" to actor.id).toString())
            linked.forEach {(doc,session) ->write("INSERT INTO floor_group_tables VALUES(?,?,?)",id,session.getValue("id")!!,doc.getValue("id")!!)}
            json("group" to id,"tables" to linked.size).also {log(op,at,id,"FLOOR_TABLE_GROUP_CREATED",reason,json(),json("label" to label,"tables" to JSONArray(frozen.map {it.table})))}
        }
    }
    @Synchronized fun setFloorSessionCapacity(op: String,selection: FloorTableSelection,next: Int,reason: String): JSONObject {
        FloorServicePolicy.capacity(next,null);nonblank(reason)
        return command("sale.validate",op,json("kind" to "FLOOR_SESSION_CAPACITY","table" to selection.table,"revision" to selection.revision,"session" to selection.session,"sessionRevision" to selection.sessionRevision,"next" to next,"reason" to reason)) {at ->
            val doc=sectorDoc(selection.table,"TABLE");checkRule(doc.getValue("revision")!!.toLong()==selection.revision,"SECTOR_REVISION")
            val session=checkedFloorSession(doc,selection.session,selection.sessionRevision,at)
            val previous=effectiveFloorCapacity(session,doc)
            floorLayoutWrite(session,doc,next,at,reason)
            json("session" to session.getValue("id")!!,"capacity" to next).also {log(op,at,session.getValue("id")!!,"FLOOR_SESSION_CAPACITY_CHANGED",reason,json("capacity" to previous),it)}
        }
    }
    @Synchronized fun transferFloorTemporaryPlace(op: String,source: FloorTableSelection,target: FloorTableSelection,reason: String): JSONObject {
        checkRule(source.table!=target.table,"FLOOR_SAME_TABLE");nonblank(reason)
        return command("sale.validate",op,json("kind" to "FLOOR_TEMPORARY_TRANSFER","source" to json("table" to source.table,"revision" to source.revision,"session" to source.session,"sessionRevision" to source.sessionRevision),"target" to json("table" to target.table,"revision" to target.revision,"session" to target.session,"sessionRevision" to target.sessionRevision),"reason" to reason)) {at ->
            val sd=sectorDoc(source.table,"TABLE");val td=sectorDoc(target.table,"TABLE")
            checkRule(sd.getValue("revision")!!.toLong()==source.revision && td.getValue("revision")!!.toLong()==target.revision,"SECTOR_REVISION")
            val ss=checkedFloorSession(sd,source.session,source.sessionRevision,at);val ts=checkedFloorSession(td,target.session,target.sessionRevision,at)
            val sc=effectiveFloorCapacity(ss,sd);val tc=effectiveFloorCapacity(ts,td)
            checkRule(sc>0 && tc<24,"FLOOR_CAPACITY_INVALID")
            // Remove only the last unoccupied place: existing people keep their seat identifiers.
            floorLayoutWrite(ss,sd,sc-1,at,reason);floorLayoutWrite(ts,td,tc+1,at,reason)
            json("sourceSession" to ss.getValue("id")!!,"targetSession" to ts.getValue("id")!!,"sourceCapacity" to sc-1,"targetCapacity" to tc+1).also {log(op,at,ss.getValue("id")!!,"FLOOR_TEMPORARY_PLACE_TRANSFERRED",reason,json("sourceCapacity" to sc,"targetCapacity" to tc),it)}
        }
    }

    @Synchronized fun rotateFloorTable(op: String,id: String,revision: Long,degrees: Double): JSONObject {
        val angle=FloorLayoutPolicy.snapRotation(degrees)
        return command("catalog.write",op,json("kind" to "FLOOR_ROTATE","id" to id,"revision" to revision,"rotation" to angle)) {at ->
            val row=sectorDoc(id,"TABLE");checkRule(row.getValue("revision")!!.toLong()==revision,"SECTOR_REVISION")
            val data=JSONObject(row.getValue("data")!!);val before=JSONObject(data.toString())
            data.put("rotation",angle)
            write("UPDATE sector_documents SET data=?,revision=revision+1 WHERE id=? AND store=? AND revision=?",data.toString(),id,actor.store,revision)
            json("table" to id,"rotation" to angle,"revision" to revision+1).also {log(op,at,id,"FLOOR_TABLE_ROTATED","Rotation aimantée du plan",before,data)}
        }
    }
    @Synchronized fun transferFloorChair(op: String,sourceId: String,sourceRevision: Long,seatNo: Int,
        targetId: String,targetRevision: Long,anchor: Double): JSONObject {
        checkRule(sourceId!=targetId,"FLOOR_SAME_TABLE")
        val desired=FloorLayoutPolicy.normalizeParam(anchor)
        return command("catalog.write",op,json("kind" to "FLOOR_CHAIR_TRANSFER","source" to sourceId,"sourceRevision" to sourceRevision,
            "seat" to seatNo,"target" to targetId,"targetRevision" to targetRevision,"anchor" to desired)) {at ->
            val source=sectorDoc(sourceId,"TABLE");val target=sectorDoc(targetId,"TABLE")
            checkRule(source.getValue("revision")!!.toLong()==sourceRevision && target.getValue("revision")!!.toLong()==targetRevision,"SECTOR_REVISION")
            val sd=JSONObject(source.getValue("data")!!);val td=JSONObject(target.getValue("data")!!)
            val beforeSource=JSONObject(sd.toString());val beforeTarget=JSONObject(td.toString())
            fun params(data: JSONObject): DoubleArray?=data.optJSONArray("seatPos")?.let {arr ->DoubleArray(arr.length()){arr.optDouble(it,Double.NaN)}}
            val sourceActive=scalar("SELECT COUNT(*) FROM sector_sessions WHERE store=? AND table_id=? AND status='OPEN'",actor.store,sourceId)>0L
            val targetActive=scalar("SELECT COUNT(*) FROM sector_sessions WHERE store=? AND table_id=? AND status='OPEN'",actor.store,targetId)>0L
            val sc=sd.getInt("capacity");val tc=td.getInt("capacity")
            val result=FloorLayoutPolicy.transfer(params(sd),sc,seatNo,params(td),tc,desired,sourceActive,targetActive)
            // Preserve the physical table shape even when the number of chairs changes.
            if(!sd.has("shape"))sd.put("shape",FloorPlanLogic.tableShape(sc).name)
            if(!td.has("shape"))td.put("shape",FloorPlanLogic.tableShape(tc).name)
            sd.put("capacity",result.source.size).put("seatPos",JSONArray(result.source.toList()))
            td.put("capacity",result.target.size).put("seatPos",JSONArray(result.target.toList()))
            checkFloorPairPlacement(sourceId,sd,targetId,td)
            write("UPDATE sector_documents SET data=?,revision=revision+1 WHERE id=? AND store=? AND revision=?",sd.toString(),sourceId,actor.store,sourceRevision)
            write("UPDATE sector_documents SET data=?,revision=revision+1 WHERE id=? AND store=? AND revision=?",td.toString(),targetId,actor.store,targetRevision)
            log(op,at,sourceId,"FLOOR_CHAIR_TRANSFERRED_OUT","Transfert de mobilier vers "+target.getValue("label"),beforeSource,sd)
            log(op,at,targetId,"FLOOR_CHAIR_TRANSFERRED_IN","Transfert de mobilier depuis "+source.getValue("label"),beforeTarget,td)
            json("source" to sourceId,"target" to targetId,"sourceCapacity" to result.source.size,"targetCapacity" to result.target.size,"anchor" to result.target.last())
        }
    }

    @Synchronized fun createFloorZone(op: String,name: String): JSONObject {
        val clean=name.trim();checkRule(clean.length in 1..100,"FLOOR_ZONE_INVALID")
        return command("catalog.write",op,json("kind" to "FLOOR_ZONE","name" to clean)) {at ->
            checkRule(scalar("SELECT COUNT(*) FROM floor_zones WHERE store=? AND lower(trim(name))=lower(?)",actor.store,clean)==0L,"FLOOR_ZONE_EXISTS")
            write("INSERT INTO floor_zones VALUES(?,?,?,?)",actor.store,clean,actor.id,at)
            json("zone" to clean).also {log(op,at,clean,"FLOOR_ZONE_CREATED","Création de zone",json(),it)}
        }
    }
    /** One transaction for a whole room generation; never leave a half-generated room. */
    private fun checkFloorPairPlacement(sourceId:String,source:JSONObject,targetId:String,target:JSONObject) {
        val originals=rows("SELECT id,data FROM sector_documents WHERE store=? AND id IN (?,?)",actor.store,sourceId,targetId).associate {it.getValue("id")!! to JSONObject(it.getValue("data")!!)}
        for((id,data) in listOf(sourceId to source,targetId to target)) {
            val previous=originals[id]
            checkFloorPlacement(id,data,previous)
        }
        if(floorCollisionZone(source)==floorCollisionZone(target)) {
            val overlap=floorFurnitureBounds(source).overlapArea(floorFurnitureBounds(target))
            val sourceBefore=originals[sourceId];val targetBefore=originals[targetId]
            val original=if(sourceBefore!=null && targetBefore!=null)floorFurnitureBounds(sourceBefore).overlapArea(floorFurnitureBounds(targetBefore)) else 0.0
            checkRule(overlap<=original+0.001,"FLOOR_TABLE_OVERLAP")
        }
    }

    private fun checkFloorPlacement(id:String,data:JSONObject,previous:JSONObject?) {
        val next=floorFurnitureBounds(data)
        val zone=floorCollisionZone(data)
        val old=previous?.takeIf {floorCollisionZone(it)==zone}?.let {floorFurnitureBounds(it)}
        if(old != null && old.samePosition(next))return
        val neighbors=rows("SELECT data FROM sector_documents WHERE store=? AND kind='TABLE' AND id<>?",actor.store,id)
        for(row in neighbors) {
            val other=JSONObject(row.getValue("data")!!)
            if(floorCollisionZone(other)!=zone)continue
            val bounds=floorFurnitureBounds(other)
            // Legacy collisions are not silently moved. Allow a move only if it reduces existing overlap.
            val remaining=next.overlapArea(bounds)
            checkRule(remaining<=0.0 || (old!=null && remaining<old.overlapArea(bounds)-0.001),"FLOOR_TABLE_OVERLAP")
        }
    }

    @Synchronized fun generateFloorTables(op: String,zone: String,targetTotal: Int,letters: Boolean,capacity: Int,individual:List<Int> = emptyList()): JSONObject {
        val clean=zone.trim();checkRule(clean.length in 1..100 && targetTotal in 1..60 && capacity in 1..24,"FLOOR_GENERATION_INVALID")
        return command("catalog.write",op,json("kind" to "FLOOR_GENERATE","zone" to clean,"total" to targetTotal,"letters" to letters,"capacity" to capacity,"individual" to JSONArray(individual))) {at ->
            val all=rows("SELECT * FROM sector_documents WHERE store=? AND kind='TABLE'",actor.store)
            val inZone=all.filter {floorCollisionZone(JSONObject(it.getValue("data")!!))==clean.lowercase(java.util.Locale.ROOT)}
            val missing=targetTotal-inZone.size;checkRule(missing>0,"FLOOR_NO_TABLES_TO_ADD")
            checkRule(individual.isEmpty() || (individual.size==missing && individual.all {it in 1..24}),"FLOOR_GENERATION_INVALID")
            val labels=FloorPlanLogic.generateLabels(all.map {it.getValue("label")!!.uppercase(java.util.Locale.ROOT)},missing,letters)
            val occupied=inZone.map {floorFurnitureBounds(JSONObject(it.getValue("data")!!))}.toMutableList()
            val planned=labels.indices.map { index ->
                val data=json("zone" to clean,"capacity" to (individual.getOrNull(index) ?: capacity))
                val pos=FloorCollisionPolicy.firstFree(floorDimensionsForData(data).footprint,occupied)
                checkRule(pos!=null,"FLOOR_PLAN_FULL")
                val point=checkNotNull(pos)
                data.put("fx",point[0]).put("fy",point[1])
                occupied.add(floorFurnitureBounds(data))
                data
            }
            write("INSERT OR IGNORE INTO floor_zones VALUES(?,?,?,?)",actor.store,clean,actor.id,at)
            labels.forEachIndexed {index,label ->
                val id=newId();val data=planned[index]
                write("INSERT INTO sector_documents VALUES(?,?,?,?,?,?)",id,actor.store,"TABLE",label,0,data.toString())
                log(op,at,id,"SECTOR_DOCUMENT_CREATED","Génération du plan",json(),json("label" to label,"data" to data))
            }
            json("zone" to clean,"created" to missing,"total" to targetTotal).also {log(op,at,clean,"FLOOR_TABLES_GENERATED","Génération atomique du plan",json(),it)}
        }
    }

    @Synchronized fun sectorView(): JSONObject {
        auth("stock.read")
        fun array(sql: String)=JSONArray(rows(sql,actor.store).map {mapJson(it)})
        val supplies=rows("SELECT s.id FROM supplies s JOIN lots l ON l.id=s.lot WHERE l.store=? ORDER BY s.rowid DESC",actor.store).map {row->val sid=row.getValue("id")!!;val s=supply(sid);mapJson(s).put("available",stock(sid)).put("reserved",stock(sid,"RESERVED")).put("quarantine",stock(sid,"QUARANTINE")).put("pending",stock(sid,"TO_DECIDE"))}
        val layouts=array("SELECT l.* FROM floor_session_layout l JOIN sector_sessions s ON s.id=l.session WHERE l.store=? AND s.status='OPEN'")
        val documents=array("SELECT * FROM sector_documents WHERE store=? ORDER BY kind,label")
        val portionSummary=rows("SELECT * FROM sector_productions WHERE store=? ORDER BY rowid DESC",actor.store).map {production->
            val sid=production.getValue("supply")!!
            val sold=scalar("SELECT COALESCE(SUM(l.qty),0) FROM sale_lines l JOIN sales s ON s.id=l.sale WHERE s.store=? AND l.supply=?",actor.store,sid)
            val servedUnpaid=scalar("SELECT COALESCE(SUM(quantity),0) FROM sector_orders WHERE store=? AND supply=? AND status='SERVED'",actor.store,sid)
            val offered=scalar("SELECT COALESCE(SUM(quantity),0) FROM sector_portion_events WHERE store=? AND supply=?",actor.store,sid)
            val returned=scalar("SELECT COALESCE(SUM(r.quantity),0) FROM sale_returns r JOIN sale_lines l ON l.id=r.line JOIN sales s ON s.id=l.sale WHERE s.store=? AND l.supply=?",actor.store,sid)
            val lost=scalar("SELECT COALESCE(SUM(d.quantity),0) FROM stock_risk_decisions d JOIN stock_risks r ON r.id=d.risk WHERE r.store=? AND r.supply=? AND d.outcome='LOSS'",actor.store,sid)
            json("supply" to sid,"prepared" to production.getValue("quantity")!!.toLong(),"sold" to sold,"servedUnpaid" to servedUnpaid,"offered" to offered,"returned" to returned,"lost" to lost,"remaining" to stock(sid),"isolated" to stock(sid,"TO_DECIDE"))
        }

        val packs=documents.objects().filter {it.getString("kind")=="PACK"}.map {doc->val data=JSONObject(doc.getString("data"));val lines=sectorIngredients(data);val stocks=lines.map {line->supplies.filter {it.getString("product")==line.getString("product") && (it.isNull("expiry") || !LocalDate.parse(it.getString("expiry")).isBefore(LocalDate.now()))}.sumOf {it.getLong("available")}};json("id" to doc.getString("id"),"label" to doc.getString("label"),"available" to SectorPolicy.packAvailable(stocks,lines.map {it.getLong("quantity")}),"price" to data.getLong("price"))}
        val seatRows=if(allowed("sale.read"))array("SELECT s.* FROM sector_seats s JOIN sector_sessions t ON t.id=s.session WHERE t.store=? ORDER BY s.installed_at") else JSONArray()
        val groupRows=if(allowed("sale.read"))JSONArray(rows("SELECT * FROM sector_groups WHERE store=? AND status='OPEN' ORDER BY created_at",actor.store).map {g ->
            mapJson(g).put("members",JSONArray(groupMembers(g.getValue("id")!!).map {mapJson(it)}))
                .put("tableMembers",JSONArray(rows("SELECT session,table_id FROM floor_group_tables WHERE group_id=?",g.getValue("id")!!).map {mapJson(it)}))
        }) else JSONArray()
        return json("preparationStations" to (if(allowed("sale.read") || allowed("catalog.write"))array("SELECT * FROM preparation_stations WHERE store=? ORDER BY label") else JSONArray()),"preparationRules" to (if(allowed("sale.read") || allowed("catalog.write"))array("SELECT * FROM product_preparation_rules WHERE store=?") else JSONArray()),"floorLayouts" to layouts,"saleTariffs" to array("SELECT parent,value FROM reference_choices WHERE store=? AND kind='VALUE' AND parent LIKE '@SALE_PRICE:%' AND active=1"),"salePackagingIds" to array("SELECT value FROM reference_choices WHERE store=? AND kind='VALUE' AND parent='@SALE_PACK' AND active=1"),"floorZones" to array("SELECT * FROM floor_zones WHERE store=? ORDER BY name"),"yieldCandidates" to array("SELECT l.session,l.supply,l.expected,l.counted,s.title,p.name FROM stocktake_lines l JOIN stocktake_sessions s ON s.id=l.session JOIN supplies q ON q.id=l.supply JOIN products p ON p.id=q.product WHERE s.store=? AND s.status='VALIDATED' AND l.bucket='AVAILABLE' AND l.expected>0 AND l.counted>0 ORDER BY s.rowid DESC"),"packaging" to array("SELECT * FROM catalog_packaging WHERE store=? AND archived=0"),"yields" to array("SELECT o.*,CASE WHEN d.observation IS NULL THEN 0 ELSE 1 END applied FROM sector_yield_observations o LEFT JOIN sector_yield_decisions d ON d.observation=o.id WHERE o.store=? ORDER BY o.rowid DESC"),"photos" to JSONArray(rows("SELECT id,store,product,supply,caption,sha256,at FROM sector_photos WHERE store=? ORDER BY rowid DESC",actor.store).map {mapJson(it)}+rows("SELECT id,entity_id product,sub_id supply,caption,sha256,at,path FROM attachments WHERE store=? AND entity='PRODUCT' ORDER BY rowid DESC",actor.store).map {mapJson(it).put("store",actor.store)}),"attachments" to array("SELECT id,entity,entity_id,sub_id,path,caption,sha256,at,actor FROM attachments WHERE store=? ORDER BY rowid"),"portionSummary" to JSONArray(portionSummary),"products" to array("SELECT i.product,f.name,f.base_unit unit,i.attributes FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.archived=0 AND f.archived=0 ORDER BY f.name"),"supplies" to JSONArray(supplies),"details" to array("SELECT * FROM sector_details WHERE store=?"),"documents" to documents,"packs" to JSONArray(packs),"food" to array("SELECT * FROM sector_food WHERE store=?"),"checks" to array("SELECT * FROM sector_checks WHERE store=? ORDER BY rowid DESC"),"units" to array("SELECT * FROM sector_unit_current WHERE store=?"),"splits" to array("SELECT * FROM sector_splits WHERE store=? ORDER BY rowid DESC"),"sessions" to if(allowed("sale.read"))array("SELECT * FROM sector_sessions WHERE store=? ORDER BY opened DESC") else JSONArray(),"orders" to if(allowed("sale.read"))array("SELECT * FROM sector_orders WHERE store=? ORDER BY at DESC") else JSONArray(),"seats" to seatRows,"groups" to groupRows,"productions" to if(allowed("cost.read"))array("SELECT * FROM sector_productions WHERE store=? ORDER BY rowid DESC") else array("SELECT id,store,supply,recipe,quantity,op FROM sector_productions WHERE store=? ORDER BY rowid DESC"),"containers" to array("SELECT container,compartment,SUM(quantity) quantity FROM sector_container_moves WHERE store=? GROUP BY container,compartment"))
    }

    private fun commercialSale(id: String)=one("SELECT * FROM sale_balances WHERE id=? AND store=?",id,actor.store) ?: error("SALE_UNKNOWN_OR_FORBIDDEN")
    private fun walletBalance(cid: String)=scalar("SELECT COALESCE(SUM(amount),0) FROM customer_wallet WHERE store=? AND customer=?",actor.store,cid)
    private fun walletAvailable(cid: String,excludeReservation: String?=null): Long {
        val held=rows("SELECT id,deposit FROM customer_reservations WHERE store=? AND customer=? AND status IN ('CREATED','CONFIRMED','READY')",actor.store,cid).filter {it["id"]!=excludeReservation}.sumOf {it.getValue("deposit")!!.toLong()}
        return walletBalance(cid)-held
    }
    private fun walletInsert(op: String,at: String,cid: String,amount: Long,kind: String,sale: String?,reservation: String?,reason: String) {
        write("INSERT INTO customer_wallet VALUES(?,?,?,?,?,?,?,?,?,?,?)",newId(),actor.store,cid,amount,kind,sale,reservation,actor.id,at,reason,op)
    }
    private fun commercialCash(op: String,at: String,method: String,amount: Long,kind: String,reference: String,reason: String) {
        auth("cash.use");checkRule(FinancialIntegrity.paymentMethod(method),"PAYMENT_METHOD_INVALID")
        val cash=activeCash() ?: error("CASH_SESSION_REQUIRED")
        if(amount<0)checkRule(expected(cash).getLong(method)>=-amount,"COMMERCIAL_CASH_INSUFFICIENT")
        write("INSERT INTO treasury_entries VALUES(?,?,?,?,?,?,?,?,?,?,?)",newId(),actor.store,cash.getValue("id"),method,amount,kind,reference,actor.id,at,reason,op)
    }
    @Synchronized fun saveCustomerProfile(op: String,cid: String,revision: Long,name: String,kind: String,phone: String,address: String,notes: String,creditLimit: Long,active: Boolean,reason: String,country: String?=null,currency: String?=null,email: String=""): JSONObject {
        nonblank(name);nonblank(reason);bounded(creditLimit);checkRule(kind in setOf("INDIVIDUAL","BUSINESS"),"COMMERCIAL_CUSTOMER_KIND")
        checkRule(phone.length<=100 && address.length<=500 && notes.length<=2000,"INVALID_TEXT")
        val cleanEmail=AccessPolicy.optionalEmail(email)
        return command("customers.write",op,json("kind" to "CUSTOMER_PROFILE","customer" to cid,"revision" to revision,"name" to name,"type" to kind,"phone" to phone,"address" to address,"email" to cleanEmail,"notes" to notes,"limit" to creditLimit,"active" to active,"reason" to reason,"country" to country,"currency" to currency)) {at ->
            val old=customer(cid);checkRule(scalar("SELECT COUNT(*) FROM customer_stores WHERE customer=?",cid)==1L,"COMMERCIAL_SHARED_PROFILE_REQUIRES_REVIEW");val profile=one("SELECT * FROM customer_profiles WHERE store=? AND customer=?",actor.store,cid)
            checkRule((profile?.get("revision")?.toLong() ?: 0L)==revision,"COMMERCIAL_PROFILE_CHANGED")
            if(old.getValue("credit_limit")!!.toLong()!=creditLimit)auth("credit.approve")
            write("UPDATE customers SET name=?,credit_limit=? WHERE id=?",name.trim(),creditLimit,cid)
            write("INSERT OR REPLACE INTO customer_profiles VALUES(?,?,?,?,?,?,?,?,?)",actor.store,cid,kind,phone.trim(),address.trim(),cleanEmail,notes.trim(),if(active)1 else 0,revision+1)
            if(country!=null && currency!=null) {
                nonblank(country);checkRule(CountryPresets.byCurrency(currency)!=null,"CURRENCY_REQUIRED")
                write("INSERT OR REPLACE INTO party_international VALUES(?,?,?,?,?)",actor.store,"CUSTOMER",cid,country,currency)
                log(op,at,cid,"CUSTOMER_LOCATION_UPDATED",reason,json(),json("country" to country,"currency" to currency))
            }
            val previousActive=profile?.get("active")!="0"
            if(previousActive!=active)log(op,at,cid,if(active)"CUSTOMER_RESTORED" else "CUSTOMER_ARCHIVED",reason,
                json("active" to previousActive,"name" to old["name"]),json("active" to active,"name" to name,"revision" to revision+1))
            json("customer" to cid,"revision" to revision+1).also {log(op,at,cid,"CUSTOMER_PROFILE_UPDATED",reason,json("customer" to mapJson(old),"profile" to profile?.let(::mapJson)),json("name" to name,"limit" to creditLimit,"type" to kind,"phone" to phone,"address" to address,"email" to cleanEmail,"notes" to notes,"active" to active))}
        }
    }
    @Synchronized fun customerAdvance(op: String,id: String,cid: String,amount: Long,method: String,refund: Boolean,reason: String): JSONObject {
        bounded(amount,true);nonblank(reason)
        return command("customer.advance",op,json("kind" to "CUSTOMER_ADVANCE","id" to id,"customer" to cid,"amount" to amount,"method" to method,"refund" to refund,"reason" to reason)) {at ->
            customer(cid);if(refund){auth("sale.refund");checkRule(amount<=walletAvailable(cid),"COMMERCIAL_WALLET_INSUFFICIENT")}
            commercialCash(op,at,method,if(refund)-amount else amount,if(refund)"ADVANCE_REFUND" else "CUSTOMER_DEPOSIT",id,reason)
            walletInsert(op,at,cid,if(refund)-amount else amount,if(refund)"REFUND" else "DEPOSIT",null,null,reason)
            json("receipt" to id,"customer" to cid,"amount" to amount,"refund" to refund,"method" to method,"wallet" to walletBalance(cid),"at" to at).also {log(op,at,cid,"CUSTOMER_ADVANCE_MOVED",reason,json(),it)}
        }
    }
    @Synchronized fun applyCustomerAdvance(op: String,id: String,saleId: String,amount: Long,reason: String): JSONObject {
        bounded(amount,true);nonblank(reason)
        return command("customer.advance",op,json("kind" to "ADVANCE_APPLICATION","id" to id,"sale" to saleId,"amount" to amount,"reason" to reason)) {at ->
            val sale=commercialSale(saleId);val cid=sale["customer"] ?: error("CREDIT_REQUIRES_IDENTIFIED_CUSTOMER")
            checkRule(amount<=sale.getValue("due")!!.toLong(),"OVERPAYMENT");checkRule(amount<=walletAvailable(cid),"COMMERCIAL_WALLET_INSUFFICIENT")
            walletInsert(op,at,cid,-amount,"APPLY",saleId,null,reason)
            write("INSERT INTO account_entries VALUES(?,?,?,?,?)",newId(),op,cid,saleId,-amount)
            json("receipt" to id,"sale" to saleId,"amount" to amount,"due" to commercialSale(saleId).getValue("due"),"wallet" to walletBalance(cid),"cashMoved" to false).also {log(op,at,saleId,"ADVANCE_APPLIED",reason,mapJson(sale),it)}
        }
    }
    @Synchronized fun creditRequest(op: String,id: String,cid: String,extra: Long,expires: String,reason: String): JSONObject {
        bounded(extra,true);nonblank(reason);checkRule(!LocalDate.parse(expires).isBefore(LocalDate.now()),"COMMERCIAL_APPROVAL_EXPIRED")
        return command("customers.write",op,json("kind" to "CREDIT_REQUEST","id" to id,"customer" to cid,"extra" to extra,"expires" to expires,"reason" to reason)) {at ->
            activeCustomer(cid);write("INSERT INTO credit_requests VALUES(?,?,?,?,?,'REQUESTED',0,?,?,?)",id,actor.store,cid,extra,expires,actor.id,at,reason)
            json("request" to id,"status" to "REQUESTED").also {log(op,at,id,"CREDIT_EXCEPTION_REQUESTED",reason,json(),it)}
        }
    }
    @Synchronized fun decideCreditRequest(op: String,id: String,revision: Long,approve: Boolean,reason: String): JSONObject {
        nonblank(reason)
        return command("credit.approve",op,json("kind" to "CREDIT_APPROVAL","id" to id,"revision" to revision,"approve" to approve,"reason" to reason)) {at ->
            val row=one("SELECT * FROM credit_requests WHERE id=? AND store=?",id,actor.store) ?: error("COMMERCIAL_APPROVAL_INVALID")
            checkRule(row.getValue("revision")!!.toLong()==revision,"COMMERCIAL_APPROVAL_CHANGED")
            write("UPDATE credit_requests SET status=?,revision=revision+1 WHERE id=?",if(approve)"APPROVED" else "REJECTED",id)
            json("request" to id,"approved" to approve).also {log(op,at,id,"CREDIT_EXCEPTION_DECIDED",reason,mapJson(row),it)}
        }
    }
    private fun creditExtra(id: String?,cid: String): Long {
        if(id==null)return 0
        val row=one("SELECT * FROM credit_requests WHERE id=? AND store=? AND customer=? AND status='APPROVED'",id,actor.store,cid) ?: error("COMMERCIAL_APPROVAL_INVALID")
        checkRule(!LocalDate.parse(row.getValue("expires")).isBefore(LocalDate.now()) && one("SELECT request FROM credit_uses WHERE request=?",id)==null,"COMMERCIAL_APPROVAL_EXPIRED_OR_USED")
        return row.getValue("extra_limit")!!.toLong()
    }
    @Synchronized fun returnSaleLine(op: String,id: String,lineId: String,qty: Long,disposition: String,reason: String): JSONObject {
        bounded(qty,true);nonblank(reason);checkRule(disposition in setOf("AVAILABLE","QUARANTINE","TO_DECIDE"),"STOCK_BUCKET_INVALID")
        return command("sale.return",op,json("kind" to "SALE_RETURN","id" to id,"line" to lineId,"qty" to qty,"disposition" to disposition,"reason" to reason)) {at ->
            val line=one("SELECT l.* FROM sale_lines l JOIN sales s ON s.id=l.sale WHERE l.id=? AND s.store=?",lineId,actor.store) ?: error("SALE_UNKNOWN_OR_FORBIDDEN")
            val saleId=line.getValue("sale")!!;val sale=commercialSale(saleId);val sid=line.getValue("supply")!!;checkRule(one("SELECT supply FROM sector_unit_current WHERE supply=?",sid)==null || qty==1000L,"SECTOR_UNIT_QUANTITY");val source=supply(sid)
            val returned=scalar("SELECT COALESCE(SUM(quantity),0) FROM sale_returns WHERE line=?",lineId)
            val prorata=CommercialPolicy.returnedAmount(line.getValue("amount")!!.toLong(),line.getValue("qty")!!.toLong(),returned,qty)
            val amount=minOf(prorata,sale.getValue("net_total")!!.toLong())
            checkRule(amount>=0,"COMMERCIAL_AMOUNT_INVALID")
            if(disposition=="AVAILABLE"){auth("stock.release");checkRule(!StockPolicy.expired(source["expiry"],LocalDate.now()),"EXPIRED_NOT_SELLABLE")}
            val snap=json("creditNote" to id,"sale" to saleId,"line" to lineId,"supply" to sid,"quantityMilli" to qty,"amount" to amount,"originalProrata" to prorata,"cappedByPriorCredits" to (amount<prorata),"disposition" to disposition,"at" to at,"reason" to reason,"fiscal" to false)
            write("INSERT INTO sale_credit_notes VALUES(?,?,?,?,?,?,?,?,?,?)",id,actor.store,saleId,amount,"RETURN",snap.toString(),actor.id,at,reason,op)
            write("INSERT INTO sale_returns VALUES(?,?,?,?,?,?)",newId(),id,lineId,qty,disposition,amount)
            stockMove(op,actor.store,sid,disposition,qty,reason)
            if(disposition=="TO_DECIDE")riskInsert(op,at,newId(),actor.store,sid,qty,"QUALITY","CUSTOMER_RETURN",id,reason)
            if(amount>0)sale["customer"]?.let {cid->write("INSERT INTO account_entries VALUES(?,?,?,?,?)",newId(),op,cid,saleId,-amount)}
            snap.also {log(op,at,saleId,"CUSTOMER_RETURN_ACCEPTED",reason,mapJson(line),it)}
        }
    }
    @Synchronized fun creditSale(op: String,id: String,saleId: String,amount: Long,reason: String): JSONObject {
        bounded(amount,true);nonblank(reason)
        return command("sale.refund",op,json("kind" to "SALE_CREDIT","id" to id,"sale" to saleId,"amount" to amount,"reason" to reason)) {at ->
            val sale=commercialSale(saleId)
            val snap=json("creditNote" to id,"sale" to saleId,"amount" to amount,"reason" to reason,"at" to at,"stockMoved" to false,"fiscal" to false)
            write("INSERT INTO sale_credit_notes VALUES(?,?,?,?,?,?,?,?,?,?)",id,actor.store,saleId,amount,"ADJUSTMENT",snap.toString(),actor.id,at,reason,op)
            sale["customer"]?.let {write("INSERT INTO account_entries VALUES(?,?,?,?,?)",newId(),op,it,saleId,-amount)}
            snap.also {log(op,at,saleId,"COMMERCIAL_CREDIT_ISSUED",reason,mapJson(sale),it)}
        }
    }
    @Synchronized fun refundSale(op: String,id: String,saleId: String,amount: Long,method: String,reason: String): JSONObject {
        bounded(amount,true);nonblank(reason)
        return command("sale.refund",op,json("kind" to "SALE_REFUND","id" to id,"sale" to saleId,"amount" to amount,"method" to method,"reason" to reason)) {at ->
            val sale=commercialSale(saleId);checkRule(amount<=sale.getValue("refundable")!!.toLong(),"COMMERCIAL_REFUND_EXCEEDED")
            val cid=sale["customer"]
            if(method=="WALLET"){auth("customer.advance");checkRule(cid!=null,"CREDIT_REQUIRES_IDENTIFIED_CUSTOMER");walletInsert(op,at,cid!!,amount,"RETURN_CREDIT",saleId,null,reason)}
            else commercialCash(op,at,method,-amount,"SALE_REFUND",id,reason)
            val snap=json("refund" to id,"sale" to saleId,"amount" to amount,"method" to method,"at" to at,"reason" to reason)
            write("INSERT INTO sale_refunds VALUES(?,?,?,?,?,?,?,?,?,?)",id,actor.store,saleId,amount,method,snap.toString(),actor.id,at,reason,op)
            if(cid!=null)write("INSERT INTO account_entries VALUES(?,?,?,?,?)",newId(),op,cid,saleId,amount)
            snap.also {log(op,at,saleId,"SALE_REFUNDED",reason,mapJson(sale),it)}
        }
    }
    @Synchronized fun reserveCustomerStock(op: String,id: String,cid: String,pickup: String,lines: List<CartLine>,deposit: Long,method: String,reason: String,draftId: String?=null): JSONObject {
        nonblank(reason);bounded(deposit);LocalDate.parse(pickup);val frozen=lines.map {it.copy()};checkRule(frozen.size in 1..100 && frozen.map {it.supply}.distinct().size==frozen.size,"COMMERCIAL_LINES_INVALID")
        return command("customer.reserve",op,json("kind" to "CUSTOMER_RESERVATION","id" to id,"customer" to cid,"pickup" to pickup,"lines" to JSONArray(frozen.map {it.toJson()}),"deposit" to deposit,"method" to method,"reason" to reason,"draftId" to draftId)) {at ->
            validateSalePacks(frozen)
            activeCustomer(cid);val total=frozen.fold(0L){sum,line->bounded(Math.addExact(sum,line.billAmount()))};checkRule(deposit<=total,"OVERPAYMENT")
            write("INSERT INTO customer_reservations VALUES(?,?,?,?,'CREATED',0,?,?,?,?,NULL,?)",id,actor.store,cid,pickup,deposit,actor.id,at,reason,op)
            frozen.forEach {line->val source=supply(line.supply);bounded(line.qty,true);bounded(line.price);checkRule(one("SELECT supply FROM sector_unit_current WHERE supply=?",line.supply)==null || line.qty==1000L,"SECTOR_UNIT_QUANTITY");checkRule(!StockPolicy.expired(source["expiry"],LocalDate.now()),"EXPIRED_NOT_SELLABLE")
                if(line.price!=source.getValue("price")!!.toLong())auth("sale.negotiate")
                write("INSERT INTO customer_reservation_lines VALUES(?,?,?,?)",id,line.supply,line.qty,line.price)
                stockMove(op,actor.store,line.supply,"AVAILABLE",-line.qty,reason);stockMove(op,actor.store,line.supply,"RESERVED",line.qty,reason)
            }
            if(deposit>0){auth("customer.advance");commercialCash(op,at,method,deposit,"RESERVATION_DEPOSIT",id,reason);walletInsert(op,at,cid,deposit,"DEPOSIT",null,id,reason)}
            if(draftId!=null){write("DELETE FROM draft_context WHERE id=? AND actor=? AND store=?",draftId,actor.id,actor.store);write("DELETE FROM drafts WHERE id=? AND actor=? AND store=?",draftId,actor.id,actor.store)}
            json("reservation" to id,"deposit" to deposit,"status" to "CREATED").apply {
                val selections=frozen.filter {it.packs.isNotEmpty()}
                if(selections.isNotEmpty())put("packSelections",JSONArray(selections.map {it.toJson()}))
            }.also {log(op,at,id,"CUSTOMER_STOCK_RESERVED",reason,json(),it)}
        }
    }
    private fun reservation(id: String)=one("SELECT * FROM customer_reservations WHERE id=? AND store=?",id,actor.store) ?: error("COMMERCIAL_RESERVATION_UNKNOWN")
    @Synchronized fun changeReservation(op: String,id: String,revision: Long,status: String,reason: String): JSONObject {
        nonblank(reason);checkRule(status in setOf("CONFIRMED","READY","CANCELLED","EXPIRED","REFUNDED"),"COMMERCIAL_RESERVATION_CHANGED")
        return command("customer.reserve",op,json("kind" to "RESERVATION_STATUS","id" to id,"revision" to revision,"status" to status,"reason" to reason)) {at ->
            val row=reservation(id);checkRule(row.getValue("revision")!!.toLong()==revision,"COMMERCIAL_RESERVATION_CHANGED")
            checkRule(ReservationLifecycle.allows(row["status"],status),"COMMERCIAL_RESERVATION_CHANGED")
            if(status=="EXPIRED")checkRule(LocalDate.parse(row.getValue("pickup")).isBefore(LocalDate.now()),"COMMERCIAL_RESERVATION_NOT_EXPIRED")
            if(status=="REFUNDED") {
                val amount=row.getValue("deposit")!!.toLong();val cid=row.getValue("customer")!!;checkRule(amount>0 && amount<=walletAvailable(cid),"COMMERCIAL_WALLET_INSUFFICIENT");auth("sale.refund");auth("customer.advance")
                commercialCash(op,at,"CASH",-amount,"RESERVATION_REFUND",id,reason);walletInsert(op,at,cid,-amount,"REFUND",null,id,reason)
            }
            if(status in setOf("CANCELLED","EXPIRED"))rows("SELECT * FROM customer_reservation_lines WHERE reservation=?",id).forEach {line->val sid=line.getValue("supply")!!;val qty=line.getValue("quantity")!!.toLong();val source=supply(sid);val expired=StockPolicy.expired(source["expiry"],LocalDate.now())
                stockMove(op,actor.store,sid,"RESERVED",-qty,reason);stockMove(op,actor.store,sid,if(expired)"TO_DECIDE" else "AVAILABLE",qty,reason)
                if(expired)riskInsert(op,at,newId(),actor.store,sid,qty,"EXPIRED","CUSTOMER_RESERVATION",id,reason)
            }
            write("UPDATE customer_reservations SET status=?,revision=revision+1 WHERE id=?",status,id)
            json("reservation" to id,"status" to status).also {log(op,at,id,"RESERVATION_STATUS_CHANGED",reason,mapJson(row),it)}
        }
    }
    private fun fundingBalance(method:String):Long = scalar("SELECT COALESCE(SUM(amount),0) FROM store_funding WHERE store=? AND method=?",actor.store,method)
    /**
     * Journal des modifications de trésorerie (v29, table funding_history) : une ligne
     * par création, modification ou suppression, avec tous les champs demandés en
     * colonnes (pas de JSON libre) : instant (at), jour (day), auteur (actor/role/device),
     * type d'action (CREATE/UPDATE/DELETE), nature de la ligne (kind), compte (method),
     * ligne concernée (original_op), valeur initiale (old_amount, null pour une création),
     * nouvelle valeur (new_amount, 0 pour une suppression) et motif/note (reason).
     * Écrite DANS la même transaction que le mouvement qu'elle trace (command() ouvre
     * la transaction) : aucune écriture de trésorerie sans trace dans le journal.
     * L'audit générique (table audit, événements STORE_FUNDING_*) porte les mêmes faits
     * mais en JSON libre non requêtable champ par champ : la table dédiée est nécessaire
     * pour un journal consultable simplement depuis l'écran Trésorerie.
     */
    private fun fundingHistoryInsert(op:String,at:String,action:String,kind:String,method:String,originalOp:String,oldAmount:Long?,newAmount:Long,reason:String) {
        write("INSERT INTO funding_history(store,id,at,day,actor,role,device,action,kind,method,original_op,old_amount,new_amount,reason) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            actor.store,op,at,at.substring(0,10),actor.id,actor.role,actor.device,action,kind,method,originalOp,oldAmount,newAmount,nonblank(reason))
    }
    /** Journal lu par fundingView() (onglet Historique) : 100 dernières entrées, plus récentes d'abord. */
    private fun fundingHistoryRows(): JSONArray =
        JSONArray(rows("SELECT * FROM funding_history WHERE store=? ORDER BY rowid DESC LIMIT 100",actor.store).map(::mapJson))
    private fun postFunding(op:String,at:String,kind:String,method:String,amount:Long,reference:String,reason:String,motif:String?=null,day:String?=null,logHistory:Boolean=true) {
        checkRule(FinancialIntegrity.paymentMethod(method),"PAYMENT_METHOD_INVALID")
        val before=fundingBalance(method)
        if(amount<0)checkRule(before>=-amount,"CAPITAL_INSUFFICIENT")
        write("INSERT INTO store_funding(store,op,kind,method,amount,reference,actor,at,reason,motif,occurred_on) VALUES(?,?,?,?,?,?,?,?,?,?,?)",actor.store,op,kind,method,amount,reference,actor.id,at,nonblank(reason),motif,day)
        // Une création = une entrée du journal. Les appels correctif (correctFunding) et
        // d'annulation (voidFunding) passent logHistory=false : ils écrivent eux-mêmes
        // leur entrée UPDATE / DELETE (avec valeur initiale et nouvelle valeur), sinon le
        // journal compterait deux fois la même action (le mouvement d'écart + la correction).
        if(logHistory)fundingHistoryInsert(op,at,"CREATE",kind,method,op,null,amount,reason)
        log(op,at,reference,"STORE_FUNDING_POSTED",reason,json("balance" to before,"method" to method),json("kind" to kind,"method" to method,"amount" to amount,"balance" to fundingBalance(method)))
    }
    /** Icônes vectorielles de l'app autorisées pour un motif de retrait (clés, jamais d'emoji) ; l'UI les résout vers R.drawable. */
    private val fundingMotifIconKeys=setOf("home","costs","receive","team","buy","wallet","tool","cash","invoice","phone")
    /** Date métier d'un mouvement (ISO) : jamais dans le futur. L'horodatage d'audit `at` reste l'instant réel d'enregistrement, la date métier ne le remplace jamais. */
    private fun fundingDay(day:String?):String? {
        if(day==null)return null
        val parsed=runCatching {LocalDate.parse(day)}.getOrElse {error("FUNDING_DATE_INVALID")}
        checkRule(!parsed.isAfter(LocalDate.now()),"FUNDING_DATE_FUTURE")
        return day
    }
    /** Un motif doit exister (actif) pour la boutique ; null = pas de motif (capital, ajustement, paiement fournisseur). */
    private fun fundingMotif(motif:String?):String? {
        if(motif==null)return null
        checkRule(one("SELECT id FROM funding_withdrawal_motifs WHERE store=? AND id=? AND active=1",actor.store,motif)!=null,"FUNDING_MOTIF_UNKNOWN")
        return motif
    }
    /** Motifs préchargés de la démo v2, semés une fois par boutique (INSERT OR IGNORE, idempotents). Les motifs créés par l'utilisateur s'y ajoutent via saveWithdrawalMotif(). */
    private fun seedWithdrawalMotifs(at:String) {
        listOf("mot_loyer" to ("Loyer / Charges" to "home"),"mot_elec" to ("Électricité / Eau / Internet" to "costs"),"mot_transp" to ("Transport / Livraison" to "receive"),"mot_salaire" to ("Salaire / Main-d'œuvre" to "team"),"mot_achats" to ("Achats divers boutique" to "buy"),"mot_perso" to ("Prélèvement personnel" to "wallet"),"mot_rep" to ("Entretien / Réparation" to "tool")).forEach {(id,pair) ->
            write("INSERT OR IGNORE INTO funding_withdrawal_motifs VALUES(?,?,?,?,1,?,?)",actor.store,id,pair.first,pair.second,actor.id,at)
        }
    }
    @Synchronized fun fundingView():JSONObject {
        auth("supplier.accounts")
        seedWithdrawalMotifs(Instant.now().toString())
        fun array(sql: String, store: String)=JSONArray(rows(sql,store).map(::mapJson))
        val methods=listOf("CASH","MOBILE_MONEY","BANK","CARD")
        val balances=methods.associateWith(::fundingBalance)
        // Marqueurs de traçabilité : une ligne d'origine est « corrigée » ou « annulée » dès qu'une
        // ligne existe dans funding_corrections pour son opération. Aucun UPDATE sur store_funding.
        val correctionFlags="(SELECT COUNT(*) FROM funding_corrections c WHERE c.store=f.store AND c.original_op=f.op AND c.action='CORRECT') AS corrected,(SELECT COUNT(*) FROM funding_corrections c WHERE c.store=f.store AND c.original_op=f.op AND c.action='VOID') AS voided"
        // Montant / motif / date effectifs : la dernière ligne corrective liée (action CORRECT)
        // l'emporte sur l'original ; sinon l'original fait foi. La date affichée est la date
        // métier (occurred_on) si elle existe, sinon le jour de l'horodatage d'enregistrement.
        val effectiveAmount="f.amount+COALESCE((SELECT SUM(c.amount) FROM store_funding c JOIN funding_corrections fc ON fc.store=c.store AND fc.correction_op=c.op WHERE fc.store=f.store AND fc.original_op=f.op),0) AS effectiveAmount"
        val effectiveMotif="COALESCE((SELECT c.motif FROM store_funding c JOIN funding_corrections fc ON fc.store=c.store AND fc.correction_op=c.op WHERE fc.store=f.store AND fc.original_op=f.op AND fc.action='CORRECT' AND c.motif IS NOT NULL ORDER BY c.rowid DESC LIMIT 1),f.motif) AS motif"
        val effectiveDay="COALESCE((SELECT c.occurred_on FROM store_funding c JOIN funding_corrections fc ON fc.store=c.store AND fc.correction_op=c.op WHERE fc.store=f.store AND fc.original_op=f.op AND fc.action='CORRECT' AND c.occurred_on IS NOT NULL ORDER BY c.rowid DESC LIMIT 1),f.occurred_on,substr(f.at,1,10)) AS day"
        val originFlag="NOT EXISTS(SELECT 1 FROM funding_corrections fc WHERE fc.store=f.store AND fc.correction_op=f.op) AS origin"
        // Une ligne supprimée (action VOID) disparaît des listes actives : elle ne reste
        // consultable que dans le journal (funding_history, onglet Historique). Une ligne
        // corrigée reste visible avec son montant effectif ; le mouvement d'écart ou
        // inverse qui la compense reste lui aussi visible (c'est un vrai mouvement).
        val notVoided="NOT EXISTS(SELECT 1 FROM funding_corrections fv WHERE fv.store=f.store AND fv.original_op=f.op AND fv.action='VOID')"
        // Nom du fournisseur d'un règlement / remboursement : la référence de la ligne store_funding
        // est l'identifiant de l'écriture du compte fournisseur.
        val supplierJoin="LEFT JOIN supplier_account_entries sae ON sae.store=f.store AND sae.id=f.reference AND f.kind IN ('SUPPLIER_PAYMENT','SUPPLIER_REFUND','EXTERNAL_PAYMENT') LEFT JOIN supplier_directory sd ON sd.store=f.store AND sd.id=sae.supplier"
        val entryColumns="f.rowid AS id,f.op,f.kind,f.method,f.amount,f.reference,f.actor,f.at,f.reason,$correctionFlags,$effectiveAmount,$effectiveMotif,$effectiveDay,$originFlag,sd.name AS supplierName"
        val debts=rows("SELECT id,name FROM supplier_directory WHERE store=? ORDER BY name,id",actor.store).mapNotNull {supplier ->
            val id=supplier.getValue("id")!!
            val due=supplierBalance(id)
            if(due>0) {
                val detail=supplierDebtDetail(id)
                // Référence affichable : la facture du premier achat à l'origine de la dette, quand elle existe. Aucune échéance n'est enregistrée dans les achats : on n'en invente pas.
                val reference=detail.optJSONArray("purchases")?.let {purchases -> if(purchases.length()>0)purchases.getJSONObject(0).optString("invoice") else ""} ?: ""
                json("id" to id,"name" to supplier.getValue("name"),"due" to due,"reference" to reference,"detail" to detail)
            } else null
        }
        val due=debts.fold(0L){total,item -> Math.addExact(total,item.getLong("due"))}
        val available=balances.values.fold(0L){total,value -> Math.addExact(total,value)}
        val withdrawalRows=rows("SELECT $entryColumns FROM store_funding f $supplierJoin WHERE f.store=? AND f.kind='WITHDRAWAL' AND NOT EXISTS(SELECT 1 FROM funding_corrections fc WHERE fc.store=f.store AND fc.correction_op=f.op) AND $notVoided ORDER BY f.rowid DESC",actor.store).map(::mapJson)
        val withdrawalsTotal=withdrawalRows.fold(0L){total,row -> Math.addExact(total,Math.abs(row.optLong("effectiveAmount")))}
        return json("balances" to JSONObject(balances),"available" to available,"supplierDue" to due,"afterSupplierDue" to Math.subtractExact(available,due),"supplierDebts" to JSONArray(debts),
            "initialized" to (initialFundingCount()>0),
            "withdrawalMotifs" to array("SELECT id,label,icon FROM funding_withdrawal_motifs WHERE store=? AND active=1 ORDER BY rowid",actor.store),
            "withdrawalEntries" to JSONArray(withdrawalRows),
            "withdrawalsTotal" to withdrawalsTotal,"withdrawalsCount" to withdrawalRows.size,
            // Capital initial + apports d'origine uniquement (les lignes correctives, dont
            // l'opération figure comme correction_op dans funding_corrections, en sont exclues,
            // ainsi que les lignes supprimées — voir $notVoided).
            // effectiveAmount = montant d'origine + somme des corrections liées.
            "capitalEntries" to array("SELECT $entryColumns FROM store_funding f $supplierJoin WHERE f.store=? AND f.kind IN ('INITIAL','CONTRIBUTION') AND NOT EXISTS(SELECT 1 FROM funding_corrections fc WHERE fc.store=f.store AND fc.correction_op=f.op) AND $notVoided ORDER BY f.rowid ASC",actor.store),
            "entries" to array("SELECT $entryColumns FROM store_funding f $supplierJoin WHERE f.store=? AND $notVoided ORDER BY f.rowid DESC LIMIT 50",actor.store),
            "history" to fundingHistoryRows())
    }
    /** Nombre de capitaux initiaux actifs. L'exclusion des INITIAL supprimés (VOID) est
     * nécessaire depuis la v29 : voidFunding() autorise désormais la suppression du capital
     * initial (l'index funding_one_initial, qui comptait TOUTES les lignes INITIAL même
     * supprimées, a été supprimé par la migration v29) et recordFunding() refuse un 2e
     * INITIAL tant qu'un INITIAL actif existe — l'unicité est donc garantie dans la
     * transaction de la commande, sans index partiel. */
    private fun initialFundingCount(): Long = scalar("SELECT COUNT(*) FROM store_funding f WHERE f.store=? AND f.kind='INITIAL' AND NOT EXISTS(SELECT 1 FROM funding_corrections c WHERE c.store=f.store AND c.original_op=f.op AND c.action='VOID')",actor.store)
    /** Détail d'origine d'une dette fournisseur : les achats (montant + produit + facture, sans date — purchase_supply_details n'en porte pas) et les écritures du compte fournisseur (type, montant signé, date, motif). La somme des deux sources égale supplierBalance(). */
    private fun supplierDebtDetail(supplierId:String):JSONObject {
        val purchases=rows("SELECT d.purchase_amount AS amount,p.name AS product,s.supplier_invoice AS invoice FROM purchase_supply_details d JOIN supplies s ON s.id=d.supply JOIN products p ON p.id=s.product WHERE d.store=? AND d.supplier_id=? ORDER BY d.supply",actor.store,supplierId).map(::mapJson)
        val entries=rows("SELECT kind,amount,at,reason,reference FROM supplier_account_entries WHERE store=? AND supplier=? ORDER BY rowid",actor.store,supplierId).map(::mapJson)
        return json("purchases" to JSONArray(purchases),"entries" to JSONArray(entries))
    }
    @Synchronized fun openingCashAvailable():Long {
        auth("cash.open");auth("credit.approve")
        return fundingBalance("CASH")
    }
    @Synchronized fun adjustFunding(op:String,method:String,target:Long,reason:String):JSONObject {
        bounded(target); nonblank(reason)
        return command("supplier.accounts",op,json("kind" to "ADJUSTMENT","method" to method,"target" to target,"reason" to reason)) {at ->
            auth("credit.approve")
            val delta=Math.subtractExact(target,fundingBalance(method))
            if(delta!=0L)postFunding(op,at,if(delta>0)"CONTRIBUTION" else "WITHDRAWAL",method,delta,op,"Ajustement : $reason")
            json("method" to method,"balance" to fundingBalance(method))
        }
    }
    /**
     * Enregistrement d'un mouvement de trésorerie saisi manuellement. Un retrait (WITHDRAWAL,
     * kind déjà autorisé par le CHECK de capital_v24) exige un motif de retrait actif : il est
     * stocké dans store_funding.motif (v28) et affiché « Retrait • <motif> ». La date métier
     * (day, ISO, jamais future) est stockée dans occurred_on ; l'horodatage d'audit reste
     * l'instant réel. Un retrait n'est jamais un ajustement de solde : adjustFunding() n'est
     * pas utilisé ici.
     */
    @Synchronized fun recordFunding(op:String,kind:String,method:String,amount:Long,reason:String,motif:String?=null,day:String?=null):JSONObject {
        bounded(amount,true);checkRule(kind in setOf("INITIAL","CONTRIBUTION","WITHDRAWAL"),"CAPITAL_KIND_INVALID")
        if(kind=="WITHDRAWAL")checkRule(motif!=null,"FUNDING_MOTIF_REQUIRED")
        val cleanMotif=fundingMotif(motif);val cleanDay=fundingDay(day)
        return command("supplier.accounts",op,json("kind" to kind,"amount" to amount,"method" to method,"reason" to reason).apply {if(cleanMotif!=null)put("motif",cleanMotif);if(cleanDay!=null)put("day",cleanDay)}) {at ->
            auth("credit.approve")
            checkRule(kind!="INITIAL" || initialFundingCount()==0L,"CAPITAL_ALREADY_INITIALIZED")
            postFunding(op,at,kind,method,if(kind=="WITHDRAWAL")-amount else amount,op,reason,cleanMotif,cleanDay)
            json("method" to method,"balance" to fundingBalance(method))
        }
    }
    /** Motif de retrait personnalisé (libellé + icône vectorielle de l'app). L'identifiant est fourni par l'appelant pour pouvoir sélectionner le motif dès sa création. */
    @Synchronized fun saveWithdrawalMotif(op:String,id:String,label:String,icon:String):JSONObject {
        val cleanLabel=nonblank(label);checkRule(cleanLabel.length<=120,"INVALID_TEXT")
        checkRule(icon in fundingMotifIconKeys,"FUNDING_MOTIF_ICON_UNKNOWN")
        return command("supplier.accounts",op,json("kind" to "WITHDRAWAL_MOTIF","id" to id,"label" to cleanLabel,"icon" to icon)) {at ->
            auth("credit.approve")
            write("INSERT INTO funding_withdrawal_motifs VALUES(?,?,?,?,1,?,?)",actor.store,id,cleanLabel,icon,actor.id,at)
            json("id" to id,"label" to cleanLabel,"icon" to icon).also {log(op,at,id,"WITHDRAWAL_MOTIF_CREATED","Motif de retrait créé",json(),it)}
        }
    }
    /** Ligne d'origine modifiable : INITIAL, CONTRIBUTION ou WITHDRAWAL saisi manuellement, qui n'est pas elle-même une ligne corrective ou d'annulation (son opération ne figure pas comme correction_op dans funding_corrections). Les lignes générées par un autre flux (paiement fournisseur, ouverture de caisse) ne sont pas modifiables ici. Une ligne déjà corrigée ou annulée ne peut plus l'être. */
    private fun correctableFundingRow(originalOp:String): Map<String,String?> {
        val row=one("SELECT op,kind,method,amount,reference FROM store_funding WHERE store=? AND op=?",actor.store,originalOp) ?: error("FUNDING_UNKNOWN")
        checkRule(row.getValue("kind") in setOf("INITIAL","CONTRIBUTION","WITHDRAWAL"),"FUNDING_NOT_CORRECTABLE")
        checkRule(one("SELECT correction_op FROM funding_corrections WHERE store=? AND correction_op=?",actor.store,originalOp)==null,"FUNDING_NOT_CORRECTABLE")
        checkRule(one("SELECT correction_op FROM funding_corrections WHERE store=? AND original_op=?",actor.store,originalOp)==null,"FUNDING_ALREADY_CORRECTED")
        return row
    }
    private fun fundingKindLabel(kind:String):String = when(kind){"INITIAL"->"Capital initial";"CONTRIBUTION"->"Apport";else->"Retrait"}
    /**
     * Correction traçable d'un mouvement (capital initial, apport ou retrait).
     * Aucun UPDATE/DELETE sur store_funding (triggers funding_no_update / funding_no_delete) :
     * la correction est un NOUVEAU mouvement (CONTRIBUTION si elle augmente le solde, WITHDRAWAL
     * sinon) du montant de l'écart, et le lien avec l'original est enregistré dans
     * funding_corrections (action CORRECT ; la référence de la ligne corrective reste sa propre
     * opération, comme toutes les autres lignes — l'unicité (store,kind,reference) l'exige).
     * La ligne d'origine reste intacte ; fundingView() la marque « corrigée » et expose son
     * montant effectif. Un capital initial se corrige de la même façon : la ligne corrective
     * n'est jamais de type INITIAL, donc un second capital initial distinct reste impossible
     * (recordFunding() refuse un INITIAL tant qu'un INITIAL actif existe). Les soldes restent
     * justes car fundingBalance() somme tous les mouvements, correction comprise ; un découvert
     * est refusé par postFunding. La modification est tracée deux fois, sans double compte :
     * l'audit générique (STORE_FUNDING_CORRECTED) et le journal de trésorerie (UPDATE, avec
     * valeur initiale et nouvelle valeur).
     */
    @Synchronized fun correctFunding(op:String,originalOp:String,newAmount:Long,reason:String,motif:String?=null,day:String?=null):JSONObject {
        bounded(newAmount,true);nonblank(reason)
        val cleanMotif=fundingMotif(motif);val cleanDay=fundingDay(day)
        return command("supplier.accounts",op,json("kind" to "FUNDING_CORRECTION","original" to originalOp,"amount" to newAmount,"reason" to reason).apply {if(cleanMotif!=null)put("motif",cleanMotif);if(cleanDay!=null)put("day",cleanDay)}) {at ->
            auth("credit.approve")
            val original=correctableFundingRow(originalOp)
            val method=original.getValue("method")!!
            val oldAmount=original.getValue("amount")!!.toLong()
            val signedNew=if(original.getValue("kind")=="WITHDRAWAL")-newAmount else newAmount
            val delta=Math.subtractExact(signedNew,oldAmount)
            checkRule(delta!=0L,"FUNDING_CORRECTION_NO_CHANGE")
            // Le motif et la date métier ne changent que pour un retrait : la ligne corrective les
            // porte, et fundingView() résout le motif / la date effectifs de l'original depuis sa
            // dernière correction. La correction exige un nouveau montant : un changement de motif,
            // de date ou de détail seul ne peut pas être retracé sans écriture d'écart.
            val correctionMotif=if(original.getValue("kind")=="WITHDRAWAL")cleanMotif else null
            postFunding(op,at,if(delta>0)"CONTRIBUTION" else "WITHDRAWAL",method,delta,op,"Correction (${fundingKindLabel(original.getValue("kind")!!)}) : $reason",correctionMotif,cleanDay,logHistory=false)
            write("INSERT INTO funding_corrections VALUES(?,?,?,?,?,?,?)",actor.store,originalOp,op,"CORRECT",at,actor.id,nonblank(reason))
            fundingHistoryInsert(op,at,"UPDATE",original.getValue("kind")!!,method,originalOp,oldAmount,signedNew,reason)
            val balance=fundingBalance(method)
            log(op,at,originalOp,"STORE_FUNDING_CORRECTED",reason,mapJson(original),json("method" to method,"oldAmount" to oldAmount,"newAmount" to signedNew,"delta" to delta,"balance" to balance))
            json("original" to originalOp,"oldAmount" to oldAmount,"newAmount" to signedNew,"method" to method,"balance" to balance)
        }
    }
    /**
     * Suppression traçable d'un mouvement (capital initial, apport ou retrait). Comme la
     * correction, c'est une écriture inverse liée à l'original (table funding_corrections,
     * action VOID), jamais un DELETE (trigger funding_no_delete) : l'original reste en base
     * mais disparaît des listes actives, et reste consultable dans le journal de trésorerie
     * (DELETE, valeur initiale → 0). Supprimer un apport ou un retrait exige que le solde
     * du moyen couvre le montant supprimé : si l'argent a déjà été dépensé après, le solde
     * est insuffisant et la suppression est refusée (FUNDING_VOID_BLOCKED).
     * Le capital initial PEUT désormais être supprimé (exigence du 04/12/2026) : l'index
     * funding_one_initial, qui comptait TOUTES les lignes INITIAL même supprimées et aurait
     * interdit ensuite tout nouveau capital, a été supprimé par la migration v29 — l'unicité
     * d'un capital actif est garantie par initialFundingCount() dans recordFunding().
     * Après suppression du capital initial, fundingView() signale initialized=false et
     * l'écran propose de nouveau « Capital initial ».
     */
    @Synchronized fun voidFunding(op:String,originalOp:String,reason:String):JSONObject {
        nonblank(reason)
        return command("supplier.accounts",op,json("kind" to "FUNDING_VOID","original" to originalOp,"reason" to reason)) {at ->
            auth("credit.approve")
            val original=correctableFundingRow(originalOp)
            val method=original.getValue("method")!!
            val oldAmount=original.getValue("amount")!!.toLong()
            if(oldAmount>0)checkRule(fundingBalance(method)>=oldAmount,"FUNDING_VOID_BLOCKED")
            postFunding(op,at,if(oldAmount>0)"WITHDRAWAL" else "CONTRIBUTION",method,-oldAmount,op,"Annulation (${fundingKindLabel(original.getValue("kind")!!)}) : $reason",logHistory=false)
            write("INSERT INTO funding_corrections VALUES(?,?,?,?,?,?,?)",actor.store,originalOp,op,"VOID",at,actor.id,nonblank(reason))
            fundingHistoryInsert(op,at,"DELETE",original.getValue("kind")!!,method,originalOp,oldAmount,0L,reason)
            val balance=fundingBalance(method)
            log(op,at,originalOp,"STORE_FUNDING_VOIDED",reason,mapJson(original),json("method" to method,"voidedAmount" to oldAmount,"balance" to balance))
            json("original" to originalOp,"voidedAmount" to oldAmount,"method" to method,"balance" to balance)
        }
    }
    private fun postSupplierFunding(op:String,at:String,method:String,amount:Long,payment:String,reason:String,source:String) {
        checkRule(source in setOf("CAPITAL","EXTERNAL"),"CAPITAL_SOURCE_INVALID")
        postFunding(op,at,if(source=="EXTERNAL")"EXTERNAL_PAYMENT" else "SUPPLIER_PAYMENT",method,if(source=="EXTERNAL")0L else -amount,payment,reason)
    }

    private fun supplierBalance(id: String): Long {
        val purchases=scalar("SELECT COALESCE(SUM(purchase_amount),0) FROM purchase_supply_details WHERE store=? AND supplier_id=?",actor.store,id)
        return Math.addExact(purchases,scalar("SELECT COALESCE(SUM(amount),0) FROM supplier_account_entries WHERE store=? AND supplier=?",actor.store,id))
    }
    @Synchronized fun supplierAccountMove(op: String,id: String,supplierId: String,kind: String,amount: Long,reference: String,method: String,reason: String,orderId: String?=null,fundingSource:String="CAPITAL"): JSONObject {
        bounded(amount,true);nonblank(reference);nonblank(reason);checkRule(kind in setOf("INVOICE","PAYMENT","CREDIT","REFUND","ADJUSTMENT"),"COMMERCIAL_SUPPLIER_KIND")
        return command("supplier.accounts",op,json("kind" to "SUPPLIER_ACCOUNT","id" to id,"supplier" to supplierId,"type" to kind,"amount" to amount,"reference" to reference,"method" to method,"reason" to reason,"order" to orderId).apply {if(fundingSource!="CAPITAL")put("fundingSource",fundingSource)}) {at ->
            checkRule(one("SELECT id FROM supplier_directory WHERE id=? AND store=?",supplierId,actor.store)!=null,"SUPPLIER_UNKNOWN_OR_FORBIDDEN")
            // VF-3 : un acompte peut être rattaché à une commande du même
            // fournisseur ; le lien est visible des deux côtés (fiche
            // commande et compte fournisseur).
            val order=orderId?.let {purchaseOrder(it)}
            if(order!=null) {
                checkRule(order["supplier_id"]==supplierId,"ORDER_SUPPLIER_MISMATCH")
                checkRule(kind=="PAYMENT","ORDER_ADVANCE_KIND_INVALID")
            }
            val before=supplierBalance(supplierId);val signed=FinancialIntegrity.supplierSigned(kind,amount)
            if(kind=="PAYMENT")postSupplierFunding(op,at,method,amount,id,reason,fundingSource)
            if(kind=="REFUND"){checkRule(before<0 && amount<=-before,"COMMERCIAL_REFUND_EXCEEDED");postFunding(op,at,"SUPPLIER_REFUND",method,amount,id,reason)}
            if(kind in setOf("INVOICE","ADJUSTMENT"))auth("credit.approve")
            write("INSERT INTO supplier_account_entries VALUES(?,?,?,?,?,?,?,?,?,?)",id,actor.store,supplierId,signed,kind,reference,actor.id,at,reason,op)
            if(order!=null)write("INSERT INTO supplier_advance_orders VALUES(?,?)",id,orderId)
            json("receipt" to id,"supplier" to supplierId,"before" to before,"amount" to signed,"after" to supplierBalance(supplierId),"type" to kind,"order" to orderId).also {log(op,at,supplierId,"SUPPLIER_ACCOUNT_MOVED",reason,json("balance" to before),it)}
        }
    }
    @Synchronized fun reconcileSupplyPayment(op: String,paymentId: String,reason: String): JSONObject {
        nonblank(reason)
        return command("supplier.accounts",op,json("kind" to "SUPPLY_PAYMENT_RECONCILE","payment" to paymentId,"reason" to reason)) {at ->
            auth("credit.approve");auth("cash.read")
            val entry=one("SELECT * FROM supplier_account_entries WHERE store=? AND id=? AND kind='PAYMENT'",actor.store,paymentId) ?: error("SUPPLIER_PAYMENT_UNKNOWN")
            val original=entry.getValue("op")!!
            checkRule(paymentId=="pay:$original","SUPPLY_PAYMENT_NOT_ELIGIBLE")
            checkRule(one("SELECT op FROM store_funding WHERE store=? AND reference=? AND kind IN ('SUPPLIER_PAYMENT','EXTERNAL_PAYMENT')",actor.store,paymentId)==null,"SUPPLY_PAYMENT_ALREADY_LINKED")
            checkRule(one("SELECT id FROM all_commercial_cash WHERE store=? AND reference=? AND kind='SUPPLIER_PAYMENT'",actor.store,paymentId)==null,"SUPPLY_PAYMENT_ALREADY_LINKED")
            val proof=one("SELECT after_state FROM audit WHERE store=? AND op=? AND event='SUPPLIER_PAYMENT_RECORDED'",actor.store,original) ?: error("SUPPLY_PAYMENT_PROOF_MISSING")
            val detail=JSONObject(proof.getValue("after_state")!!);val amount=-entry.getValue("amount")!!.toLong()
            checkRule(amount>0 && detail.getLong("amount")==amount,"SUPPLY_PAYMENT_PROOF_MISMATCH")
            val method=detail.getString("method")
            commercialCash(op,at,method,-amount,"SUPPLIER_PAYMENT",paymentId,reason)
            json("payment" to paymentId,"originalOperation" to original,"amount" to amount,"method" to method).also {log(op,at,paymentId,"SUPPLY_PAYMENT_RECONCILED",reason,mapJson(entry),it)}
        }
    }
    @Synchronized fun saveWholesaleTier(op: String,product: String,minimum: Long,price: Long,active: Boolean,reason: String): JSONObject {
        bounded(minimum,true);bounded(price);nonblank(reason)
        return command("catalog.write",op,json("kind" to "WHOLESALE_TIER","product" to product,"minimum" to minimum,"price" to price,"active" to active,"reason" to reason)) {at ->
            catalogItem(product,true);val old=one("SELECT * FROM wholesale_tiers WHERE store=? AND product=? AND minimum_milli=?",actor.store,product,minimum.toString())
            write("INSERT OR REPLACE INTO wholesale_tiers VALUES(?,?,?,?,?)",actor.store,product,minimum,price,if(active)1 else 0)
            json("product" to product,"minimum" to minimum,"price" to price,"active" to active).also {log(op,at,product,"WHOLESALE_TIER_CHANGED",reason,old?.let(::mapJson) ?: json(),it)}
        }
    }
    @Synchronized fun originalInvoice(saleId: String): JSONObject {
        auth("sale.read");val row=one("SELECT i.snapshot FROM invoices i JOIN sales s ON s.id=i.sale WHERE i.sale=? AND s.store=?",saleId,actor.store) ?: error("SALE_UNKNOWN_OR_FORBIDDEN")
        return JSONObject(row.getValue("snapshot")!!)
    }
    @Synchronized fun commercialView(): JSONObject {
        auth("accounts.read")
        val customers=rows("SELECT c.*,p.kind,p.phone,p.address,p.email,p.notes,p.active,p.revision,pi.country,pi.currency FROM customers c JOIN customer_stores cs ON cs.customer=c.id LEFT JOIN customer_profiles p ON p.customer=c.id AND p.store=cs.store LEFT JOIN party_international pi ON pi.store=cs.store AND pi.kind='CUSTOMER' AND pi.party=c.id WHERE cs.store=? ORDER BY c.name",actor.store).map {row->mapJson(row).put("debt",balance(row.getValue("id")!!)).put("wallet",walletBalance(row.getValue("id")!!)).put("walletAvailable",walletAvailable(row.getValue("id")!!))}
        val sales=rows("SELECT s.*,i.id invoice,o.at,COALESCE(c.name,'Client anonyme · '||s.id) customer_name FROM sale_balances s JOIN invoices i ON i.sale=s.id JOIN operations o ON o.id=s.op LEFT JOIN customers c ON c.id=s.customer WHERE s.store=? ORDER BY o.rowid DESC",actor.store).map {row->mapJson(row).put("lines",JSONArray(rows("SELECT l.*,p.name,p.unit,COALESCE((SELECT SUM(quantity) FROM sale_returns r WHERE r.line=l.id),0) returned FROM sale_lines l JOIN supplies s ON s.id=l.supply JOIN products p ON p.id=s.product WHERE l.sale=?",row.getValue("id")!!).map(::mapJson)))}
        val reservations=rows("SELECT r.*,c.name FROM customer_reservations r JOIN customers c ON c.id=r.customer WHERE r.store=? ORDER BY r.rowid DESC",actor.store).map {row ->
            val packs=reservationPacks(row)
            mapJson(row).put("lines",JSONArray(rows("SELECT r.*,p.name,p.unit FROM customer_reservation_lines r JOIN supplies s ON s.id=r.supply JOIN products p ON p.id=s.product WHERE r.reservation=?",row.getValue("id")!!).map {line ->
                val presentation=packs[line.getValue("supply")!!].orEmpty()
                mapJson(line).apply {if(presentation.isNotEmpty())put("packs",JSONArray(presentation.map {it.jsonValue()}))}
            }))
        }
        val suppliers=if(allowed("supplier.accounts"))rows("SELECT * FROM supplier_directory WHERE store=? ORDER BY name",actor.store).map {row->mapJson(row).put("balance",supplierBalance(row.getValue("id")!!)).put("unknownPurchaseCount",scalar("SELECT COUNT(*) FROM purchase_supply_details WHERE store=? AND supplier_id=? AND purchase_amount IS NULL",actor.store,row.getValue("id")!!))} else emptyList()
        fun array(sql: String)=JSONArray(rows(sql,actor.store).map(::mapJson))
        return json("products" to array("SELECT i.product,f.name,f.base_unit FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.archived=0 AND f.archived=0 ORDER BY f.name"),"supplyProducts" to array("SELECT s.id,s.product FROM supplies s JOIN lots l ON l.id=s.lot WHERE l.store=?"),"customers" to JSONArray(customers),"sales" to JSONArray(sales),"reservations" to JSONArray(reservations),"suppliers" to JSONArray(suppliers),"requests" to array("SELECT r.*,c.name FROM credit_requests r JOIN customers c ON c.id=r.customer WHERE r.store=? ORDER BY r.rowid DESC"),"walletEntries" to array("SELECT * FROM customer_wallet WHERE store=? ORDER BY rowid DESC"),"notes" to array("SELECT * FROM sale_credit_notes WHERE store=? ORDER BY rowid DESC"),"refunds" to array("SELECT * FROM sale_refunds WHERE store=? ORDER BY rowid DESC"),"cashMovements" to if(allowed("cash.read"))array("SELECT * FROM all_commercial_cash WHERE store=? ORDER BY at DESC,id DESC") else JSONArray(),"supplierEntries" to if(allowed("supplier.accounts"))array("SELECT e.*,a.order_id,EXISTS(SELECT 1 FROM all_commercial_cash cc WHERE cc.store=e.store AND cc.reference=e.id AND cc.kind='SUPPLIER_PAYMENT') cash_linked,EXISTS(SELECT 1 FROM store_funding f WHERE f.store=e.store AND f.reference=e.id AND f.kind IN ('SUPPLIER_PAYMENT','EXTERNAL_PAYMENT')) funding_linked FROM supplier_account_entries e LEFT JOIN supplier_advance_orders a ON a.entry=e.id WHERE e.store=? ORDER BY e.rowid DESC") else JSONArray(),"tiers" to array("SELECT t.*,p.name,p.unit FROM wholesale_tiers t JOIN products p ON p.id=t.product WHERE t.store=? ORDER BY p.name,t.minimum_milli"))
    }

    private fun stockMove(op: String,store: String,sid: String,bucket: String,qty: Long,reason: String) {
        checkRule(qty!=0L,"STOCK_ZERO_MOVEMENT")
        val current=scalar("SELECT COALESCE(SUM(qty),0) FROM movements WHERE store=? AND supply=? AND bucket=?",store,sid,bucket)
        StockPolicy.quantity(Math.addExact(current,qty),false)
        write("INSERT INTO movements VALUES(?,?,?,?,?,?,?)",newId(),op,store,sid,bucket,qty,reason)
    }
    private fun stockAudit(op: String,at: String,store: String,id: String,event: String,reason: String,before: JSONObject,after: JSONObject) {
        write("INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",newId(),op,actor.id,actor.role,actor.device,store,at,id,event,reason,before.toString(),after.toString())
    }
    private fun stockCost(store: String,sid: String,qty: Long): JSONObject {
        val row=one("SELECT * FROM cost_landed_versions WHERE store=? AND supply=? ORDER BY rowid DESC LIMIT 1",store,sid)
        if(row==null)return json("known" to false,"quantityMilli" to qty)
        val unit=exact(row.getValue("unit_numerator")!!,row.getValue("unit_denominator")!!)
        return json("known" to true,"version" to row.getValue("id"),"quantityMilli" to qty,"unit" to exactJson(unit),"value" to exactJson(unit.multiply(CostEngine.Exact(qty,1000))))
    }
    private fun riskInsert(op: String,at: String,id: String,store: String,sid: String,qty: Long,kind: String,origin: String,ref: String?,reason: String) {
        write("INSERT INTO stock_risks VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",id,store,sid,qty,kind,origin,ref,actor.id,at,reason,stockCost(store,sid,qty).toString(),op)
    }
    @Synchronized fun isolateStock(op: String,id: String,sid: String,qty: Long,source: String,kind: String,reason: String): JSONObject {
        StockPolicy.quantity(qty,true);nonblank(reason);checkRule(source in setOf("AVAILABLE","QUARANTINE"),"STOCK_BUCKET_INVALID")
        return command("stock.hold",op,json("kind" to "STOCK_ISOLATE","id" to id,"supply" to sid,"qty" to qty,"source" to source,"cause" to kind,"reason" to reason)) {at ->
            supply(sid);stockMove(op,actor.store,sid,source,-qty,reason);stockMove(op,actor.store,sid,"TO_DECIDE",qty,reason)
            riskInsert(op,at,id,actor.store,sid,qty,kind,source,null,reason)
            json("risk" to id,"quantity" to qty).also {log(op,at,id,"STOCK_RISK_OPENED",reason,json(),it)}
        }
    }
    @Synchronized fun decideStockRisk(op: String,id: String,risk: String,qty: Long,outcome: String,reason: String): JSONObject {
        StockPolicy.quantity(qty,true);nonblank(reason)
        return command("stock.risk.decide",op,json("kind" to "STOCK_RISK_DECISION","id" to id,"risk" to risk,"qty" to qty,"outcome" to outcome,"reason" to reason)) {at ->
            val row=one("SELECT * FROM stock_risks WHERE id=? AND store=?",risk,actor.store) ?: error("STOCK_RISK_UNKNOWN")
            val decided=scalar("SELECT COALESCE(SUM(quantity),0) FROM stock_risk_decisions WHERE risk=?",risk)
            checkRule(qty<=row.getValue("quantity")!!.toLong()-decided,"PENDING_QUANTITY_EXCEEDED")
            checkRule(outcome in setOf("RELEASE","QUARANTINE","LOSS","SUPPLIER_RETURN"),"INVALID_OUTCOME")
            val sid=row.getValue("supply")!!;val item=supply(sid)
            if(outcome=="RELEASE")checkRule(!StockPolicy.expired(item["expiry"],LocalDate.now()),"EXPIRED_NOT_SELLABLE")
            val cost=stockCost(actor.store,sid,qty)
            write("INSERT INTO stock_risk_decisions VALUES(?,?,?,?,?,?,?,?,?)",id,risk,qty,outcome,actor.id,at,reason,cost.toString(),op)
            // VF-8 (Master §6) : un retour fournisseur reçoit sa référence RTF à sa création.
            val reference=if(outcome=="SUPPLIER_RETURN")assignReference("RTF",id,actor.store,at) else null
            stockMove(op,actor.store,sid,"TO_DECIDE",-qty,reason)
            if(outcome=="RELEASE" || outcome=="QUARANTINE")stockMove(op,actor.store,sid,if(outcome=="RELEASE")"AVAILABLE" else "QUARANTINE",qty,reason)
            json("decision" to id,"outcome" to outcome,"quantity" to qty,"cost" to cost,"reference" to reference).also {log(op,at,risk,"STOCK_RISK_DECIDED",reason,mapJson(row),it);if(!allowed("cost.read"))it.remove("cost")}
        }
    }
    @Synchronized fun isolateExpiredStock(op: String,ids: List<String>,reason: String): JSONObject {
        nonblank(reason);val frozen=ids.toList();checkRule(frozen.size in 1..100 && frozen.distinct().size==frozen.size,"STOCK_SCOPE_INVALID")
        return command("stock.hold",op,json("kind" to "STOCK_EXPIRY_ISOLATION","supplies" to JSONArray(frozen),"reason" to reason)) {at ->
            val results=frozen.map {sid ->val item=supply(sid);checkRule(StockPolicy.expired(item["expiry"],LocalDate.now()),"STOCK_NOT_EXPIRED")
                val qty=stock(sid);checkRule(qty>0,"INSUFFICIENT_SOURCE_STOCK");val id=newId()
                stockMove(op,actor.store,sid,"AVAILABLE",-qty,reason);stockMove(op,actor.store,sid,"TO_DECIDE",qty,reason);riskInsert(op,at,id,actor.store,sid,qty,"EXPIRED","AVAILABLE",null,reason)
                json("risk" to id,"supply" to sid,"quantity" to qty).also {log(op,at,id,"EXPIRED_STOCK_ISOLATED",reason,json(),it)}
            }
            json("isolated" to JSONArray(results),"lossConfirmed" to false)
        }
    }
    @Synchronized fun locateStock(op: String,sid: String,zone: String,bin: String,reason: String): JSONObject {
        nonblank(reason);checkRule(zone.length<=100 && bin.length<=100,"STOCK_LOCATION_INVALID")
        return command("stock.hold",op,json("kind" to "STOCK_LOCATION","supply" to sid,"zone" to zone,"bin" to bin,"reason" to reason)) {at ->
            supply(sid);val before=one("SELECT * FROM stock_locations WHERE store=? AND supply=?",actor.store,sid)
            write("INSERT OR REPLACE INTO stock_locations VALUES(?,?,?,?)",actor.store,sid,zone.trim(),bin.trim())
            json("supply" to sid,"zone" to zone,"bin" to bin).also {log(op,at,sid,"STOCK_LOCATION_CHANGED",reason,before?.let(::mapJson) ?: json(),it)}
        }
    }
    @Synchronized fun stockFefo(product: String,qty: Long): JSONObject {
        auth("stock.read");catalogItem(product)
        val layers=rows("SELECT s.id,s.expiry,COALESCE((SELECT MIN(o.at) FROM receipts r JOIN operations o ON o.id=r.op WHERE r.supply=s.id),'1900-01-01') received FROM supplies s JOIN lots l ON l.id=s.lot WHERE l.store=? AND s.product=?",actor.store,product).map {StockPolicy.Layer(it.getValue("id"),it["expiry"],it.getValue("received")!!.take(10),stock(it.getValue("id")!!))}
        return json("product" to product,"quantity" to qty,"suggested" to JSONObject(StockPolicy.fefo(layers,qty,LocalDate.now())),"physicalRecommendation" to true,"valuationMethodChanged" to false)
    }
    @Synchronized fun initializeStock(op: String,id: String,entries: List<StockInitialInput>,reason: String): JSONObject {
        nonblank(reason);val frozen=entries.map {it.copy()};checkRule(frozen.size in 1..1000 && frozen.map {it.supply}.distinct().size==frozen.size,"STOCK_SCOPE_INVALID")
        val payload=JSONArray(frozen.map {json("supply" to it.supply,"product" to it.product,"qty" to it.quantity,"expiry" to it.expiry,"purchase" to it.purchase,"lot" to it.lot)})
        return command("stock.initialize",op,json("kind" to "STOCK_INITIALIZATION","id" to id,"entries" to payload,"reason" to reason)) {at ->
            checkRule(scalar("SELECT COUNT(*) FROM movements WHERE store=?",actor.store)==0L,"STOCK_INITIALIZATION_NOT_EMPTY")
            checkRule(one("SELECT store FROM stock_initializations WHERE store=?",actor.store)==null,"STOCK_ALREADY_INITIALIZED")
            frozen.forEach {entry ->val item=catalogItem(entry.product,true);StockPolicy.quantity(entry.quantity,true);entry.expiry?.let {LocalDate.parse(it)};entry.purchase?.let {CostEngine.money(it)}
                val lot=one("SELECT store FROM lots WHERE id=?",entry.lot)
                if(lot==null) {write("INSERT INTO lots VALUES(?,?)",entry.lot,actor.store);assignReference("LOT",entry.lot,actor.store,at)} else checkRule(lot["store"]==actor.store,"STOCK_SCOPE_INVALID")
                write("INSERT INTO supplies VALUES(?,?,?,?,?,?,?,?,?)",entry.supply,entry.lot,entry.product,"Stock initial","INITIALISATION",qtyText(entry.quantity),item.getValue("base_unit"),entry.quantity,entry.expiry)
                val expired=StockPolicy.expired(entry.expiry,LocalDate.now())
                val receiptId=newId();write("INSERT INTO receipts VALUES(?,?,?,?,?,?,?)",receiptId,op,entry.supply,entry.quantity,if(expired)0 else entry.quantity,0,if(expired)entry.quantity else 0);assignReference("REC",receiptId,actor.store,at)
                stockMove(op,actor.store,entry.supply,if(expired)"TO_DECIDE" else "AVAILABLE",entry.quantity,reason)
                if(entry.purchase!=null) {
                    val landed=CostEngine.landed(entry.purchase,0,entry.quantity)
                    write("INSERT INTO cost_landed_versions VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",actor.store,newId(),entry.supply,entry.purchase,0,entry.quantity,"ACCEPTED",landed.unitCost.numerator.toString(),landed.unitCost.denominator.toString(),json("initialization" to id).toString(),actor.id,at,reason)
                }
                if(expired)riskInsert(op,at,newId(),actor.store,entry.supply,entry.quantity,"EXPIRED","INITIALIZATION",id,reason)
            }
            write("INSERT INTO stock_initializations VALUES(?,?,?,?,?,?,?)",actor.store,id,actor.id,at,reason,payload.toString(),op)
            json("initialization" to id,"lines" to frozen.size).also {log(op,at,id,"STOCK_INITIALIZED",reason,json(),it)}
        }
    }
    private fun transferRow(id: String)=one("SELECT * FROM stock_transfers WHERE id=? AND (origin=? OR destination=?)",id,actor.store,actor.store) ?: error("STOCK_TRANSFER_UNKNOWN")
    private fun transferLines(id: String)=rows("SELECT * FROM stock_transfer_lines WHERE transfer=? ORDER BY id",id)
    private fun transferRemaining(line: Map<String,String?>): Long {
        val id=line.getValue("id")!!
        return StockPolicy.remaining(line.getValue("quantity")!!.toLong(),scalar("SELECT COALESCE(SUM(accepted+pending+quarantine),0) FROM stock_transfer_receipts WHERE line=?",id),scalar("SELECT COALESCE(SUM(quantity),0) FROM stock_transfer_incidents WHERE line=?",id))
    }
    private fun transferUpdate(id: String,status: String,at: String) {val row=transferRow(id);StockPolicy.transition(row.getValue("status"),status);write("UPDATE stock_transfers SET status=?,revision=revision+1,updated=? WHERE id=?",status,at,id)}
    @Synchronized fun transferTargets(store: String): JSONObject {
        auth("stock.transfer.send");checkRule(transferAuthorizer!=null,"STOCK_SCOPE_AUTH_REQUIRED");transferAuthorizer!!.invoke(store,"stock.transfer.receive")
        return json("store" to store,"products" to JSONArray(rows("SELECT i.product,COALESCE(i.price_override,f.default_price) price,f.name,f.base_unit,i.attributes FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.archived=0 AND f.archived=0 ORDER BY f.name,i.product",store).map(::mapJson)))
    }
    @Synchronized fun requestStockTransfer(op: String,id: String,destination: String,fees: Long,entries: List<StockTransferInput>,reason: String): JSONObject {
        nonblank(reason);CostEngine.money(fees);val frozen=entries.map {it.copy()};checkRule(frozen.size in 1..100 && frozen.map {it.supply}.distinct().size==frozen.size && destination!=actor.store,"STOCK_SCOPE_INVALID")
        val payload=JSONArray(frozen.map {json("source" to it.supply,"target" to it.targetProduct,"qty" to it.quantity,"weight" to it.feeWeight)})
        return command("stock.transfer.send",op,json("kind" to "TRANSFER_REQUEST","id" to id,"destination" to destination,"fees" to fees,"lines" to payload,"reason" to reason)) {at ->
            checkRule(transferAuthorizer!=null,"STOCK_SCOPE_AUTH_REQUIRED");transferAuthorizer!!.invoke(destination,"stock.transfer.receive")
            write("INSERT INTO stock_transfers VALUES(?,?,?,'REQUESTED',0,?,?,?,?,?,?)",id,actor.store,destination,fees,actor.id,at,at,reason,op)
            val reference=assignReference("TRF",id,actor.store,at,codeFor(destination))
            frozen.forEach {entry ->StockPolicy.quantity(entry.quantity,true);StockPolicy.quantity(entry.feeWeight,true);val source=supply(entry.supply)
                checkRule(one("SELECT supply FROM sector_unit_current WHERE supply=?",entry.supply)==null || entry.quantity==1000L,"SECTOR_UNIT_QUANTITY")
                checkRule(!StockPolicy.expired(source["expiry"],LocalDate.now()),"EXPIRED_NOT_SELLABLE")
                val target=one("SELECT f.base_unit FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.product=? AND i.archived=0 AND f.archived=0",destination,entry.targetProduct) ?: error("STOCK_TARGET_PRODUCT_UNKNOWN")
                checkRule(target["base_unit"]==source["unit"],"STOCK_TRANSFER_UNIT_MISMATCH")
                val line=newId();val targetSupply=newId();val targetLot=newId()
                write("INSERT INTO stock_transfer_lines VALUES(?,?,?,?,?,?,?,?,?)",id,line,entry.supply,entry.targetProduct,entry.quantity,entry.feeWeight,targetSupply,targetLot,mapJson(source).toString())
                stockMove(op,actor.store,entry.supply,"AVAILABLE",-entry.quantity,reason);stockMove(op,actor.store,entry.supply,"RESERVED",entry.quantity,reason)
            }
            json("transfer" to id,"status" to "REQUESTED","reference" to reference).also {log(op,at,id,"TRANSFER_REQUESTED",reason,json(),it)}
        }
    }
    @Synchronized fun respondStockTransfer(op: String,id: String,revision: Long,accept: Boolean,reason: String): JSONObject {
        nonblank(reason)
        return command("stock.transfer.receive",op,json("kind" to "TRANSFER_RESPONSE","id" to id,"revision" to revision,"accept" to accept,"reason" to reason)) {at ->
            val row=transferRow(id);checkRule(row["destination"]==actor.store && row["status"]=="REQUESTED" && row.getValue("revision")!!.toLong()==revision,"STOCK_TRANSFER_CHANGED")
            if(!accept)releaseTransferReservation(op,at,row,reason)
            val status=if(accept)"ACCEPTED" else "REJECTED";transferUpdate(id,status,at)
            json("transfer" to id,"status" to status).also {stockAudit(op,at,row.getValue("origin")!!,id,"TRANSFER_RESPONSE",reason,mapJson(row),it);log(op,at,id,"TRANSFER_RESPONSE",reason,mapJson(row),it)}
        }
    }
    private fun releaseTransferReservation(op: String,at: String,row: Map<String,String?>,reason: String) {
        val origin=row.getValue("origin")!!
        transferLines(row.getValue("id")!!).forEach {line ->val sid=line.getValue("source_supply")!!;val qty=line.getValue("quantity")!!.toLong();val source=JSONObject(line.getValue("source_snapshot")!!)
            stockMove(op,origin,sid,"RESERVED",-qty,reason)
            val expired=StockPolicy.expired(source.optString("expiry").takeUnless {it.isBlank() || it=="null"},LocalDate.now())
            stockMove(op,origin,sid,if(expired)"TO_DECIDE" else "AVAILABLE",qty,reason)
            if(expired)riskInsert(op,at,newId(),origin,sid,qty,"EXPIRED","RESERVED",row.getValue("id"),reason)
        }
    }
    @Synchronized fun cancelStockTransfer(op: String,id: String,revision: Long,reason: String): JSONObject {
        nonblank(reason)
        return command("stock.transfer.send",op,json("kind" to "TRANSFER_CANCEL","id" to id,"revision" to revision,"reason" to reason)) {at ->
            val row=transferRow(id);checkRule(row["origin"]==actor.store && row["status"] in setOf("REQUESTED","ACCEPTED") && row.getValue("revision")!!.toLong()==revision,"STOCK_TRANSFER_CHANGED")
            releaseTransferReservation(op,at,row,reason);transferUpdate(id,"CANCELLED",at)
            json("transfer" to id,"status" to "CANCELLED").also {log(op,at,id,"TRANSFER_CANCELLED",reason,mapJson(row),it)}
        }
    }
    @Synchronized fun dispatchStockTransfer(op: String,id: String,revision: Long,reason: String): JSONObject {
        nonblank(reason)
        return command("stock.transfer.send",op,json("kind" to "TRANSFER_DISPATCH","id" to id,"revision" to revision,"reason" to reason)) {at ->
            val row=transferRow(id);checkRule(row["origin"]==actor.store && row["status"]=="ACCEPTED" && row.getValue("revision")!!.toLong()==revision,"STOCK_TRANSFER_CHANGED")
            checkRule(transferAuthorizer!=null,"STOCK_SCOPE_AUTH_REQUIRED");val target=row.getValue("destination")!!;transferAuthorizer!!.invoke(target,"stock.transfer.receive")
            val lines=transferLines(id);val shares=CostEngine.allocate(row.getValue("fees")!!.toLong(),CostEngine.AllocationBasis.CUSTOM,lines.map {CostEngine.AllocationTarget(it.getValue("id"),"declared-weight",CostEngine.Exact(it.getValue("fee_weight")!!.toLong(),1))})
            lines.forEach {line ->val sid=line.getValue("source_supply")!!;val source=supply(sid);val qty=line.getValue("quantity")!!.toLong();val targetSupply=line.getValue("target_supply")!!;val targetLot=line.getValue("target_lot")!!
                checkRule(!StockPolicy.expired(source["expiry"],LocalDate.now()),"EXPIRED_NOT_SELLABLE")
                checkRule(one("SELECT i.product FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.product=? AND i.archived=0 AND f.archived=0 AND f.base_unit=?",target,line.getValue("target_product")!!,source.getValue("unit")!!)!=null,"STOCK_TARGET_PRODUCT_UNKNOWN")
                stockMove(op,actor.store,sid,"RESERVED",-qty,reason);stockMove(op,actor.store,sid,"IN_TRANSIT",qty,reason)
                write("INSERT INTO lots VALUES(?,?)",targetLot,target);assignReference("LOT",targetLot,target,at)
                write("INSERT INTO supplies VALUES(?,?,?,?,?,?,?,?,?)",targetSupply,targetLot,line.getValue("target_product"),source.getValue("supplier"),source.getValue("supplier_invoice"),qtyText(qty),source.getValue("unit"),qty,source["expiry"])
                one("SELECT identity_supply FROM sector_unit_current WHERE supply=?",sid)?.let {identity->write("INSERT INTO sector_unit_links VALUES(?,?,?)",targetSupply,identity.getValue("identity_supply"),target)}
                one("SELECT * FROM sector_food WHERE supply=?",sid)?.let {food->write("INSERT INTO sector_food VALUES(?,?,?,?,?,?)",targetSupply,target,food.getValue("batch"),food.getValue("mode"),food["next_check"],food.getValue("data"))}
                rows("SELECT * FROM sector_photos WHERE store=? AND supply=?",actor.store,sid).forEach {photo->write("INSERT INTO sector_photos VALUES(?,?,?,?,?,?,?,?,?)",newId(),target,line.getValue("target_product"),targetSupply,photo.getValue("caption"),photo.getValue("sha256"),photo.getValue("image_base64"),at,op)}


                val originCost=stockCost(actor.store,sid,qty);val fee=shares.shares.getValue(line.getValue("id")!!)
                val unit=if(originCost.getBoolean("known")) {val original=originCost.getJSONObject("unit");exact(original.getString("n"),original.getString("d")).add(CostEngine.Exact(fee,1).multiply(CostEngine.Exact(1000,qty)))} else null
                val inputs=json("transfer" to id,"line" to line.getValue("id"),"originStore" to actor.store,"sourceSupply" to sid,"parentLot" to source.getValue("lot"),"supplier" to source.getValue("supplier"),"invoice" to source.getValue("supplier_invoice"),"originCost" to originCost,"fee" to fee,"quantityMilli" to qty)
                write("INSERT INTO stock_transfer_costs VALUES(?,?,?,?,?,?)",line.getValue("id"),originCost.toString(),fee,unit?.numerator?.toString(),unit?.denominator?.toString(),inputs.toString())
                if(unit!=null) {
                    val originalValue=originCost.getJSONObject("value");val purchase=exact(originalValue.getString("n"),originalValue.getString("d")).roundTo(1,java.math.RoundingMode.HALF_UP)
                    write("INSERT INTO cost_landed_versions VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",target,newId(),targetSupply,purchase,fee,qty,"ORDERED",unit.numerator.toString(),unit.denominator.toString(),inputs.put("displayPurchaseRounded",true).toString(),actor.id,at,reason)
                }
                stockAudit(op,at,target,targetSupply,"TRANSFER_SUBLOT_CREATED",reason,json(),inputs)
            }
            transferUpdate(id,"DISPATCHED",at)
            json("transfer" to id,"status" to "DISPATCHED").also {log(op,at,id,"TRANSFER_DISPATCHED",reason,mapJson(row),it)}
        }
    }
    @Synchronized fun receiveStockTransfer(op: String,id: String,revision: Long,lineId: String,accepted: Long,pending: Long,quarantine: Long,reason: String): JSONObject {
        listOf(accepted,pending,quarantine).forEach {StockPolicy.quantity(it,false)};val qty=StockPolicy.quantity(Math.addExact(Math.addExact(accepted,pending),quarantine),true);nonblank(reason)
        return command("stock.transfer.receive",op,json("kind" to "TRANSFER_RECEIPT","id" to id,"revision" to revision,"line" to lineId,"accepted" to accepted,"pending" to pending,"quarantine" to quarantine,"reason" to reason)) {at ->
            val row=transferRow(id);checkRule(row["destination"]==actor.store && row["status"] in setOf("DISPATCHED","PARTIAL") && row.getValue("revision")!!.toLong()==revision,"STOCK_TRANSFER_CHANGED")
            val line=transferLines(id).singleOrNull {it["id"]==lineId} ?: error("STOCK_TRANSFER_LINE_UNKNOWN");checkRule(qty<=transferRemaining(line),"STOCK_TRANSFER_OVER_RECEIPT")
            val target=line.getValue("target_supply")!!;val item=supply(target);if(accepted>0)checkRule(!StockPolicy.expired(item["expiry"],LocalDate.now()),"EXPIRED_NOT_SELLABLE")
            write("INSERT INTO stock_transfer_receipts VALUES(?,?,?,?,?,?,?,?,?)",newId(),lineId,accepted,pending,quarantine,actor.id,at,reason,op)
            stockMove(op,row.getValue("origin")!!,line.getValue("source_supply")!!,"IN_TRANSIT",-qty,reason)
            val receiptId=newId();write("INSERT INTO receipts VALUES(?,?,?,?,?,?,?)",receiptId,op,target,qty,accepted,0,pending+quarantine);assignReference("REC",receiptId,actor.store,at)
            if(accepted>0)stockMove(op,actor.store,target,"AVAILABLE",accepted,reason)
            if(quarantine>0)stockMove(op,actor.store,target,"QUARANTINE",quarantine,reason)
            if(pending>0) {stockMove(op,actor.store,target,"TO_DECIDE",pending,reason);riskInsert(op,at,newId(),actor.store,target,pending,"TRANSFER_CONTROL","IN_TRANSIT",id,reason)}
            val status=if(transferLines(id).all {transferRemaining(it)==0L})"RECEIVED" else "PARTIAL";transferUpdate(id,status,at)
            json("transfer" to id,"status" to status,"received" to qty).also {log(op,at,id,"TRANSFER_RECEIVED",reason,mapJson(row),it);stockAudit(op,at,row.getValue("origin")!!,id,"TRANSFER_RECEIVED_AT_DESTINATION",reason,json(),it)}
        }
    }
    @Synchronized fun reportTransitIncident(op: String,id: String,revision: Long,lineId: String,qty: Long,reason: String): JSONObject {
        StockPolicy.quantity(qty,true);nonblank(reason)
        return command("stock.transfer.send",op,json("kind" to "TRANSIT_INCIDENT","id" to id,"revision" to revision,"line" to lineId,"qty" to qty,"reason" to reason)) {at ->
            auth("stock.hold");val row=transferRow(id);checkRule(row["origin"]==actor.store && row["status"] in setOf("DISPATCHED","PARTIAL") && row.getValue("revision")!!.toLong()==revision,"STOCK_TRANSFER_CHANGED")
            val line=transferLines(id).singleOrNull {it["id"]==lineId} ?: error("STOCK_TRANSFER_LINE_UNKNOWN");checkRule(qty<=transferRemaining(line),"STOCK_TRANSFER_OVER_RECEIPT")
            val sid=line.getValue("source_supply")!!;val risk=newId();stockMove(op,actor.store,sid,"IN_TRANSIT",-qty,reason);stockMove(op,actor.store,sid,"TO_DECIDE",qty,reason);riskInsert(op,at,risk,actor.store,sid,qty,"TRANSIT_INCIDENT","IN_TRANSIT",id,reason)
            write("INSERT INTO stock_transfer_incidents VALUES(?,?,?,?,?)",newId(),lineId,qty,risk,op)
            val status=if(transferLines(id).all {transferRemaining(it)==0L})"RECEIVED" else "PARTIAL";transferUpdate(id,status,at)
            json("risk" to risk,"lossConfirmed" to false,"transfer" to id,"status" to status).also {log(op,at,id,"TRANSFER_INCIDENT_RECORDED",reason,json(),it)}
        }
    }
    private fun stocktakeRow(id: String)=one("SELECT * FROM stocktake_sessions WHERE id=? AND store=?",id,actor.store) ?: error("STOCKTAKE_UNKNOWN")
    @Synchronized fun startStocktake(op: String,id: String,title: String,scope: String,filter: String,selected: List<String>): JSONObject {
        nonblank(title);val frozen=selected.toList()
        return command("stock.count",op,json("kind" to "STOCKTAKE_START","id" to id,"title" to title,"scope" to scope,"filter" to filter,"selected" to JSONArray(frozen))) {at ->
            val candidates=rows("SELECT s.id,f.category,f.brand,COALESCE(z.zone,'') zone FROM supplies s JOIN lots l ON l.id=s.lot LEFT JOIN catalog_items i ON i.store=l.store AND i.product=s.product LEFT JOIN catalog_families f ON f.store=i.store AND f.id=i.family LEFT JOIN stock_locations z ON z.store=l.store AND z.supply=s.id WHERE l.store=? ORDER BY s.id",actor.store)
            val ids=candidates.filter {when(scope) {"FULL"->true;"CATEGORY"->it["category"]==filter;"BRAND"->it["brand"]==filter;"ZONE"->it["zone"]==filter;"PARTIAL","TARGETED"->it["id"] in frozen;else->error("STOCK_SCOPE_INVALID")}}.map {it.getValue("id")!!}
            checkRule(ids.size in 1..1000 && (scope !in setOf("PARTIAL","TARGETED") || ids.toSet()==frozen.toSet()),"STOCK_SCOPE_INVALID")
            write("INSERT INTO stocktake_sessions VALUES(?,?,?,?,?,'DRAFT',0,?,?,?,?)",id,actor.store,title,scope,filter,actor.id,at,at,op)
            ids.forEach {sid ->listOf("AVAILABLE","QUARANTINE","TO_DECIDE").forEach {bucket ->write("INSERT INTO stocktake_lines VALUES(?,?,?,?,?,NULL,'')",id,sid,bucket,stock(sid,bucket),movementRevision(sid))}}
            json("stocktake" to id,"lines" to ids.size*3).also {log(op,at,id,"STOCKTAKE_STARTED",title,json(),it)}
        }
    }
    @Synchronized fun saveStocktakeLine(op: String,id: String,revision: Long,sid: String,bucket: String,counted: Long,reason: String,rebase: Boolean=false): JSONObject {
        StockPolicy.quantity(counted,false);nonblank(reason)
        return command("stock.count",op,json("kind" to "STOCKTAKE_COUNT","id" to id,"revision" to revision,"supply" to sid,"bucket" to bucket,"counted" to counted,"reason" to reason,"rebase" to rebase)) {at ->
            val session=stocktakeRow(id);checkRule(session["status"]=="DRAFT" && session.getValue("revision")!!.toLong()==revision,"STOCKTAKE_CHANGED")
            val line=one("SELECT * FROM stocktake_lines WHERE session=? AND supply=? AND bucket=?",id,sid,bucket) ?: error("STOCKTAKE_LINE_UNKNOWN")
            val expected=if(rebase)stock(sid,bucket) else line.getValue("expected")!!.toLong();val movement=if(rebase)movementRevision(sid) else line.getValue("movement_revision")!!.toLong()
            write("UPDATE stocktake_lines SET counted=?,reason=?,expected=?,movement_revision=? WHERE session=? AND supply=? AND bucket=?",counted,reason,expected,movement,id,sid,bucket)
            write("UPDATE stocktake_sessions SET revision=revision+1,updated=? WHERE id=?",at,id)
            json("stocktake" to id,"revision" to revision+1).also {log(op,at,id,if(rebase)"STOCKTAKE_RECOUNTED" else "STOCKTAKE_LINE_SAVED",reason,mapJson(line),json("supply" to sid,"bucket" to bucket,"counted" to counted,"expected" to expected))}
        }
    }
    @Synchronized fun finishStocktake(op: String,id: String,revision: Long,cancel: Boolean,reason: String): JSONObject {
        nonblank(reason)
        return command("stock.count",op,json("kind" to "STOCKTAKE_FINISH","id" to id,"revision" to revision,"cancel" to cancel,"reason" to reason)) {at ->
            val session=stocktakeRow(id);checkRule(session["status"]=="DRAFT" && session.getValue("revision")!!.toLong()==revision,"STOCKTAKE_CHANGED")
            val lines=rows("SELECT * FROM stocktake_lines WHERE session=? ORDER BY supply,bucket",id)
            if(!cancel) {
                lines.forEach {line ->val sid=line.getValue("supply")!!;val bucket=line.getValue("bucket")!!
                    checkRule(line["counted"]!=null,"STOCKTAKE_INCOMPLETE")
                    checkRule(movementRevision(sid)==line.getValue("movement_revision")!!.toLong() && stock(sid,bucket)==line.getValue("expected")!!.toLong(),"STOCKTAKE_RECOUNT_REQUIRED")
                    val delta=line.getValue("counted")!!.toLong()-line.getValue("expected")!!.toLong()
                    if(delta!=0L)auth("stock.risk.decide")
                    if(bucket=="TO_DECIDE")checkRule(delta==0L,"STOCKTAKE_PENDING_DECISION_REQUIRED")
                    if(delta>0 && bucket=="AVAILABLE")checkRule(!StockPolicy.expired(supply(sid)["expiry"],LocalDate.now()),"EXPIRED_NOT_SELLABLE")
                }
                lines.forEach {line ->val delta=line.getValue("counted")!!.toLong()-line.getValue("expected")!!.toLong()
                    if(delta!=0L) {
                        val sid=line.getValue("supply")!!;val bucket=line.getValue("bucket")!!;val why=line.getValue("reason")!!
                        stockMove(op,actor.store,sid,bucket,delta,why)
                        if(delta<0) {stockMove(op,actor.store,sid,"TO_DECIDE",-delta,why);riskInsert(op,at,newId(),actor.store,sid,-delta,"SUSPECTED_LOSS",bucket,id,why)}
                        log(op,at,line.getValue("supply")!!,"STOCKTAKE_ADJUSTED",line.getValue("reason")!!,json("expected" to line.getValue("expected"),"bucket" to line.getValue("bucket")),json("counted" to line.getValue("counted"),"difference" to delta,"stocktake" to id))}
                }
            }
            val status=if(cancel)"CANCELLED" else "VALIDATED";write("UPDATE stocktake_sessions SET status=?,revision=revision+1,updated=? WHERE id=?",status,at,id)
            json("stocktake" to id,"status" to status).also {log(op,at,id,"STOCKTAKE_CLOSED",reason,mapJson(session),it)}
        }
    }
    @Synchronized fun stocktakeView(id: String): JSONObject {
        auth("stock.count");val session=stocktakeRow(id)
        val lines=rows("SELECT l.*,p.name,p.unit FROM stocktake_lines l JOIN supplies s ON s.id=l.supply JOIN products p ON p.id=s.product WHERE l.session=? ORDER BY p.name,l.supply,l.bucket",id).map {line ->
            mapJson(line).put("current",stock(line.getValue("supply")!!,line.getValue("bucket")!!)).put("conflict",movementRevision(line.getValue("supply")!!)!=line.getValue("movement_revision")!!.toLong())
        }
        return mapJson(session).put("lines",JSONArray(lines))
    }
    private fun stockRiskSummary(risks: List<JSONObject>,decisions: List<JSONObject>): JSONObject {
        var riskValue=CostEngine.Exact(0,1);var lossValue=CostEngine.Exact(0,1);var riskUnknown=0;var lossUnknown=0
        risks.filter {it.getLong("remaining")>0}.forEach {row->
            val cost=stockCost(actor.store,row.getString("supply"),row.getLong("remaining"))
            if(cost.getBoolean("known")){val value=cost.getJSONObject("value");riskValue=riskValue.add(exact(value.getString("n"),value.getString("d")))} else riskUnknown++
        }
        decisions.filter {it.getString("outcome")=="LOSS"}.forEach {row->
            val cost=JSONObject(row.getString("cost_json"))
            if(cost.getBoolean("known")){val value=cost.getJSONObject("value");lossValue=lossValue.add(exact(value.getString("n"),value.getString("d")))} else lossUnknown++
        }
        return json("riskValueKnown" to exactJson(riskValue),"riskUnknownCount" to riskUnknown,"confirmedLossValueKnown" to exactJson(lossValue),"lossUnknownCount" to lossUnknown,"riskIsNotConfirmedLoss" to true)
    }
    @Synchronized fun stockOperationsView(): JSONObject {
        auth("stock.read")
        val items=rows("SELECT s.*,p.name,p.unit,COALESCE(z.zone,'') zone,COALESCE(z.bin,'') bin FROM supplies s JOIN lots l ON l.id=s.lot JOIN products p ON p.id=s.product LEFT JOIN stock_locations z ON z.store=l.store AND z.supply=s.id WHERE l.store=? ORDER BY p.name,s.id",actor.store).map {item ->
            val sid=item.getValue("id")!!;val result=mapJson(item);val buckets=json()
            listOf("AVAILABLE","RESERVED","QUARANTINE","IN_TRANSIT","TO_DECIDE").forEach {b->buckets.put(b,stock(sid,b))}
            result.put("buckets",buckets).put("expired",StockPolicy.expired(item["expiry"],LocalDate.now()))
            if(allowed("cost.read"))result.put("cost",stockCost(actor.store,sid,1_000))
            result
        }
        val risks=rows("SELECT r.*,r.quantity-COALESCE((SELECT SUM(d.quantity) FROM stock_risk_decisions d WHERE d.risk=r.id),0) remaining,p.name,p.unit FROM stock_risks r JOIN supplies s ON s.id=r.supply JOIN products p ON p.id=s.product WHERE r.store=? ORDER BY r.rowid DESC",actor.store).map {row->mapJson(row).also {if(!allowed("cost.read"))it.remove("cost_json")}}
        val decisions=rows("SELECT d.*,r.store,r.supply,p.name,p.unit,COALESCE(ref.reference,'') reference FROM stock_risk_decisions d JOIN stock_risks r ON r.id=d.risk JOIN supplies s ON s.id=r.supply JOIN products p ON p.id=s.product LEFT JOIN object_references ref ON ref.store=r.store AND ref.kind='RTF' AND ref.object_id=d.id WHERE r.store=? ORDER BY d.rowid DESC",actor.store).map {row->mapJson(row).also {if(!allowed("cost.read"))it.remove("cost_json")}}
        val transfers=if(allowed("stock.transfer.send") || allowed("stock.transfer.receive"))rows("SELECT t.*,COALESCE(ref.reference,'') reference FROM stock_transfers t LEFT JOIN object_references ref ON ref.store=t.origin AND ref.kind='TRF' AND ref.object_id=t.id WHERE t.origin=? OR t.destination=? ORDER BY t.rowid DESC",actor.store,actor.store).map {row->
            mapJson(row).put("lines",JSONArray(transferLines(row.getValue("id")!!).map {line->
                mapJson(line).put("remaining",transferRemaining(line)).also {result->
                    if(allowed("cost.read"))one("SELECT * FROM stock_transfer_costs WHERE line=?",line.getValue("id")!!)?.let {result.put("cost",mapJson(it))}
                }
            }))
        } else emptyList()
        val stocktakes=if(allowed("stock.count"))rows("SELECT * FROM stocktake_sessions WHERE store=? ORDER BY rowid DESC",actor.store).map(::mapJson) else emptyList()
        return json("summary" to if(allowed("cost.read"))stockRiskSummary(risks,decisions) else JSONObject.NULL,"products" to JSONArray(rows("SELECT i.product,f.name,f.base_unit,i.attributes FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.archived=0 AND f.archived=0 ORDER BY f.name",actor.store).map(::mapJson)),"categories" to JSONArray(rows("SELECT id,name FROM catalog_categories WHERE store=? AND archived=0 ORDER BY name",actor.store).map(::mapJson)),"brands" to JSONArray(rows("SELECT DISTINCT brand FROM catalog_families WHERE store=? AND brand IS NOT NULL ORDER BY brand",actor.store).map(::mapJson)),"items" to JSONArray(items),"risks" to JSONArray(risks),"decisions" to JSONArray(decisions),"transfers" to JSONArray(transfers),"stocktakes" to JSONArray(stocktakes),"attachments" to JSONArray(rows("SELECT id,entity,entity_id,sub_id,path,caption,sha256,at,actor FROM attachments WHERE store=? ORDER BY rowid",actor.store).map(::mapJson)),"canInitialize" to (allowed("stock.initialize") && scalar("SELECT COUNT(*) FROM movements WHERE store=?",actor.store)==0L && one("SELECT store FROM stock_initializations WHERE store=?",actor.store)==null))
    }

    private fun costPeriod(from: String,to: String): Pair<LocalDate,LocalDate> {
        val a=LocalDate.parse(from);val b=LocalDate.parse(to)
        checkRule(a.toString()==from && b.toString()==to && a.year>=1900 && b.year<=9998 && !b.isBefore(a),"COST_PERIOD_INVALID")
        return a to b
    }
    private fun exact(n: String,d: String)=CostEngine.Exact(java.math.BigInteger(n),java.math.BigInteger(d))
    private fun exactJson(value: CostEngine.Exact)=json("n" to value.numerator.toString(),"d" to value.denominator.toString(),"display" to value.decimal(4))
    private fun costSource(id: String)=one("SELECT * FROM cost_sources WHERE store=? AND id=?",actor.store,id) ?: error("COST_SOURCE_UNKNOWN")
    private fun activeCostSource(id: String)=costSource(id).also {checkRule(one("SELECT source FROM cost_source_voids WHERE store=? AND source=?",actor.store,id)==null,"COST_SOURCE_VOIDED")}
    private fun sourceInsert(store: String,id: String,key: String,kind: String,label: String,amount: Long,from: String,to: String,document: String?,at: String,reason: String,nature: String="ACTUAL") {
        checkRule(nature in setOf("ACTUAL","BUDGET") && (kind!="DIRECT" || nature=="ACTUAL"),"COST_NATURE_INVALID")
        write("INSERT INTO cost_sources(store,id,source_key,classification,label,amount,period_from,period_to,document_ref,actor,at,reason,nature) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",store,id,key.trim().uppercase(java.util.Locale.ROOT),kind,label,amount,from,to,document,actor.id,at,reason,nature)
    }
    @Synchronized fun addCostSource(op: String,id: String,key: String,kind: String,label: String,amount: Long,from: String,to: String,document: String?,reason: String,nature: String="ACTUAL"): JSONObject {
        listOf(id,key,label,reason).forEach(::nonblank);CostEngine.money(amount);costPeriod(from,to)
        checkRule(kind in setOf("DIRECT","OPERATING"),"COST_CLASSIFICATION_INVALID")
        // Modification n° 4 — salaires : la ligne « Salaires & charges de
        // personnel » est calculée depuis les fiches employés, jamais saisie
        // à la main (une saisie manuelle serait comptée en plus de la ligne
        // automatique). Les anciennes lignes manuelles restent en base
        // comme historique mais sont exclues du calcul de K (operatingSources).
        checkRule(!(kind=="OPERATING" && label.trim()==CatalogPresets.salaryOperatingLabel),"COST_SALARY_AUTOMATIC")
        return command("cost.write",op,json("kind" to "COST_SOURCE","id" to id,"key" to key,"type" to kind,"label" to label,"amount" to amount,"from" to from,"to" to to,"document" to document,"reason" to reason,"nature" to nature)) {at ->
            sourceInsert(actor.store,id,key,kind,label,amount,from,to,document,at,reason,nature)
            json("source" to id).also {log(op,at,id,"COST_SOURCE_CREATED",reason,json(),mapJson(costSource(id)))}
        }
    }
    @Synchronized fun allocateCompanyCost(op: String,id: String,key: String,label: String,amount: Long,from: String,to: String,weights: Map<String,Long>,document: String?,reason: String,nature: String="ACTUAL"): JSONObject {
        listOf(id,key,label,reason).forEach(::nonblank);costPeriod(from,to);CostEngine.money(amount)
        // Modification n° 4 — salaires : pas de ligne salaires manuelle
        // non plus via une charge commune (même double comptage).
        checkRule(label.trim()!=CatalogPresets.salaryOperatingLabel,"COST_SALARY_AUTOMATIC")
        val frozen=weights.toSortedMap();val allocation=CostEngine.allocate(amount,CostEngine.AllocationBasis.CUSTOM,frozen.map {(store,weight)->CostEngine.AllocationTarget(store,"company-weight",CostEngine.Exact(weight,1))})
        return command("cost.company.write",op,json("kind" to "COMPANY_COST","id" to id,"key" to key,"label" to label,"amount" to amount,"from" to from,"to" to to,"weights" to JSONObject(frozen),"document" to document,"reason" to reason,"nature" to nature)) {at ->
            checkRule(scopeAuthorizer!=null,"COST_SCOPE_AUTH_REQUIRED")
            frozen.keys.forEach {scopeAuthorizer!!.invoke(it,"cost.company.write")}
            sourceInsert(actor.store,id,key,"OPERATING",label,amount,from,to,document,at,reason,nature)
            allocation.shares.forEach {(target,share)->
                write("INSERT INTO cost_company_shares VALUES(?,?,?,?,?,?)",actor.store,id,target,share,frozen.getValue(target).toString(),"1")
                val mirror="company:${actor.store}:$id:$target"
                sourceInsert(target,mirror,"company:${actor.store}:$key","OPERATING",label,share,from,to,document,at,reason,nature)
                write("INSERT INTO audit VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",newId(),op,actor.id,actor.role,actor.device,target,at,mirror,"COMPANY_COST_ALLOCATED",reason,json().toString(),json("originStore" to actor.store,"source" to id,"amount" to share,"weight" to frozen.getValue(target)).toString())
            }
            json("source" to id,"shares" to JSONObject(allocation.shares))
        }
    }
    @Synchronized fun voidCostSource(op: String,id: String,reason: String): JSONObject {
        nonblank(reason)
        return command("cost.write",op,json("kind" to "COST_VOID","id" to id,"reason" to reason)) {at ->
            val source=activeCostSource(id)
            // Modification n° 4 — salaires : la ligne automatique ne
            // s'annule pas — un salaire erroné se corrige dans la fiche de
            // l'employé, la ligne est recalculée à la lecture suivante.
            checkRule(!id.startsWith("salary:"),"COST_SALARY_AUTOMATIC")
            checkRule(one("SELECT id FROM operating_expenses WHERE store=? AND source=?",actor.store,id)==null,"EXPENSE_USE_DEDICATED_VOID")
            checkRule(!id.startsWith("company:"),"COST_VOID_AT_ORIGIN_REQUIRED")
            val shares=rows("SELECT target_store FROM cost_company_shares WHERE origin_store=? AND source=?",actor.store,id)
            if(shares.isNotEmpty()) {
                auth("cost.company.write");checkRule(scopeAuthorizer!=null,"COST_SCOPE_AUTH_REQUIRED")
                shares.forEach {share ->val target=share.getValue("target_store")!!;scopeAuthorizer!!.invoke(target,"cost.company.write");write("INSERT INTO cost_source_voids VALUES(?,?,?,?,?)",target,"company:${actor.store}:$id:$target",actor.id,at,reason)}
            }
            write("INSERT INTO cost_source_voids VALUES(?,?,?,?,?)",actor.store,id,actor.id,at,reason)
            json("source" to id).also {log(op,at,id,"COST_SOURCE_VOIDED",reason,mapJson(source),json("voided" to true))}
        }
    }
    @Synchronized fun allocateDirectCost(op: String,id: String,source: String,basis: String,dimension: String,weights: Map<String,String>,reason: String): JSONObject {
        nonblank(reason);val type=CostEngine.AllocationBasis.valueOf(basis);val frozen=weights.toSortedMap()
        return command("cost.write",op,json("kind" to "DIRECT_ALLOCATION","id" to id,"source" to source,"basis" to basis,"dimension" to dimension,"weights" to JSONObject(frozen),"reason" to reason)) {at ->
            val charge=activeCostSource(source);checkRule(charge["classification"]=="DIRECT","COST_DIRECT_SOURCE_REQUIRED")
            checkRule(scalar("SELECT COUNT(*) FROM cost_period_closures WHERE store=? AND period_from<=? AND period_to>=?",actor.store,charge.getValue("period_to")!!,charge.getValue("period_from")!!)==0L,"COST_PERIOD_CLOSED")
            val targets=frozen.map {(supplyId,entered)->
                val s=supply(supplyId)
                val weight=when(type) {
                    CostEngine.AllocationBasis.PURCHASE_VALUE -> {
                        val purchase=one("SELECT purchase_amount FROM purchase_supply_details WHERE supply=? AND store=?",supplyId,actor.store)?.get("purchase_amount") ?: error("COST_PURCHASE_UNKNOWN")
                        CostEngine.Exact(purchase.toLong(),1)
                    }
                    CostEngine.AllocationBasis.QUANTITY -> CostEngine.Exact(s.getValue("ordered")!!.toLong(),1)
                    CostEngine.AllocationBasis.DIRECT -> CostEngine.Exact.ONE
                    else -> {val parts=entered.split('/');checkRule(parts.size in 1..2,"COST_WEIGHT_INVALID");exact(parts[0],parts.getOrElse(1){"1"})}
                }
                val dim=when(type) {CostEngine.AllocationBasis.PURCHASE_VALUE->"XAF";CostEngine.AllocationBasis.QUANTITY->s.getValue("unit")!!;else->nonblank(dimension)}
                CostEngine.AllocationTarget(supplyId,dim,weight)
            }
            val allocation=CostEngine.allocate(charge.getValue("amount")!!.toLong(),type,targets)
            write("INSERT INTO cost_direct_runs VALUES(?,?,?,?,?,?,?,0,?,?,?)",actor.store,id,source,basis,dimension,JSONObject(frozen).toString(),"LARGEST_REMAINDER_STABLE_ID",actor.id,at,reason)
            allocation.shares.forEach {(target,share)->val value=allocation.exactShares.getValue(target);write("INSERT INTO cost_direct_shares VALUES(?,?,?,?,?,?)",actor.store,id,target,share,value.numerator.toString(),value.denominator.toString())}
            write("UPDATE cost_direct_runs SET sealed=1 WHERE store=? AND id=?",actor.store,id)
            json("allocation" to id,"shares" to JSONObject(allocation.shares)).also {log(op,at,id,"DIRECT_COST_ALLOCATED",reason,json(),it)}
        }
    }
    private fun landedRow(id: String)=one("SELECT * FROM cost_landed_versions WHERE store=? AND id=?",actor.store,id) ?: error("COST_LANDED_UNKNOWN")
    @Synchronized fun publishLandedCost(op: String,id: String,supplyId: String,purchaseOverride: Long?,quantityBasis: String,manualQuantity: Long?,reason: String): JSONObject {
        nonblank(reason);purchaseOverride?.let {bounded(it)}
        return command("cost.publish",op,json("kind" to "LANDED_COST","id" to id,"supply" to supplyId,"purchase" to purchaseOverride,"quantityBasis" to quantityBasis,"manual" to manualQuantity,"reason" to reason)) {at ->
            val s=supply(supplyId)
            val purchase=purchaseOverride ?: one("SELECT purchase_amount FROM purchase_supply_details WHERE supply=? AND store=?",supplyId,actor.store)?.get("purchase_amount")?.toLong()
            val shares=rows("SELECT sh.*,r.source FROM cost_direct_shares sh JOIN cost_direct_runs r ON r.store=sh.store AND r.id=sh.run WHERE sh.store=? AND sh.supply=? AND r.sealed=1 AND NOT EXISTS(SELECT 1 FROM cost_source_voids v WHERE v.store=r.store AND v.source=r.source)",actor.store,supplyId)
            val fees=shares.fold(0L) {sum,share->Math.addExact(sum,share.getValue("amount")!!.toLong())}
            val qty=when(quantityBasis) {"ORDERED"->s.getValue("ordered")!!.toLong();"ACCEPTED"->scalar("SELECT COALESCE(SUM(accepted),0) FROM receipts WHERE supply=?",supplyId)+rows("SELECT after_state FROM audit WHERE store=? AND object_id=? AND event='PENDING_RESOLVED'",actor.store,supplyId).sumOf {JSONObject(it.getValue("after_state")!!).getLong("accepted")};"MANUAL"->manualQuantity ?: error("COST_QUANTITY_INVALID");else->error("COST_QUANTITY_BASIS_INVALID")}
            val result=CostEngine.landed(purchase,fees,qty)
            val inputs=json("supply" to mapJson(s),"allocations" to JSONArray(shares.map(::mapJson)),"purchaseOverride" to purchaseOverride,"quantityBasis" to quantityBasis)
            write("INSERT INTO cost_landed_versions VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",actor.store,id,supplyId,result.purchaseAmount,result.directFees,qty,quantityBasis,result.unitCost.numerator.toString(),result.unitCost.denominator.toString(),inputs.toString(),actor.id,at,reason)
            json("landed" to id,"total" to result.totalAmount,"unit" to exactJson(result.unitCost)).also {log(op,at,id,"LANDED_COST_PUBLISHED",reason,json(),it)}
        }
    }
    private fun referenceRow(id: String)=one("SELECT * FROM cost_reference_versions WHERE store=? AND id=? AND sealed=1",actor.store,id) ?: error("COST_REFERENCE_UNPUBLISHED")
    private fun referenceModel(row: Map<String,String?>): CostEngine.Reference {
        val horizon=CostEngine.Horizon(actor.store,LocalDate.parse(row.getValue("period_from")),LocalDate.parse(row.getValue("period_to")))
        return CostEngine.Reference(row.getValue("id"),row.getValue("method"),horizon,horizon,row.getValue("operating_total")!!.toLong(),row.getValue("landed_base")!!.toLong(),LocalDate.parse(row.getValue("effective")))
    }
    // ---- Modification n° 4 — salaires : ligne automatique ----
    // La ligne « Salaires & charges de personnel » n'est plus saisie à la
    // main : elle vaut (total mensuel des employés actifs) × (mois civils
    // couverts par l'horizon, mois entamé = mois plein). Elle entre dans le
    // coefficient K par operatingSources, seul entonnoir des trois lectures
    // qui le calculent (previewCostReference, publishCostReference,
    // costObserved) : toute charge retenue pour K passe par là.
    // La ligne est représentée par une source comme les autres (id et clé
    // stables « salary:<début>:<fin>:<nature> ») mais ses champs sont
    // DÉTERMINISTES : la simulation et la publication doivent produire la
    // même ligne à l'octet près, sinon la comparaison d'aperçu
    // (COST_PREVIEW_CHANGED) refuserait chaque publication dès qu'un
    // salaire est renseigné. D'où : horodatage fixe (début d'horizon) et
    // motif fixe, repris tels quels à la matérialisation.
    private fun salarySourceId(from: String,to: String,nature: String)="salary:$from:$to:$nature"
    private fun salarySourceReason()="Salaires calculés depuis les fiches employés"
    private fun salaryMonths(from: LocalDate,to: LocalDate): Long =
        ChronoUnit.MONTHS.between(from.withDayOfMonth(1),to.withDayOfMonth(1))+1
    private fun salaryMonthlyTotal(): Long {
        val total=salaryMonthlyTotalProvider?.invoke() ?: 0L
        checkRule(total>=0,"COST_SALARY_INVALID")
        return total
    }
    /** Volet « Employés Bento & Salaires » : détail des salaires par
     * salarié pour la boîte ⓘ (vide quand le fournisseur n'est pas
     * branché) — le total de la boîte égale salaryMonthlyTotal. */
    private fun salaryBreakdown(): JSONArray = salaryBreakdownProvider?.invoke() ?: JSONArray()
    /** Ligne de salaire manuelle qui entre réellement dans K : charge
     * d'exploitation active, non annulée, dont le libellé mentionne un
     * salaire (« salair », insensible à la casse), hors libellé canonique
     * de la ligne automatique et hors dépenses d'anciennes règles
     * « Salaires » (exclues du K comme la ligne historique). */
    private fun hasManualSalaryLine(): Boolean {
        val label=CatalogPresets.salaryOperatingLabel
        return scalar("SELECT COUNT(*) FROM cost_sources s WHERE s.store=? AND s.classification='OPERATING' AND s.nature IN ('ACTUAL','BUDGET') AND LOWER(s.label) LIKE '%salair%' AND s.label<>? AND s.source_key NOT LIKE 'SALARY:%' AND NOT EXISTS(SELECT 1 FROM cost_source_voids v WHERE v.store=s.store AND v.source=s.id) AND NOT EXISTS(SELECT 1 FROM operating_expenses e JOIN operating_rules r ON r.store=e.store AND r.id=e.rule WHERE e.store=s.store AND s.id='expense:'||e.id AND (r.category=? OR r.category=?))",
            actor.store,label,CatalogPresets.salaryRuleCategory,label)>0L
    }
    /** Volet « Employés Bento & Salaires » : un salaire est défini
     * quelque part quand le total automatique des fiches est non nul OU
     * quand une ligne manuelle de salaire entre dans K. Sinon les coûts
     * de revient ignorent les charges de personnel — l'alerte (non
     * bloquante) affichée sur les charges le dit. */
    private fun hasAnySalary(): Boolean = salaryMonthlyTotal()>0L || hasManualSalaryLine()
    /** Ligne salaires de l'horizon, au format d'une ligne de cost_sources
     * (mêmes clés, montants en chaînes comme les lignes lues en base) ;
     * null quand aucun salaire n'est renseigné (total mensuel 0). */
    private fun salarySourceRow(from: String,to: String,nature: String): Map<String,String?>? {
        val monthly=salaryMonthlyTotal()
        if(monthly==0L)return null
        val (a,b)=costPeriod(from,to)
        val amount=try {Math.multiplyExact(monthly,salaryMonths(a,b))} catch(e: ArithmeticException) {throw IllegalArgumentException("INVALID_INTEGER")}
        bounded(amount)
        return mapOf("store" to actor.store,"id" to salarySourceId(from,to,nature),
            "source_key" to salarySourceId(from,to,nature).uppercase(java.util.Locale.ROOT),
            "classification" to "OPERATING","label" to CatalogPresets.salaryOperatingLabel,
            "amount" to amount.toString(),"period_from" to from,"period_to" to to,
            "document_ref" to null,"actor" to actor.id,"at" to "${from}T00:00:00Z",
            "reason" to salarySourceReason(),"nature" to nature)
    }
    /** Matérialise la ligne salaires d'un horizon en vraie source
     * (idempotente : une seule ligne par horizon et par nature), AVANT la
     * simulation interne de publishCostReference — la publication doit
     * pouvoir lier la source dans cost_reference_sources (clé étrangère)
     * et le contrôle de scellement doit retrouver son montant. La ligne
     * écrite est identique, champ pour champ, à la ligne synthétique lue
     * par la simulation : l'aperçu ne change pas entre les deux. */
    private fun ensureSalarySource(from: String,to: String,nature: String) {
        val row=salarySourceRow(from,to,nature) ?: return
        if(one("SELECT id FROM cost_sources WHERE store=? AND id=?",actor.store,row.getValue("id")!!)!=null)return
        sourceInsert(actor.store,row.getValue("id")!!,row.getValue("source_key")!!,"OPERATING",
            row.getValue("label")!!,row.getValue("amount")!!.toLong(),from,to,null,row.getValue("at")!!,row.getValue("reason")!!,nature)
    }
    private fun operatingSources(from: String,to: String,nature: String="ACTUAL"): List<Map<String,String?>> {
        // Les lignes salaires matérialisées ou saisies à la main avant cette
        // modification sont EXCLUES du calcul de K : seule la ligne
        // automatique (ré-ajoutée ci-dessous) compte — sinon un salaire
        // serait compté deux fois. Exclusion en deux volets : (a) toute
        // source au libellé canonique qui n'est pas la ligne automatique ;
        // (b) toute dépense réelle rattachée à une ancienne règle de
        // catégorie « Salaires » (son libellé libre ne porte pas forcément
        // le libellé canonique). Le contrôle de chevauchement partiel ignore
        // lui aussi les lignes salaires : la ligne automatique couvre
        // exactement l'horizon demandé, quel que soit l'horizon.
        val salaryExclusion="AND NOT (s.label='${CatalogPresets.salaryOperatingLabel}' AND s.source_key NOT LIKE 'SALARY:%') " +
            "AND NOT EXISTS(SELECT 1 FROM operating_expenses e JOIN operating_rules r ON r.store=e.store AND r.id=e.rule WHERE e.store=s.store AND s.id='expense:'||e.id AND (r.category='${CatalogPresets.salaryRuleCategory}' OR r.category='${CatalogPresets.salaryOperatingLabel}'))"
        checkRule(scalar("SELECT COUNT(*) FROM cost_sources s WHERE s.store=? AND s.classification='OPERATING' AND s.nature=? AND s.period_from<=? AND s.period_to>=? AND (s.period_from<? OR s.period_to>?) AND NOT EXISTS(SELECT 1 FROM cost_source_voids v WHERE v.store=s.store AND v.source=s.id) AND NOT EXISTS(SELECT 1 FROM cost_company_shares c WHERE c.origin_store=s.store AND c.source=s.id) $salaryExclusion",actor.store,nature,to,from,from,to)==0L,"COST_PERIOD_PARTIAL_SOURCE")
        val kept=rows("SELECT s.* FROM cost_sources s WHERE s.store=? AND s.classification='OPERATING' AND s.nature=? AND s.period_from>=? AND s.period_to<=? AND NOT EXISTS(SELECT 1 FROM cost_source_voids v WHERE v.store=s.store AND v.source=s.id) AND NOT EXISTS(SELECT 1 FROM cost_company_shares c WHERE c.origin_store=s.store AND c.source=s.id) $salaryExclusion ORDER BY s.id",actor.store,nature,from,to)
        val salary=salarySourceRow(from,to,nature)
        return if(salary==null)kept else kept+salary
    }
    @Synchronized fun previewCostReference(method: String,from: String,to: String,effective: String,base: Long): JSONObject {
        auth("cost.read");val period=costPeriod(from,to)
        val sources=operatingSources(from,to,if(method=="BUDGET_ANNUAL")"BUDGET" else "ACTUAL");val charges=sources.fold(0L) {sum,s->Math.addExact(sum,s.getValue("amount")!!.toLong())}
        checkRule(sources.isNotEmpty(),"COST_CHARGES_UNKNOWN")
        val horizon=CostEngine.Horizon(actor.store,period.first,period.second)
        val model=CostEngine.Reference("preview",method,horizon,horizon,charges,base,LocalDate.parse(effective))
        val impacts=rows("SELECT c.*,s.product,p.name FROM cost_landed_versions c JOIN supplies s ON s.id=c.supply JOIN products p ON p.id=s.product WHERE c.store=? AND c.rowid=(SELECT MAX(c2.rowid) FROM cost_landed_versions c2 WHERE c2.store=c.store AND c2.supply=c.supply) ORDER BY c.supply",actor.store).map {row ->
            val cd1=exact(row.getValue("unit_numerator")!!,row.getValue("unit_denominator")!!)
            json("product" to row.getValue("product"),"name" to row.getValue("name"),"landedVersion" to row.getValue("id"),"cd1" to exactJson(cd1),"cc2EstimatedCandidate" to exactJson(cd1.multiply(CostEngine.Exact.ONE.add(model.k))))
        }
        return json("simulation" to true,"charges" to charges,"baseDeclared" to base,"k" to exactJson(model.k),"shortHorizon" to model.shortHorizon,"sources" to JSONArray(sources.map(::mapJson)),"method" to method,"from" to from,"to" to to,"effective" to effective,"impacts" to JSONArray(impacts))
    }
    @Synchronized fun publishCostReference(op: String,id: String,method: String,from: String,to: String,effective: String,landedBase: Long,reason: String,expectedPreview: String?=null): JSONObject {
        val period=costPeriod(from,to);val date=LocalDate.parse(effective);nonblank(reason)
        return command("cost.publish",op,json("kind" to "COST_REFERENCE","id" to id,"method" to method,"from" to from,"to" to to,"effective" to effective,"base" to landedBase,"reason" to reason,"expectedPreview" to expectedPreview)) {at ->
            // Modification n° 4 — salaires : la ligne automatique de
            // l'horizon est matérialisée AVANT la simulation interne, sinon
            // l'aperçu comparé ne la verrait pas comme source liée.
            ensureSalarySource(from,to,if(method=="BUDGET_ANNUAL")"BUDGET" else "ACTUAL")
            if(expectedPreview!=null)checkRule(canonicalJson(previewCostReference(method,from,to,effective,landedBase))==expectedPreview,"COST_PREVIEW_CHANGED")
            val sources=operatingSources(from,to,if(method=="BUDGET_ANNUAL")"BUDGET" else "ACTUAL");val charges=sources.fold(0L) {sum,s->Math.addExact(sum,s.getValue("amount")!!.toLong())}
        checkRule(sources.isNotEmpty(),"COST_CHARGES_UNKNOWN")
            val horizon=CostEngine.Horizon(actor.store,period.first,period.second)
            val model=CostEngine.Reference(id,method,horizon,horizon,charges,landedBase,date)
            val inputs=json("sources" to JSONArray(sources.map(::mapJson)),"baseDeclared" to landedBase,"baseScope" to actor.store,"from" to from,"to" to to,"baseNature" to if(method=="BUDGET_ANNUAL")"BUDGET" else "DECLARED_RECONCILED_CD1")
            write("INSERT INTO cost_reference_versions VALUES(?,?,?,?,?,?,?,?,?,?,?,?,0,?,?,?)",actor.store,id,method,from,to,effective,charges,landedBase,model.k.numerator.toString(),model.k.denominator.toString(),inputs.toString(),if(model.shortHorizon)1 else 0,actor.id,at,reason)
            sources.forEach {write("INSERT INTO cost_reference_sources VALUES(?,?,?)",actor.store,id,it.getValue("id"))}
            write("UPDATE cost_reference_versions SET sealed=1 WHERE store=? AND id=?",actor.store,id)
            json("reference" to id,"k" to exactJson(model.k),"shortHorizon" to model.shortHorizon).also {log(op,at,id,"COST_REFERENCE_PUBLISHED",reason,json(),it)}
        }
    }
    @Synchronized fun costQuote(landedId: String,referenceId: String,on: String,marginKind: String,margin: String,step: Long,rounding: String,ownerPrice: Long): JSONObject {
        auth("cost.read");val landed=landedRow(landedId);val reference=referenceModel(referenceRow(referenceId));val parts=margin.split('/')
        checkRule(parts.size in 1..2,"COST_QUOTE_INVALID")
        val result=CostEngine.quote(actor.store,LocalDate.parse(on),exact(landed.getValue("unit_numerator")!!,landed.getValue("unit_denominator")!!),reference,CostEngine.MarginKind.valueOf(marginKind),exact(parts[0],parts.getOrElse(1){"1"}),step,java.math.RoundingMode.valueOf(rounding),ownerPrice)
        return json("landed" to landedId,"reference" to referenceId,"on" to on,"store" to actor.store,"cd1" to exactJson(result.cd1),"operatingEstimated" to exactJson(result.operatingShare),"cc2Estimated" to exactJson(result.cc2Estimated),"suggestedSource" to exactJson(result.suggestedSource),"suggestedRounded" to result.suggestedRounded,"ownerPrice" to ownerPrice,"grossMargin" to exactJson(result.commercialMargin),"estimatedContribution" to exactJson(result.estimatedContribution),"method" to reference.method,"periodFrom" to reference.horizon.from.toString(),"periodTo" to reference.horizon.to.toString(),"shortHorizon" to reference.shortHorizon)
    }
    @Synchronized fun decideCostPrice(op: String,id: String,landedId: String,referenceId: String,on: String,marginKind: String,margin: String,step: Long,rounding: String,ownerPrice: Long,reason: String): JSONObject {
        nonblank(reason)
        return command("cost.publish",op,json("kind" to "PRICE_DECISION","id" to id,"landed" to landedId,"reference" to referenceId,"on" to on,"marginKind" to marginKind,"margin" to margin,"step" to step,"rounding" to rounding,"price" to ownerPrice,"reason" to reason)) {at ->
            auth("catalog.write");checkRule(on==LocalDate.now().toString(),"COST_PRICE_EFFECTIVE_TODAY_REQUIRED");val calculation=costQuote(landedId,referenceId,on,marginKind,margin,step,rounding,ownerPrice)
            val source=supply(landedRow(landedId).getValue("supply")!!);val sku=source.getValue("product")!!;val item=catalogItem(sku,true)
            write("INSERT INTO cost_price_decisions VALUES(?,?,?,?,?,?,?,?,?,?)",actor.store,id,sku,referenceId,landedId,ownerPrice,calculation.toString(),actor.id,at,reason)
            write("UPDATE catalog_items SET price_override=? WHERE store=? AND product=?",ownerPrice,actor.store,sku);syncFamilyProducts(item.getValue("family")!!)
            json("decision" to id,"product" to sku,"price" to ownerPrice).also {log(op,at,sku,"COST_PRICE_DECIDED",reason,mapJson(item),calculation)}
        }
    }
    @Synchronized fun costObserved(referenceId: String,from: String,to: String,base: Long,threshold: String): JSONObject {
        auth("cost.read");val period=costPeriod(from,to);val reference=referenceModel(referenceRow(referenceId))
        val sources=operatingSources(from,to);val charges=sources.fold(0L) {sum,s->Math.addExact(sum,s.getValue("amount")!!.toLong())}
        checkRule(sources.isNotEmpty(),"COST_CHARGES_UNKNOWN")
        val horizon=CostEngine.Horizon(actor.store,period.first,period.second);val delta=CostEngine.observedDelta(reference,horizon,horizon,charges,base)
        val p=threshold.split('/');checkRule(p.size in 1..2,"COST_THRESHOLD_INVALID");val limit=exact(p[0],p.getOrElse(1){"1"})
        return json("kObserved" to exactJson(CostEngine.Exact(charges,base)),"kReference" to exactJson(reference.k),"delta" to exactJson(delta),"alert" to CostEngine.exceedsThreshold(delta,limit),"thresholdPoints" to exactJson(limit),"from" to from,"to" to to,"baseDeclared" to base)
    }
    private fun costLayers(product: String): List<CostEngine.Layer> {
        catalogItem(product)
        return rows("SELECT s.id FROM supplies s JOIN lots l ON l.id=s.lot WHERE l.store=? AND s.product=? ORDER BY s.id",actor.store,product).mapNotNull {s ->
            val id=s.getValue("id")!!;val qty=stock(id,"AVAILABLE")+stock(id,"QUARANTINE")+stock(id,"RESERVED")+stock(id,"IN_TRANSIT")
            if(qty==0L)null else {
                val cost=one("SELECT * FROM cost_landed_versions WHERE store=? AND supply=? ORDER BY rowid DESC LIMIT 1",actor.store,id) ?: error("COST_PURCHASE_UNKNOWN")
                val received=one("SELECT MIN(o.at) at FROM receipts r JOIN operations o ON o.id=r.op WHERE r.supply=?",id)?.get("at") ?: error("COST_RECEIPT_UNKNOWN")
                CostEngine.Layer(id,actor.store,product,LocalDate.parse(received.take(10)),qty,exact(cost.getValue("unit_numerator")!!,cost.getValue("unit_denominator")!!))
            }
        }
    }
    @Synchronized fun costValuation(product: String,qty: Long,method: String,specific: String?): JSONObject {
        auth("cost.read");val layers=costLayers(product);val result=CostEngine.value(actor.store,product,qty,layers,CostEngine.ValuationMethod.valueOf(method),specific)
        return json("product" to product,"quantityMilli" to qty,"method" to method,"total" to exactJson(result.total),"unit" to exactJson(result.unitCost),"consumedSimulation" to JSONObject(result.consumedMilli),"layers" to JSONArray(layers.map {json("id" to it.id,"quantityMilli" to it.remainingMilli,"received" to it.received.toString(),"unit" to exactJson(it.unitCd1))}),"simulation" to true)
    }
    @Synchronized fun saveCostValuation(op: String,id: String,product: String,qty: Long,method: String,specific: String?,reason: String): JSONObject {
        nonblank(reason)
        return command("cost.publish",op,json("kind" to "VALUATION","id" to id,"product" to product,"qty" to qty,"method" to method,"specific" to specific,"reason" to reason)) {at ->
            val result=costValuation(product,qty,method,specific)
            write("INSERT INTO cost_valuation_versions VALUES(?,?,?,?,?,?,?,?,?,?)",actor.store,id,product,method,qty,result.getJSONArray("layers").toString(),result.toString(),actor.id,at,reason)
            json("valuation" to id).also {log(op,at,id,"COST_VALUATION_SAVED",reason,json(),result)}
        }
    }
    @Synchronized fun costView(): JSONObject {
        auth("cost.read")
        fun array(sql: String)=JSONArray(rows(sql,actor.store).map(::mapJson))
        return json("sources" to array("SELECT s.*,CASE WHEN v.source IS NULL THEN 0 ELSE 1 END voided FROM cost_sources s LEFT JOIN cost_source_voids v ON v.store=s.store AND v.source=s.id WHERE s.store=? ORDER BY s.rowid DESC"),
            // Modification n° 4 — salaires : total mensuel automatique
            // (brut + charges des employés actifs), repris dans le K via
            // operatingSources ; affiché dans « Charges de référence ».
            // Volet « Employés Bento & Salaires » : détail par salarié
            // (boîte ⓘ) et alerte « aucun salaire défini ».
            "salaryMonthlyTotal" to salaryMonthlyTotal(),
            "salaryLabel" to CatalogPresets.salaryOperatingLabel,
            "salaryBreakdown" to salaryBreakdown(),
            "hasAnySalary" to hasAnySalary(),
            "allocations" to array("SELECT * FROM cost_direct_runs WHERE store=? AND sealed=1 ORDER BY rowid DESC"),
            "landed" to array("SELECT c.*,s.product,p.name FROM cost_landed_versions c JOIN supplies s ON s.id=c.supply JOIN products p ON p.id=s.product WHERE c.store=? ORDER BY c.rowid DESC"),
            "references" to array("SELECT * FROM cost_reference_versions WHERE store=? AND sealed=1 ORDER BY effective DESC"),
            "closures" to array("SELECT * FROM cost_period_closures WHERE store=? ORDER BY period_to DESC"),
            "valuations" to array("SELECT * FROM cost_valuation_versions WHERE store=? ORDER BY rowid DESC"),
            "prices" to array("SELECT * FROM cost_price_decisions WHERE store=? ORDER BY rowid DESC"),
            "supplies" to array("SELECT s.id,s.product,s.lot,s.ordered,p.name,p.unit,d.purchase_amount FROM supplies s JOIN lots l ON l.id=s.lot JOIN products p ON p.id=s.product LEFT JOIN purchase_supply_details d ON d.supply=s.id WHERE l.store=? ORDER BY s.rowid DESC"),
            // VF-5: justificatifs photo des charges (facture d'électricité, reçus…).
            "attachments" to array("SELECT id,entity,entity_id,sub_id,path,caption,sha256,at,actor FROM attachments WHERE store=? ORDER BY rowid"))
    }
    @Synchronized fun closeCostPeriod(op: String,id: String,from: String,to: String,referenceId: String,method: String,reason: String): JSONObject {
        costPeriod(from,to);nonblank(reason);CostEngine.ValuationMethod.valueOf(method)
        return command("cost.publish",op,json("kind" to "COST_CLOSE","id" to id,"from" to from,"to" to to,"reference" to referenceId,"method" to method,"reason" to reason)) {at ->
            checkRule(LocalDate.parse(to).isBefore(LocalDate.now()),"COST_PERIOD_NOT_FINISHED")
            referenceRow(referenceId)
            val state=costView();state.remove("closures")
            val snapshot=json("periodFrom" to from,"periodTo" to to,"reference" to mapJson(referenceRow(referenceId)),"valuationMethod" to method,"stateAtClosure" to state,"capturedAt" to at).toString();val hash=MessageDigest.getInstance("SHA-256").digest(snapshot.toByteArray()).joinToString("") {"%02x".format(it)}
            write("INSERT INTO cost_period_closures VALUES(?,?,?,?,?,?,?,?,?,?,?)",actor.store,id,from,to,referenceId,method,snapshot,hash,actor.id,at,reason)
            json("closure" to id,"sha256" to hash).also {log(op,at,id,"COST_PERIOD_CLOSED",reason,json(),it)}
        }
    }

    private fun catalogItem(id: String,active: Boolean=false): Map<String,String?> = one("SELECT i.*,f.name family_name,f.base_unit,f.default_price,f.category,f.brand,f.model,f.segment,f.archived family_archived FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.product=?",actor.store,id)?.also {
        if(active)checkRule(it["archived"]=="0" && it["family_archived"]=="0","CATALOG_ARCHIVED")
    } ?: error("PRODUCT_UNKNOWN_OR_FORBIDDEN")
    private fun catalogFamily(id: String)=one("SELECT * FROM catalog_families WHERE store=? AND id=?",actor.store,id) ?: error("CATALOG_FAMILY_UNKNOWN")
    private fun mapJson(values: Map<String,String?>)=JSONObject().also {o -> values.forEach {(k,v)->o.put(k,v ?: JSONObject.NULL)}}
    @Synchronized fun catalogView(): JSONObject {
        if(allowed("buy.write"))listOf("DIRECT","ORDER").forEach {kind ->
            val checkpoint=runCatching {SupplyCheckpoint.read(contextForReads,actor,kind)}.getOrNull()
            if(checkpoint!=null) {
                val parsed=JSONObject(checkpoint)
                if(!saveSupplyDraft(kind,parsed.getString("operation"),checkpoint))SupplyCheckpoint.clear(contextForReads,actor,kind)
            }
        }
        if(!allowed("stock.read") && !allowed("catalog.write") && !allowed("buy.write"))auth("receive.validate")
        fun array(sql: String)=JSONArray(rows(sql,actor.store).map(::mapJson))
        return json(
            "lotCharges" to if(allowed("buy.write") || allowed("cost.read"))array("SELECT * FROM lot_common_charges WHERE store=? AND amount>0 ORDER BY lot,id") else JSONArray(),
            "referenceChoices" to JSONArray(rows("SELECT * FROM reference_choices WHERE store=? AND active=1 ORDER BY kind,parent,value",actor.store).map {mapJson(it)}),
            "supplyDrafts" to if(allowed("buy.write"))JSONArray(rows("SELECT kind,operation,payload,updated_at FROM supply_journey_drafts WHERE store=? AND actor=?",actor.store,actor.id).map {mapJson(it)}) else JSONArray(),
            "categories" to array("SELECT * FROM catalog_categories WHERE store=? ORDER BY name,id"),
            // Modification n° 12 : unités de base créées par l'utilisateur
            // dans cette boutique — elles persistent (contrairement à
            // l'ancien ajout de session, écart STEVE-10) et rejoignent les
            // listes proposées à côté de CatalogPresets.units.
            "customUnits" to array("SELECT code,label FROM catalog_custom_units WHERE store=? ORDER BY label,code"),
            "families" to array("SELECT * FROM catalog_families WHERE store=? ORDER BY name,id"),
            "items" to array("SELECT i.*,f.name family_name,f.base_unit,f.category,f.brand,f.model,f.segment,f.archived family_archived,COALESCE(i.price_override,f.default_price) effective_price FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? ORDER BY f.name,i.variant_key,i.product"),
            "aliases" to array("SELECT * FROM catalog_aliases WHERE store=? ORDER BY label"),
            "packaging" to array("SELECT * FROM catalog_packaging WHERE store=? ORDER BY label,id"),
            "suppliers" to if(allowed("buy.write"))array("SELECT d.*,p.country,p.kind,p.currency,p.contact,p.city,p.lead_days,p.terms FROM supplier_directory d LEFT JOIN supplier_profiles p ON p.store=d.store AND p.supplier=d.id WHERE d.store=? ORDER BY d.name,d.id") else JSONArray(),
            "lots" to if(allowed("buy.write") || allowed("receive.validate"))array("SELECT l.id,d.label,d.mode,d.ordered_at,d.notes,(SELECT MIN(a.at) FROM audit a WHERE a.store=l.store AND a.object_id=l.id AND a.event='SUPPLY_LOT_CREATED') created_at,COALESCE(ref.reference,'') reference FROM lots l LEFT JOIN purchase_lot_details d ON d.store=l.store AND d.lot=l.id LEFT JOIN object_references ref ON ref.store=l.store AND ref.kind='LOT' AND ref.object_id=l.id WHERE l.store=? ORDER BY l.rowid DESC") else JSONArray(),
            "supplies" to if(allowed("buy.write") || allowed("receive.validate"))array("SELECT s.*,p.name,p.unit,d.supplier_id,d.mode,d.unit_purchase_price,d.purchase_amount,COALESCE((SELECT SUM(sh.amount) FROM cost_direct_shares sh JOIN cost_direct_runs r ON r.store=sh.store AND r.id=sh.run WHERE sh.store=l.store AND sh.supply=s.id AND r.sealed=1 AND NOT EXISTS(SELECT 1 FROM cost_source_voids v WHERE v.store=r.store AND v.source=r.source)),0) fees,COALESCE((SELECT SUM(r.received) FROM receipts r WHERE r.supply=s.id),0) received,COALESCE((SELECT SUM(r.accepted) FROM receipts r WHERE r.supply=s.id),0) accepted,COALESCE((SELECT SUM(r.refused) FROM receipts r WHERE r.supply=s.id),0) refused,COALESCE((SELECT SUM(m.qty) FROM movements m WHERE m.supply=s.id AND m.store=l.store AND m.bucket='TO_DECIDE'),0) pending,COALESCE(lref.reference,'') lot_reference FROM supplies s JOIN lots l ON l.id=s.lot JOIN products p ON p.id=s.product LEFT JOIN purchase_supply_details d ON d.supply=s.id LEFT JOIN object_references lref ON lref.store=l.store AND lref.kind='LOT' AND lref.object_id=s.lot WHERE l.store=? ORDER BY s.rowid DESC") else JSONArray(),
            "nativeParts" to if(allowed("buy.write") || allowed("receive.validate"))array("SELECT n.* FROM purchase_native_parts n JOIN purchase_supply_details d ON d.supply=n.supply WHERE d.store=? ORDER BY n.supply,n.position") else JSONArray(),
            "orders" to if(allowed("buy.write") || allowed("receive.validate"))array("SELECT o.*,d.name supplier_name,(SELECT COUNT(*) FROM purchase_order_lines l WHERE l.order_id=o.id) line_count,(SELECT COALESCE(SUM(-e.amount),0) FROM supplier_advance_orders a JOIN supplier_account_entries e ON e.id=a.entry WHERE a.order_id=o.id AND e.kind='PAYMENT') advance_total,COALESCE(ref.reference,'') reference FROM purchase_orders o LEFT JOIN supplier_directory d ON d.store=o.store AND d.id=o.supplier_id LEFT JOIN object_references ref ON ref.store=o.store AND ref.kind='CMD' AND ref.object_id=o.id WHERE o.store=? ORDER BY o.rowid DESC") else JSONArray(),
            // VF-8 (Master §6) : historique des réceptions avec leur référence
            // REC, pour l'historique de chaque achat (détail de l'achat).
            "receipts" to if(allowed("buy.write") || allowed("receive.validate"))array("SELECT r.id,r.supply,r.received,r.accepted,r.refused,r.pending,o.at,COALESCE(ref.reference,'') reference FROM receipts r JOIN operations o ON o.id=r.op JOIN supplies s ON s.id=r.supply JOIN lots l ON l.id=s.lot LEFT JOIN object_references ref ON ref.store=l.store AND ref.kind='REC' AND ref.object_id=r.id WHERE l.store=? ORDER BY r.rowid DESC") else JSONArray(),
            "orderLines" to if(allowed("buy.write") || allowed("receive.validate"))array("SELECT l.order_id,l.supply FROM purchase_order_lines l JOIN purchase_orders o ON o.id=l.order_id WHERE o.store=?") else JSONArray(),
            "orderAdvances" to if(allowed("buy.write") || allowed("supplier.accounts"))array("SELECT a.entry,a.order_id,e.amount,e.reference,e.at FROM supplier_advance_orders a JOIN supplier_account_entries e ON e.id=a.entry JOIN purchase_orders o ON o.id=a.order_id WHERE o.store=? ORDER BY e.rowid DESC") else JSONArray(),
            // VF-5: références des photos (fichiers de l'application) — produits,
            // documents d'achat et de fournisseur, justificatifs de charges.
            "attachments" to array("SELECT id,entity,entity_id,sub_id,path,caption,sha256,at,actor FROM attachments WHERE store=? ORDER BY rowid"))
    }
    /**
     * Refonte, Chantier 2 ter : la catégorie porte aussi sa MINIATURE
     * (colonne « thumb », base commerce v16) — le slug d'une image de la
     * bibliothèque pré-chargée (ProductThumbs), choisi par le commerçant
     * pour ce niveau de rangement. Sémantique du paramètre [thumb] :
     * null = ne pas toucher au choix existant (création : aucun choix
     * explicite) ; "" = effacer le choix explicite (retour au défaut
     * automatique du niveau) ; un slug = le choix explicite, validé
     * contre la bibliothèque. Le choix persiste AVEC la catégorie (base
     * de données, donc sauvegardes comprises), jamais dans les
     * préférences de l'appareil.
     */
    @Synchronized fun referenceCopyOptions():JSONObject {
        auth("dashboard.global");checkRule(actor.role=="OWNER","PERMISSION_DENIED")
        fun scoped(sql:String)=JSONArray(rows(sql,actor.store).map {mapJson(it)})
        return json("clients" to scoped("SELECT c.id,c.name FROM customers c JOIN customer_stores cs ON cs.customer=c.id LEFT JOIN customer_profiles p ON p.customer=c.id AND p.store=cs.store WHERE cs.store=? AND COALESCE(p.active,1)=1 ORDER BY c.name,c.id"),
            "suppliers" to scoped("SELECT id,name FROM supplier_directory WHERE store=? AND archived=0 ORDER BY name,id"),
            "categories" to scoped("SELECT id,name FROM catalog_categories WHERE store=? AND archived=0 ORDER BY name,id"))
    }
    @Synchronized fun copyStoreReference(op:String,target:String,kind:String,id:String):JSONObject {
        checkRule(actor.role=="OWNER" && target!=actor.store,"STORE_FORBIDDEN")
        val authorize=dashboardAuthorizer ?: error("STORE_FORBIDDEN")
        return command("dashboard.global",op,json("kind" to "REFERENCE_COPY","type" to kind,"target" to target,"source" to id)) {at ->
            authorize(target,"dashboard.global")
            val copy=newId()
            when(kind) {
                "clients" -> {
                    val original=activeCustomer(id)
                    write("INSERT INTO customers(id,name,credit_limit) VALUES(?,?,0)",copy,original.getValue("name"))
                    write("INSERT INTO customer_stores(customer,store) VALUES(?,?)",copy,target)
                    write("INSERT INTO customer_profiles(store,customer,kind,phone,address,email,notes,active,revision) SELECT ?,?,kind,phone,address,email,'',1,0 FROM customer_profiles WHERE store=? AND customer=?",target,copy,actor.store,id)
                }
                "suppliers" -> {
                    checkRule(one("SELECT id FROM supplier_directory WHERE store=? AND id=? AND archived=0",actor.store,id)!=null,"SUPPLIER_UNKNOWN_OR_ARCHIVED")
                    write("INSERT INTO supplier_directory(id,store,name,phone,address,email) SELECT ?,?,name,phone,address,email FROM supplier_directory WHERE store=? AND id=?",copy,target,actor.store,id)
                    write("INSERT INTO supplier_profiles(store,supplier,country,kind,currency,contact,city,lead_days,terms) SELECT ?,?,country,kind,currency,contact,city,lead_days,terms FROM supplier_profiles WHERE store=? AND supplier=?",target,copy,actor.store,id)
                }
                "categories" -> {
                    val original=one("SELECT name FROM catalog_categories WHERE store=? AND id=? AND archived=0",actor.store,id) ?: error("CATEGORY_UNKNOWN")
                    checkRule(one("SELECT id FROM catalog_categories WHERE store=? AND parent IS NULL AND name=? COLLATE NOCASE",target,original.getValue("name")!!)==null,"REFERENCE_ALREADY_EXISTS")
                    write("INSERT INTO catalog_categories(id,store,name,parent) VALUES(?,?,?,NULL)",copy,target,original.getValue("name"))
                }
                else -> error("INVALID_REFERENCE_KIND")
            }
            json("sourceStore" to actor.store,"sourceId" to id,"targetStore" to target,"targetId" to copy,"type" to kind).also {
                log(op,at,copy,"STORE_REFERENCE_COPIED","Copie volontaire d’une fiche sans historique",json(),it)
            }
        }
    }
    @Synchronized fun saveCategory(op: String,id: String,name: String,parent: String?,reason: String,thumb: String?=null): JSONObject {
        val clean=CatalogPolicy.label(name);nonblank(reason)
        if(thumb!=null && thumb.isNotBlank())checkRule(thumb in ProductThumbs.slugs,"CATEGORY_THUMB_UNKNOWN")
        return command("catalog.write",op,json("kind" to "CATEGORY","id" to id,"name" to clean,"parent" to parent,"reason" to reason,"thumb" to thumb)) {at ->
            val graph=rows("SELECT id,parent FROM catalog_categories WHERE store=?",actor.store).associate {it.getValue("id")!! to it["parent"]}
            CatalogPolicy.categoryParent(id,parent,graph)
            val before=one("SELECT * FROM catalog_categories WHERE store=? AND id=?",actor.store,id)
            if(before==null)write("INSERT INTO catalog_categories(id,store,name,parent,thumb) VALUES(?,?,?,?,?)",id,actor.store,clean,parent,thumb?.ifBlank {null})
            else if(thumb==null)write("UPDATE catalog_categories SET name=?,parent=? WHERE store=? AND id=?",clean,parent,actor.store,id)
            else write("UPDATE catalog_categories SET name=?,parent=?,thumb=? WHERE store=? AND id=?",clean,parent,thumb.ifBlank {null},actor.store,id)
            json("category" to id).also {log(op,at,id,"CATEGORY_SAVED",reason,before?.let(::mapJson) ?: json(),json("name" to clean,"parent" to parent,"thumb" to thumb))}
        }
    }
    /**
     * Modification n° 12 — unité de base créée par l'utilisateur (depuis
     * le « + » du sélecteur d'unité) : elle est conservée pour la
     * boutique et rejointe aux listes proposées aux sessions suivantes,
     * sur le même patron journalisé que les catégories (saveCategory).
     * Le code est la forme normalisée du nom (minuscules) ; un code déjà
     * porté par un préréglage de l'application n'est jamais écrasé.
     */
    @Synchronized fun saveCustomUnit(op: String,code: String,label: String): JSONObject {
        val cleanCode=CatalogPolicy.label(code).lowercase(java.util.Locale.ROOT);val cleanLabel=CatalogPolicy.label(label)
        checkRule(CatalogPresets.units.none {it.first==cleanCode},"CUSTOM_UNIT_IS_PRESET")
        return command("catalog.write",op,json("kind" to "CUSTOM_UNIT","code" to cleanCode,"label" to cleanLabel)) {at ->
            val before=one("SELECT * FROM catalog_custom_units WHERE store=? AND code=?",actor.store,cleanCode)
            write("INSERT OR REPLACE INTO catalog_custom_units(store,code,label) VALUES(?,?,?)",actor.store,cleanCode,cleanLabel)
            json("unit" to cleanCode).also {log(op,at,cleanCode,"CUSTOM_UNIT_SAVED","Création depuis le sélecteur d'unité",before?.let(::mapJson) ?: json(),json("code" to cleanCode,"label" to cleanLabel))}
        }
    }
    @Synchronized fun createFamily(op: String,id: String,sku: String,name: String,unit: String,price: Long,category: String?,brand: String?,model: String?,segment: String?=null,variants: List<Pair<String,Map<String,String>>> = emptyList()): JSONObject {
        val clean=CatalogPolicy.label(name);val base=CatalogPolicy.label(unit);bounded(price)
        val frozen=validatedVariantBatch(variants)
        return command("catalog.write",op,json("kind" to "FAMILY","id" to id,"sku" to sku,"name" to clean,"unit" to base,"price" to price,"category" to category,"brand" to brand,"model" to model,"segment" to segment).also {if(frozen.isNotEmpty())it.put("variants",variantBatchPayload(frozen))}) {at ->
            if(category!=null)checkRule(one("SELECT id FROM catalog_categories WHERE store=? AND id=? AND archived=0",actor.store,category)!=null,"CATEGORY_PARENT_UNKNOWN")
            val duplicate=rows("SELECT name,base_unit,brand,model,segment,category FROM catalog_families WHERE store=?",actor.store).any {f ->
                f["name"]?.let {CatalogPolicy.label(it).lowercase(java.util.Locale.ROOT)}==clean.lowercase(java.util.Locale.ROOT) && f["base_unit"]==base && f["brand"]==CatalogPolicy.optionalLabel(brand) && f["model"]==CatalogPolicy.optionalLabel(model) && f["segment"]==CatalogPolicy.optionalLabel(segment) && f["category"]==category
            }
            checkRule(!duplicate,"CATALOG_PRODUCT_EXISTS")
            write("INSERT INTO catalog_families(id,store,name,category,brand,model,segment,base_unit,default_price) VALUES(?,?,?,?,?,?,?,?,?)",id,actor.store,clean,category,CatalogPolicy.optionalLabel(brand),CatalogPolicy.optionalLabel(model),CatalogPolicy.optionalLabel(segment),base,price)
            if(frozen.isNotEmpty()) {
                frozen.forEach {(idSku,attributes) ->insertVariantWithReferences(op,at,idSku,id,attributes)}
                json("family" to id,"product" to frozen.first().first,"products" to JSONArray(frozen.map {it.first}))
            } else {
            write("INSERT INTO products(id,name,unit,price) VALUES(?,?,?,?)",sku,clean,base,price)
            write("INSERT INTO catalog_items(store,product,family,variant_key,attributes) VALUES(?,?,?,'','{}')",actor.store,sku,id)
            write("INSERT INTO catalog_packaging(id,store,product,label,base_unit,numerator,denominator,kind) VALUES(?,?,?,?,?,1,1,'DETERMINISTIC')","unit:"+sku,actor.store,sku,base,base)
            json("family" to id,"product" to sku).also {log(op,at,sku,"PRODUCT_CREATED","Création du catalogue",json(),json("name" to clean,"unit" to base,"price" to price,"family" to id))}
            }
        }
    }
    @Synchronized fun editFamily(op: String,id: String,name: String,price: Long,category: String?,brand: String?,model: String?,reason: String,segment: String?=null): JSONObject {
        val clean=CatalogPolicy.label(name);bounded(price);nonblank(reason)
        return command("catalog.write",op,json("kind" to "FAMILY_EDIT","id" to id,"name" to clean,"price" to price,"category" to category,"brand" to brand,"model" to model,"segment" to segment,"reason" to reason)) {at ->
            val before=catalogFamily(id)
            if(category!=null)checkRule(one("SELECT id FROM catalog_categories WHERE store=? AND id=? AND archived=0",actor.store,category)!=null,"CATEGORY_PARENT_UNKNOWN")
            write("UPDATE catalog_families SET name=?,default_price=?,category=?,brand=?,model=?,segment=? WHERE store=? AND id=?",clean,price,category,CatalogPolicy.optionalLabel(brand),CatalogPolicy.optionalLabel(model),CatalogPolicy.optionalLabel(segment),actor.store,id)
            syncFamilyProducts(id)
            json("family" to id).also {log(op,at,id,"FAMILY_UPDATED",reason,mapJson(before),mapJson(catalogFamily(id)))}
        }
    }
    private fun syncFamilyProducts(id: String) {
        val family=catalogFamily(id)
        rows("SELECT product,attributes,price_override FROM catalog_items WHERE store=? AND family=?",actor.store,id).forEach {item ->
            val attrs=JSONObject(item.getValue("attributes")!!)
            val suffix=attrs.keys().asSequence().sorted().joinToString(" · ") {attrs.getString(it)}
            val name=family.getValue("name")!!+if(suffix.isBlank())"" else " · $suffix"
            val price=CatalogPolicy.effectivePrice(family.getValue("default_price")!!.toLong(),item["price_override"]?.toLong())
            // Legacy SKU ids may be shared across stores. Never overwrite another store's presentation.
            val other=scalar("SELECT COUNT(*) FROM catalog_items WHERE product=? AND store<>?",item.getValue("product")!!,actor.store)
            if(other==0L)write("UPDATE products SET name=?,price=? WHERE id=?",name,price,item.getValue("product"))
        }
    }
    private fun insertVariant(op: String,at: String,sku: String,family: String,attributes: Map<String,String>,price: Long?): JSONObject {
        checkRule(attributes.isNotEmpty(),"VARIANT_ATTRIBUTES_INVALID")
        val frozen=attributes.toMap();val key=CatalogPolicy.variantKey(frozen);price?.let {bounded(it)}
            val f=catalogFamily(family);checkRule(f["archived"]=="0","CATALOG_ARCHIVED")
            val label=f.getValue("name")!!+" · "+frozen.toSortedMap().values.joinToString(" · ")
            val effective=CatalogPolicy.effectivePrice(f.getValue("default_price")!!.toLong(),price)
            write("INSERT INTO products VALUES(?,?,?,?)",sku,label,f.getValue("base_unit"),effective)
            write("INSERT INTO catalog_items(store,product,family,variant_key,attributes,price_override) VALUES(?,?,?,?,?,?)",actor.store,sku,family,key,JSONObject(frozen).toString(),price)
            write("INSERT INTO catalog_packaging(id,store,product,label,base_unit,numerator,denominator,kind) VALUES(?,?,?,?,?,1,1,'DETERMINISTIC')","unit:"+sku,actor.store,sku,f.getValue("base_unit"),f.getValue("base_unit"))
            return json("product" to sku).also {log(op,at,sku,"PRODUCT_CREATED","Variante réellement commercialisée",json(),json("family" to family,"attributes" to JSONObject(frozen),"price" to effective))}
    }
    private fun validatedVariantBatch(variants: List<Pair<String,Map<String,String>>>): List<Pair<String,Map<String,String>>> {
        val frozen=variants.map {(sku,attrs) ->nonblank(sku);sku to attrs.toMap()}
        checkRule(frozen.size<=100 && frozen.map {it.first}.distinct().size==frozen.size,"ORDER_LINES_INVALID")
        checkRule(frozen.all {it.second.isNotEmpty()} && frozen.map {CatalogPolicy.variantKey(it.second)}.distinct().size==frozen.size,"CATALOG_VARIANT_EXISTS")
        return frozen
    }
    private fun variantBatchPayload(frozen: List<Pair<String,Map<String,String>>>) = JSONArray(frozen.map {(sku,attrs) ->json("sku" to sku,"attributes" to JSONObject(attrs))})
    private fun insertVariantWithReferences(op:String,at:String,sku:String,family:String,attributes:Map<String,String>):JSONObject {
        val key=CatalogPolicy.variantKey(attributes)
        checkRule(one("SELECT product FROM catalog_items WHERE store=? AND family=? AND variant_key=?",actor.store,family,key)==null,"CATALOG_VARIANT_EXISTS")
        val result=insertVariant(op,at,sku,family,attributes,null)
        attributes.forEach { (key,value) ->
            val name=GovernancePolicy.label(key);val choice=GovernancePolicy.label(value)
            checkRule(!name.startsWith("@"),"REFERENCE_PARENT")
            write("INSERT OR IGNORE INTO reference_choices VALUES(?,?,?,?,1,0,?,?)",actor.store,"ATTRIBUTE","",name,actor.id,at)
            write("INSERT OR IGNORE INTO reference_choices VALUES(?,?,?,?,1,0,?,?)",actor.store,"VALUE",name,choice,actor.id,at)
        }
        return result
    }
    @Synchronized fun createCatalogVariant(op: String,sku: String,family: String,attributes: Map<String,String>): JSONObject {
        val frozen=attributes.toMap()
        return command("catalog.write",op,json("kind" to "CATALOG_VARIANT","sku" to sku,"family" to family,"attributes" to JSONObject(frozen))) {at ->
            insertVariantWithReferences(op,at,sku,family,frozen)
        }
    }
    @Synchronized fun createCatalogVariants(op:String,family:String,variants:List<Pair<String,Map<String,String>>>):JSONObject {
        val frozen=validatedVariantBatch(variants)
        checkRule(frozen.isNotEmpty(),"VARIANT_ATTRIBUTES_INVALID")
        return command("catalog.write",op,json("kind" to "CATALOG_VARIANTS","family" to family,"variants" to variantBatchPayload(frozen))) {at ->
            frozen.forEach {(sku,attrs) ->insertVariantWithReferences(op,at,sku,family,attrs)}
            json("products" to JSONArray(frozen.map {it.first}))
        }
    }
    @Synchronized fun setVariantPrice(op: String,sku: String,price: Long?,reason: String): JSONObject {
        price?.let {bounded(it)};nonblank(reason)
        return command("catalog.write",op,json("kind" to "VARIANT_PRICE","sku" to sku,"price" to price,"reason" to reason)) {at ->
            val before=catalogItem(sku)
            write("UPDATE catalog_items SET price_override=? WHERE store=? AND product=?",price,actor.store,sku)
            syncFamilyProducts(before.getValue("family")!!)
            json("product" to sku).also {log(op,at,sku,"VARIANT_PRICE_CHANGED",reason,mapJson(before),mapJson(catalogItem(sku)))}
        }
    }
    @Synchronized fun saveAlias(op: String,sku: String,label: String,remove: Boolean=false): JSONObject {
        val clean=CatalogPolicy.label(label);val key=CatalogPolicy.searchKey(clean)
        return command("catalog.write",op,json("kind" to "ALIAS","sku" to sku,"label" to clean,"remove" to remove)) {at ->
            catalogItem(sku)
            if(remove)write("DELETE FROM catalog_aliases WHERE store=? AND product=? AND search_key=?",actor.store,sku,key)
            else write("INSERT OR REPLACE INTO catalog_aliases(store,product,search_key,label) VALUES(?,?,?,?)",actor.store,sku,key,clean)
            json("product" to sku).also {log(op,at,sku,"CATALOG_ALIAS_CHANGED",if(remove)"Alias retiré" else "Appellation locale ajoutée",json(),json("label" to clean,"removed" to remove))}
        }
    }
    @Synchronized fun savePackaging(op: String,id: String,sku: String,label: String,format: String?,numerator: Long,denominator: Long,kind: String,reason: String,sell: Boolean=false): JSONObject {
        val clean=CatalogPolicy.label(label);val type=CatalogPolicy.ConversionKind.valueOf(kind);nonblank(reason)
        return command("catalog.write",op,json("kind" to "PACKAGING","id" to id,"sku" to sku,"label" to clean,"format" to format,"n" to numerator,"d" to denominator,"type" to kind,"reason" to reason,"sell" to sell)) {at ->
            if(sell)checkRule(kind=="DETERMINISTIC","PACKAGING_NOT_DETERMINISTIC")
            val item=catalogItem(sku,true);val pack=CatalogPolicy.Packaging(id,sku,item.getValue("base_unit")!!,numerator,denominator,type)
            val before=one("SELECT * FROM catalog_packaging WHERE store=? AND id=?",actor.store,id)
            checkRule(before==null || before["product"]==sku,"PACKAGING_PRODUCT_MISMATCH")
            if(before==null)write("INSERT INTO catalog_packaging(id,store,product,label,format_label,base_unit,numerator,denominator,kind) VALUES(?,?,?,?,?,?,?,?,?)",id,actor.store,sku,clean,CatalogPolicy.optionalLabel(format),pack.baseUnit,pack.numerator,pack.denominator,kind)
            else write("UPDATE catalog_packaging SET label=?,format_label=?,numerator=?,denominator=?,kind=?,revision=revision+1 WHERE store=? AND id=?",clean,CatalogPolicy.optionalLabel(format),pack.numerator,pack.denominator,kind,actor.store,id)
            write("INSERT OR IGNORE INTO reference_choices VALUES(?,?,?,?,1,0,?,?)",actor.store,"FORMAT","",clean,actor.id,at)
            if(sell)write("INSERT OR IGNORE INTO reference_choices VALUES(?,?,?,?,1,0,?,?)",actor.store,"VALUE","@SALE_PACK",id,actor.id,at)
            json("packaging" to id).also {log(op,at,id,"PACKAGING_SAVED",reason,before?.let(::mapJson) ?: json(),mapJson(one("SELECT * FROM catalog_packaging WHERE store=? AND id=?",actor.store,id)!!))}
        }
    }
    @Synchronized fun setSalePackageTariff(op: String,id: String,sku: String,amount: Long?): JSONObject {
        amount?.let {bounded(it,true)}
        return command("catalog.write",op,json("kind" to "SALE_PACKAGE_TARIFF","id" to id,"sku" to sku,"amount" to amount)) {at ->
            activeSalePack(id,sku)
            val key=SALE_PRICE_PREFIX+id
            val before=salePackageTariff(id)
            write("DELETE FROM reference_choices WHERE store=? AND kind='VALUE' AND parent=?",actor.store,key)
            if(amount!=null)write("INSERT INTO reference_choices VALUES(?,?,?,?,1,0,?,?)",actor.store,"VALUE",key,amount.toString(),actor.id,at)
            val label=activeSalePack(id,sku).getString("label")
            json("packaging" to id,"amount" to amount,"label" to label).also {log(op,at,id,"SALE_PACKAGE_TARIFF_CHANGED","Tarif de vente du conditionnement",json("amount" to before,"label" to label),it)}
        }
    }
    private fun salePackageTariff(id: String): Long? = one("SELECT value FROM reference_choices WHERE store=? AND kind='VALUE' AND parent=? AND active=1",actor.store,SALE_PRICE_PREFIX+id)?.get("value")?.toLongOrNull()
    @Synchronized fun setSalePackaging(op: String,id: String,active: Boolean): JSONObject =
        command("catalog.write",op,json("kind" to "SALE_PACKAGING","id" to id,"active" to active)) {at ->
            checkRule(one("SELECT id FROM catalog_packaging WHERE store=? AND id=? AND kind='DETERMINISTIC' AND archived=0",actor.store,id)!=null,"PACKAGING_NOT_DETERMINISTIC")
            val previous=one("SELECT revision FROM reference_choices WHERE store=? AND kind='VALUE' AND parent='@SALE_PACK' AND value=?",actor.store,id)
            write("INSERT OR REPLACE INTO reference_choices VALUES(?,?,?,?,?,?,?,?)",actor.store,"VALUE","@SALE_PACK",id,if(active)1 else 0,(previous?.get("revision")?.toInt() ?: -1)+1,actor.id,at)
            json("active" to active).also {log(op,at,id,"SALE_PACKAGING_CHANGED","Conditionnement de vente",json(),it)}
        }
    /**
     * Fiche fournisseur (Master §19). Les champs de base vivent dans
     * supplier_directory ; les compléments internationaux (pays, type,
     * devise, personne-ressource, ville, délai habituel, conditions) vivent
     * dans supplier_profiles. Un paramètre de profil à null = « pas fourni »
     * (création rapide, ancienne fiche) : la valeur existante est conservée.
     * Une chaîne vide = effacement explicite du champ.
     */
    @Synchronized fun saveSupplier(op: String,id: String,name: String,phone: String?,address: String?,notes: String?,reason: String,
        country: String?=null,supplierKind: String?=null,currency: String?=null,contact: String?=null,city: String?=null,leadDays: String?=null,terms: String?=null,
        /** Courriel facultatif (raccord modif 8) : null = valeur conservée
         * (les appelants qui ne le connaissent pas ne l'effacent pas),
         * "" = effacement explicite, sinon valeur validée. */
        email: String?=null): JSONObject {
        val clean=CatalogPolicy.label(name);nonblank(reason)
        val cleanEmail=email?.let {AccessPolicy.optionalEmail(it)}
        
        if(currency!=null && currency.isNotBlank())checkRule(CatalogPresets.supplierCurrencies.any {it.first==currency},"SUPPLIER_CURRENCY_INVALID")
        val leadParsed=leadDays?.takeIf {it.isNotBlank()}?.let {text -> text.trim().toIntOrNull()?.also {checkRule(it in 0..3650,"SUPPLIER_LEAD_DAYS_INVALID")} ?: error("SUPPLIER_LEAD_DAYS_INVALID")}
        return command("buy.write",op,json("kind" to "SUPPLIER","id" to id,"name" to clean,"phone" to phone,"address" to address,"email" to cleanEmail,"notes" to notes,"reason" to reason,
            "country" to country,"supplierKind" to supplierKind,"currency" to currency,"contact" to contact,"city" to city,"leadDays" to leadDays,"terms" to terms)) {at ->
            if(!supplierKind.isNullOrBlank())checkRule(CatalogPresets.supplierKinds.any {it.first==supplierKind} ||
                one("SELECT value FROM reference_choices WHERE store=? AND kind='VALUE' AND parent='@SUPPLIER_TYPE' AND value=? AND active=1",actor.store,supplierKind)!=null,"SUPPLIER_KIND_INVALID")
            val before=one("SELECT * FROM supplier_directory WHERE store=? AND id=?",actor.store,id)
            if(before==null) {
                val selectedCountry=CountryPresets.countries.firstOrNull {it.name==country || it.iso==country} ?: error("COUNTRY_CURRENCY_REQUIRED")
                checkRule(phone.orEmpty().startsWith(selectedCountry.dial) && phone.orEmpty().count {it.isDigit()}>selectedCountry.dial.count {it.isDigit()},"PHONE_REQUIRED")
                checkRule(currency==selectedCountry.currencyCode,"SUPPLIER_CURRENCY_INVALID")
            }
            if(before==null)write("INSERT INTO supplier_directory(id,store,name,phone,address,email,notes) VALUES(?,?,?,?,?,?,?)",id,actor.store,clean,CatalogPolicy.optionalLabel(phone),CatalogPolicy.optionalLabel(address),cleanEmail ?: "",CatalogPolicy.optionalLabel(notes))
            else write("UPDATE supplier_directory SET name=?,phone=?,address=?,email=?,notes=? WHERE store=? AND id=?",clean,CatalogPolicy.optionalLabel(phone),CatalogPolicy.optionalLabel(address),cleanEmail ?: (before.get("email") ?: ""),CatalogPolicy.optionalLabel(notes),actor.store,id)
            if(country!=null || supplierKind!=null || currency!=null || contact!=null || city!=null || leadDays!=null || terms!=null) {
                val profile=one("SELECT * FROM supplier_profiles WHERE store=? AND supplier=?",actor.store,id)
                fun merged(param: String?,key: String): String? = if(param!=null)CatalogPolicy.optionalLabel(param) else profile?.get(key)
                val newLead: Any? = if(leadDays!=null)leadParsed else profile?.get("lead_days")?.toInt()
                write("INSERT OR REPLACE INTO supplier_profiles(store,supplier,country,kind,currency,contact,city,lead_days,terms) VALUES(?,?,?,?,?,?,?,?,?)",
                    actor.store,id,merged(country,"country"),merged(supplierKind,"kind"),merged(currency,"currency"),merged(contact,"contact"),merged(city,"city"),newLead,merged(terms,"terms"))
            }
            json("supplier" to id).also {log(op,at,id,"SUPPLIER_SAVED",reason,before?.let(::mapJson) ?: json(),mapJson(one("SELECT * FROM supplier_directory WHERE store=? AND id=?",actor.store,id)!!))}
        }
    }
    @Synchronized fun ownerHideSupplier(op: String,id: String): JSONObject {
        validateSession();checkRule(actor.role=="OWNER","OWNER_REQUIRED")
        return archiveCatalog(op,"SUPPLIER",id,true,"Fournisseur retiré depuis Approvisionnement")
    }
    @Synchronized fun deletedItems(limit:Int=250): JSONObject {
        validateSession();checkRule(actor.role=="OWNER","OWNER_REQUIRED")
        val data=rows("SELECT rowid AS cursor,id,actor,at,object_id,event,reason,before_state,after_state FROM audit WHERE store=? AND (event IN ('REFERENCE_REMOVED','LOT_CHARGE_WITHDRAWN','SUPPLY_DRAFT_DISCARDED','PHOTO_REMOVED','DOCUMENT_REMOVED','ORDER_REMAINDER_CANCELLED','TRANSFER_CANCELLED','INVENTORY_CANCELLED','SALE_REFUNDED','COMMERCIAL_CREDIT_ISSUED','CUSTOMER_ARCHIVED') OR (event='CATALOG_ARCHIVE_CHANGED' AND json_valid(after_state) AND json_extract(after_state,'$.archived')=1) OR (event IN ('ORDER_STATUS_CHANGED','RESERVATION_STATUS_CHANGED') AND json_valid(after_state) AND json_extract(after_state,'$.status')='CANCELLED')) ORDER BY rowid DESC LIMIT ?",actor.store,limit.coerceIn(1,500).toString())
        return json("items" to JSONArray(data.map(::mapJson)))
    }

    @Synchronized fun archiveCatalog(op: String,kind: String,id: String,archive: Boolean,reason: String): JSONObject {
        nonblank(reason)
        val table=when(kind) {"CATEGORY"->"catalog_categories";"FAMILY"->"catalog_families";"ITEM"->"catalog_items";"PACKAGING"->"catalog_packaging";"SUPPLIER"->"supplier_directory";else->error("CATALOG_KIND_INVALID")}
        val key=if(kind=="ITEM")"product" else "id"
        return command(if(kind=="SUPPLIER")"buy.write" else "catalog.write",op,json("kind" to "ARCHIVE","targetKind" to kind,"id" to id,"archive" to archive,"reason" to reason)) {at ->
            val before=one("SELECT * FROM $table WHERE store=? AND $key=?",actor.store,id) ?: error("CATALOG_TARGET_UNKNOWN")
            val snapshot=if(kind=="SUPPLIER")mapJson(before).apply {
                one("SELECT * FROM supplier_profiles WHERE store=? AND supplier=?",actor.store,id)?.let {put("profil",mapJson(it))}
            } else mapJson(before)
            write("UPDATE $table SET archived=? WHERE store=? AND $key=?",if(archive)1 else 0,actor.store,id)
            json("id" to id).also {log(op,at,id,"CATALOG_ARCHIVE_CHANGED",reason,snapshot,json("archived" to archive,"kind" to kind))}
        }
    }
    @Synchronized fun linkLegacySupply(op: String,id: String,supplierId: String,amount: Long?,reason: String): JSONObject {
        amount?.let {bounded(it)};nonblank(reason)
        return command("buy.write",op,json("kind" to "LEGACY_SUPPLY_LINK","id" to id,"supplier" to supplierId,"amount" to amount,"reason" to reason)) {at ->
            val source=supply(id)
            checkRule(one("SELECT supply FROM purchase_supply_details WHERE supply=?",id)==null,"SUPPLY_ALREADY_LINKED")
            checkRule(one("SELECT id FROM supplier_directory WHERE store=? AND id=? AND archived=0",actor.store,supplierId)!=null,"SUPPLIER_UNKNOWN_OR_ARCHIVED")
            write("INSERT INTO purchase_supply_details(supply,store,product,supplier_id,purchase_amount) VALUES(?,?,?,?,?)",id,actor.store,source.getValue("product"),supplierId,amount)
            json("supply" to id).also {log(op,at,id,"LEGACY_SUPPLY_LINKED",reason,mapJson(source),json("supplier" to supplierId,"purchaseAmount" to amount))}
        }
    }
    @Synchronized fun saveLotCommonCharge(op: String,lot: String,id: String,label: String,amount: Long,basis: String,revision: Long,reason: String): JSONObject {
        val clean=CatalogPolicy.label(label);bounded(amount);nonblank(reason)
        checkRule(basis in setOf("PURCHASE_VALUE","QUANTITY","CUSTOM"),"COST_WEIGHT_INVALID")
        return command("cost.write",op,json("kind" to "LOT_COMMON_CHARGE","lot" to lot,"id" to id,"label" to clean,"amount" to amount,"basis" to basis,"revision" to revision,"reason" to reason)) {at ->
            checkRule(one("SELECT id FROM lots WHERE store=? AND id=?",actor.store,lot)!=null,"LOT_STORE_CONFLICT")
            val old=one("SELECT * FROM lot_common_charges WHERE store=? AND lot=? AND id=?",actor.store,lot,id)
            checkRule((old?.get("revision")?.toLong() ?: -1)==revision,"REFERENCE_REVISION")
            val published=lotHasReceipts(lot)
            checkRule(!published || old==null,"LOT_CHARGE_FROZEN")
            if(old==null)write("INSERT INTO lot_common_charges VALUES(?,?,?,?,?,?,0,?,?)",actor.store,lot,id,clean,amount,basis,actor.id,at)
            else write("UPDATE lot_common_charges SET label=?,amount=?,basis=?,revision=revision+1,actor=?,at=? WHERE store=? AND lot=? AND id=?",clean,amount,basis,actor.id,at,actor.store,lot,id)
            if(published)reallocateLotCommonCharges(op,at,lot,reason,onlyCharge=id,allowReceived=true)
            else reallocateLotCommonCharges(op,at,lot,reason)
            json("lot" to lot,"charge" to id,"amount" to amount).also {log(op,at,id,"LOT_COMMON_CHARGE_SAVED",reason,old?.let(::mapJson) ?: json(),it)}
        }
    }
    /** Called inside the caller's transaction, after all new supplies exist. Never reallocates article-specific sources. */
    @Synchronized fun withdrawLotCharge(op: String,lot: String,id: String,revision: Long,reason: String): JSONObject {
        nonblank(reason)
        return command("cost.write",op,json("kind" to "LOT_CHARGE_WITHDRAWAL","lot" to lot,"charge" to id,"revision" to revision,"reason" to reason)) {at ->
            val previous=one("SELECT * FROM lot_common_charges WHERE store=? AND lot=? AND id=?",actor.store,lot,id) ?: error("LOT_CHARGE_UNKNOWN")
            checkRule(previous.getValue("revision")?.toLong()==revision,"REFERENCE_REVISION")
            val sources=rows("SELECT m.source FROM lot_charge_sources m WHERE m.store=? AND m.lot=? AND m.charge=? AND NOT EXISTS(SELECT 1 FROM cost_source_voids v WHERE v.store=m.store AND v.source=m.source)",actor.store,lot,id)
            sources.forEach {write("INSERT INTO cost_source_voids VALUES(?,?,?,?,?)",actor.store,it.getValue("source"),actor.id,at,reason)}
            if(sources.isEmpty() && scalar("SELECT COUNT(*) FROM lot_charge_sources WHERE store=? AND lot=? AND charge=?",actor.store,lot,id)==0L)
                write("DELETE FROM lot_common_charges WHERE store=? AND lot=? AND id=?",actor.store,lot,id)
            else write("UPDATE lot_common_charges SET amount=0,revision=revision+1,actor=?,at=? WHERE store=? AND lot=? AND id=?",actor.id,at,actor.store,lot,id)
            json("charge" to id,"removed" to true).also {log(op,at,id,"LOT_CHARGE_WITHDRAWN",reason,mapJson(previous),it)}
        }
    }
    private fun lotHasReceipts(lot: String): Boolean = scalar("SELECT COUNT(*) FROM supplies s JOIN lots l ON l.id=s.lot JOIN receipts r ON r.supply=s.id WHERE l.store=? AND l.id=?",actor.store,lot)>0
    private fun reallocateLotCommonCharges(op: String,at: String,lot: String,reason: String,allocationKey: String=op,
        onlyCharge: String?=null,allowReceived: Boolean=false) {
        if(!allowReceived && lotHasReceipts(lot))return
        val targets=rows("SELECT s.id,s.ordered,p.unit,d.purchase_amount FROM supplies s JOIN lots l ON l.id=s.lot JOIN products p ON p.id=s.product LEFT JOIN purchase_supply_details d ON d.supply=s.id AND d.store=l.store WHERE l.store=? AND s.lot=? ORDER BY s.id",actor.store,lot)
        val charges=rows("SELECT * FROM lot_common_charges WHERE store=? AND lot=? AND amount>0 ORDER BY id",actor.store,lot)
        charges.filter {onlyCharge==null || it["id"]==onlyCharge}.forEach {charge ->
            val chargeId=charge.getValue("id")!!
            val previous=rows("SELECT m.source FROM lot_charge_sources m WHERE m.store=? AND m.lot=? AND m.charge=? AND NOT EXISTS(SELECT 1 FROM cost_source_voids v WHERE v.store=m.store AND v.source=m.source)",actor.store,lot,chargeId)
            previous.forEach {old ->write("INSERT INTO cost_source_voids VALUES(?,?,?,?,?)",actor.store,old.getValue("source"),actor.id,at,reason)}
            if(targets.isNotEmpty()) {
                val basis=CostEngine.AllocationBasis.valueOf(charge.getValue("basis")!!)
                val allocation=CostEngine.allocate(charge.getValue("amount")!!.toLong(),basis,targets.map {row ->
                    val weight=when(basis) {
                        CostEngine.AllocationBasis.PURCHASE_VALUE -> CostEngine.Exact(row["purchase_amount"]?.toLong() ?: error("COST_PURCHASE_UNKNOWN"),1)
                        CostEngine.AllocationBasis.QUANTITY -> CostEngine.Exact(row.getValue("ordered")!!.toLong(),1)
                        else -> CostEngine.Exact.ONE
                    }
                    CostEngine.AllocationTarget(row.getValue("id")!!,if(basis==CostEngine.AllocationBasis.QUANTITY)row.getValue("unit")!! else LocaleSettingsHolder.currencyCode,weight)
                })
                val source="lotfee:"+UUID.nameUUIDFromBytes("$allocationKey:$chargeId".toByteArray(Charsets.UTF_8));val run="lotalloc:$source"
                val day=at.take(10)
                sourceInsert(actor.store,source,source,"DIRECT",charge.getValue("label")!!,charge.getValue("amount")!!.toLong(),day,day,null,at,reason)
                write("INSERT INTO lot_charge_sources VALUES(?,?,?,?)",actor.store,lot,chargeId,source)
                write("INSERT INTO cost_direct_runs VALUES(?,?,?,?,?,?,?,0,?,?,?)",actor.store,run,source,basis.name,LocaleSettingsHolder.currencyCode,json("lot" to lot).toString(),"LARGEST_REMAINDER_STABLE_ID",actor.id,at,reason)
                allocation.shares.forEach {(supply,share) ->
                    val exact=allocation.exactShares.getValue(supply)
                    write("INSERT INTO cost_direct_shares VALUES(?,?,?,?,?,?)",actor.store,run,supply,share,exact.numerator.toString(),exact.denominator.toString())
                }
                write("UPDATE cost_direct_runs SET sealed=1 WHERE store=? AND id=?",actor.store,run)
                log(op,at,lot,if(onlyCharge==null)"LOT_COMMON_CHARGES_REALLOCATED" else "LOT_LATE_CHARGE_ALLOCATED",reason,json(),json("charge" to chargeId,"shares" to JSONObject(allocation.shares)))
            }
        }
    }

    @Synchronized fun editPurchaseLot(op: String,id: String,label: String,notes: String?,reason: String): JSONObject {
        val clean=CatalogPolicy.label(label);nonblank(reason)
        return command("buy.write",op,json("kind" to "LOT_EDIT","id" to id,"label" to clean,"notes" to notes,"reason" to reason)) {at ->
            checkRule(one("SELECT id FROM lots WHERE id=? AND store=?",id,actor.store)!=null,"LOT_STORE_CONFLICT")
            val before=one("SELECT * FROM purchase_lot_details WHERE store=? AND lot=?",actor.store,id)
            if(before==null)write("INSERT INTO purchase_lot_details(store,lot,label,mode,notes) VALUES(?,?,?,'UNKNOWN',?)",actor.store,id,clean,CatalogPolicy.optionalLabel(notes))
            else write("UPDATE purchase_lot_details SET label=?,notes=? WHERE store=? AND lot=?",clean,CatalogPolicy.optionalLabel(notes),actor.store,id)
            json("lot" to id).also {log(op,at,id,"PURCHASE_LOT_UPDATED",reason,before?.let(::mapJson) ?: json(),json("label" to clean,"notes" to notes))}
        }
    }
    @Synchronized fun createPurchase(op: String,id: String,lot: String,lotLabel: String,mode: String,sku: String,supplierId: String,invoice: String,parts: List<PurchaseNativeInput>,purchaseAmount: Long?,expiry: String?,direct: ReceiptInput?,reason: String): JSONObject {
        listOf(id,lot,lotLabel,invoice,reason).forEach(::nonblank);checkRule(mode in setOf("DIRECT","TRACKED"),"PURCHASE_MODE_INVALID")
        checkRule((mode=="DIRECT")== (direct!=null),"PURCHASE_RECEIPT_REQUIRED")
        val frozen=parts.toList();purchaseAmount?.let {bounded(it)};expiry?.let {LocalDate.parse(it)}
        val payload=json("kind" to "PURCHASE","id" to id,"lot" to lot,"label" to lotLabel,"mode" to mode,"sku" to sku,"supplier" to supplierId,"invoice" to invoice,"parts" to JSONArray(frozen.map {json("qty" to it.quantity,"pack" to it.packagingId)}),"amount" to purchaseAmount,"expiry" to expiry,"direct" to direct?.let {json("received" to it.received,"accepted" to it.accepted,"refused" to it.refused,"pending" to it.pending)},"reason" to reason)
        return command("buy.write",op,payload) {at ->
            purchaseRows(op,at,id,lot,lotLabel,mode,sku,supplierId,invoice,frozen,purchaseAmount,expiry,direct,reason)
        }
    }
    private fun purchaseRows(op: String,at: String,id: String,lot: String,lotLabel: String,mode: String,sku: String,supplierId: String,invoice: String,frozen: List<PurchaseNativeInput>,purchaseAmount: Long?,expiry: String?,direct: ReceiptInput?,reason: String,reallocate: Boolean=true): JSONObject {
            nonblank(lot)
            val item=catalogItem(sku,true)
            val supplier=one("SELECT * FROM supplier_directory WHERE store=? AND id=? AND archived=0",actor.store,supplierId) ?: error("SUPPLIER_UNKNOWN_OR_ARCHIVED")
            val snapshots=frozen.map {input ->
                val p=one("SELECT * FROM catalog_packaging WHERE store=? AND id=? AND product=? AND archived=0",actor.store,input.packagingId,sku) ?: error("PACKAGING_UNKNOWN_OR_ARCHIVED")
                val conversion=CatalogPolicy.Packaging(p.getValue("id")!!,sku,p.getValue("base_unit")!!,p.getValue("numerator")!!.toLong(),p.getValue("denominator")!!.toLong(),CatalogPolicy.ConversionKind.valueOf(p.getValue("kind")!!))
                Triple(CatalogPolicy.NativePart(input.quantity,p.getValue("label")!!,conversion),p.getValue("revision")!!.toInt(),p)
            }
            val converted=CatalogPolicy.convert(sku,item.getValue("base_unit")!!,snapshots.map {it.first})
            // An estimate is displayed as an estimate; it is never accepted as deterministic stock.
            val ordered=converted.stockQuantityMilli()
            val prior=one("SELECT store FROM lots WHERE id=?",lot)
            checkRule(prior==null || prior["store"]==actor.store,"LOT_STORE_CONFLICT")
            if(prior==null) {write("INSERT INTO lots VALUES(?,?)",lot,actor.store);assignReference("LOT",lot,actor.store,at)}
            val detail=one("SELECT mode FROM purchase_lot_details WHERE store=? AND lot=?",actor.store,lot)
            if(detail==null)write("INSERT INTO purchase_lot_details(store,lot,label,mode,ordered_at) VALUES(?,?,?,?,?)",actor.store,lot,lotLabel,if(prior==null)mode else "UNKNOWN",at)
            else if(detail["mode"]!=mode && detail["mode"]!="MIXED" && detail["mode"]!="UNKNOWN")write("UPDATE purchase_lot_details SET mode='MIXED' WHERE store=? AND lot=?",actor.store,lot)
            val nativeQty=frozen.joinToString(" + ") {it.quantity}
            val nativePack=snapshots.joinToString(" + ") {it.first.enteredPackaging}
            write("INSERT INTO supplies VALUES(?,?,?,?,?,?,?,?,?)",id,lot,sku,supplier.getValue("name"),invoice,nativeQty,nativePack,ordered,expiry)
            write("INSERT INTO purchase_supply_details(supply,store,product,supplier_id,mode,purchase_amount) VALUES(?,?,?,?,?,?)",id,actor.store,sku,supplierId,mode,purchaseAmount)
            snapshots.forEachIndexed {index,(native,revision,_) ->
                val p=native.conversion
                write("INSERT INTO purchase_native_parts(supply,position,entered_quantity,entered_packaging,packaging_id,packaging_revision,base_unit,numerator,denominator,kind) VALUES(?,?,?,?,?,?,?,?,?,?)",id,index,native.enteredQuantity,native.enteredPackaging,p.id,revision,p.baseUnit,p.numerator,p.denominator,p.kind.name)
            }
            if(reallocate)reallocateLotCommonCharges(op,at,lot,reason,"$op:$id")
            if(direct!=null) {
                auth("receive.validate")
                if(direct.received>0)CatalogPolicy.receipt(ordered,0,direct.received,direct.accepted,direct.refused,direct.pending)
                else checkRule(direct.received==0L && direct.accepted==0L && direct.refused==0L && direct.pending==0L,"RECEIPT_PARTITION_INVALID")
                if(direct.received>0)recordReceipt(op,at,id,direct.received,direct.accepted,direct.refused,direct.pending,reason)
            }

            return json("supply" to id,"ordered" to ordered,"lot" to lot,"lotReference" to referenceOf("LOT",lot,actor.store)).also {log(op,at,id,"SUPPLY_CREATED",reason,json(),json("product" to sku,"supplier" to supplierId,"ordered" to ordered,"lotReference" to referenceOf("LOT",lot,actor.store),"nativeParts" to JSONArray(snapshots.map {json("quantity" to it.first.enteredQuantity,"packaging" to it.first.enteredPackaging)}),"purchaseAmount" to purchaseAmount,"mode" to mode))}
    }

    @Synchronized fun createVariantPurchase(op: String,id: String,lot: String,lotLabel: String,mode: String,draft: VariantDraft,supplierId: String,invoice: String,parts: List<PurchaseNativeInput>,purchaseAmount: Long?,expiry: String?,direct: ReceiptInput?,reason: String): JSONObject {
        listOf(id,lot,lotLabel,invoice,reason).forEach(::nonblank)
        checkRule(mode in setOf("DIRECT","TRACKED") && ((mode=="DIRECT")==(direct!=null)),"PURCHASE_MODE_INVALID")
        purchaseAmount?.let {bounded(it)};expiry?.let {LocalDate.parse(it)}
        val frozen=parts.toList();val attrs=draft.attributes.toMap()
        val payload=json("kind" to "VARIANT_FIRST_PURCHASE","id" to id,"lot" to lot,"label" to lotLabel,"mode" to mode,"sku" to draft.sku,"family" to draft.family,"attributes" to JSONObject(attrs),"price" to draft.price,"supplier" to supplierId,"invoice" to invoice,"parts" to JSONArray(frozen.map {json("qty" to it.quantity,"pack" to it.packagingId)}),"amount" to purchaseAmount,"expiry" to expiry,"direct" to direct?.let {json("received" to it.received,"accepted" to it.accepted,"refused" to it.refused,"pending" to it.pending)},"reason" to reason)
        return command("buy.write",op,payload) {at ->
            auth("catalog.write")
            insertVariant(op,at,draft.sku,draft.family,attrs,draft.price)
            purchaseRows(op,at,id,lot,lotLabel,mode,draft.sku,supplierId,invoice,frozen,purchaseAmount,expiry,direct,reason)
        }
    }
    private fun purchaseOrder(id: String): Map<String,String?> = one("SELECT * FROM purchase_orders WHERE id=? AND store=?",id,actor.store) ?: error("ORDER_UNKNOWN")
    /** (commandé, reçu) en milli-unités par ligne de la commande, pour l'état de réception dérivé. */
    private fun orderLineQuantities(orderId: String): List<Pair<Long,Long>> =
        rows("SELECT s.ordered,COALESCE((SELECT SUM(r.received) FROM receipts r WHERE r.supply=s.id),0) received FROM purchase_order_lines l JOIN supplies s ON s.id=l.supply WHERE l.order_id=? ORDER BY s.rowid",orderId)
            .map {it.getValue("ordered")!!.toLong() to it.getValue("received")!!.toLong()}
    private fun orderPendingDecision(orderId: String): Long =
        scalar("SELECT COALESCE(SUM(m.qty),0) FROM purchase_order_lines l JOIN movements m ON m.supply=l.supply AND m.store=? AND m.bucket='TO_DECIDE' WHERE l.order_id=?",actor.store,orderId)

    /**
     * VF-3 — Commande multi-produits (Master §20.1, parcours « commander et
     * suivre ») : un seul geste crée l'en-tête de commande et toutes ses
     * lignes, chez un seul fournisseur. Chaque ligne est créée par le même
     * code que l'achat simple suivi (purchaseRows) : conversions, lots et
     * historique natif restent identiques, la réception ne change pas.
     */
    /** Achat groupé de variantes issues du constructeur graphique : un lot et un fournisseur, N variantes, chacune avec ses propres conditionnements/quantités. */
    @Synchronized fun createVariantPurchases(op: String,lot: String,lotLabel: String,mode: String,lines: List<MultiVariantPurchaseInput>,supplierId: String,invoice: String,purchaseAmount: Long?,expiry: String?,reason: String): JSONObject {
        checkRule(lines.isNotEmpty() && lines.size<=100,"ORDER_LINES_INVALID")
        lines.forEach { line -> CatalogPolicy.variantKey(line.draft.attributes);nonblank(line.supply);checkRule(line.parts.isNotEmpty(),"PURCHASE_PARTS_EMPTY") }
        val payload=json("kind" to "MULTI_VARIANT_PURCHASE","lot" to lot,"count" to lines.size,"supplier" to supplierId)
        return command("buy.write",op,payload) {at ->
            checkRule(one("SELECT id FROM supplier_directory WHERE store=? AND id=? AND archived=0",actor.store,supplierId)!=null,"SUPPLIER_UNKNOWN_OR_ARCHIVED")
            lines.forEachIndexed {index,line ->
                val draft=line.draft
                write("INSERT INTO catalog_items(product,store,family,attributes,price_override,archived) VALUES(?,?,?,?,?,0)",draft.sku,actor.store,draft.family,JSONObject(draft.attributes).toString(),draft.price)
                line.packagingSetups.forEach {setup ->
                    checkRule(setup.numerator>0 && setup.denominator>0,"PACKAGING_RATIO");val clean=CatalogPolicy.label(setup.label)
                    write("INSERT INTO catalog_packaging(id,store,product,label,format_label,base_unit,numerator,denominator,kind) VALUES(?,?,?,?,?,?,?,?,?)",setup.id,actor.store,draft.sku,clean,null,draft.baseUnit,setup.numerator,setup.denominator,"DETERMINISTIC")
                    write("INSERT OR IGNORE INTO reference_choices VALUES(?,?,?,?,1,0,?,?)",actor.store,"FORMAT","",clean,actor.id,at)
                }
                line.salePackagingIds.distinct().forEach {packId ->
                    checkRule(one("SELECT id FROM catalog_packaging WHERE store=? AND id=? AND product=? AND kind='DETERMINISTIC' AND archived=0",actor.store,packId,draft.sku)!=null,"PACKAGING_NOT_DETERMINISTIC")
                    write("INSERT OR REPLACE INTO reference_choices VALUES(?,?,?,?,1,0,?,?)",actor.store,"VALUE","@SALE_PACK",packId,actor.id,at)
                }
                purchaseRows(op,at,line.supply,lot,lotLabel,mode,draft.sku,supplierId,invoice,line.parts,purchaseAmount,expiry,null,reason)
                log(op,at,draft.sku,"VARIANT_CREATED",reason,json(),json("family" to draft.family,"attributes" to JSONObject(draft.attributes),"batchIndex" to index))
            }
            json("lot" to lot,"variants" to lines.size,"supplies" to org.json.JSONArray(lines.map {it.supply}))
        }
    }

    @Synchronized fun createPurchaseOrder(op: String,orderId: String,supplierId: String,invoice: String,expectedAt: String?,lines: List<PurchaseOrderLineInput>,reason: String): JSONObject {
        nonblank(orderId);nonblank(reason)
        val cleanInvoice=invoice.ifBlank {"Sans facture pour le moment"};nonblank(cleanInvoice)
        checkRule(lines.size in 1..50,"ORDER_LINES_INVALID")
        checkRule(lines.map {it.supply}.distinct().size==lines.size,"ORDER_LINE_DUPLICATE")
        checkRule(lines.map {it.lot}.distinct().size==lines.size,"ORDER_LOT_DUPLICATE")
        val expected=expectedAt?.takeIf {it.isNotBlank()}?.also {LocalDate.parse(it)}
        lines.forEach {line -> listOf(line.supply,line.lot,line.lotLabel).forEach(::nonblank);line.purchaseAmount?.let {bounded(it)};line.expiry?.let {LocalDate.parse(it)}}
        val frozen=lines.toList()
        val payload=json("kind" to "PURCHASE_ORDER","id" to orderId,"supplier" to supplierId,"invoice" to cleanInvoice,"expectedAt" to expected,"reason" to reason,
            "lines" to JSONArray(frozen.map {line -> json("supply" to line.supply,"lot" to line.lot,"label" to line.lotLabel,"sku" to line.sku,"amount" to line.purchaseAmount,"expiry" to line.expiry,"parts" to JSONArray(line.parts.map {json("qty" to it.quantity,"pack" to it.packagingId)}))}))
        return command("buy.write",op,payload) {at ->
            checkRule(one("SELECT id FROM supplier_directory WHERE store=? AND id=? AND archived=0",actor.store,supplierId)!=null,"SUPPLIER_UNKNOWN_OR_ARCHIVED")
            write("INSERT INTO purchase_orders(id,store,supplier_id,invoice,status,ordered_at,expected_at,actor) VALUES(?,?,?,?,?,?,?,?)",orderId,actor.store,supplierId,cleanInvoice,OrderPolicy.ORDERED,at,expected,actor.id)
            val reference=assignReference("CMD",orderId,actor.store,at)
            frozen.forEach {line ->
                purchaseRows(op,at,line.supply,line.lot,line.lotLabel,"TRACKED",line.sku,supplierId,cleanInvoice,line.parts,line.purchaseAmount,line.expiry,null,reason)
                write("INSERT INTO purchase_order_lines VALUES(?,?)",orderId,line.supply)
            }
            json("order" to orderId,"reference" to reference,"supplies" to JSONArray(frozen.map {it.supply}),"lines" to frozen.size).also {
                log(op,at,orderId,"PURCHASE_ORDER_CREATED",reason,json(),json("supplier" to supplierId,"reference" to reference,"lines" to frozen.size,"expectedAt" to expected,"invoice" to cleanInvoice))
            }
        }
    }

    /**
     * Transition du cycle de vie (§20.1) : geste explicite, journalisé.
     * Les gardes métier vivent ici : annulation seulement sans aucune
     * réception ; clôture seulement réception complète et plus rien
     * « à décider » — l'état de réception reste dérivé des lignes réelles.
     */
    @Synchronized fun setPurchaseOrderStatus(op: String,orderId: String,target: String,reason: String): JSONObject {
        nonblank(reason);checkRule(target in setOf(OrderPolicy.CONFIRMED,OrderPolicy.SHIPPED,OrderPolicy.IN_TRANSIT,OrderPolicy.CLOSED,OrderPolicy.CANCELLED),"ORDER_STATUS_INVALID")
        return command("buy.write",op,json("kind" to "ORDER_STATUS","id" to orderId,"target" to target,"reason" to reason)) {at ->
            val order=purchaseOrder(orderId);val from=order.getValue("status")!!
            checkRule(OrderPolicy.canTransition(from,target),"ORDER_TRANSITION_INVALID")
            val quantities=orderLineQuantities(orderId)
            if(target==OrderPolicy.CANCELLED)checkRule(quantities.all {it.second==0L},"ORDER_HAS_RECEIPTS")
            if(target==OrderPolicy.CLOSED) {
                checkRule(OrderPolicy.receptionState(quantities)==OrderPolicy.RECEPTION_FULL,"ORDER_NOT_FULLY_RECEIVED")
                checkRule(orderPendingDecision(orderId)==0L,"ORDER_PENDING_DECISION")
            }
            write("UPDATE purchase_orders SET status=?,revision=revision+1 WHERE id=? AND store=?",target,orderId,actor.store)
            json("order" to orderId,"status" to target).also {log(op,at,orderId,"ORDER_STATUS_CHANGED",reason,json("status" to from),it)}
        }
    }

    /** Annulation partielle (§20.1) : le reste non reçu ne viendra plus ; la commande se clôt sur ce qui a été reçu. */
    @Synchronized fun cancelPurchaseOrderRemainder(op: String,orderId: String,reason: String,expectedRevision:Long?=null): JSONObject {
        nonblank(reason)
        return command("buy.write",op,json("kind" to "ORDER_CANCEL_REMAINDER","id" to orderId,"reason" to reason).apply {if(expectedRevision!=null)put("revision",expectedRevision)}) {at ->
            val order=purchaseOrder(orderId);val from=order.getValue("status")!!
            checkRule(expectedRevision==null || order.getValue("revision")!!.toLong()==expectedRevision,"ORDER_PREVIEW_STALE")
            checkRule(from in OrderPolicy.ACTIVE,"ORDER_NOT_ACTIVE")
            val quantities=orderLineQuantities(orderId)
            checkRule(quantities.any {it.second>0},"ORDER_NOTHING_RECEIVED")
            checkRule(quantities.any {it.second<it.first},"ORDER_NOTHING_REMAINS")
            checkRule(orderPendingDecision(orderId)==0L,"ORDER_PENDING_DECISION")
            val detail=rows("SELECT s.id,s.ordered,p.purchase_amount,COALESCE((SELECT SUM(r.received) FROM receipts r WHERE r.supply=s.id),0) received FROM purchase_order_lines l JOIN supplies s ON s.id=l.supply LEFT JOIN purchase_supply_details p ON p.supply=s.id AND p.store=? WHERE l.order_id=? ORDER BY s.rowid",actor.store,orderId)
            val advances=scalar("SELECT COALESCE(-SUM(e.amount),0) FROM supplier_advance_orders a JOIN supplier_account_entries e ON e.id=a.entry WHERE a.order_id=? AND e.store=?",orderId,actor.store)
            val frozenLines=detail.map {line ->
                val ordered=line.getValue("ordered")!!.toLong();val received=line.getValue("received")!!.toLong()
                json("supply" to line.getValue("id"),"ordered" to ordered,"received" to received,"cancelled" to (ordered-received).coerceAtLeast(0),"purchaseAmount" to line["purchase_amount"]?.toLongOrNull())
            }
            write("UPDATE purchase_orders SET status=?,rest_cancelled=1,revision=revision+1 WHERE id=? AND store=?",OrderPolicy.CLOSED,orderId,actor.store)
            json("order" to orderId,"status" to OrderPolicy.CLOSED,"restCancelled" to true,"lines" to JSONArray(frozenLines),"advancesPreserved" to advances,"automaticRefund" to false).also {log(op,at,orderId,"ORDER_REMAINDER_CANCELLED",reason,json("status" to from),it)}
        }
    }

    /** Litige (§20.1) : signalement indépendant du statut, levé explicitement ; chaque changement est journalisé. */
    @Synchronized fun setPurchaseOrderDispute(op: String,orderId: String,disputed: Boolean,reason: String): JSONObject {
        nonblank(reason)
        return command("buy.write",op,json("kind" to "ORDER_DISPUTE","id" to orderId,"disputed" to disputed,"reason" to reason)) {at ->
            val order=purchaseOrder(orderId)
            checkRule(order.getValue("status")!=OrderPolicy.CANCELLED,"ORDER_NOT_ACTIVE")
            checkRule((order.getValue("disputed")=="1")!=disputed,"ORDER_DISPUTE_UNCHANGED")
            write("UPDATE purchase_orders SET disputed=?,revision=revision+1 WHERE id=? AND store=?",if(disputed)1 else 0,orderId,actor.store)
            json("order" to orderId,"disputed" to disputed).also {log(op,at,orderId,if(disputed)"ORDER_DISPUTE_RAISED" else "ORDER_DISPUTE_CLEARED",reason,json("disputed" to (order.getValue("disputed")=="1")),it)}
        }
    }

    /** Correction de la date d'arrivée attendue et/ou du n° de facture de la commande (le délai réel s'apprend en route). */
    @Synchronized fun updatePurchaseOrder(op: String,orderId: String,expectedAt: String?,invoice: String?,reason: String): JSONObject {
        nonblank(reason);expectedAt?.takeIf {it.isNotBlank()}?.let {LocalDate.parse(it)}
        return command("buy.write",op,json("kind" to "ORDER_UPDATE","id" to orderId,"expectedAt" to expectedAt,"invoice" to invoice,"reason" to reason)) {at ->
            val order=purchaseOrder(orderId)
            checkRule(order.getValue("status") in OrderPolicy.ACTIVE,"ORDER_NOT_ACTIVE")
            val newExpected=if(expectedAt==null)order["expected_at"] else expectedAt.takeIf {it.isNotBlank()}
            val newInvoice=if(invoice==null)order["invoice"] else nonblank(invoice)
            write("UPDATE purchase_orders SET expected_at=?,invoice=?,revision=revision+1 WHERE id=? AND store=?",newExpected,newInvoice,orderId,actor.store)
            json("order" to orderId,"expectedAt" to newExpected,"invoice" to newInvoice).also {log(op,at,orderId,"ORDER_UPDATED",reason,mapJson(order),it)}
        }
    }

    @Synchronized fun addProduct(op: String,id: String,name: String,unit: String,price: Long): JSONObject {
        listOf(id,name,unit).forEach(::nonblank);bounded(price)
        return command("catalog.write",op,JSONArray(listOf(id,name,unit,price))) { at ->
            write("INSERT INTO products VALUES(?,?,?,?)",id,name.trim(),unit.trim(),price)
            val family="legacy:"+actor.store.toByteArray().joinToString("") {"%02X".format(it)}+":"+id.toByteArray().joinToString("") {"%02X".format(it)}
            write("INSERT INTO catalog_families(id,store,name,base_unit,default_price) VALUES(?,?,?,?,?)",family,actor.store,name.trim(),unit.trim(),price)
            write("INSERT INTO catalog_items(store,product,family,variant_key,attributes) VALUES(?,?,?,'','{}')",actor.store,id,family)
            write("INSERT INTO catalog_packaging(id,store,product,label,base_unit,numerator,denominator,kind) VALUES(?,?,?,?,?,1,1,'DETERMINISTIC')","unit:"+id,actor.store,id,unit.trim(),unit.trim())
            json("product" to id).also { log(op,at,id,"PRODUCT_CREATED","Création du produit",json(),it) }
        }
    }
    @Synchronized fun addSupply(op: String,id: String,lot: String,product: String,supplier: String,invoice: String,nativeQty: String,pack: String,ordered: Long,expiry: String?): JSONObject {
        listOf(id,lot,product,supplier,invoice,nativeQty,pack).forEach(::nonblank);bounded(ordered,true);expiry?.let { LocalDate.parse(it) }
        return command("buy.write",op,JSONArray(listOf(id,lot,product,supplier,invoice,nativeQty,pack,ordered,expiry))) { at ->
            checkRule(one("SELECT p.id FROM products p WHERE p.id=? AND (EXISTS(SELECT 1 FROM audit a WHERE a.object_id=p.id AND a.store=? AND a.event='PRODUCT_CREATED') OR EXISTS(SELECT 1 FROM supplies s JOIN lots l ON l.id=s.lot WHERE s.product=p.id AND l.store=?))",product,actor.store,actor.store)!=null,"PRODUCT_UNKNOWN_OR_FORBIDDEN")
            catalogItem(product,true)
            val prior=one("SELECT * FROM lots WHERE id=?",lot);checkRule(prior==null || prior["store"]==actor.store,"LOT_STORE_CONFLICT")
            if(prior==null) {write("INSERT INTO lots VALUES(?,?)",lot,actor.store);assignReference("LOT",lot,actor.store,at)}
            write("INSERT INTO supplies VALUES(?,?,?,?,?,?,?,?,?)",id,lot,product,supplier,invoice,nativeQty,pack,ordered,expiry)
            json("supply" to id,"lotReference" to referenceOf("LOT",lot,actor.store)).also { log(op,at,id,"SUPPLY_CREATED","Approvisionnement déclaré",json(),it) }
        }
    }
    private fun supply(id: String): Map<String,String?> = one("SELECT s.*,p.name,p.unit,p.price FROM supplies s JOIN lots l ON l.id=s.lot JOIN products p ON p.id=s.product WHERE s.id=? AND l.store=?",id,actor.store)?.let {raw ->
        val item=one("SELECT i.attributes,COALESCE(i.price_override,f.default_price) effective_price,f.name,f.base_unit FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.product=?",actor.store,raw.getValue("product")!!)
        if(item==null)raw else {
            val attrs=JSONObject(item.getValue("attributes")!!)
            val suffix=attrs.keys().asSequence().sorted().joinToString(" · ") {attrs.getString(it)}
            raw+mapOf("name" to (item.getValue("name")!!+if(suffix.isBlank())"" else " · $suffix"),"unit" to item.getValue("base_unit"),"price" to item.getValue("effective_price"))
        }
    }?.let {presentation ->
        val unit=one("SELECT * FROM sector_unit_current WHERE supply=? AND store=?",id,actor.store)
        if(unit==null)presentation else presentation+mapOf("price" to (unit["price"] ?: presentation["price"]),"name" to (presentation["name"]+" · "+listOfNotNull(unit["imei"],unit["serial"]).joinToString(" / ").ifBlank {"Unité N/A · "+id.take(8)}))
    } ?: error("SUPPLY_UNKNOWN_OR_FORBIDDEN")
    private fun stock(id: String,bucket: String="AVAILABLE")=scalar("SELECT COALESCE(SUM(qty),0) FROM movements WHERE supply=? AND store=? AND bucket=?",id,actor.store,bucket)
    @Synchronized fun receive(op: String,id: String,received: Long,accepted: Long,refused: Long,pending: Long,reason: String): JSONObject {
        bounded(received,true);listOf(accepted,refused,pending).forEach { bounded(it) };nonblank(reason)
        checkRule(received==Math.addExact(Math.addExact(accepted,refused),pending),"RECEIPT_PARTITION_INVALID")
        return command("receive.validate",op,JSONArray(listOf(id,received,accepted,refused,pending,reason))) { at ->
            recordReceipt(op,at,id,received,accepted,refused,pending,reason)
        }
    }
    private fun recordReceipt(op: String,at: String,id: String,received: Long,accepted: Long,refused: Long,pending: Long,reason: String): JSONObject {
            checkRule(one("SELECT child FROM sector_splits WHERE child=?",id)==null && one("SELECT supply FROM sector_productions WHERE supply=?",id)==null,"SECTOR_INTERNAL_SUPPLY_ALREADY_STOCKED")
            val s=supply(id);val prior=scalar("SELECT COALESCE(SUM(received),0) FROM receipts WHERE supply=?",id)
            checkRule(Math.addExact(prior,received)<=s.getValue("ordered")!!.toLong(),"OVER_RECEIPT")
            if(accepted>0)checkRule(s["expiry"]==null || !LocalDate.parse(s["expiry"]).isBefore(LocalDate.now()),"EXPIRED_NOT_SELLABLE")
            val rid=newId();write("INSERT INTO receipts VALUES(?,?,?,?,?,?,?)",rid,op,id,received,accepted,refused,pending)
            val reference=assignReference("REC",rid,actor.store,at)
            listOf("AVAILABLE" to accepted,"TO_DECIDE" to pending).filter { it.second>0 }.forEach { (bucket,q) ->
                write("INSERT INTO movements VALUES(?,?,?,?,?,?,?)",newId(),op,actor.store,id,bucket,q,reason)
            }
            return json("receipt" to rid,"reference" to reference,"accepted" to accepted,"pending" to pending).also { log(op,at,id,"RECEIPT_VALIDATED",reason,json(),it) }
    }
    @Synchronized fun resolvePending(op: String,id: String,accepted: Long,refused: Long,reason: String): JSONObject {
        bounded(accepted);bounded(refused);nonblank(reason)
        val quantity=bounded(Math.addExact(accepted,refused),true)
        return command("receive.validate",op,JSONArray(listOf("RESOLVE_PENDING",id,accepted,refused,reason))) { at ->
            val item=supply(id)
            val before=stock(id,"TO_DECIDE")
            val reservedForRisks=scalar("SELECT COALESCE(SUM(r.quantity-COALESCE((SELECT SUM(d.quantity) FROM stock_risk_decisions d WHERE d.risk=r.id),0)),0) FROM stock_risks r WHERE r.store=? AND r.supply=?",actor.store,id)
            checkRule(quantity<=before-reservedForRisks,"PENDING_QUANTITY_EXCEEDED")
            if(accepted>0)checkRule(item["expiry"]==null || !LocalDate.parse(item["expiry"]).isBefore(LocalDate.now()),"EXPIRED_NOT_SELLABLE")
            write("INSERT INTO movements VALUES(?,?,?,?,?,?,?)",newId(),op,actor.store,id,"TO_DECIDE",-quantity,reason)
            if(accepted>0)write("INSERT INTO movements VALUES(?,?,?,?,?,?,?)",newId(),op,actor.store,id,"AVAILABLE",accepted,reason)
            json("supply" to id,"accepted" to accepted,"refused" to refused,"pending" to (before-quantity)).also {
                log(op,at,id,"PENDING_RESOLVED",reason,json("pending" to before),it)
            }
        }
    }
    @Synchronized fun countStock(op: String,id: String,expected: Long,counted: Long,reason: String): JSONObject {
        bounded(expected);bounded(counted);nonblank(reason)
        return command("stock.count",op,JSONArray(listOf("STOCK_COUNT",id,expected,counted,reason))) { at ->
            val item=supply(id)
            val current=stock(id)
            checkRule(current==expected,"STOCK_CHANGED_RECOUNT_REQUIRED")
            val delta=Math.subtractExact(counted,current)
            if(delta>0)checkRule(item["expiry"]==null || !LocalDate.parse(item["expiry"]).isBefore(LocalDate.now()),"EXPIRED_NOT_SELLABLE")
            if(delta!=0L)auth("stock.risk.decide")
            if(delta!=0L)write("INSERT INTO movements VALUES(?,?,?,?,?,?,?)",newId(),op,actor.store,id,"AVAILABLE",delta,reason)
            if(delta<0) {stockMove(op,actor.store,id,"TO_DECIDE",-delta,reason);riskInsert(op,at,newId(),actor.store,id,-delta,"SUSPECTED_LOSS","AVAILABLE",null,reason)}
            json("supply" to id,"before" to current,"counted" to counted,"difference" to delta).also {
                log(op,at,id,"STOCK_COUNT_VALIDATED",reason,json("available" to current),it)
            }
        }
    }
    private fun movementRevision(id: String)=scalar("SELECT COALESCE(MAX(rowid),0) FROM movements WHERE store=? AND supply=?",actor.store,id)
    private fun inventoryRow(id: String)=one("SELECT * FROM inventory_sessions WHERE id=? AND store=? AND actor=?",id,actor.store,actor.id) ?: error("INVENTORY_UNKNOWN_OR_FORBIDDEN")
    @Synchronized fun inventories(): List<JSONObject> {
        auth("stock.count");return rows("SELECT id,title,status,revision,created,updated FROM inventory_sessions WHERE store=? AND actor=? ORDER BY rowid DESC LIMIT 100",actor.store,actor.id).map { JSONObject(it) }
    }
    @Synchronized fun inventory(id: String): JSONObject {
        auth("stock.count")
        db.beginTransactionNonExclusive()
        try {
            val row=inventoryRow(id)
            val lines=JSONArray(row.getValue("payload")!!)
            var missing=0;var conflicts=0;var changed=0;var unchanged=0;var expiredSurplus=0
            lines.objects().forEach { line ->
                val sid=line.getString("supply");val current=stock(sid);val revision=movementRevision(sid)
                val conflict=revision!=line.getLong("movementRevision") || current!=line.getLong("expected")
                val counted=if(line.isNull("counted"))null else line.getLong("counted")
                val delta=counted?.let { Math.subtractExact(it,line.getLong("expected")) }
                val expiry=supply(sid)["expiry"]
                val blocked=delta!=null && delta>0 && expiry!=null && LocalDate.parse(expiry).isBefore(LocalDate.now())
                line.put("currentAvailable",current).put("currentMovementRevision",revision).put("stockChanged",conflict)
                    .put("difference",delta ?: JSONObject.NULL).put("expiredSurplus",blocked)
                if(counted==null)missing++ else if(delta==0L)unchanged++ else changed++
                if(conflict)conflicts++
                if(blocked)expiredSurplus++
            }
            val draft=row["status"]=="DRAFT"
            val result=JSONObject(row).put("lines",lines).put("review",json(
                "missing" to missing,"conflicts" to conflicts,"changed" to changed,"unchanged" to unchanged,
                "expiredSurplus" to expiredSurplus,"ready" to (draft && lines.length()>0 && missing==0 && conflicts==0 && expiredSurplus==0)))
            result.remove("payload");db.setTransactionSuccessful();return result
        } finally { db.endTransaction() }
    }
    @Synchronized fun startInventory(op: String,id: String,title: String,ids: List<String>): JSONObject {
        nonblank(id);nonblank(title);checkRule(ids.size in 1..100 && ids.distinct().size==ids.size,"INVENTORY_SCOPE_INVALID")
        return command("stock.count",op,JSONArray(listOf("INVENTORY_START",id,title,JSONArray(ids)))) { at ->
            val lines=ids.map { sid ->
                val item=supply(sid)
                json("supply" to sid,"name" to item["name"],"unit" to item["unit"],"expected" to stock(sid),"movementRevision" to movementRevision(sid),"counted" to JSONObject.NULL,"reason" to "")
            }
            write("INSERT INTO inventory_sessions VALUES(?,?,?,?,?,?,?,?,?,?)",id,actor.store,actor.id,title,"DRAFT",JSONArray(lines).toString(),0L,at,at,null)
            json("inventory" to id).also { log(op,at,id,"INVENTORY_STARTED",title,json(),json("lines" to ids.size)) }
        }
    }
    @Synchronized fun saveInventoryLine(op: String,id: String,revision: Long,sid: String,counted: Long,reason: String): JSONObject {
        bounded(counted);bounded(revision);nonblank(reason)
        return command("stock.count",op,JSONArray(listOf("INVENTORY_LINE",id,revision,sid,counted,reason))) { at ->
            val row=inventoryRow(id);checkRule(row["status"]=="DRAFT","INVENTORY_CLOSED")
            checkRule(row.getValue("revision")!!.toLong()==revision,"INVENTORY_DRAFT_CHANGED")
            val lines=JSONArray(row.getValue("payload")!!);val line=lines.objects().firstOrNull { it.getString("supply")==sid } ?: error("INVENTORY_LINE_UNKNOWN")
            val before=json("counted" to line.opt("counted"),"reason" to line.optString("reason"))
            line.put("counted",counted).put("reason",reason)
            write("UPDATE inventory_sessions SET payload=?,revision=revision+1,updated=? WHERE id=?",lines.toString(),at,id)
            json("inventory" to id,"revision" to (revision+1)).also { log(op,at,id,"INVENTORY_LINE_SAVED",reason,before,json("supply" to sid,"counted" to counted)) }
        }
    }
    @Synchronized fun refreshInventoryLine(op: String,id: String,revision: Long,sid: String): JSONObject {
        bounded(revision)
        return command("stock.count",op,JSONArray(listOf("INVENTORY_REFRESH",id,revision,sid))) { at ->
            val row=inventoryRow(id);checkRule(row["status"]=="DRAFT","INVENTORY_CLOSED")
            checkRule(row.getValue("revision")!!.toLong()==revision,"INVENTORY_DRAFT_CHANGED")
            supply(sid);val lines=JSONArray(row.getValue("payload")!!)
            val line=lines.objects().firstOrNull { it.getString("supply")==sid } ?: error("INVENTORY_LINE_UNKNOWN")
            val before=JSONObject(line.toString())
            line.put("expected",stock(sid)).put("movementRevision",movementRevision(sid)).put("counted",JSONObject.NULL).put("reason","")
            write("UPDATE inventory_sessions SET payload=?,revision=revision+1,updated=? WHERE id=?",lines.toString(),at,id)
            json("inventory" to id).also { log(op,at,id,"INVENTORY_LINE_REFRESHED","Nouveau relevé ; recomptage requis",before,line) }
        }
    }
    @Synchronized fun finishInventory(op: String,id: String,revision: Long,cancel: Boolean,reason: String): JSONObject {
        bounded(revision);nonblank(reason)
        return command("stock.count",op,JSONArray(listOf("INVENTORY_FINISH",id,revision,cancel,reason))) { at ->
            val row=inventoryRow(id);checkRule(row["status"]=="DRAFT","INVENTORY_CLOSED")
            checkRule(row.getValue("revision")!!.toLong()==revision,"INVENTORY_DRAFT_CHANGED")
            val lines=JSONArray(row.getValue("payload")!!).objects()
            if(!cancel) {
                checkRule(lines.isNotEmpty(),"INVENTORY_SCOPE_INVALID")
                lines.forEach { line ->
                    checkRule(!line.isNull("counted"),"INVENTORY_INCOMPLETE")
                    val sid=line.getString("supply");val item=supply(sid);val counted=bounded(line.getLong("counted"));nonblank(line.getString("reason"))
                    checkRule(movementRevision(sid)==line.getLong("movementRevision") && stock(sid)==line.getLong("expected"),"INVENTORY_STOCK_CHANGED")
                    if(counted>line.getLong("expected"))checkRule(item["expiry"]==null || !LocalDate.parse(item["expiry"]).isBefore(LocalDate.now()),"EXPIRED_NOT_SELLABLE")
                }
                lines.forEach { line ->
                    val sid=line.getString("supply");val delta=Math.subtractExact(line.getLong("counted"),line.getLong("expected"))
                    if(delta!=0L)auth("stock.risk.decide")
                    if(delta!=0L)write("INSERT INTO movements VALUES(?,?,?,?,?,?,?)",newId(),op,actor.store,sid,"AVAILABLE",delta,line.getString("reason"))
                    if(delta<0) {stockMove(op,actor.store,sid,"TO_DECIDE",-delta,line.getString("reason"));riskInsert(op,at,newId(),actor.store,sid,-delta,"SUSPECTED_LOSS","AVAILABLE",id,line.getString("reason"))}
                }
            }
            val status=if(cancel)"CANCELLED" else "VALIDATED"
            write("UPDATE inventory_sessions SET status=?,revision=revision+1,updated=?,closed_op=? WHERE id=?",status,at,op,id)
            json("inventory" to id,"status" to status,"lines" to lines.size).also { log(op,at,id,if(cancel)"INVENTORY_CANCELLED" else "INVENTORY_VALIDATED",reason,json("status" to "DRAFT"),it) }
        }
    }
    @Synchronized fun quarantineStock(op: String,id: String,quantity: Long,release: Boolean,reason: String): JSONObject {
        bounded(quantity,true);nonblank(reason)
        return command(if(release)"stock.release" else "stock.hold",op,JSONArray(listOf("QUARANTINE",id,quantity,release,reason))) { at ->
            val item=supply(id)
            val source=if(release)"QUARANTINE" else "AVAILABLE"
            val target=if(release)"AVAILABLE" else "QUARANTINE"
            val before=stock(id,source)
            checkRule(quantity<=before,"INSUFFICIENT_SOURCE_STOCK")
            if(release)checkRule(item["expiry"]==null || !LocalDate.parse(item["expiry"]).isBefore(LocalDate.now()),"EXPIRED_NOT_SELLABLE")
            bounded(Math.addExact(stock(id,target),quantity))
            write("INSERT INTO movements VALUES(?,?,?,?,?,?,?)",newId(),op,actor.store,id,source,-quantity,reason)
            write("INSERT INTO movements VALUES(?,?,?,?,?,?,?)",newId(),op,actor.store,id,target,quantity,reason)
            json("supply" to id,"available" to stock(id),"quarantine" to stock(id,"QUARANTINE")).also {
                log(op,at,id,if(release)"QUARANTINE_RELEASED" else "STOCK_QUARANTINED",reason,json("source" to source,"quantity" to before),it)
            }
        }
    }
    private val readQueries by lazy { JSONObject(contextForReads.assets.open("read_queries.json").bufferedReader().use { it.readText() }) }
    @Synchronized fun stockHistory(id: String,before: Long=Long.MAX_VALUE,limit: Int=30): JSONObject {
        auth("stock.read");auth("audit.read");nonblank(id)
        checkRule(before>0 && limit in 1..100,"INVALID_PAGE")
        db.beginTransactionNonExclusive()
        try {
            val item=supply(id)
            val found=rows(readQueries.getString("history"),actor.store,id,before.toString(),(limit+1).toString())
            val visible=found.take(limit)
            val result=json("supply" to id,"name" to item["name"],"unit" to item["unit"],
                "available" to stock(id),"pending" to stock(id,"TO_DECIDE"),"quarantine" to stock(id,"QUARANTINE"),
                "entries" to JSONArray(visible.map { JSONObject(it) }),
                "next" to if(found.size>limit)visible.last().getValue("cursor")!!.toLong() else 0L)
            db.setTransactionSuccessful();return result
        } finally { db.endTransaction() }
    }
    @Synchronized fun activityReport(start: String="",end: String=""): JSONObject {
        auth("sale.read");auth("accounts.read");auth("cash.read")
        checkRule(start.length<=10 && end.length<=10,"INVALID_DATE_RANGE")
        val first=start.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
        val last=end.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
        checkRule(first==null || last==null || !first.isAfter(last),"INVALID_DATE_RANGE")
        db.beginTransactionNonExclusive()
        try {
            val args=arrayOf(actor.store,start,start,end,end)
            val sales=rows(readQueries.getString("sales"),*args).first()
            val payments=rows(readQueries.getString("payments"),*args)
            val due=rows(readQueries.getString("due"),actor.store).first()
            val result=json("start" to start,"end" to end,"generatedAt" to Instant.now().toString(),
                "salesCount" to sales.getValue("count")!!.toLong(),"salesTotal" to sales.getValue("total")!!.toLong(),
                "payments" to JSONArray(payments.map { JSONObject(it) }),
                "dueNow" to due.getValue("amount")!!.toLong(),"dueSalesNow" to due.getValue("count")!!.toLong())
            val operating=scalar("SELECT COALESCE(SUM(c.amount),0) FROM cost_sources c WHERE c.store=? AND c.classification='OPERATING' AND c.nature='ACTUAL' AND NOT EXISTS(SELECT 1 FROM cost_company_shares sh WHERE sh.origin_store=c.store AND sh.source=c.id) AND (?='' OR c.period_from>=?) AND (?='' OR c.period_to<=?) AND NOT EXISTS(SELECT 1 FROM cost_source_voids v WHERE v.store=c.store AND v.source=c.id)",actor.store,start,start,end,end)
            val overlapping=scalar("SELECT COUNT(*) FROM cost_sources c WHERE c.store=? AND c.classification='OPERATING' AND c.nature='ACTUAL' AND NOT EXISTS(SELECT 1 FROM cost_company_shares sh WHERE sh.origin_store=c.store AND sh.source=c.id) AND (?='' OR c.period_to>=?) AND (?='' OR c.period_from<=?) AND ((?<>'' AND c.period_from<?) OR (?<>'' AND c.period_to>?)) AND NOT EXISTS(SELECT 1 FROM cost_source_voids v WHERE v.store=c.store AND v.source=c.id)",actor.store,start,start,end,end,start,start,end,end)
            result.put("operatingActual",operating).put("operatingPartialPeriods",overlapping).put("salesLessOperatingBeforeGoods",sales.getValue("total")!!.toLong()-operating)
            db.setTransactionSuccessful();return result
        } finally { db.endTransaction() }
    }
    /**
     * EXP-001 : trace de synthèse d'un import de référentiel. Les écritures
     * elles-mêmes sont déjà journalisées ligne par ligne par les commandes
     * du dépôt (saveCategory / saveSupplier / createFamily / editFamily) ;
     * cet événement garde le bilan du fichier : nature, source, compteurs.
     * L'import ne touche jamais un événement validé.
     */
    @Synchronized fun recordImport(op: String,kind: String,source: String,created: Int,updated: Int,refused: Int): JSONObject {
        checkRule(kind in setOf("PRODUCTS","SUPPLIERS","CATEGORIES"),"IMPORT_KIND_INVALID")
        checkRule(created>=0 && updated>=0 && refused>=0,"IMPORT_COUNT_INVALID")
        val permission=if(kind=="SUPPLIERS")"buy.write" else "catalog.write"
        val detail=json("kind" to "REFERENCE_IMPORT","target" to kind,"source" to source.take(200),"created" to created,"updated" to updated,"refused" to refused)
        return command(permission,op,detail) { at ->
            detail.also { log(op,at,"IMPORT:$kind","REFERENCE_IMPORTED","Import de référentiel confirmé après aperçu",json(),it) }
        }
    }
    /**
     * EXP-002 : chaque export de rapport est journalisé (qui, quoi,
     * période, format) avant que le fichier ne soit partagé.
     */
    @Synchronized fun recordExport(op: String,report: String,format: String,start: String,end: String,lines: Int): JSONObject {
        checkRule(format in setOf("PDF","CSV"),"EXPORT_FORMAT_INVALID")
        checkRule(report in setOf("ACTIVITY","CATALOG"),"EXPORT_REPORT_INVALID")
        checkRule(start.length<=10 && end.length<=10 && lines>=0,"EXPORT_DETAIL_INVALID")
        val detail=json("kind" to "REPORT_EXPORT","report" to report,"format" to format,"start" to start,"end" to end,"lines" to lines)
        return command(if(report=="CATALOG")"catalog.write" else "sale.read",op,detail) { at ->
            if(report=="ACTIVITY") {auth("accounts.read");auth("cash.read")}
            detail.also { log(op,at,"EXPORT:$report","REPORT_EXPORTED","Export du rapport ($format)",json("start" to start,"end" to end),it) }
        }
    }
    private fun activeCash()=one("SELECT s.* FROM cash_sessions s WHERE s.store=? AND s.actor=? AND s.device=? AND NOT EXISTS(SELECT 1 FROM cash_closures c WHERE c.session=s.id)",actor.store,actor.id,actor.device)
    private fun expected(s: Map<String,String?>): JSONObject {
        val o=json("CASH" to s.getValue("opening")!!.toLong(),"MOBILE_MONEY" to 0L,"CARD" to 0L,"BANK" to 0L)
        rows("SELECT method,SUM(amount) value FROM cash_entries WHERE session=? GROUP BY method",s.getValue("id")!!).forEach { r -> val m=r.getValue("method")!!;o.put(m,Math.addExact(o.getLong(m),r.getValue("value")!!.toLong())) }
        rows("SELECT method,SUM(amount) value FROM all_commercial_cash WHERE session=? GROUP BY method",s.getValue("id")!!).forEach {r->val m=r.getValue("method")!!;o.put(m,Math.addExact(o.getLong(m),r.getValue("value")!!.toLong()))};return o
    }
    @Synchronized fun openCash(op: String,opening: Long,fromCapital:Boolean=false): JSONObject {
        bounded(opening)
        return command("cash.open",op,JSONArray(if(fromCapital)listOf(opening,true) else listOf(opening))) { at ->
            checkRule(activeCash()==null,"CASH_ALREADY_OPEN");val id=newId()
            if(fromCapital && opening>0){auth("credit.approve");postFunding(op,at,"CASH_OPENING","CASH",-opening,id,"Fonds initial transféré du magasin")}
            write("INSERT INTO cash_sessions VALUES(?,?,?,?,?,?,?)",id,actor.store,actor.id,actor.device,opening,op,at)
            json("session" to id).also { log(op,at,id,"CASH_OPENED","Fonds initial déclaré",json(),json("opening" to opening,"source" to if(fromCapital)"CAPITAL" else "DECLARED")) }
        }
    }
    private fun supervisedCashAllowed(): Boolean = actor.role in setOf("OWNER","MANAGER")
    @Synchronized fun supervisedCashSessions(): JSONObject {
        auth("cash.read");auth("cash.close");checkRule(supervisedCashAllowed(),"PERMISSION_DENIED")
        val sessions=rows("SELECT s.* FROM cash_sessions s WHERE s.store=? AND NOT (s.actor=? AND s.device=?) AND NOT EXISTS(SELECT 1 FROM cash_closures c WHERE c.session=s.id) ORDER BY s.at,s.id",actor.store,actor.id,actor.device)
        return json("items" to JSONArray(sessions.map {s -> mapJson(s).put("expected",expected(s)).put("dailyExpenses",dailyExpenseTotal(s.getValue("id")!!))}))
    }
    @Synchronized fun closeCash(op: String,id: String,cash: Long,mobile: Long,card: Long,reason: String,bank: Long=0): JSONObject {
        listOf(cash,mobile,card,bank).forEach { bounded(it) };checkRule(reason.length<=500,"INVALID_TEXT")
        return command("cash.close",op,JSONArray(listOf(id,cash,mobile,card,reason,bank))) { at ->
            auth("cash.read")
            val own=activeCash()?.takeIf {it["id"]==id}
            val s=own ?: run {
                checkRule(supervisedCashAllowed(),"CASH_NOT_OPEN")
                one("SELECT s.* FROM cash_sessions s WHERE s.store=? AND s.id=? AND NOT EXISTS(SELECT 1 FROM cash_closures c WHERE c.session=s.id)",actor.store,id) ?: error("CASH_NOT_OPEN")
            }
            val e=expected(s);val counted=json("CASH" to cash,"MOBILE_MONEY" to mobile,"CARD" to card,"BANK" to bank);val diff=json()
            var mismatch=false
            listOf("CASH","MOBILE_MONEY","CARD","BANK").forEach { m -> val d=counted.getLong(m)-e.getLong(m);diff.put(m,d);if(d!=0L)mismatch=true }
            if(mismatch) nonblank(reason)
            write("INSERT INTO cash_closures VALUES(?,?,?,?,?,?,?,?)",newId(),id,op,e.toString(),counted.toString(),diff.toString(),reason,at)
            json("session" to id,"session_actor" to s["actor"],"supervised" to (own==null),"expected" to e,"counted" to counted,"differences" to diff,"alert_required" to mismatch).also { log(op,at,id,"CASH_CLOSED",reason.ifBlank { "Clôture sans écart" },e,it) }
        }
    }
    private fun validateSalePacks(grouped: List<CartLine>) {
        grouped.forEach {line -> checkRule(line.packs.sumOf {it.stock}<=line.qty,"SALE_PACK_QUANTITY")}
            val packed=grouped.flatMap {line ->line.packs.map {line to it}}
            checkRule(packed.size<=400,"CART_TOO_LARGE")
            packed.groupBy {it.second.group}.forEach {(id,members) ->
                val part=members.first().second
                checkRule(id.matches(Regex("[A-Za-z0-9_-]{1,100}")) && part.entered.length<=32,"SALE_PACK_QUANTITY")
                val sku=supply(members.first().first.supply).getValue("product")!!
                val pack=one("SELECT * FROM catalog_packaging WHERE store=? AND id=? AND product=? AND archived=0 AND kind='DETERMINISTIC'",actor.store,part.packaging,sku) ?: error("PACKAGING_NOT_DETERMINISTIC")
                checkRule(one("SELECT value FROM reference_choices WHERE store=? AND kind='VALUE' AND parent='@SALE_PACK' AND value=? AND active=1",actor.store,part.packaging)!=null,"PACKAGING_NOT_DETERMINISTIC")
                checkRule(part.label==pack.getValue("label") && packQuantity(part.entered,mapJson(pack),sku)==part.expected &&
                    members.sumOf {it.second.stock}==part.expected && members.all {(line,slice) ->slice.stock>0L && slice.copy(stock=part.stock,billed=part.billed)==part && supply(line.supply)["product"]==sku},"SALE_PACK_QUANTITY")
                val tariff=salePackageTariff(part.packaging)
                checkRule(part.tariff==tariff,"SALE_PACK_TARIFF_CHANGED")
                if(tariff==null)checkRule(members.all {it.second.billed==null},"SALE_PACK_QUANTITY")
                else {
                    checkRule(members.map {it.first.supply}.distinct().size==members.size,"SALE_PACK_QUANTITY")
                    val shares=tariffShares(packagePrice(part.entered,tariff),members.map {it.first.supply to it.second.stock})
                    checkRule(members.all {it.second.billed==shares[it.first.supply]},"SALE_PACK_QUANTITY")
                }
            }
    }
    private fun activeSalePack(id: String,sku: String): JSONObject {
        val pack=one("SELECT * FROM catalog_packaging WHERE store=? AND id=? AND product=? AND archived=0 AND kind='DETERMINISTIC'",actor.store,id,sku) ?: error("PACKAGING_NOT_DETERMINISTIC")
        checkRule(one("SELECT value FROM reference_choices WHERE store=? AND kind='VALUE' AND parent='@SALE_PACK' AND value=? AND active=1",actor.store,id)!=null,"PACKAGING_NOT_DETERMINISTIC")
        return mapJson(pack)
    }
    private fun reservationPacks(row: Map<String,String?>): Map<String,List<SalePackSlice>> {
        val result=one("SELECT result FROM operations WHERE store=? AND id=?",actor.store,row.getValue("op")!!)?.get("result") ?: return emptyMap()
        return JSONObject(result).catalogRows("packSelections").associate {line ->line.getString("supply") to line.catalogRows("packs").map {SalePackSlice.read(it)}}
    }
    private fun servicePack(row: Map<String,String?>): List<SalePackSlice> = row["data"]?.let {data ->
        JSONObject(data).optJSONObject("salePack")?.let {listOf(SalePackSlice.read(it))}
    } ?: emptyList()
    @Synchronized fun sale(op: String,lines: List<CartLine>,payments: List<Pair<String,Long>>,customerId: String?=null,lineTotals: Map<String,Long> = emptyMap(),advance: Long=0,approval: String?=null,reservationId: String?=null,reason: String="Vente validée",servedOrders: List<String> = emptyList(),servedGroup: String?=null): JSONObject {
        checkRule(lines.size in 1..200,"CART_EMPTY_OR_TOO_LARGE");checkRule(payments.size<=20,"INVALID_PAYMENTS")
        val payload=json("lines" to JSONArray(lines.map { it.toJson() }),"payments" to JSONArray(payments.map { json("method" to it.first,"amount" to it.second) }))
        if(servedOrders.isNotEmpty())payload.put("servedOrders",JSONArray(servedOrders))
        if(servedGroup!=null)payload.put("servedGroup",servedGroup)
        if(customerId!=null)payload.put("customer",customerId)
        if(lineTotals.isNotEmpty())payload.put("lineTotals",JSONObject(lineTotals))
        if(advance!=0L)payload.put("advance",advance)
        if(approval!=null)payload.put("approval",approval)
        if(reservationId!=null)payload.put("reservation",reservationId)
        if(reason!="Vente validée")payload.put("reason",reason)
        bounded(advance);nonblank(reason)
        return command("sale.validate",op,payload) { at ->
            auth("cash.use");val session=activeCash() ?: error("CASH_SESSION_REQUIRED")
            lines.forEach {bounded(it.qty,true)}
            var grouped=mergeSaleCart(lines)
            if(reservationId==null && servedOrders.isEmpty())validateSalePacks(grouped)
            checkRule(lineTotals.isEmpty() || (grouped.map {it.supply}.distinct().size==grouped.size && lineTotals.keys.all {id->grouped.any {it.supply==id}}),"COMMERCIAL_LINES_INVALID")
            val served=if(servedOrders.isEmpty())emptyList() else {
                checkRule(servedOrders.size<=100 && servedOrders.distinct().size==servedOrders.size && lineTotals.isEmpty() && reservationId==null,"SECTOR_LINES")
                val orders=servedOrders.map {id->one("SELECT o.*,c.at consumed_at FROM sector_orders o JOIN sector_order_consumptions c ON c.order_id=o.id WHERE o.store=? AND o.id=? AND o.status='SERVED' AND o.sale IS NULL",actor.store,id) ?: error("SECTOR_ORDER_NOT_SERVED")}
                if(servedGroup==null)checkRule(orders.map {it["session"]}.distinct().size==1,"SECTOR_SESSION_MISMATCH")
                else {
                    checkRule(one("SELECT id FROM sector_groups WHERE id=? AND store=? AND status='OPEN'",servedGroup,actor.store)!=null,"SECTOR_GROUP_UNKNOWN")
                    val members=groupMembers(servedGroup).map {it.getValue("session")!! to it.getValue("seat")!!}.toSet()
                    checkRule(orders.all {(it.getValue("session")!! to it.getValue("seat")!!) in members},"SECTOR_SCOPE")
                }
                val expected=orders.groupBy {it.getValue("supply")!! to it.getValue("price")!!.toLong()}.mapValues {(_,values)->values.sumOf {it.getValue("quantity")!!.toLong()}}
                checkRule(grouped.associate {(it.supply to it.price) to it.qty}==expected,"SECTOR_ORDER_CHANGED")
                val frozen=orders.map {order ->
                    val sid=order.getValue("supply")!!;val source=supply(sid)
                    CartLine(sid,source.getValue("name")!!,source.getValue("unit")!!,order.getValue("quantity")!!.toLong(),order.getValue("price")!!.toLong(),servicePack(order))
                }
                grouped=mergeSaleCart(frozen)
                orders
            }

            val reservationRow=reservationId?.let {id->
                auth("customer.reserve");val row=reservation(id)
                checkRule(row["customer"]==customerId && row["status"] in setOf("CREATED","CONFIRMED","READY"),"COMMERCIAL_RESERVATION_CHANGED")
                val held=rows("SELECT * FROM customer_reservation_lines WHERE reservation=?",id)
                checkRule(held.size==grouped.size && held.all {h->grouped.any {it.supply==h["supply"] && it.qty==h.getValue("quantity")!!.toLong() && it.price==h.getValue("unit_price")!!.toLong()}},"COMMERCIAL_RESERVATION_CHANGED")
                val commercial=reservationPacks(row)
                grouped=grouped.map {it.copy(packs=commercial[it.supply].orEmpty())}
                checkRule(advance>=row.getValue("deposit")!!.toLong(),"COMMERCIAL_RESERVATION_DEPOSIT_REQUIRED")
                held.forEach {h->val sid=h.getValue("supply")!!;val qty=h.getValue("quantity")!!.toLong();stockMove(op,actor.store,sid,"RESERVED",-qty,reason);stockMove(op,actor.store,sid,"AVAILABLE",qty,reason)}
                row
            }
            val need=mutableMapOf<String,Long>();val snapshotLines=JSONArray();var total=0L
            grouped.forEach { l ->
                bounded(l.price);val s=supply(l.supply);val expiry=s["expiry"]
                checkRule(expiry==null || !LocalDate.parse(expiry).isBefore(if(served.isEmpty())LocalDate.now() else served.filter {it["supply"]==l.supply}.maxOf {LocalDate.parse(it.getValue("consumed_at")!!.take(10))}),"EXPIRED_NOT_SELLABLE")
                checkRule(one("SELECT supply FROM sector_unit_current WHERE supply=?",l.supply)==null || l.qty==1000L,"SECTOR_UNIT_QUANTITY")
                need[l.supply]=bounded(Math.addExact(need[l.supply] ?: 0L,l.qty),true)
                val basePrice=s.getValue("price")!!.toLong()
                val tier=one("SELECT price FROM wholesale_tiers WHERE store=? AND product=? AND active=1 AND minimum_milli<=? ORDER BY minimum_milli DESC LIMIT 1",actor.store,s.getValue("product")!!,l.qty.toString())?.get("price")?.toLong()
                val referencePrice=tier ?: basePrice
                val value=lineTotals[l.supply]?.let {bounded(it)} ?: l.billAmount()
                if(served.isEmpty() && ((l.price!=referencePrice && l.price!=basePrice) || (value!=l.billAmount() && (tier==null || value!=l.billAmount(tier))))){auth("sale.negotiate");nonblank(reason)}
                total=bounded(Math.addExact(total,value))
                val unitRecord=one("SELECT * FROM sector_unit_current WHERE supply=? AND store=?",l.supply,actor.store)
                val unitSnapshot=unitRecord?.let {mapJson(it).put("soldOn",at.take(10)).put("warrantyEnd",SectorPolicy.warrantyEnd(at.take(10),it.getValue("days")!!.toInt()))}
                snapshotLines.put(json("physicalUnit" to unitSnapshot,"supply" to l.supply,"name" to s["name"],"unit" to s["unit"],"qty" to l.qty,"price" to l.price,"amount" to value,"catalogPrice" to basePrice,"tierPrice" to tier,"exactUnit" to exactJson(CostEngine.Exact(value,1).multiply(CostEngine.Exact(1000,l.qty))),"adjustmentReason" to reason))
            }
            checkRule(total>0,"ZERO_TOTAL_NOT_SUPPORTED")
            if(served.isEmpty())need.forEach { (id,q) -> checkRule(stock(id)>=q,"INSUFFICIENT_AVAILABLE_STOCK") }
            if(served.isEmpty())need.keys.forEach {sid->val source=supply(sid);val expiry=source["expiry"]
                rows("SELECT s.id FROM supplies s JOIN lots l ON l.id=s.lot WHERE l.store=? AND s.product=? AND s.expiry>=? AND (?='' OR s.expiry<?)",actor.store,source.getValue("product")!!,LocalDate.now().toString(),expiry.orEmpty(),expiry.orEmpty()).forEach {earlier->val id=earlier.getValue("id")!!;checkRule((need[id] ?: 0L)>=stock(id),"SECTOR_FEFO_PRIORITY")}
            }

            val paid=payments.fold(0L) { acc,p -> checkRule(FinancialIntegrity.paymentMethod(p.first),"PAYMENT_METHOD_INVALID");bounded(Math.addExact(acc,bounded(p.second,true))) }
            checkRule(Math.addExact(paid,advance)<=total,"OVERPAYMENT")
            val due=total-paid-advance
            if(advance>0){auth("customer.advance");checkRule(customerId!=null,"CREDIT_REQUIRES_IDENTIFIED_CUSTOMER");checkRule(advance<=walletAvailable(customerId!!,reservationId),"COMMERCIAL_WALLET_INSUFFICIENT")}
            val customer=customerId?.let(::activeCustomer)
            if(due>0) {
                checkRule(customer!=null,"CREDIT_REQUIRES_IDENTIFIED_CUSTOMER");auth("credit.allow")
                val balance=balance(customerId!!)
                checkRule(Math.addExact(balance.coerceAtLeast(0),due)<=Math.addExact(customer!!.getValue("credit_limit")!!.toLong(),creditExtra(approval,customerId)),"CREDIT_LIMIT_EXCEEDED")
            }
            val saleId=newId();val invoice=ReferenceNumbers.invoice(currentStoreCode(),saleId)
            write("INSERT INTO sales VALUES(?,?,?,?,?)",saleId,op,actor.store,customerId,total)
            grouped.forEach { l ->
                val lineId=newId()
                write("INSERT INTO sale_lines VALUES(?,?,?,?,?,?)",lineId,saleId,l.supply,l.qty,l.price,lineTotals[l.supply] ?: l.billAmount())
                write("INSERT INTO sale_line_cost_basis SELECT ?,unit_numerator,unit_denominator FROM cost_landed_versions WHERE store=? AND supply=? ORDER BY rowid DESC LIMIT 1",lineId,actor.store,l.supply)
                if(one("SELECT supply FROM sector_unit_current WHERE supply=?",l.supply)!=null)write("INSERT INTO sector_sale_units VALUES(?,?,?)",lineId,l.supply,stockCost(actor.store,l.supply,l.qty).toString())
                if(served.isEmpty())write("INSERT INTO movements VALUES(?,?,?,?,?,?,?)",newId(),op,actor.store,l.supply,"AVAILABLE",-l.qty,"Vente validée")
            }
            if(servedOrders.isNotEmpty())servedOrders.forEach {id->write("UPDATE sector_orders SET status='PAID',sale=?,revision=revision+1 WHERE id=?",saleId,id)}
            val commercial=invoiceCommercialLines(grouped,snapshotLines)
            val snap=json("invoice" to invoice,"sale" to saleId,"store" to actor.store,"at" to at,"customer_id" to customerId,"customer" to (customer?.getValue("name") ?: ("Client anonyme · "+saleId)),"lines" to snapshotLines,"total" to total,"paid" to paid+advance,"cashPaid" to paid,"advanceApplied" to advance,"due" to due,"reason" to reason,"fiscal" to false,"currencyCode" to LocaleSettingsHolder.currencyCode,"currencySymbol" to LocaleSettingsHolder.currencySymbol).apply {if(commercial!=null)put("commercialLines",commercial)}
            val presentation=one("SELECT template,profile,revision FROM invoice_profiles WHERE store=? AND locked=1",actor.store)
            snap.put("invoiceTemplate",presentation?.get("template") ?: "CLASSIQUE")
            presentation?.let {snap.put("invoiceProfile",JSONObject(it.getValue("profile")!!)).put("invoiceProfileRevision",it.getValue("revision")!!.toLong())}
            if(servedGroup!=null)snap.put("restaurantGroup",servedGroup).put("restaurantAllocations",JSONArray(served.map {order ->json("order" to order["id"],"session" to order["session"],"seat" to order["seat"],"supply" to order["supply"],"quantity" to order["quantity"],"price" to order["price"])}))
            write("INSERT INTO invoices VALUES(?,?,?)",invoice,saleId,snap.toString())
            payments.forEach { pay ->
                val pid=newId();write("INSERT INTO payments VALUES(?,?,?,?,?)",pid,op,saleId,pay.first,pay.second)
                write("INSERT INTO cash_entries VALUES(?,?,?,?,?,?)",newId(),session.getValue("id"),pid,pay.first,pay.second,op)
            }
            if(advance>0)walletInsert(op,at,customerId!!,-advance,"APPLY",saleId,reservationId,reason)
            if(approval!=null && due>0)write("INSERT INTO credit_uses VALUES(?,?,?)",approval,saleId,op)
            if(reservationRow!=null)write("UPDATE customer_reservations SET status='COLLECTED',revision=revision+1,sale=? WHERE id=?",saleId,reservationId)
            if(customerId!=null) {
                write("INSERT INTO account_entries VALUES(?,?,?,?,?)",newId(),op,customerId,saleId,total)
                if(paid+advance>0)write("INSERT INTO account_entries VALUES(?,?,?,?,?)",newId(),op,customerId,saleId,-paid-advance)
            }
            // Draft consumption and business commit are one transaction.
            write("DELETE FROM draft_context WHERE id=? AND actor=? AND store=?",op,actor.id,actor.store)
            write("DELETE FROM drafts WHERE id=? AND actor=? AND store=?",op,actor.id,actor.store)
            json("sale" to saleId,"invoice" to invoice,"total" to total,"paid" to paid,"due" to due).also { log(op,at,saleId,"SALE_VALIDATED","Vente validée",json(),it) }
        }
    }
    @Synchronized fun saveDraft(op: String,lines: List<CartLine>,customerId: String?=null) {
        inSessionTransaction {saveDraftAuthorized(op,lines,customerId)}
    }
    private fun saveDraftAuthorized(op: String,lines: List<CartLine>,customerId: String?) {
        auth("sale.draft");checkRule(lines.size<=200,"CART_TOO_LARGE");nonblank(op)
        // Validate before replacing an existing valid draft.
        lines.forEach { line -> nonblank(line.supply);nonblank(line.name);nonblank(line.unit);bounded(line.qty,true);bounded(line.price);lineAmount(line.qty,line.price) }
        db.beginTransaction();try {
            customerId?.let(::activeCustomer)
            val prior=one("SELECT actor,store FROM drafts WHERE id=?",op)
            checkRule(prior==null || (prior["actor"]==actor.id && prior["store"]==actor.store),"DRAFT_SCOPE_CONFLICT")
            if(one("SELECT id FROM operations WHERE id=?",op)==null) {
                write("DELETE FROM draft_context WHERE actor=? AND store=?",actor.id,actor.store)
                write("DELETE FROM drafts WHERE actor=? AND store=?",actor.id,actor.store)
                if(lines.isNotEmpty()) {
                    write("INSERT INTO drafts VALUES(?,?,?,?,?)",op,actor.store,actor.id,JSONArray(lines.map { it.toJson() }).toString(),Instant.now().toString())
                    write("INSERT INTO draft_context VALUES(?,?,?,?)",op,actor.store,actor.id,customerId)
                }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    @Synchronized fun snapshot(): LocalSnapshot {
        validateSession()
        val items=if(allowed("stock.read")) {
            // VF-4 (§14): the sale search reuses the catalogue's alias keys —
            // loaded once per snapshot, grouped by product.
            val aliasKeys=rows("SELECT product,search_key FROM catalog_aliases WHERE store=?",actor.store).groupBy({it.getValue("product")!!},{it.getValue("search_key")!!})
            // VF-5: première photo fichier de chaque produit, pour les tuiles de vente.
            val photoPaths=LinkedHashMap<String,String>()
            rows("SELECT entity_id,path FROM attachments WHERE store=? AND entity='PRODUCT' ORDER BY rowid",actor.store).forEach {row -> photoPaths.putIfAbsent(row.getValue("entity_id")!!,row.getValue("path")!!)}
            // Refonte, Chantier 2 ter : miniature de type de chaque
            // produit, résolue AU PLUS FIN (catégorie du produit, puis
            // ses parentes) depuis les catégories de la boutique —
            // choix explicite persisté d'abord, défaut des catégories
            // de départ ensuite (CategoryThumbs). Lecture seule.
            val thumbByProduct=HashMap<String,String>()
            run {
                val cats=rows("SELECT id,parent,thumb FROM catalog_categories WHERE store=?",actor.store)
                val parentOf=cats.associate {it.getValue("id")!! to it["parent"]}
                val explicit=cats.associate {it.getValue("id")!! to it["thumb"]}
                fun resolveThumb(categoryId: String?): String {
                    var current=categoryId;val seen=HashSet<String>()
                    while(current!=null && seen.add(current)) {
                        explicit[current]?.takeIf {it.isNotBlank()}?.let {return it}
                        CategoryThumbs.forSeed(current)?.let {return it}
                        current=parentOf[current]
                    }
                    return ""
                }
                rows("SELECT i.product,f.category FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=?",actor.store).forEach {row ->
                    thumbByProduct[row.getValue("product")!!]=resolveThumb(row["category"])
                }
            }
            rows("SELECT s.id,s.product,p.name,p.unit,p.price,s.expiry,s.lot,s.supplier,s.ordered,COALESCE((SELECT SUM(received) FROM receipts WHERE supply=s.id),0) received,COALESCE((SELECT SUM(accepted) FROM receipts WHERE supply=s.id),0) accepted,COALESCE((SELECT SUM(refused) FROM receipts WHERE supply=s.id),0) refused FROM supplies s JOIN lots l ON l.id=s.lot JOIN products p ON p.id=s.product WHERE l.store=? ORDER BY p.name,s.id",actor.store).map { r ->
                val id=r.getValue("id")!!;val presentation=supply(id);StockItem(id,presentation.getValue("name")!!,presentation.getValue("unit")!!,presentation.getValue("price")!!.toLong(),stock(id),stock(id,"TO_DECIDE"),r["expiry"],stock(id,"QUARANTINE"),r["lot"].orEmpty(),r["supplier"].orEmpty(),r.getValue("ordered")!!.toLong(),r.getValue("received")!!.toLong(),r.getValue("accepted")!!.toLong(),r.getValue("refused")!!.toLong(),r.getValue("product")!!,aliasKeys[r.getValue("product")!!].orEmpty(),photoPaths[r.getValue("product")!!].orEmpty(),thumbByProduct[r.getValue("product")!!].orEmpty())
            }
        } else emptyList()
        val cash=if(allowed("cash.read"))activeCash() else null;val draft=if(allowed("sale.draft"))one("SELECT d.*,dc.customer FROM drafts d LEFT JOIN draft_context dc ON dc.id=d.id AND dc.store=d.store AND dc.actor=d.actor WHERE d.store=? AND d.actor=? ORDER BY d.at DESC LIMIT 1",actor.store,actor.id) else null
        return LocalSnapshot(if(allowed("stock.read") || allowed("catalog.write"))rows("SELECT p.* FROM products p WHERE EXISTS(SELECT 1 FROM audit a WHERE a.store=? AND a.object_id=p.id AND a.event='PRODUCT_CREATED') OR EXISTS(SELECT 1 FROM supplies s JOIN lots l ON l.id=s.lot WHERE s.product=p.id AND l.store=?) ORDER BY p.name",actor.store,actor.store).map {p ->
                val item=one("SELECT i.attributes,COALESCE(i.price_override,f.default_price) effective_price,f.name FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.product=?",actor.store,p.getValue("id")!!)
                if(item==null)p else {val attrs=JSONObject(item.getValue("attributes")!!);val suffix=attrs.keys().asSequence().sorted().joinToString(" · ") {attrs.getString(it)};p+mapOf("name" to (item.getValue("name")!!+if(suffix.isBlank())"" else " · $suffix"),"price" to item.getValue("effective_price"))}
            } else emptyList(),items,
            if(allowed("sale.read"))rows("SELECT i.snapshot FROM invoices i JOIN sales s ON s.id=i.sale JOIN operations o ON o.id=s.op WHERE s.store=? ORDER BY o.at DESC LIMIT 100",actor.store).map { JSONObject(it.getValue("snapshot")!!) } else emptyList(),
            if(allowed("audit.read"))rows("SELECT * FROM audit WHERE store=? ORDER BY at DESC LIMIT 100",actor.store) else emptyList(),cash?.let { JSONObject(it) },cash?.let { expected(it) },draft?.let { JSONObject(it) },
            if(allowed("accounts.read") || allowed("sale.validate"))rows("SELECT c.*,COALESCE(cp.active,1) active FROM customers c JOIN customer_stores cs ON cs.customer=c.id LEFT JOIN customer_profiles cp ON cp.store=cs.store AND cp.customer=c.id LEFT JOIN party_international pi ON pi.store=cs.store AND pi.kind='CUSTOMER' AND pi.party=c.id WHERE cs.store=? ORDER BY c.name",actor.store).map { c -> c + ("balance" to if(allowed("accounts.read"))balance(c.getValue("id")!!).toString() else "0") } else emptyList(),
            if(allowed("accounts.read"))rows("SELECT s.id,s.customer,s.net_total total,i.id invoice,c.name,s.paid FROM sale_balances s JOIN invoices i ON i.sale=s.id LEFT JOIN customers c ON c.id=s.customer WHERE s.store=? AND s.due>0 ORDER BY s.id",actor.store) else emptyList(),
            if(allowed("accounts.read"))rows("SELECT pr.snapshot FROM payment_receipts pr JOIN payments p ON p.id=pr.payment JOIN sales s ON s.id=p.sale WHERE s.store=? ORDER BY pr.rowid DESC LIMIT 100",actor.store).map { JSONObject(it.getValue("snapshot")!!) } else emptyList())
    }
    private fun customer(id: String): Map<String,String?> = one("SELECT c.* FROM customers c JOIN customer_stores cs ON cs.customer=c.id WHERE c.id=? AND cs.store=?",id,actor.store) ?: error("CUSTOMER_UNKNOWN_OR_FORBIDDEN")
    private fun activeCustomer(id:String):Map<String,String?> {
        val row=customer(id)
        checkRule(one("SELECT active FROM customer_profiles WHERE store=? AND customer=?",actor.store,id)?.get("active")!="0","COMMERCIAL_CUSTOMER_INACTIVE")
        return row
    }
    private fun balance(id: String): Long = scalar("SELECT COALESCE(SUM(ae.amount),0) FROM account_entries ae JOIN sales s ON s.id=ae.sale WHERE ae.customer=? AND s.store=?",id,actor.store)
    @Synchronized fun addInternationalCustomer(op: String,id: String,name: String,phone: String,country: String,currency: String,email: String=""): JSONObject {
        nonblank(id);nonblank(name);nonblank(country)
        checkRule(CountryPresets.byCurrency(currency)!=null,"CURRENCY_REQUIRED")
        val cleanEmail=AccessPolicy.optionalEmail(email)
        return command("customers.write",op,json("kind" to "CUSTOMER_INTERNATIONAL","id" to id,"name" to name,"phone" to phone,"email" to cleanEmail,"country" to country,"currency" to currency)) {at ->
            write("INSERT INTO customers VALUES(?,?,?)",id,name.trim(),0)
            write("INSERT INTO customer_stores VALUES(?,?)",id,actor.store)
            write("INSERT INTO customer_profiles VALUES(?,?,?,?,?,?,?,?,?)",actor.store,id,"INDIVIDUAL",phone.trim(),"",cleanEmail,"",1,1)
            write("INSERT INTO party_international VALUES(?,?,?,?,?)",actor.store,"CUSTOMER",id,country,currency)
            json("customer" to id).also {log(op,at,id,"CUSTOMER_CREATED","Création client international",json(),json("name" to name,"country" to country,"currency" to currency))}
        }
    }
    /** A single idempotent transaction covers order/purchase, receipt, FX, fees and supplier payment. */

    @Synchronized fun saveOperatingRule(op: String,id: String,revision: Long,label: String,category: String,amount: Long,cadence: String,firstDue: String,scope: String,active: Boolean,reason: String): JSONObject {
        val clean=GovernancePolicy.label(label);val cat=GovernancePolicy.label(category);bounded(amount);nonblank(reason)
        // Modification n° 4 — salaires : plus aucune règle prévue de
        // catégorie « Salaires » — ni création, ni modification (y compris
        // archiver) : la ligne est calculée depuis les fiches employés.
        // Les anciennes règles restent en base, visibles comme historique
        // dans operatingView (legacySalaryRules), sans échéance ni effet.
        checkRule(cat!=CatalogPresets.salaryRuleCategory && cat!=CatalogPresets.salaryOperatingLabel,"EXPENSE_SALARY_AUTOMATIC")
        GovernancePolicy.months(cadence);val first=LocalDate.parse(firstDue)
        checkRule(!first.isBefore(LocalDate.now().minusYears(10)) && !first.isAfter(LocalDate.now().plusYears(10)),"EXPENSE_DATE_RANGE")
        checkRule(scope in setOf("STORE","COMPANY"),"EXPENSE_SCOPE")
        return command("cost.write",op,json("kind" to "OPERATING_RULE","id" to id,"revision" to revision,"label" to clean,"category" to cat,"amount" to amount,"cadence" to cadence,"firstDue" to firstDue,"scope" to scope,"active" to active,"reason" to reason)) {at ->
            if(scope=="COMPANY")auth("cost.company.write")
            val old=one("SELECT * FROM operating_rules WHERE store=? AND id=?",actor.store,id)
            if(old?.get("scope")=="COMPANY")auth("cost.company.write")
            checkRule((old?.get("revision")?.toLong() ?: -1)==revision,"EXPENSE_REVISION")
            if(old==null)write("INSERT INTO operating_rules VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",actor.store,id,clean,cat,amount,cadence,firstDue,scope,if(active)1 else 0,0,actor.id,at)
            else write("UPDATE operating_rules SET label=?,category=?,amount=?,cadence=?,first_due=?,scope=?,active=?,revision=revision+1,actor=?,at=? WHERE store=? AND id=? AND revision=?",clean,cat,amount,cadence,firstDue,scope,if(active)1 else 0,actor.id,at,actor.store,id,revision)
            json("rule" to id,"revision" to revision+1).also {log(op,at,id,"OPERATING_RULE_SAVED",reason,old?.let {mapJson(it)} ?: json(),it)}
        }
    }
    private fun expenseRow(id: String)=one("SELECT * FROM operating_expenses WHERE store=? AND id=?",actor.store,id) ?: error("EXPENSE_UNKNOWN")
    private fun expensePaid(id: String)=scalar("SELECT COALESCE(SUM(amount),0) FROM operating_payments WHERE store=? AND expense=?",actor.store,id)
    private fun expensePayment(op: String,at: String,id: String,expense: String,amount: Long,method: String,paidOn: String,reason: String) {
        bounded(amount,true);checkRule(FinancialIntegrity.paymentMethod(method),"PAYMENT_METHOD_INVALID")
        checkRule(!LocalDate.parse(paidOn).isAfter(LocalDate.now()),"EXPENSE_PAYMENT_FUTURE")
        val row=expenseRow(expense)
        activeCostSource(row.getValue("source")!!)
        checkRule(one("SELECT expense FROM operating_voids WHERE store=? AND expense=?",actor.store,expense)==null,"EXPENSE_VOID")
        checkRule(amount<=row.getValue("amount")!!.toLong()-expensePaid(expense),"OVERPAYMENT")
        commercialCash(op,at,method,-amount,"OPERATING_PAYMENT",id,reason)
        write("INSERT INTO operating_payments VALUES(?,?,?,?,?,?,?,?,?)",actor.store,id,expense,amount,method,paidOn,actor.id,at,op)
    }
    @Synchronized fun recordOperatingExpense(op: String,id: String,ruleId: String?,due: String,label: String,amount: Long,from: String,to: String,document: String,paid: Long,method: String,paidOn: String,reason: String): JSONObject {
        val clean=GovernancePolicy.label(label);bounded(amount,true);bounded(paid);checkRule(paid<=amount,"OVERPAYMENT");costPeriod(from,to);LocalDate.parse(due);nonblank(reason);checkRule(document.length<=120,"INVALID_TEXT")
        return command("cost.write",op,json("kind" to "OPERATING_EXPENSE","id" to id,"rule" to ruleId,"due" to due,"label" to clean,"amount" to amount,"from" to from,"to" to to,"document" to document,"paid" to paid,"method" to method,"paidOn" to paidOn,"reason" to reason)) {at ->
            ruleId?.let {rid ->
                val rule=one("SELECT * FROM operating_rules WHERE store=? AND id=? AND active=1",actor.store,rid) ?: error("EXPENSE_RULE_UNKNOWN")
                // Modification n° 4 — salaires : aucune dépense réelle sur
                // une ancienne règle « Salaires » (elle ne génère déjà plus
                // d'échéance) — les salaires passent par les fiches employés.
                checkRule(rule.getValue("category")!=CatalogPresets.salaryRuleCategory && rule.getValue("category")!=CatalogPresets.salaryOperatingLabel,"EXPENSE_SALARY_AUTOMATIC")
                checkRule(GovernancePolicy.occurrence(rule.getValue("first_due")!!,rule.getValue("cadence")!!,due),"EXPENSE_DUE_INVALID")
                if(rule["scope"]=="COMPANY")auth("cost.company.write")
            }
            insertOperatingExpense(op,at,id,ruleId,due,clean,amount,from,to,document,paid,method,paidOn,reason)
        }
    }
    private fun insertOperatingExpense(op:String,at:String,id:String,ruleId:String?,due:String,clean:String,amount:Long,from:String,to:String,document:String,paid:Long,method:String,paidOn:String,reason:String):JSONObject {
            // Modification n° 4 — salaires : le libellé canonique est
            // réservé à la ligne automatique — aucune dépense réelle (y
            // compris dépense courante de caisse) ne peut le porter, sinon
            // elle serait exclue du K comme historique tout en ayant été
            // payée, ou comptée en double si elle passait.
            checkRule(clean!=CatalogPresets.salaryOperatingLabel,"EXPENSE_SALARY_AUTOMATIC")
            val source="expense:$id"
            write("INSERT INTO cost_sources(store,id,source_key,classification,label,amount,period_from,period_to,document_ref,actor,at,reason,nature) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",actor.store,source,"expense:$id","OPERATING",clean,amount,from,to,document,actor.id,at,reason,"ACTUAL")
            write("INSERT INTO operating_expenses VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",actor.store,id,ruleId,due,clean,amount,from,to,source,document,actor.id,at,op)
            if(paid>0)expensePayment(op,at,"expense-pay:$op",id,paid,method,paidOn,reason)
            return json("expense" to id,"source" to source,"amount" to amount,"paid" to paid,"due" to amount-paid).also {log(op,at,id,"OPERATING_EXPENSE_RECORDED",reason,json(),it)}
    }
    @Synchronized fun recordDailyCashExpense(op:String,session:String,label:String,amount:Long,reason:String):JSONObject {
        val clean=GovernancePolicy.label(label);bounded(amount,true);nonblank(reason)
        checkRule(reason.length<=500,"INVALID_TEXT")
        return command("cash.use",op,json("kind" to "DAILY_CASH_EXPENSE","session" to session,"label" to clean,"amount" to amount,"reason" to reason)) {at ->
            auth("cash.read")
            val cash=activeCash() ?: error("CASH_SESSION_REQUIRED")
            checkRule(cash["id"]==session,"CASH_SESSION_REQUIRED")
            val today=LocalDate.now().toString()
            insertOperatingExpense(op,at,"daily:$op",null,today,clean,amount,today,today,"",amount,"CASH",today,reason)
        }
    }
    private fun dailyExpenseTotal(session:String):Long = scalar("SELECT COALESCE(SUM(-c.amount),0) FROM all_commercial_cash c JOIN operating_payments p ON p.store=c.store AND p.id=c.reference WHERE c.store=? AND c.session=? AND c.kind='OPERATING_PAYMENT' AND p.expense LIKE 'daily:%'",actor.store,session)
    @Synchronized fun dailyCashExpenses(session:String):JSONObject {
        auth("cash.read")
        fun array(sql: String, store: String, session: String)=JSONArray(rows(sql,store,session).map(::mapJson))
        checkRule(activeCash()?.get("id")==session,"CASH_SESSION_REQUIRED")
        val query="FROM all_commercial_cash c JOIN operating_payments p ON p.store=c.store AND p.id=c.reference JOIN operating_expenses e ON e.store=p.store AND e.id=p.expense WHERE c.store=? AND c.session=? AND c.kind='OPERATING_PAYMENT' AND e.id LIKE 'daily:%'"
        return json("total" to scalar("SELECT COALESCE(SUM(-c.amount),0) $query",actor.store,session),
            "items" to array("SELECT e.id,e.label,-c.amount AS amount,c.at $query ORDER BY c.at DESC,c.id LIMIT 30",actor.store,session))
    }
    @Synchronized fun payOperatingExpense(op: String,id: String,amount: Long,method: String,paidOn: String,reason: String): JSONObject {
        nonblank(reason)
        return command("cost.write",op,json("kind" to "OPERATING_PAYMENT","expense" to id,"amount" to amount,"method" to method,"paidOn" to paidOn,"reason" to reason)) {at ->
            expensePayment(op,at,"expense-pay:$op",id,amount,method,paidOn,reason)
            json("expense" to id,"paid" to expensePaid(id)).also {log(op,at,id,"OPERATING_EXPENSE_PAID",reason,json(),it)}
        }
    }
    @Synchronized fun voidOperatingExpense(op: String,id: String,reason: String): JSONObject {
        nonblank(reason)
        return command("cost.write",op,json("kind" to "OPERATING_VOID","expense" to id,"reason" to reason)) {at ->
            auth("credit.approve");val row=expenseRow(id)
            checkRule(one("SELECT expense FROM operating_voids WHERE store=? AND expense=?",actor.store,id)==null,"EXPENSE_VOID")
            val shares=rows("SELECT target_store FROM cost_company_shares WHERE origin_store=? AND source=?",actor.store,row.getValue("source")!!)
            if(shares.isNotEmpty()) {
                auth("cost.company.write");checkRule(scopeAuthorizer!=null,"COST_SCOPE_AUTH_REQUIRED")
                shares.forEach {share ->val target=share.getValue("target_store")!!;scopeAuthorizer!!.invoke(target,"cost.company.write");write("INSERT INTO cost_source_voids VALUES(?,?,?,?,?)",target,"company:${actor.store}:${row.getValue("source")}:$target",actor.id,at,reason)}
            }
            write("INSERT INTO cost_source_voids VALUES(?,?,?,?,?)",actor.store,row.getValue("source"),actor.id,at,reason)
            rows("SELECT method,SUM(amount) amount FROM operating_payments WHERE store=? AND expense=? GROUP BY method",actor.store,id).forEach {pay ->
                commercialCash(op,at,pay.getValue("method")!!,pay.getValue("amount")!!.toLong(),"OPERATING_REFUND","$id:${pay.getValue("method")}",reason)
            }
            write("INSERT INTO operating_voids VALUES(?,?,?,?,?,?)",actor.store,id,actor.id,at,reason,op)
            json("expense" to id,"refunded" to expensePaid(id)).also {log(op,at,id,"OPERATING_EXPENSE_VOIDED",reason,mapJson(row),it)}
        }
    }
    @Synchronized fun operatingView(): JSONObject {
        auth("cost.read")
        val rules=rows("SELECT * FROM operating_rules WHERE store=? ORDER BY label",actor.store)
        val expenses=rows("SELECT e.*,EXISTS(SELECT 1 FROM operating_voids v WHERE v.store=e.store AND v.expense=e.id) voided,COALESCE((SELECT SUM(p.amount) FROM operating_payments p WHERE p.store=e.store AND p.expense=e.id),0) paid FROM operating_expenses e WHERE e.store=? ORDER BY e.due DESC,e.id",actor.store)
        val occurrences=JSONArray();val today=LocalDate.now();val through=today.plusMonths(3).toString()
        // Modification n° 4 — salaires : les anciennes règles de catégorie
        // « Salaires » ne génèrent plus d'échéance — la ligne est calculée
        // depuis les fiches employés ; elles restent listées dans « rules »
        // et sont exposées séparément comme historique (legacySalaryRules).
        rules.filter {it["active"]=="1" && it["category"]!=CatalogPresets.salaryRuleCategory && it["category"]!=CatalogPresets.salaryOperatingLabel}.forEach {rule ->
            GovernancePolicy.dueDates(rule.getValue("first_due")!!,rule.getValue("cadence")!!,through).forEach {due ->
                if(expenses.none {it["rule"]==rule["id"] && it["due"]==due})occurrences.put(json("rule" to rule["id"],"label" to rule["label"],"amount" to rule.getValue("amount")!!.toLong(),"due" to due,"late" to LocalDate.parse(due).isBefore(today)))
            }
        }
        return json("rules" to JSONArray(rules.map {mapJson(it)}),"expenses" to JSONArray(expenses.map {mapJson(it)}),"occurrences" to occurrences,
            "payments" to JSONArray(rows("SELECT * FROM operating_payments WHERE store=? ORDER BY at DESC",actor.store).map {mapJson(it)}),
            // Modification n° 4 — salaires : total mensuel automatique et
            // anciennes règles manuelles (historique, non comptées).
            // Volet « Employés Bento & Salaires » : détail par salarié
            // (boîte ⓘ) et alerte « aucun salaire défini ».
            "salaryMonthlyTotal" to salaryMonthlyTotal(),
            "salaryLabel" to CatalogPresets.salaryOperatingLabel,
            "salaryBreakdown" to salaryBreakdown(),
            "hasAnySalary" to hasAnySalary(),
            "legacySalaryRules" to JSONArray(rules.filter {it["category"]==CatalogPresets.salaryRuleCategory || it["category"]==CatalogPresets.salaryOperatingLabel}.map {mapJson(it)}))
    }
    @Synchronized fun invoiceProfile(): JSONObject {
        auth("sale.read");return one("SELECT * FROM invoice_profiles WHERE store=?",actor.store)?.let {mapJson(it)} ?: json("revision" to -1,"template" to "CLASSIQUE","profile" to "{}","locked" to 0)
    }
    @Synchronized fun saveInvoiceProfile(op: String,revision: Long,template: String,profile: String,lock: Boolean,reason: String): JSONObject {
        InvoiceTemplate.valueOf(template);nonblank(reason);checkRule(profile.length<=8000,"INVALID_TEXT");val p=JSONObject(profile)
        for(key in listOf("name","company","address","city","phone","code"))checkRule(p.optString(key).length<=300,"INVALID_TEXT")
        return command("mode.manage",op,json("kind" to "INVOICE_PROFILE","revision" to revision,"template" to template,"profile" to p,"locked" to lock,"reason" to reason)) {at ->
            val old=one("SELECT * FROM invoice_profiles WHERE store=?",actor.store)
            checkRule((old?.get("revision")?.toLong() ?: -1)==revision,"INVOICE_PROFILE_REVISION")
            checkRule(old?.get("locked")!="1","INVOICE_PROFILE_LOCKED")
            checkRule(!lock || p.optString("name").isNotBlank(),"INVOICE_PROFILE_NAME")
            write("INSERT OR REPLACE INTO invoice_profiles VALUES(?,?,?,?,?,?,?)",actor.store,template,p.toString(),if(lock)1 else 0,revision+1,actor.id,at)
            json("revision" to revision+1,"template" to template,"locked" to lock).also {log(op,at,actor.store,"INVOICE_PROFILE_SAVED",reason,old?.let {mapJson(it)} ?: json(),it)}
        }
    }
    @Synchronized fun unlockInvoiceProfile(op: String,revision: Long,reason: String): JSONObject {
        nonblank(reason)
        return command("mode.manage",op,json("kind" to "INVOICE_PROFILE_UNLOCK","revision" to revision,"reason" to reason)) {at ->
            checkRule(actor.role=="OWNER","OWNER_REQUIRED")
            val old=one("SELECT * FROM invoice_profiles WHERE store=?",actor.store) ?: error("INVOICE_PROFILE_UNKNOWN")
            checkRule(old.getValue("revision")!!.toLong()==revision && old["locked"]=="1","INVOICE_PROFILE_REVISION")
            write("UPDATE invoice_profiles SET locked=0,revision=revision+1,actor=?,at=? WHERE store=? AND revision=?",actor.id,at,actor.store,revision)
            json("revision" to revision+1).also {log(op,at,actor.store,"INVOICE_PROFILE_UNLOCKED",reason,mapJson(old),it)}
        }
    }
    private fun documentPermission(entity: String)=if(entity=="EXPENSE")"cost.write" else AttachmentPolicy.permissionFor(entity)
    private fun documentTarget(entity: String,target: String,subId: String?) {if(entity=="EXPENSE")expenseRow(target) else attachmentTarget(entity,target,subId)}
    @Synchronized fun attachDocument(op: String,id: String,entity: String,target: String,subId: String?,name: String,mime: String,bytes: ByteArray): JSONObject {
        checkRule(id.matches(Regex("[A-Za-z0-9_-]{1,100}")),"DOCUMENT_ID")
        GovernancePolicy.document(bytes,mime);val safe=GovernancePolicy.filename(name,mime)
        val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
        return command(documentPermission(entity),op,json("kind" to "BINARY_DOCUMENT","id" to id,"entity" to entity,"target" to target,"sub" to subId,"name" to safe,"mime" to mime,"sha256" to hash)) {at ->
            documentTarget(entity,target,subId)
            checkRule(scalar("SELECT COUNT(*) FROM binary_documents d WHERE d.store=? AND d.entity=? AND d.target=? AND d.sub_id=? AND NOT EXISTS(SELECT 1 FROM binary_document_voids v WHERE v.store=d.store AND v.document=d.id)",actor.store,entity,target,subId ?: "")<20,"ATTACHMENT_LIMIT")
            insertBinaryProof(op,at,id,entity,target,subId,safe,mime,bytes,hash)
        }
    }
    private fun insertBinaryProof(op: String,at: String,id: String,entity: String,target: String,subId: String?,safe: String,mime: String,bytes: ByteArray,hash: String): JSONObject {
            write("INSERT INTO binary_documents VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",actor.store,id,entity,target,subId ?: "",safe,mime,bytes.size,hash,"",actor.id,at,op)
            var offset=0;var part=0
            while(offset<bytes.size){val end=minOf(offset+49152,bytes.size);val chunk=bytes.copyOfRange(offset,end);write("INSERT INTO binary_document_chunks VALUES(?,?,?,?)",actor.store,id,part,java.util.Base64.getEncoder().encodeToString(chunk));chunk.fill(0);offset=end;part++}
            return json("document" to id,"name" to safe,"mime" to mime,"size" to bytes.size,"sha256" to hash).also {log(op,at,id,"DOCUMENT_ATTACHED",safe,json(),it)}
    }
    @Synchronized fun documents(entity: String,target: String,subId: String?): JSONObject {
        auth(if(entity in setOf("CHARGE","EXPENSE"))"cost.read" else "stock.read");documentTarget(entity,target,subId)
        return json("documents" to JSONArray(rows("SELECT d.id,d.name,d.mime,d.size,d.sha256,d.actor,d.at FROM binary_documents d WHERE d.store=? AND d.entity=? AND d.target=? AND d.sub_id=? AND NOT EXISTS(SELECT 1 FROM binary_document_voids v WHERE v.store=d.store AND v.document=d.id) ORDER BY d.at DESC",actor.store,entity,target,subId ?: "").map {mapJson(it)}))
    }
    internal fun clearDocumentExports() {
        java.io.File(contextForReads.cacheDir,"exports/documents").listFiles()?.filter {it.isFile}?.forEach {it.delete()}
    }
    @Synchronized fun documentBytes(id: String): Pair<String,ByteArray> {
        val row=one("SELECT * FROM binary_documents d WHERE d.store=? AND d.id=? AND NOT EXISTS(SELECT 1 FROM binary_document_voids v WHERE v.store=d.store AND v.document=d.id)",actor.store,id) ?: error("DOCUMENT_UNKNOWN")
        auth(if(row["entity"] in setOf("CHARGE","EXPENSE"))"cost.read" else "stock.read")
        val output=java.io.ByteArrayOutputStream()
        rows("SELECT payload FROM binary_document_chunks WHERE store=? AND document=? ORDER BY part",actor.store,id).forEach {chunk ->
            val bytes=java.util.Base64.getDecoder().decode(chunk.getValue("payload")!!)
            checkRule(output.size()+bytes.size<=8388608,"DOCUMENT_SIZE");output.write(bytes);bytes.fill(0)
        }
        val bytes=output.toByteArray();checkRule(bytes.size==row.getValue("size")!!.toInt(),"DOCUMENT_HASH_MISMATCH")
        val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
        checkRule(hash==row["sha256"],"DOCUMENT_HASH_MISMATCH");return row.getValue("mime")!! to bytes
    }
    @Synchronized fun detachDocument(op: String,id: String,reason: String): JSONObject {
        nonblank(reason);val row=one("SELECT entity FROM binary_documents WHERE store=? AND id=?",actor.store,id) ?: error("DOCUMENT_UNKNOWN")
        return command(documentPermission(row.getValue("entity")!!),op,json("kind" to "DOCUMENT_REMOVE","id" to id,"reason" to reason)) {at ->
            write("INSERT INTO binary_document_voids VALUES(?,?,?,?,?,?)",actor.store,id,actor.id,at,reason,op)
            json("document" to id).also {log(op,at,id,"DOCUMENT_REMOVED",reason,json(),it)}
        }
    }
    @Synchronized fun referenceChoices(): JSONObject {
        auth("stock.read");return json("choices" to JSONArray(rows("SELECT * FROM reference_choices WHERE store=? ORDER BY kind,parent,value",actor.store).map {mapJson(it)}))
    }
    private fun managedReferenceParent(parent: String): Boolean = !parent.startsWith("@") || parent in setOf("@SUPPLIER_TYPE","@LOT_CHARGE")
    @Synchronized fun ownerRemoveReferenceChoice(op: String,kind: String,parent: String,value: String,revision: Long,reason: String): JSONObject {
        return ownerSetReferenceStatus(op,kind,parent,value,revision,false,reason)
    }
    @Synchronized fun ownerSetReferenceStatus(op: String,kind: String,parent: String,value: String,revision: Long,active: Boolean,reason: String): JSONObject {
        validateSession();checkRule(actor.role=="OWNER","OWNER_REQUIRED")
        checkRule(managedReferenceParent(parent) && kind in setOf("FORMAT","ATTRIBUTE","VALUE"),"REFERENCE_PARENT")
        nonblank(reason)
        val permission=when(parent){"@SUPPLIER_TYPE" -> "buy.write";"@LOT_CHARGE" -> "cost.write";else -> "catalog.write"}
        return command(permission,op,json("kind" to "REFERENCE_STATUS","referenceKind" to kind,"parent" to parent,"value" to value,"revision" to revision,"active" to active,"reason" to reason)) {at ->
            val current=one("SELECT * FROM reference_choices WHERE store=? AND kind=? AND parent=? AND value=?",actor.store,kind,parent,value) ?: error("REFERENCE_UNKNOWN")
            checkRule(current["revision"]?.toLong()==revision,"REFERENCE_REVISION")
            checkRule((current["active"]=="1")!=active,"REFERENCE_REVISION")
            write("UPDATE reference_choices SET active=?,revision=revision+1,actor=?,at=? WHERE store=? AND kind=? AND parent=? AND value=?",if(active)1 else 0,actor.id,at,actor.store,kind,parent,value)
            json("kind" to kind,"parent" to parent,"value" to value,"active" to active).also {log(op,at,value,if(active)"REFERENCE_RESTORED" else "REFERENCE_REMOVED",reason,mapJson(current),it)}
        }
    }
    @Synchronized fun saveReferenceChoice(op: String,kind: String,parent: String,value: String,revision: Long,active: Boolean,reason: String): JSONObject {
        checkRule(!parent.startsWith(SALE_PRICE_PREFIX),"REFERENCE_PARENT")
        checkRule(managedReferenceParent(parent),"REFERENCE_PARENT")
        if(!active)checkRule(actor.role=="OWNER","OWNER_REQUIRED")
        val clean=GovernancePolicy.label(value);checkRule(kind in setOf("FORMAT","ATTRIBUTE","VALUE"),"REFERENCE_KIND");checkRule(parent.length<=120,"INVALID_TEXT");nonblank(reason)
        checkRule(kind!="VALUE" || parent.isNotBlank(),"REFERENCE_PARENT")
        val permission=when(parent) {
            "@SUPPLIER_TYPE" -> {checkRule(kind=="VALUE","REFERENCE_KIND");"buy.write"}
            "@LOT_CHARGE" -> {checkRule(kind=="VALUE","REFERENCE_KIND");"cost.write"}
            else -> "catalog.write"
        }
        return command(permission,op,json("kind" to "REFERENCE_CHOICE","type" to kind,"parent" to parent,"value" to clean,"revision" to revision,"active" to active,"reason" to reason)) {at ->
            val old=one("SELECT * FROM reference_choices WHERE store=? AND kind=? AND parent=? AND value=?",actor.store,kind,parent,clean)
            if(old?.get("active")=="0" && active)checkRule(actor.role=="OWNER","OWNER_REQUIRED")
            checkRule((old?.get("revision")?.toLong() ?: -1)==revision,"REFERENCE_REVISION")
            write("INSERT OR REPLACE INTO reference_choices VALUES(?,?,?,?,?,?,?,?)",actor.store,kind,parent,clean,if(active)1 else 0,revision+1,actor.id,at)
            json("type" to kind,"value" to clean,"active" to active).also {log(op,at,clean,"REFERENCE_CHOICE_SAVED",reason,old?.let {mapJson(it)} ?: json(),it)}
        }
    }

    @Synchronized fun saveSupplyDraft(kind: String,operation: String,payload: String): Boolean {
        auth("buy.write");checkRule(kind in setOf("DIRECT","ORDER") && payload.length<=250000,"DRAFT_INVALID")
        val parsed=JSONObject(payload);checkRule(parsed.getInt("version")==1 && parsed.getString("operation")==operation && parsed.getBoolean("direct")== (kind=="DIRECT"),"DRAFT_INVALID")
        return inSessionTransaction {
            db.beginTransaction();try {
                val retired=one("SELECT operation FROM retired_supply_drafts WHERE store=? AND actor=? AND operation=?",actor.store,actor.id,operation)!=null
                val committed=one("SELECT id FROM operations WHERE id=?",operation)!=null
                if(!retired && !committed)write("INSERT OR REPLACE INTO supply_journey_drafts VALUES(?,?,?,?,?,?)",actor.store,actor.id,kind,operation,payload,Instant.now().toString())
                db.setTransactionSuccessful();!retired && !committed
            } finally {db.endTransaction()}
        }
    }
    @Synchronized fun discardSupplyDraft(kind: String,operation: String) {
        checkRule(kind in setOf("DIRECT","ORDER") && operation.matches(Regex("[A-Za-z0-9_-]{1,100}")),"DRAFT_INVALID")
        val op="discard-supply:$operation"
        command("buy.write",op,json("kind" to "SUPPLY_DRAFT_DISCARD","draftKind" to kind,"draft" to operation)) {at ->
            checkRule(one("SELECT id FROM operations WHERE id=?",operation)==null,"DRAFT_INVALID")
            val previous=one("SELECT operation FROM supply_journey_drafts WHERE store=? AND actor=? AND kind=?",actor.store,actor.id,kind)
            checkRule(previous==null || previous["operation"]==operation,"DRAFT_INVALID")
            write("INSERT OR IGNORE INTO retired_supply_drafts VALUES(?,?,?)",actor.store,actor.id,operation)
            write("DELETE FROM supply_journey_drafts WHERE store=? AND actor=? AND kind=? AND operation=?",actor.store,actor.id,kind,operation)
            json("kind" to kind,"removed" to true).also {
                log(op,at,operation,"SUPPLY_DRAFT_DISCARDED","Abandon confirmé du brouillon",json("kind" to kind),it)
            }
        }
        runCatching {
            if(one("SELECT operation FROM supply_journey_drafts WHERE store=? AND actor=? AND kind=?",actor.store,actor.id,kind)==null)
                SupplyCheckpoint.clearProof(contextForReads,actor,kind)
        }
    }
    @Synchronized fun saveSupplyJourney(op: String,orderId: String,direct: Boolean,supplierId: String,invoice: String,
        lines: List<SupplyJourneyInput>,quote: FxQuote,on: String,expected: String?,paidOriginal: String,method: String,reason: String,paymentQuote: FxQuote=quote,paidShopOverride: Long?=null,newLot: SupplyNewLotInput?=null,proof: SupplyProofInput?=null,globalPrice: String?=null,globalWeights: Map<String,Long> = emptyMap(),globalBasis: String="CUSTOM",fundingSource:String="CAPITAL"): JSONObject {
        checkRule(lines.size in 1..1000 && lines.map {it.id}.distinct().size==lines.size,"ORDER_LINES_INVALID")
        newLot?.let {lot ->
            checkRule(lines.all {it.lot==lot.id} && lot.charges.size<=50 && lot.charges.map {it.id}.distinct().size==lot.charges.size,"LOT_REQUIRED")
            CatalogPolicy.optionalLabel(lot.label);LocalDate.parse(lot.effectiveDate)
            lot.charges.forEach {CatalogPolicy.label(it.label);bounded(it.amount);checkRule(it.basis in setOf("PURCHASE_VALUE","QUANTITY","CUSTOM"),"COST_WEIGHT_INVALID")}
        }
        val proofHash=proof?.let {
            checkRule(it.id.matches(Regex("[A-Za-z0-9_-]{1,100}")),"DOCUMENT_ID")
            GovernancePolicy.document(it.bytes,it.mime)
            MessageDigest.getInstance("SHA-256").digest(it.bytes).joinToString(""){b -> "%02x".format(b)}
        }
        quote.checked();val day=LocalDate.parse(on);checkRule(!day.isAfter(LocalDate.now()),"RECEIPT_DATE_FUTURE")
        expected?.let {LocalDate.parse(it)}
        checkRule(quote.target==LocaleSettingsHolder.currencyCode,"FX_SHOP_CURRENCY_CHANGED")
        paymentQuote.checked();checkRule(paymentQuote.target==quote.target,"FX_SHOP_CURRENCY_CHANGED")
        val paid=paidShopOverride?.let {bounded(it)} ?: FxPolicy.toShop(paidOriginal,paymentQuote)
        val apportioned=globalPrice?.let {price ->
            checkRule(globalWeights.keys==lines.map {it.id}.toSet() && globalWeights.values.all {it in 1..1_000_000_000_000L},"COST_WEIGHT_INVALID")
            checkRule(globalBasis in setOf("CUSTOM","QUANTITY","WEIGHT","VOLUME","PURCHASE_VALUE"),"COST_WEIGHT_INVALID")
            val dimension=when(globalBasis){"WEIGHT" -> "kg";"VOLUME" -> "litre";"PURCHASE_VALUE" -> quote.source;else -> "weight"}
            CostEngine.allocate(FxPolicy.toShop(price,quote),CostEngine.AllocationBasis.valueOf(globalBasis),lines.map {line ->
                CostEngine.AllocationTarget(line.id,dimension,CostEngine.Exact(globalWeights.getValue(line.id),1))
            }).shares
        }
        val total=globalPrice?.let {FxPolicy.toShop(it,quote)} ?: lines.fold(0L){sum,line -> Math.addExact(sum,FxPolicy.toShop(line.originalAmount,quote))}
        val split=SupplierPaymentSplit.of(total,paid)
        checkRule(FinancialIntegrity.paymentMethod(method),"PAYMENT_METHOD_INVALID")
        val linePayload=lines.map {line ->
            val receipt=line.receipt?.let {r ->json("received" to r.received,"accepted" to r.accepted,"refused" to r.refused,"pending" to r.pending)}
            val fees=JSONArray(line.fees.map {fee ->json("label" to fee.first,"amount" to fee.second)})
            val parts=JSONArray(line.parts.map {part ->json("quantity" to part.quantity,"packaging" to part.packagingId)})
            json("id" to line.id,"lot" to line.lot,"product" to line.product,"amount" to line.originalAmount,
                "expiry" to line.expiry,"reason" to line.reason,"fees" to fees,"parts" to parts,"receipt" to receipt)
        }
        val payload=json("kind" to "SUPPLY_JOURNEY","order" to orderId,"direct" to direct,"supplier" to supplierId,
            "invoice" to invoice,"on" to on,"expected" to expected,"source" to quote.source,"target" to quote.target,
            "rate" to quote.rate,"rateDate" to quote.date,"provider" to quote.provider,"paid" to paidOriginal,
            "method" to method,"reason" to reason,"paymentCurrency" to paymentQuote.source,"paymentRate" to paymentQuote.rate,"paymentDate" to paymentQuote.date,"paymentProvider" to paymentQuote.provider,"paidShop" to paid,"paidOriginal" to paidOriginal,"fundingSource" to fundingSource,"lines" to JSONArray(linePayload))
        newLot?.let {lot -> payload.put("newLot",json("id" to lot.id,"label" to lot.label,"date" to lot.effectiveDate,"charges" to JSONArray(lot.charges.map {json("id" to it.id,"label" to it.label,"amount" to it.amount,"basis" to it.basis)})))}
        globalPrice?.let {payload.put("globalPrice",it);payload.put("globalBasis",globalBasis);payload.put("allocationWeights",JSONObject(globalWeights))}
        proof?.let {payload.put("proof",json("id" to it.id,"name" to it.name,"mime" to it.mime,"sha256" to proofHash))}
        return command("buy.write",op,payload) {at ->
            if(direct)auth("receive.validate")
            if(paid>0) {
                auth("supplier.accounts")
                if(fundingSource=="CAPITAL")checkRule(fundingBalance(method)>=paid,"CAPITAL_INSUFFICIENT")
            }
            val supplier=one("SELECT d.*,p.country,p.currency FROM supplier_directory d LEFT JOIN supplier_profiles p ON p.store=d.store AND p.supplier=d.id WHERE d.store=? AND d.id=? AND d.archived=0",actor.store,supplierId) ?: error("SUPPLIER_UNKNOWN_OR_ARCHIVED")
            nonblank(supplier["country"].orEmpty());nonblank(supplier["currency"].orEmpty())
            if(!direct) {
                write("INSERT INTO purchase_orders(id,store,supplier_id,invoice,status,ordered_at,expected_at,actor) VALUES(?,?,?,?,?,?,?,?)",orderId,actor.store,supplierId,invoice.ifBlank {"Sans facture pour le moment"},OrderPolicy.ORDERED,at,expected,actor.id)
                assignReference("CMD",orderId,actor.store,at)
            }
            newLot?.let {lot ->
                checkRule(one("SELECT id FROM lots WHERE id=?",lot.id)==null,"LOT_STORE_CONFLICT")
                write("INSERT INTO lots VALUES(?,?)",lot.id,actor.store)
                assignReference("LOT",lot.id,actor.store,at)
                write("INSERT INTO purchase_lot_details(store,lot,label,mode,ordered_at) VALUES(?,?,?,?,?)",actor.store,lot.id,CatalogPolicy.optionalLabel(lot.label) ?: "",if(direct)"DIRECT" else "TRACKED",lot.effectiveDate)
                if(lot.charges.isNotEmpty())auth("cost.write")
                lot.charges.forEach {c ->
                    write("INSERT INTO lot_common_charges VALUES(?,?,?,?,?,?,0,?,?)",actor.store,lot.id,c.id,c.label,c.amount,c.basis,actor.id,at)
                    log(op,at,c.id,"LOT_COMMON_CHARGE_SAVED",reason,json(),json("lot" to lot.id,"amount" to c.amount,"basis" to c.basis))
                }
                log(op,at,lot.id,"SUPPLY_LOT_CREATED",reason,json(),json("effectiveDate" to lot.effectiveDate,"label" to lot.label))
            }
            val openLots=lines.map {it.lot}.distinct().filterNot(::lotHasReceipts)
            lines.forEach {line ->
                checkRule((line.receipt!=null)==direct,"PURCHASE_RECEIPT_REQUIRED")
                val amount=apportioned?.getValue(line.id) ?: FxPolicy.toShop(line.originalAmount,quote)
                purchaseRows(op,at,line.id,line.lot,"${supplier.getValue("name")} · $on",if(direct)"DIRECT" else "TRACKED",line.product,supplierId,invoice.ifBlank {"Sans facture pour le moment"},line.parts,amount,line.expiry,line.receipt,line.reason.ifBlank {reason},reallocate=false)
                if(!direct)write("INSERT INTO purchase_order_lines(order_id,supply) VALUES(?,?)",orderId,line.id)
                write("INSERT INTO purchase_fx VALUES(?,?,?,?,?,?,?,?,?,?)",line.id,actor.store,quote.source,quote.target,line.originalAmount,quote.rate,quote.date,quote.provider,on,op)
                line.fees.forEachIndexed {index,fee ->
                    auth("cost.write");val source="fee:${line.id}:$index";val run="alloc:${line.id}:$index"
                    sourceInsert(actor.store,source,source,"DIRECT",fee.first,fee.second,on,on,invoice.ifBlank {null},at,reason)
                    write("INSERT INTO cost_direct_runs VALUES(?,?,?,?,?,?,?,0,?,?,?)",actor.store,run,source,"DIRECT",quote.target,json(line.id to "1").toString(),"LARGEST_REMAINDER_STABLE_ID",actor.id,at,reason)
                    write("INSERT INTO cost_direct_shares VALUES(?,?,?,?,?,?)",actor.store,run,line.id,fee.second,fee.second.toString(),"1")
                    write("UPDATE cost_direct_runs SET sealed=1 WHERE store=? AND id=?",actor.store,run)
                    log(op,at,source,"DIRECT_COST_ALLOCATED",reason,json(),json("supply" to line.id,"amount" to fee.second))
                }
            }
            openLots.forEach {lot ->reallocateLotCommonCharges(op,at,lot,reason,"$op:$lot",allowReceived=true)}
            proof?.let {
                val entity=if(direct)"SUPPLY" else "ORDER"
                val target=if(direct)lines.first().id else orderId
                auth(documentPermission(entity));documentTarget(entity,target,null)
                insertBinaryProof(op,at,it.id,entity,target,null,GovernancePolicy.filename(it.name,it.mime),it.mime,it.bytes,checkNotNull(proofHash))
            }
            if(paid>0) {
                val payment="pay:$op"
                postSupplierFunding(op,at,method,paid,payment,reason,fundingSource)
                write("INSERT INTO supplier_account_entries VALUES(?,?,?,?,?,?,?,?,?,?)",payment,actor.store,supplierId,-paid,"PAYMENT",invoice.ifBlank {"Achat"}+" · "+op,actor.id,at,reason,op)
                if(!direct)write("INSERT INTO supplier_advance_orders VALUES(?,?)",payment,orderId)
                log(op,at,supplierId,"SUPPLIER_PAYMENT_RECORDED",reason,json(),json("amount" to paid,"original" to paidOriginal,"currency" to paymentQuote.source,"rate" to paymentQuote.rate,"rateDate" to paymentQuote.date,"provider" to paymentQuote.provider,"shopAmount" to paid,"method" to method,"fundingSource" to fundingSource,"applied" to split.applied,"advance" to split.advance))
            }
            write("DELETE FROM supply_journey_drafts WHERE store=? AND actor=? AND operation=?",actor.store,actor.id,op)
            json("order" to if(direct)null else orderId,"lines" to lines.size,"total" to total,"paid" to paid,"due" to split.due,"applied" to split.applied,"advance" to split.advance,"supplierBalance" to supplierBalance(supplierId)).also {log(op,at,op,if(direct)"DIRECT_PURCHASE_COMPLETED" else "PURCHASE_ORDER_CREATED",reason,json(),it)}
        }
    }

    @Synchronized fun addCustomer(op: String,id: String,name: String,creditLimit: Long): JSONObject {
        nonblank(id);nonblank(name);bounded(creditLimit)
        return command("customers.write",op,JSONArray(listOf(id,name,creditLimit))) { at ->
            if(creditLimit>0)auth("credit.approve")
            write("INSERT INTO customers VALUES(?,?,?)",id,name.trim(),creditLimit)
            write("INSERT INTO customer_stores VALUES(?,?)",id,actor.store)
            json("customer" to id).also { log(op,at,id,"CUSTOMER_CREATED","Création client",json(),json("credit_limit" to creditLimit)) }
        }
    }
    @Synchronized fun settle(op: String,saleId: String,method: String,amount: Long,reason: String): JSONObject {
        bounded(amount,true);nonblank(reason);checkRule(FinancialIntegrity.paymentMethod(method),"PAYMENT_METHOD_INVALID")
        return command("payment.receive",op,JSONArray(listOf(saleId,method,amount,reason))) { at ->
            auth("cash.use");val cash=activeCash() ?: error("CASH_SESSION_REQUIRED")
            val sale=one("SELECT * FROM sales WHERE id=? AND store=?",saleId,actor.store) ?: error("SALE_UNKNOWN_OR_FORBIDDEN")
            val financial=commercialSale(saleId);val paid=financial.getValue("paid")!!.toLong()
            val total=financial.getValue("net_total")!!.toLong();checkRule(amount<=financial.getValue("due")!!.toLong(),"OVERPAYMENT")
            val pid=newId();val receipt=ReferenceNumbers.receipt(currentStoreCode(),pid)
            write("INSERT INTO payments VALUES(?,?,?,?,?)",pid,op,saleId,method,amount)
            write("INSERT INTO cash_entries VALUES(?,?,?,?,?,?)",newId(),cash.getValue("id"),pid,method,amount,op)
            sale["customer"]?.let { cid -> write("INSERT INTO account_entries VALUES(?,?,?,?,?)",newId(),op,cid,saleId,-amount) }
            val snapshot=json("id" to receipt,"sale" to saleId,"store" to actor.store,"at" to at,"amount" to amount,"method" to method,"paid_total" to paid+amount,"due" to total-paid-amount)
            write("INSERT INTO payment_receipts VALUES(?,?,?)",receipt,pid,snapshot.toString())
            snapshot.also { log(op,at,saleId,"PAYMENT_RECEIVED",reason,json("paid" to paid),it) }
        }
    }
    @Synchronized fun statement(customerId: String): JSONObject {
        auth("accounts.read");customer(customerId)
        db.beginTransaction();try {
            var running=0L;val entries=JSONArray()
            rows("SELECT ae.*,o.at,o.device FROM account_entries ae JOIN sales s ON s.id=ae.sale JOIN operations o ON o.id=ae.op WHERE ae.customer=? AND s.store=? ORDER BY o.at,ae.rowid",customerId,actor.store).forEach { row ->
                val before=running;running=Math.addExact(running,row.getValue("amount")!!.toLong())
                entries.put(json("at" to row["at"],"sale" to row["sale"],"operation" to row["op"],"amount" to row["amount"]!!.toLong(),"before" to before,"after" to running))
            }
            val result=json("customer" to customerId,"opening" to 0L,"entries" to entries,"closing" to running)
            db.setTransactionSuccessful();return result
        } finally { db.endTransaction() }
    }
    private val browseQueries by lazy { JSONObject(contextForReads.assets.open("browse_queries.json").bufferedReader().use { it.readText() }) }
    private fun validateBrowse(query: String,start: String,end: String,before: Long,limit: Int) {
        checkRule(query.length<=200,"SEARCH_TOO_LONG");checkRule(before>0 && limit in 1..100,"INVALID_PAGE")
        checkRule(start.length<=10 && end.length<=10,"INVALID_DATE_RANGE")
        val first=start.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
        val last=end.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
        checkRule(first==null || last==null || !first.isAfter(last),"INVALID_DATE_RANGE")
    }
    @Synchronized fun browseInvoices(query: String="",start: String="",end: String="",status: String="ALL",before: Long=Long.MAX_VALUE,limit: Int=30): JSONObject {
        auth("sale.read");validateBrowse(query,start,end,before,limit);checkRule(status in listOf("ALL","DUE","PAID"),"INVALID_INVOICE_FILTER")
        db.beginTransactionNonExclusive()
        try {
            val found=rows(browseQueries.getString("invoices"),actor.store,before.toString(),query,query,query,start,start,end,end,status,status,status,(limit+1).toString())
            val visible=found.take(limit)
            val entries=visible.map { row ->
                json("invoice" to JSONObject(row.getValue("payload")!!),"cursor" to row.getValue("cursor")!!.toLong(),
                    "paid" to row.getValue("paid")!!.toLong(),"due" to Math.subtractExact(row.getValue("total")!!.toLong(),row.getValue("paid")!!.toLong()))
            }
            val result=json("entries" to JSONArray(entries),"next" to if(found.size>limit)visible.last().getValue("cursor")!!.toLong() else 0L,
                "query" to query,"start" to start,"end" to end,"status" to status)
            db.setTransactionSuccessful();return result
        } finally { db.endTransaction() }
    }
    @Synchronized fun browseAudit(query: String="",start: String="",end: String="",before: Long=Long.MAX_VALUE,limit: Int=30): JSONObject {
        auth("audit.read");validateBrowse(query,start,end,before,limit)
        val found=rows(browseQueries.getString("audit"),actor.store,before.toString(),query,query,query,query,query,query,start,start,end,end,(limit+1).toString())
        val visible=found.take(limit)
        return json("entries" to JSONArray(visible.map { JSONObject(it) }),"next" to if(found.size>limit)visible.last().getValue("cursor")!!.toLong() else 0L,
            "query" to query,"start" to start,"end" to end)
    }
    /**
     * Global search (read-only): minimal labels only — never amounts or details.
     * The UI decides, per result, whether the current profile may open it
     * ("found but restricted" results stay visible but are not openable).
     */
    @Synchronized fun globalSearch(query: String): JSONObject {
        validateSession()
        val q=query.trim()
        checkRule(q.length in 2..200,"SEARCH_TOO_LONG")
        val pattern="%"+q.replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%"
        fun hits(sql: String): JSONArray {
            val out=JSONArray()
            rows(sql,actor.store,pattern).forEach { row ->
                val hit=json("id" to row.getValue("id"),"label" to row.getValue("label"))
                row["detail"]?.let {hit.put("detail",it)}
                out.put(hit)
            }
            return out
        }
        return json(
            "products" to hits("SELECT i.product id,f.name label,NULL detail FROM catalog_items i JOIN catalog_families f ON f.store=i.store AND f.id=i.family WHERE i.store=? AND i.archived=0 AND f.archived=0 AND f.name LIKE ? ESCAPE '\\' ORDER BY f.name LIMIT 8"),
            "customers" to hits("SELECT c.id id,c.name label,NULL detail FROM customers c JOIN customer_stores cs ON cs.customer=c.id WHERE cs.store=? AND NOT EXISTS(SELECT 1 FROM customer_profiles cp WHERE cp.store=cs.store AND cp.customer=c.id AND cp.active=0) AND c.name LIKE ? ESCAPE '\\' ORDER BY c.name LIMIT 8"),
            "suppliers" to hits("SELECT id,name label,NULL detail FROM supplier_directory WHERE store=? AND name LIKE ? ESCAPE '\\' ORDER BY name LIMIT 8"),
            "invoices" to hits("SELECT i.id id,i.id label,o.at detail FROM invoices i JOIN sales s ON s.id=i.sale JOIN operations o ON o.id=s.op WHERE s.store=? AND i.id LIKE ? ESCAPE '\\' ORDER BY o.at DESC LIMIT 8"))
    }
    private fun stockAt(store: String,id: String,bucket: String="AVAILABLE")=scalar("SELECT COALESCE(SUM(qty),0) FROM movements WHERE supply=? AND store=? AND bucket=?",id,store,bucket)

    /**
     * Alert facts of one store, computed from live data (ALT-001). The same
     * situations the home and the "À traiter" page have always shown, now as
     * stable-keyed facts the registry can attach a lifecycle to. Gating
     * mirrors the snapshot: stock facts need stock.read, the cash fact
     * cash.read, the receivables fact accounts.read.
     */
    private fun computeAlertFacts(store: String,cashOpen: Boolean): List<AlertFact> {
        val facts=mutableListOf<AlertFact>()
        if(allowed("cash.read") && !cashOpen)
            facts+=AlertFact("cash",AlertPolicy.KIND_CASH_CLOSED,"Caisse fermée","Ouvrez une session pour encaisser.","closed")
        if(actor.role=="OWNER" && allowed("cash.read")) {
            rows("SELECT c.id,c.at,c.expected,c.counted,c.differences,c.reason FROM cash_closures c JOIN cash_sessions s ON s.id=c.session WHERE s.store=? ORDER BY c.at DESC,c.id",store).forEach { closure ->
                val differences=JSONObject(closure.getValue("differences")!!)
                val expected=JSONObject(closure.getValue("expected")!!)
                val counted=JSONObject(closure.getValue("counted")!!)
                val channels=listOf("CASH" to "Espèces","MOBILE_MONEY" to "Mobile Money","CARD" to "Carte","BANK" to "Virement")
                val details=channels.filter {differences.optLong(it.first)!=0L}.map {(code,label) ->
                    val d=differences.optLong(code)
                    "$label : ${if(d>0)"+" else ""}${moneyText(d)} (${moneyText(counted.optLong(code))} compté, ${moneyText(expected.optLong(code))} attendu)"
                }
                if(details.isNotEmpty()) {
                    val id=closure.getValue("id")!!
                    facts+=AlertFact("cash-variance-$id",AlertPolicy.KIND_CASH_VARIANCE,"Écart de clôture",(details+"Motif : ${closure["reason"].orEmpty()}").joinToString("\n"),id)
                }
            }
        }
        if(allowed("stock.read")) {
            val today=LocalDate.now()
            val expiredIds=mutableListOf<String>();var quarantineTotal=0L
            rows("SELECT s.id,p.name,p.unit,s.expiry FROM supplies s JOIN lots l ON l.id=s.lot JOIN products p ON p.id=s.product WHERE l.store=? ORDER BY p.name,s.id",store).forEach { r ->
                val id=r.getValue("id")!!
                val pending=stockAt(store,id,"TO_DECIDE")
                if(pending>0)facts+=AlertFact(AlertPolicy.pendingKey(id),AlertPolicy.KIND_PENDING_RECEIPT,"Réception à contrôler",
                    "${r.getValue("name")} · ${qtyText(pending)} ${r.getValue("unit")} à statuer",pending.toString())
                val expiry=r["expiry"]
                if(expiry!=null && runCatching { LocalDate.parse(expiry).isBefore(today) }.getOrDefault(true))expiredIds+=id
                quarantineTotal+=stockAt(store,id,"QUARANTINE")
            }
            if(expiredIds.isNotEmpty())facts+=AlertFact("expired",AlertPolicy.KIND_EXPIRED,"Lots expirés",
                "${expiredIds.size} approvisionnements exclus du disponible.",expiredIds.joinToString(","))
            if(quarantineTotal>0)facts+=AlertFact("hold",AlertPolicy.KIND_QUARANTINE,"Stock isolé",
                "Des quantités restent en quarantaine, hors vente.",quarantineTotal.toString())
        }
        if(allowed("accounts.read")) {
            val dueRows=rows("SELECT id,due FROM sale_balances WHERE store=? AND due>0 ORDER BY id",store)
            if(dueRows.isNotEmpty()) {
                val total=dueRows.sumOf { it.getValue("due")!!.toLong() }
                facts+=AlertFact("receivables",AlertPolicy.KIND_RECEIVABLES,"Créances clients",
                    "${dueRows.size} vente(s) · ${moneyText(total)} restant à relancer.",dueRows.joinToString(",") { it.getValue("id")!! })
            }
        }
        // VF-3 : commande suivie dont la date d'arrivée attendue est dépassée
        // et dont la réception n'est pas complète — le commerçant doit
        // relancer le fournisseur. L'état de réception est dérivé des lignes.
        if(allowed("buy.write") || allowed("receive.validate")) {
            val today=LocalDate.now()
            rows("SELECT o.id,o.status,o.expected_at,d.name supplier_name FROM purchase_orders o LEFT JOIN supplier_directory d ON d.store=o.store AND d.id=o.supplier_id WHERE o.store=? AND o.status IN ('ORDERED','CONFIRMED','SHIPPED','IN_TRANSIT') AND o.expected_at IS NOT NULL",store).forEach { order ->
                val expected=runCatching { LocalDate.parse(order.getValue("expected_at")!!) }.getOrNull()
                if(expected!=null) {
                    val quantities=rows("SELECT s.ordered,COALESCE((SELECT SUM(r.received) FROM receipts r WHERE r.supply=s.id),0) received FROM purchase_order_lines l JOIN supplies s ON s.id=l.supply WHERE l.order_id=?",order.getValue("id")!!)
                        .map {it.getValue("ordered")!!.toLong() to it.getValue("received")!!.toLong()}
                    if(OrderPolicy.isLate(expected,today,order.getValue("status")!!,OrderPolicy.receptionState(quantities)))
                        facts+=AlertFact(AlertPolicy.lateOrderKey(order.getValue("id")!!),AlertPolicy.KIND_LATE_ORDER,"Commande en retard",
                            "${order["supplier_name"] ?: "Fournisseur"} · arrivée attendue le ${DateEntry.formatFr(expected)} · ${quantities.count {it.second<it.first}} ligne(s) encore en attente",
                            order.getValue("expected_at")!!)
                }
            }
        }
        // LIC-002/003: the licence situation of THIS store's trade (trial
        // ending, licence to renew, expired trade) is an alert like the
        // others; the fact itself is computed by the access repository,
        // which owns coverage, for the store being examined.
        licenseFactProvider?.invoke(store)?.let { facts+=it }
        // VF-8 (USR-002.7) : échecs de connexion répétés (fait du dépôt des accès).
        authFactProvider?.invoke(store)?.let { facts+=it }
        return facts
    }

    private fun storedStatus(row: Map<String,String?>?): AlertStatus? =
        row?.let { runCatching { AlertStatus.valueOf(it.getValue("status")!!) }.getOrNull() }

    /**
     * The alerts of the current store, with their lifecycle (ALT-001):
     * computed facts are reconciled against the alert registry — new
     * episodes appear as Active, treated alerts stay treated while the same
     * episode continues, episodes whose situation disappeared are dropped
     * (their history stays in the journal). Reading never closes an alert.
     */
    @Synchronized fun alertsView(): JSONObject {
        auth("stock.read")
        val now=Instant.now();val nowText=now.toString();val nowMs=now.toEpochMilli()
        val facts=computeAlertFacts(actor.store,activeCash()!=null)
        db.beginTransaction()
        try {
            val stored=rows("SELECT * FROM alert_states WHERE store=?",actor.store).associateBy { it.getValue("alert_key")!! }
            val views=facts.map { fact ->
                val row=stored[fact.key];val previous=storedStatus(row)
                val status=AlertPolicy.resolveEpisode(previous,row?.get("signature"),fact.signature)
                var firstSeen=row?.getValue("first_seen") ?: nowText
                var updatedAt=row?.getValue("updated_at") ?: nowText
                var updatedBy=row?.getValue("updated_by") ?: actor.id
                if(row==null) {
                    write("INSERT INTO alert_states VALUES(?,?,?,?,?,?,?,?)",actor.store,fact.key,fact.kind,status.name,fact.signature,nowText,nowText,actor.id)
                    firstSeen=nowText;updatedAt=nowText;updatedBy=actor.id
                } else if(status!=previous || row.getValue("signature")!=fact.signature || row.getValue("kind")!=fact.kind) {
                    // A treated alert whose episode changed restarts its clock;
                    // any other row keeps the first_seen of its episode.
                    if(previous==AlertStatus.DONE && status==AlertStatus.ACTIVE)firstSeen=nowText
                    write("UPDATE alert_states SET kind=?,status=?,signature=?,first_seen=?,updated_at=?,updated_by=? WHERE store=? AND alert_key=?",
                        fact.kind,status.name,fact.signature,firstSeen,nowText,actor.id,actor.store,fact.key)
                    updatedAt=nowText;updatedBy=actor.id
                }
                val firstSeenMs=runCatching { Instant.parse(firstSeen).toEpochMilli() }.getOrDefault(nowMs)
                AlertView(fact.key,fact.kind,fact.title,fact.body,status,
                    AlertPolicy.effectiveLevel(fact.kind,status,firstSeenMs,nowMs),AlertPolicy.baseLevel(fact.kind),
                    firstSeen,updatedAt,updatedBy)
            }
            val live=facts.map { it.key }.toSet()
            stored.keys.filter { it !in live && !it.startsWith("cash-variance-") }.forEach { key -> write("DELETE FROM alert_states WHERE store=? AND alert_key=?",actor.store,key) }
            db.setTransactionSuccessful()
            val sorted=views.sortedWith(compareBy({it.status==AlertStatus.DONE},{it.level.rank},{it.firstSeen}))
            return json("alerts" to JSONArray(sorted.map { v -> json("key" to v.key,"kind" to v.kind,"title" to v.title,"body" to v.body,
                "status" to v.status.name,"level" to v.level.name,"levelLabel" to v.level.label,"baseLevel" to v.baseLevel.name,
                "firstSeen" to v.firstSeen,"updatedAt" to v.updatedAt,"updatedBy" to v.updatedBy) }),
                "generatedAt" to nowText)
        } finally { db.endTransaction() }
    }

    /**
     * One lifecycle transition on one alert (ALT-001): the only way an alert
     * changes status. Guarded by alerts.manage, validated against
     * AlertPolicy, and written to the permanent journal with author and time.
     */
    @Synchronized fun setAlertStatus(op: String,key: String,target: String,reason: String): JSONObject {
        val targetStatus=runCatching { AlertStatus.valueOf(target) }.getOrElse { error("ALERT_STATUS_INVALID") }
        nonblank(reason)
        return command("alerts.manage",op,json("alert" to key,"target" to targetStatus.name,"reason" to reason)) { at ->
            val facts=computeAlertFacts(actor.store,activeCash()!=null)
            val fact=facts.firstOrNull { it.key==key } ?: error("ALERT_UNKNOWN")
            val row=one("SELECT * FROM alert_states WHERE store=? AND alert_key=?",actor.store,key)
            val previous=storedStatus(row)
            val current=AlertPolicy.resolveEpisode(previous,row?.get("signature"),fact.signature)
            checkRule(AlertPolicy.canTransition(current,targetStatus),"ALERT_TRANSITION_INVALID")
            val firstSeen=if(row==null || (previous==AlertStatus.DONE && current==AlertStatus.ACTIVE)) at else row.getValue("first_seen")!!
            if(row==null)write("INSERT INTO alert_states VALUES(?,?,?,?,?,?,?,?)",actor.store,key,fact.kind,targetStatus.name,fact.signature,firstSeen,at,actor.id)
            else write("UPDATE alert_states SET kind=?,status=?,signature=?,first_seen=?,updated_at=?,updated_by=? WHERE store=? AND alert_key=?",
                fact.kind,targetStatus.name,fact.signature,firstSeen,at,actor.id,actor.store,key)
            val event=when(targetStatus) {
                AlertStatus.IN_PROGRESS -> "ALERT_IN_PROGRESS"
                AlertStatus.DONE -> "ALERT_RESOLVED"
                AlertStatus.ACTIVE -> "ALERT_REOPENED"
            }
            json("alert" to key,"status" to targetStatus.name).also {
                log(op,at,key,event,reason,json("status" to current.name,"title" to fact.title),it)
            }
        }
    }

    /**
     * Owner dashboard, global view (DSH-001): today's key figures and the
     * alert situation of every store of the company, consolidated and per
     * store. Every store is authorized through the dashboard scope grant
     * (same company + dashboard.global in the caller's role for that store).
     * Alert counts are reconciled read-only against each store's registry —
     * the dashboard never writes another store's registry.
     */
    @Synchronized fun ownerDashboard(storeIds: List<String>): JSONObject {
        auth("dashboard.global")
        checkRule(dashboardAuthorizer!=null,"DASHBOARD_SCOPE_AUTH_REQUIRED")
        val ids=storeIds.map { nonblank(it) }.distinct()
        checkRule(ids.size in 1..50,"DASHBOARD_STORES_INVALID")
        ids.forEach { dashboardAuthorizer!!.invoke(it,"dashboard.global") }
        val today=LocalDate.now().toString();val now=Instant.now();val nowMs=now.toEpochMilli()
        var tSalesCount=0L;var tSalesTotal=0L;var tPayments=0L;var tDueCount=0L;var tDueTotal=0L;var tActive=0;var tImmediate=0
        var tMargin=0L;var tMarginKnown=true
        val storesJson=JSONArray()
        ids.forEach { sid ->
            val sales=rows(readQueries.getString("sales"),sid,today,today,today,today).first()
            val salesCount=sales.getValue("count")!!.toLong();val salesTotal=sales.getValue("total")!!.toLong()
            val credits=scalar("SELECT COALESCE(SUM(amount),0) FROM sale_credit_notes WHERE store=? AND substr(at,1,10)=?",sid,today)
            val netSales=Math.subtractExact(salesTotal,credits)
            val costs=rows("SELECT l.qty,c.unit_numerator,c.unit_denominator FROM sale_lines l JOIN sales s ON s.id=l.sale JOIN operations o ON o.id=s.op AND o.store=s.store LEFT JOIN sale_line_cost_basis c ON c.line=l.id WHERE s.store=? AND substr(o.at,1,10)=? UNION ALL SELECT -r.quantity qty,c.unit_numerator,c.unit_denominator FROM sale_returns r JOIN sale_credit_notes n ON n.id=r.note LEFT JOIN sale_line_cost_basis c ON c.line=r.line WHERE n.store=? AND substr(n.at,1,10)=? AND r.disposition='AVAILABLE'",sid,today,sid,today)
            val margin=if(costs.any {it["unit_numerator"]==null || it["unit_denominator"]==null})null else {
                val cogs=costs.fold(CostEngine.Exact(0,1)){sum,line ->
                    sum.add(exact(line.getValue("unit_numerator")!!,line.getValue("unit_denominator")!!).multiply(CostEngine.Exact(line.getValue("qty")!!.toLong(),1000)))
                }
                Math.subtractExact(netSales,cogs.decimal(0).toLong())
            }
            val charges=scalar("SELECT COALESCE(SUM(e.amount),0) FROM operating_expenses e WHERE e.store=? AND e.due=? AND NOT EXISTS(SELECT 1 FROM operating_voids v WHERE v.store=e.store AND v.expense=e.id)",sid,today)
            val result=margin?.let {Math.subtractExact(it,charges)}
            val funding=if(runCatching {dashboardAuthorizer!!.invoke(sid,"supplier.accounts")}.isSuccess)
                scalar("SELECT COALESCE(SUM(amount),0) FROM store_funding WHERE store=?",sid) else null
            if(margin==null)tMarginKnown=false else tMargin+=margin
            val payments=rows(readQueries.getString("payments"),sid,today,today,today,today).sumOf { it.getValue("amount")!!.toLong() }
            val due=rows(readQueries.getString("due"),sid).first()
            val dueCount=due.getValue("count")!!.toLong();val dueTotal=due.getValue("amount")!!.toLong()
            val cashOpen=one("SELECT s.id FROM cash_sessions s WHERE s.store=? AND NOT EXISTS(SELECT 1 FROM cash_closures c WHERE c.session=s.id) LIMIT 1",sid)!=null
            val stored=rows("SELECT * FROM alert_states WHERE store=?",sid).associateBy { it.getValue("alert_key")!! }
            val byLevel=mutableMapOf<String,Int>();val top=mutableListOf<AlertView>()
            computeAlertFacts(sid,cashOpen).forEach { fact ->
                val row=stored[fact.key];val status=AlertPolicy.resolveEpisode(storedStatus(row),row?.get("signature"),fact.signature)
                if(status!=AlertStatus.DONE) {
                    val firstSeen=row?.getValue("first_seen") ?: now.toString()
                    val firstSeenMs=runCatching { Instant.parse(firstSeen).toEpochMilli() }.getOrDefault(nowMs)
                    val level=AlertPolicy.effectiveLevel(fact.kind,status,firstSeenMs,nowMs)
                    byLevel[level.name]=(byLevel[level.name] ?: 0)+1
                    top+=AlertView(fact.key,fact.kind,fact.title,fact.body,status,level,AlertPolicy.baseLevel(fact.kind),
                        firstSeen,row?.getValue("updated_at") ?: now.toString(),row?.getValue("updated_by") ?: actor.id)
                }
            }
            val activeCount=top.size;val immediateCount=byLevel["IMMEDIATE"] ?: 0
            tSalesCount+=salesCount;tSalesTotal+=netSales;tPayments+=payments;tDueCount+=dueCount;tDueTotal+=dueTotal
            tActive+=activeCount;tImmediate+=immediateCount
            storesJson.put(json("store" to sid,"salesCount" to salesCount,"salesTotal" to netSales,"paymentsTotal" to payments,"margin" to margin,"credits" to credits,"recordedCharges" to charges,"trackedResult" to result,"funding" to funding,
                "dueCount" to dueCount,"dueTotal" to dueTotal,"cashOpen" to cashOpen,"alertsActive" to activeCount,
                "immediate" to (byLevel["IMMEDIATE"] ?: 0),"handle" to (byLevel["HANDLE"] ?: 0),
                "watch" to (byLevel["WATCH"] ?: 0),"opportunity" to (byLevel["OPPORTUNITY"] ?: 0),
                "top" to JSONArray(top.sortedWith(compareBy({it.level.rank},{it.firstSeen})).take(3).map { v ->
                    json("key" to v.key,"kind" to v.kind,"title" to v.title,"body" to v.body,"status" to v.status.name,
                        "level" to v.level.name,"levelLabel" to v.level.label,"firstSeen" to v.firstSeen) })))
        }
        return json("today" to today,"generatedAt" to now.toString(),
            "totals" to json("salesCount" to tSalesCount,"salesTotal" to tSalesTotal,"paymentsTotal" to tPayments,"margin" to if(tMarginKnown)tMargin else null,
                "dueCount" to tDueCount,"dueTotal" to tDueTotal,"alertsActive" to tActive,"alertsImmediate" to tImmediate),
            "stores" to storesJson)
    }

    @Synchronized fun invoiceStatus(saleId: String): JSONObject {
        auth("sale.read")
        val sale=one("SELECT s.net_total total,s.paid,s.due FROM sale_balances s WHERE s.id=? AND s.store=?",saleId,actor.store) ?: error("SALE_UNKNOWN_OR_FORBIDDEN")
        val total=sale.getValue("total")!!.toLong();val paid=sale.getValue("paid")!!.toLong()
        return json("total" to total,"paid" to paid,"due" to sale.getValue("due")!!.toLong())
    }
    // ---- BKP-001: online encrypted copy + backup audit trail ----
    /**
     * Consistent copy of this database, re-encrypted under [passphrase],
     * produced through the LIVE connection (sqlcipher_export): no second
     * connection ever opens the file, so a restore point or an archive can
     * be taken while the shop works. Owner only. The copy is a standalone
     * SQLCipher database carrying the same user_version.
     */
    @Synchronized fun exportCopy(target: File,passphrase: String): JSONObject {
        validateSession();checkRule(actor.role=="OWNER","OWNER_REQUIRED")
        target.parentFile?.mkdirs()
        listOf("","-wal","-shm","-journal").forEach {File(target.path+it).delete()}
        val version=scalar("PRAGMA user_version");val autoVacuum=scalar("PRAGMA auto_vacuum")
        db.execSQL("ATTACH DATABASE ? AS backup_copy KEY ?",arrayOf(target.absolutePath,passphrase))
        try {
            db.execSQL("PRAGMA backup_copy.auto_vacuum=$autoVacuum")
            db.beginTransaction()
            try {
                db.rawQuery("SELECT sqlcipher_export('backup_copy')",emptyArray<String>()).use {check(it.moveToFirst()) {"BACKUP_EXPORT_FAILED"}}
                db.execSQL("PRAGMA backup_copy.user_version=$version")
                db.setTransactionSuccessful()
            } finally {db.endTransaction()}
        } finally {db.execSQL("DETACH DATABASE backup_copy")}
        check(target.exists() && target.length()>0) {"BACKUP_EXPORT_FAILED"}
        return json("file" to target.name,"bytes" to target.length(),"version" to version)
    }
    /** Backup/restore events in the permanent audit journal (immutable like every audit row). */
    @Synchronized fun logBackupEvent(op: String,event: String,reason: String): JSONObject =
        command("audit.read",op,json("event" to event)) {at -> log(op,at,"backup",event,reason,json(),json());json("recorded" to true)}

    // ---- MOD-001/MOD-002: Standard / Expert display mode of this store ----
    // The mode only governs interface visibility (ModePolicy). It is NOT a
    // security right: every repository command below and elsewhere stays
    // guarded by AccessPolicy permissions in both modes. Mode changes are
    // owner-only (mode.manage) and journaled like every other change.
    private fun currentStoreMode(): ModePolicy.StoreModeConfig {
        val row=one("SELECT * FROM store_modes WHERE store=?",actor.store) ?: return ModePolicy.StoreModeConfig()
        return ModePolicy.StoreModeConfig(
            mode=runCatching { ModePolicy.DisplayMode.valueOf(row["mode"] ?: "STANDARD") }.getOrDefault(ModePolicy.DisplayMode.STANDARD),
            carved=ModePolicy.decodeCarved(row["carved"]),
            locked=row["locked"]=="1")
    }
    private fun modeJson(config: ModePolicy.StoreModeConfig): JSONObject =
        json("mode" to config.mode.name,"locked" to config.locked,"carved" to JSONArray(config.carved.sorted()))
    private fun writeStoreMode(at: String,config: ModePolicy.StoreModeConfig) {
        if(one("SELECT store FROM store_modes WHERE store=?",actor.store)==null)
            write("INSERT INTO store_modes VALUES(?,?,?,?,?,?)",actor.store,config.mode.name,ModePolicy.encodeCarved(config.carved),if(config.locked) 1 else 0,at,actor.id)
        else write("UPDATE store_modes SET mode=?,carved=?,locked=?,updated_at=?,updated_by=? WHERE store=?",
            config.mode.name,ModePolicy.encodeCarved(config.carved),if(config.locked) 1 else 0,at,actor.id,actor.store)
    }
    /**
     * This store's display-mode configuration, with the latest changes.
     * Readable by any signed-in user of the store: the interface needs it to
     * filter itself. An establishment without a row is Standard, nothing
     * carved, unlocked.
     */
    @Synchronized fun modeConfig(): JSONObject {
        validateSession()
        val row=one("SELECT * FROM store_modes WHERE store=?",actor.store)
        val history=rows("SELECT at,event,actor FROM audit WHERE store=? AND object_id='store-mode' ORDER BY at DESC LIMIT 5",actor.store)
        return modeJson(currentStoreMode()).also {
            it.put("updatedAt",row?.get("updated_at") ?: JSONObject.NULL)
            it.put("updatedBy",row?.get("updated_by") ?: JSONObject.NULL)
            it.put("history",JSONArray(history.map { h -> json("at" to h["at"],"event" to h["event"],"by" to h["actor"]) }))
        }
    }
    /** Owner-only mode switch (MOD-001). Refused while the configuration is locked (MOD-002). */
    @Synchronized fun setDisplayMode(op: String,mode: String,reason: String): JSONObject {
        val target=ModePolicy.parseMode(mode);nonblank(reason)
        return command("mode.manage",op,json("target" to target.name,"reason" to reason)) { at ->
            val current=currentStoreMode()
            checkRule(!current.locked,"MODE_CONFIG_LOCKED")
            val next=current.copy(mode=target)
            writeStoreMode(at,next)
            modeJson(next).also { log(op,at,"store-mode","MODE_SWITCHED",reason,modeJson(current),it) }
        }
    }
    /** Owner-only carved configuration (MOD-002): Expert capabilities kept visible in Standard mode. */
    @Synchronized fun setCarvedCapabilities(op: String,carved: List<String>,reason: String): JSONObject {
        val selection=carved.toSet();ModePolicy.validateCarved(selection);nonblank(reason)
        return command("mode.manage",op,json("carved" to JSONArray(selection.sorted()),"reason" to reason)) { at ->
            val current=currentStoreMode()
            checkRule(!current.locked,"MODE_CONFIG_LOCKED")
            val next=current.copy(carved=selection)
            writeStoreMode(at,next)
            modeJson(next).also { log(op,at,"store-mode","MODE_CARVED_UPDATED",reason,modeJson(current),it) }
        }
    }
    /**
     * Lock or unlock the whole mode configuration (MOD-002). Unlocking is
     * always available to the mode.manage holder (the owner): the lock is
     * reversible by an authorized person, never a dead end.
     */
    @Synchronized fun setModeLock(op: String,locked: Boolean,reason: String): JSONObject {
        nonblank(reason)
        return command("mode.manage",op,json("locked" to locked,"reason" to reason)) { at ->
            val current=currentStoreMode()
            checkRule(current.locked!=locked,if(locked) "MODE_ALREADY_LOCKED" else "MODE_NOT_LOCKED")
            val next=current.copy(locked=locked)
            writeStoreMode(at,next)
            modeJson(next).also { log(op,at,"store-mode",if(locked) "MODE_LOCKED" else "MODE_UNLOCKED",reason,modeJson(current),it) }
        }
    }
    override fun close() {synchronized(helperLock) {helperInstance?.close();helperInstance=null}}
}
