package cm.multicommerce.client

import android.content.Context
import net.zetetic.database.sqlcipher.SQLiteDatabase
import android.os.SystemClock
import org.json.JSONArray
import java.time.Instant
import java.util.UUID

class AccessDb(private val context: Context,name: String): EncryptedOpenHelper(context,name,10) {
    override fun onConfigure(db: SQLiteDatabase) {super.onConfigure(db)}
    override fun onCreate(db: SQLiteDatabase) {context.assets.open("access_schema.sql").bufferedReader().useLines {lines -> lines.filter {it.isNotBlank()}.forEach {db.execSQL(it)}}}
    override fun onUpgrade(db: SQLiteDatabase,oldVersion: Int,newVersion: Int) {
        check(oldVersion in 1..9 && newVersion==10) {"ACCESS_MIGRATION_REQUIRED"}
        val migrations=buildList {
            if(oldVersion<2)add("access_migration_1_2.sql")
            if(oldVersion<3)add("access_migration_2_3.sql")
            if(oldVersion<4)add("access_migration_3_4.sql")
            if(oldVersion<5)add("access_migration_4_5.sql")
            if(oldVersion<6)add("access_migration_5_6.sql")
            if(oldVersion<7)add("access_migration_6_7.sql")
            if(oldVersion<8)add("access_migration_7_8.sql")
            if(oldVersion<9)add("access_migration_8_9.sql")
            if(oldVersion<10)add("access_migration_9_10.sql")
        }
        migrations.forEach {file ->
            context.assets.open(file).bufferedReader().useLines {lines ->
                lines.filter {it.isNotBlank()}.forEach {db.execSQL(it)}
            }
        }
    }

}
class SecurityRepository(context: Context,name: String="opaline-access-v1.db",private val vault: CredentialVault=CredentialVault()): AutoCloseable {
    private val appContext=context.applicationContext
    private val databaseName=name
    // T7: same recreatable-helper pattern as LocalCommerce — a closed
    // EncryptedOpenHelper has its secret wiped and can never reopen, so
    // close() drops the instance and the next access builds a fresh one.
    private val helperLock=Any()
    @Volatile private var helperInstance: AccessDb?=null
    private val helper: AccessDb get() {
        helperInstance?.let {return it}
        return synchronized(helperLock) {helperInstance ?: AccessDb(appContext,databaseName).also {helperInstance=it}}
    }
    private val db get()=helper.writableDatabase
    private val tickets=SessionLedger {SystemClock.elapsedRealtime()}
    private val approvals=ReauthenticationWindow {SystemClock.elapsedRealtime()}
    private fun rows(sql: String,vararg args: String): List<Map<String,String>> = db.rawQuery(sql,args).use {c -> buildList {
        while(c.moveToNext())add(c.columnNames.indices.associate {c.getColumnName(it) to c.getString(it)})
    }}
    private fun row(sql: String,vararg args: String)=rows(sql,*args).firstOrNull()
    private fun write(sql: String,vararg args: Any?)=db.execSQL(sql,args)
    private fun <T> tx(work: ()->T): T {db.beginTransaction();return try {val result=work();db.setTransactionSuccessful();result} finally {db.endTransaction()}}
    private fun event(actor: String,store: String,action: String,target: String,reason: String,
        before: org.json.JSONObject=org.json.JSONObject(),after: org.json.JSONObject=org.json.JSONObject()) {
        write("INSERT INTO security_events(id,at,actor,store,event,target,reason,before_state,after_state) VALUES(?,?,?,?,?,?,?,?,?)",
            newId(),Instant.now().toString(),actor,store,action,target,nonblank(reason),before.toString(),after.toString())
    }
    fun commandBoundary(token: String,sid: String,stillActive: ()->Boolean): SessionTransactionBoundary =
        SessionTransactionBoundary(this) {
            check(stillActive()) {"SESSION_INVALID"}
            authorize(token,sid,"")
        }

    private fun store(id: String): StoreAccess {
        val r=row("SELECT * FROM stores WHERE id=?",id) ?: error("STORE_UNKNOWN")
        // VF-5: the complete store profile (address, city, phone, logo file
        // reference) lives in its own detail table so the stores row and
        // every historical positional insert stay untouched.
        val p=row("SELECT * FROM store_profiles WHERE store=?",id)
        return StoreAccess(r.getValue("id"),r.getValue("name"),r.getValue("code"),r.getValue("company"),r.getValue("sector").toInt(),
            p?.get("address").orEmpty(),p?.get("city").orEmpty(),p?.get("phone").orEmpty(),p?.get("logo_path").orEmpty(),
            p?.get("email").orEmpty(),p?.get("niu").orEmpty(),p?.get("website").orEmpty())
    }
    /**
     * VF-5: upsert of the editable profile fields. null = not provided (kept), "" = cleared.
     * Modification n° 8 — établissement : courriel, NIU et site internet
     * suivent la même convention ; le courriel est validé ici, une seule
     * fois, pour tous les appelants (création, ajout, modification, logo).
     */
    private fun saveStoreProfile(id: String,address: String?,city: String?,phone: String?,
        email: String?=null,niu: String?=null,website: String?=null) {
        if(address==null && city==null && phone==null && email==null && niu==null && website==null)return
        val current=row("SELECT * FROM store_profiles WHERE store=?",id)
        fun text(value: String?,key: String,max: Int): String = value?.trim()?.also {require(it.length<=max) {"STORE_PROFILE_INVALID"}} ?: current?.get(key).orEmpty()
        write("INSERT OR REPLACE INTO store_profiles(store,address,city,phone,logo_path,email,niu,website) VALUES(?,?,?,?,?,?,?,?)",id,
            text(address,"address",500),text(city,"city",500),text(phone,"phone",100),
            current?.get("logo_path").orEmpty(),
            email?.let {AccessPolicy.optionalEmail(it)} ?: current?.get("email").orEmpty(),
            text(niu,"niu",100),text(website,"website",500))
    }
    private fun rights(role: String): Set<String> {
        if(role=="OWNER")return AccessPolicy.permissions
        val r=row("SELECT permissions FROM roles WHERE id=?",role) ?: error("ROLE_UNKNOWN")
        return JSONArray(r.getValue("permissions")).let {a -> (0 until a.length()).map {a.getString(it)}.toSet()}.also {AccessPolicy.grants(it)}
    }
    @Synchronized fun configured(): Boolean = row("SELECT value FROM settings WHERE key='owner'")!=null
    /** Modification n° 2 : le pays et la monnaie de travail enregistrés (chaînes vides si jamais choisis — l'appelant retombe sur Cameroun / XAF). */
    @Synchronized fun savedLocale(): Pair<String,String> =
        (row("SELECT value FROM settings WHERE key='country_iso'")?.get("value") ?: "") to
        (row("SELECT value FROM settings WHERE key='currency_code'")?.get("value") ?: "")
    /** Modification n° 2 : changement ultérieur du pays / de la monnaie (Réglages), réservé au propriétaire. */
    @Synchronized fun updateLocale(token: String,countryIso: String,currencyCode: String) {
        val ticket=owner(token)
        tx {
            val previous=savedLocale()
            val stored=previous.second.ifBlank {"XAF"}
            FinancialIntegrity.sameCurrency(stored,currencyCode.trim().uppercase(java.util.Locale.ROOT))
            require(CountryPresets.byIso(countryIso)!=null) {"COUNTRY_CURRENCY_REQUIRED"}
            write("INSERT OR REPLACE INTO settings VALUES('country_iso',?)",countryIso.trim().uppercase())
            write("INSERT OR REPLACE INTO settings VALUES('currency_code',?)",currencyCode.trim().uppercase())
            event(ticket.user,ticket.store,"LOCALE_UPDATED",ticket.store,"Pays mis à jour ; monnaie comptable conservée",json("country" to previous.first,"currency" to stored),json("country" to countryIso,"currency" to stored))
        }
    }
    // Setup is atomic. Existing commerce store/user identifiers are retained, never rewritten.
    @Synchronized fun setup(company: String,shop: String,code: String,owner: String,login: String,password: CharArray,
        legacyStore: String?,legacyUser: String?,deviceConfirmed: Boolean,sector: Int=0,
        address: String="",city: String="",phone: String="",countryIso: String="",currencyCode: String="",
        /** Modification n° 8 — établissement : courriel, NIU et site
         * internet, facultatifs dès la première création (la chaîne
         * d'appel — écran, MainActivity — les transmet quand elle les
         * connaît ; absents, ils restent vides et se complètent ensuite
         * dans « Modifier l'établissement »). */
        email: String="",niu: String="",website: String="") {
        try {
            require(!configured()) {"ALREADY_CONFIGURED"};AccessPolicy.password(password)
            if(legacyStore!=null)require(deviceConfirmed) {"DEVICE_CONFIRM_REQUIRED"}
            require(sector in 0..4) {"SECTOR_INVALID"}
            // Modification n° 8 — établissement : les nouveaux champs
            // facultatifs sont bornés comme dans saveStoreProfile.
            require(niu.trim().length<=100 && website.trim().length<=500) {"STORE_PROFILE_INVALID"}
            val normalized=AccessPolicy.login(login);val storeCode=AccessPolicy.storeCode(code)
            val salt=PasswordHasher.salt();val uid=legacyUser?.takeIf {it.isNotBlank()} ?: newId();val sid=legacyStore ?: newId()
            val hash=PasswordHasher.derive(password,salt);val encrypted=try {vault.seal(hash,uid)} finally {hash.fill(0)}
            tx {
                check(!configured()) {"ALREADY_CONFIGURED"}
                val cid=newId();write("INSERT INTO companies VALUES(?,?)",cid,nonblank(company))
                write("INSERT INTO stores VALUES(?,?,?,?,?)",sid,cid,nonblank(shop),storeCode,sector)
                // VF-5: first-configuration may already carry the store's
                // address / city / phone (all optional — creation stays fast).
                // Modification n° 8 — établissement : courriel, NIU et site
                // internet, facultatifs eux aussi ; le courriel est validé.
                if(address.isNotBlank() || city.isNotBlank() || phone.isNotBlank() || email.isNotBlank() || niu.isNotBlank() || website.isNotBlank())
                    write("INSERT INTO store_profiles(store,address,city,phone,logo_path,email,niu,website) VALUES(?,?,?,?,?,?,?,?)",sid,
                        address.trim(),city.trim(),phone.trim(),"",AccessPolicy.optionalEmail(email),niu.trim(),website.trim())
                AccessPolicy.roles.forEach { (id,values) -> write("INSERT INTO roles VALUES(?,?,?)",id,AccessPolicy.labels.getValue(id),JSONArray(values.sorted()).toString()) }
                write("INSERT INTO users(id,login,name,enabled,salt,verifier,iterations) VALUES(?,?,?,1,?,?,?)",uid,normalized,nonblank(owner),salt,encrypted,PasswordHasher.ITERATIONS)
                write("INSERT INTO memberships VALUES(?,?,?)",uid,sid,"OWNER")
                write("INSERT INTO settings VALUES('owner',?)",uid)
                // LIC-002: the 30-day trial starts with the owner's first
                // configuration and is kept in this encrypted database.
                write("INSERT INTO settings VALUES('trial_started_at',?)",System.currentTimeMillis().toString())
                // Modification n° 2: the chosen country and working currency
                // are recorded with the initial configuration and read back
                // at every launch (LocaleSettingsHolder).
                if(countryIso.isNotBlank())write("INSERT INTO settings VALUES('country_iso',?)",countryIso.trim().uppercase())
                if(currencyCode.isNotBlank())write("INSERT INTO settings VALUES('currency_code',?)",currencyCode.trim().uppercase())
                event(uid,sid,if(legacyStore==null)"SPACE_CREATED" else "LEGACY_SPACE_CLAIMED",uid,"Initialisation locale ; identifiants commerciaux conservés")
            }
        } finally {password.fill('\u0000')}
    }
    // Shared rate limit for login, personal password change and owner reauthentication.
    // Never log a submitted login/password or reset a verifier on a decryption error.
    private fun verifyPassword(user: Map<String,String>?,password: CharArray,usePin: Boolean=false): Boolean {
        val now=System.currentTimeMillis()
        if(user!=null && user.getValue("locked_until").toLong()>now)error("LOGIN_TEMPORARILY_LOCKED")
        val salt=if(usePin)user?.get("pin_salt") else user?.get("salt")
        val verifier=if(usePin)user?.get("pin_verifier") else user?.get("verifier")
        val actual=PasswordHasher.derive(password,salt ?: "AAAAAAAAAAAAAAAAAAAAAA==",
            user?.getValue("iterations")?.toInt() ?: PasswordHasher.ITERATIONS)
        val valid=try {
            val expected=if(user==null || verifier==null)ByteArray(32) else vault.open(verifier,user.getValue("id")+if(usePin)":pin" else "")
            try {PasswordHasher.matches(actual,expected) && user!=null && verifier!=null && user.getValue("enabled")=="1"}
            finally {expected.fill(0)}
        } finally {actual.fill(0)}
        if(user!=null) {
            if(valid)write("UPDATE users SET failures=0,locked_until=0 WHERE id=?",user.getValue("id"))
            else {
                val count=user.getValue("failures").toInt()+1
                tx {
                    write("UPDATE users SET failures=?,locked_until=? WHERE id=?",if(count>=5)0 else count,
                        if(count>=5)now+300_000 else 0,user.getValue("id"))
                    event("anonymous","","CREDENTIAL_FAILED",user.getValue("id"),"Vérification refusée")
                }
            }
        }
        return valid
    }
    @Synchronized fun login(login: String,password: CharArray,usePin: Boolean=false): AccessSession {
        try {
            require(password.size<=128) {"LOGIN_INVALID"}
            val normalized=runCatching {AccessPolicy.login(login)}.getOrDefault("")
            val user=row("SELECT * FROM users WHERE login=?",normalized)
            if(!verifyPassword(user,password,usePin))error("LOGIN_INVALID")
            val uid=user!!.getValue("id")
            val membership=row("SELECT store FROM memberships WHERE user=? ORDER BY store LIMIT 1",uid) ?: error("NO_STORE_ACCESS")
            event(uid,membership.getValue("store"),"LOGIN",uid,"Connexion locale")
            return issue(uid,membership.getValue("store"))
        } finally {password.fill('\u0000')}
    }
    private fun issue(uid: String,sid: String): AccessSession {
        val user=row("SELECT * FROM users WHERE id=? AND enabled=1",uid) ?: error("SESSION_INVALID")
        val role=row("SELECT role FROM memberships WHERE user=? AND store=?",uid,sid)?.getValue("role") ?: error("STORE_FORBIDDEN")
        val token=tickets.issue(uid,sid,user.getValue("revision").toLong())
        return AccessSession(token,uid,user.getValue("name"),store(sid),role,rights(role),user.getValue("must_change")=="1",!user["pin_verifier"].isNullOrBlank())
    }
    private fun ticket(token: String): SessionLedger.Ticket {
        val t=tickets.peek(token)
        val user=row("SELECT enabled,revision FROM users WHERE id=?",t.user)
        return tickets.validate(token,user?.get("revision")?.toLong() ?: -1L,user?.get("enabled")=="1")
    }

    @Synchronized fun authorize(token: String,sid: String,permission: String) {
        val t=ticket(token);check(t.store==sid) {"STORE_FORBIDDEN"}
        val role=row("SELECT role FROM memberships WHERE user=? AND store=?",t.user,sid)?.getValue("role") ?: error("STORE_FORBIDDEN")
        if(permission.isNotEmpty()) {
            check(row("SELECT must_change FROM users WHERE id=?",t.user)?.get("must_change")=="0") {"PASSWORD_CHANGE_REQUIRED"}
            check(permission in rights(role)) {"PERMISSION_DENIED"}
        }
    }
    /** Narrow company-cost grant; ordinary session store isolation remains unchanged. */
    @Synchronized fun authorizeCostScope(token: String,sid: String,permission: String) {
        check(permission=="cost.company.write") {"PERMISSION_DENIED"}
        val t=ticket(token);authorize(token,t.store,permission)
        check(store(sid).company==store(t.store).company) {"STORE_FORBIDDEN"}
        val role=row("SELECT role FROM memberships WHERE user=? AND store=?",t.user,sid)?.getValue("role") ?: error("STORE_FORBIDDEN")
        check(permission in rights(role)) {"PERMISSION_DENIED"}
    }
    /** Owner dashboard grant (DSH-001): same-company stores only, and the
     * caller's role in the TARGET store must itself hold dashboard.global. */
    @Synchronized fun authorizeDashboardScope(token: String,sid: String,permission: String) {
        check(permission=="dashboard.global" || permission=="supplier.accounts") {"PERMISSION_DENIED"}
        val t=ticket(token);authorize(token,t.store,"dashboard.global");authorize(token,t.store,permission)
        check(store(sid).company==store(t.store).company) {"STORE_FORBIDDEN"}
        val role=row("SELECT role FROM memberships WHERE user=? AND store=?",t.user,sid)?.getValue("role") ?: error("STORE_FORBIDDEN")
        check(permission in rights(role)) {"PERMISSION_DENIED"}
    }
    @Synchronized fun authorizeTransferScope(token: String,sid: String,permission: String) {
        check(permission in setOf("stock.transfer.send","stock.transfer.receive")) {"PERMISSION_DENIED"}
        val t=ticket(token);authorize(token,t.store,"")
        check(row("SELECT must_change FROM users WHERE id=?",t.user)?.get("must_change")=="0") {"PASSWORD_CHANGE_REQUIRED"}
        check(store(sid).company==store(t.store).company) {"STORE_FORBIDDEN"}
        val role=row("SELECT role FROM memberships WHERE user=? AND store=?",t.user,sid)?.getValue("role") ?: error("STORE_FORBIDDEN")
        check(permission in rights(role)) {"PERMISSION_DENIED"}
    }
    private fun owner(token: String,requireFresh: Boolean=true): SessionLedger.Ticket {
        val t=ticket(token);authorize(token,t.store,"")
        check(row("SELECT value FROM settings WHERE key='owner'")?.get("value")==t.user) {"OWNER_REQUIRED"}
        check(row("SELECT must_change FROM users WHERE id=?",t.user)?.get("must_change")=="0") {"PASSWORD_CHANGE_REQUIRED"}
        if(requireFresh)approvals.requireFresh(token)
        return t
    }
    @Synchronized fun reauthenticateOwner(token: String,password: CharArray) {
        try {
            approvals.forget(token)
            val t=owner(token,requireFresh=false)
            require(verifyPassword(row("SELECT * FROM users WHERE id=?",t.user),password)) {"LOGIN_INVALID"}
            event(t.user,t.store,"SENSITIVE_REAUTH",t.user,"Réauthentification propriétaire pour action sensible")
            approvals.grant(token)
        } finally {password.fill('\u0000')}
    }
    @Synchronized fun logout(token: String) {approvals.forget(token);tickets.remove(token)?.let {event(it.user,it.store,"LOGOUT",it.user,"Verrouillage de la session")}}
    @Synchronized fun lockAll() {approvals.clear();tickets.clear()}
    @Synchronized fun currentSession(token: String): AccessSession {
        val t=ticket(token);val user=row("SELECT * FROM users WHERE id=?",t.user) ?: error("SESSION_INVALID")
        val role=row("SELECT role FROM memberships WHERE user=? AND store=?",t.user,t.store)?.getValue("role") ?: error("STORE_FORBIDDEN")
        return AccessSession(token,t.user,user.getValue("name"),store(t.store),role,rights(role),user.getValue("must_change")=="1",!user["pin_verifier"].isNullOrBlank())
    }
    @Synchronized fun overview(token: String): SecurityOverview {
        val t=ticket(token);authorize(token,t.store,"")
        val isOwner=row("SELECT value FROM settings WHERE key='owner'")?.get("value")==t.user
        val stores=if(isOwner)rows("SELECT id FROM stores ORDER BY name") else rows("SELECT store id FROM memberships WHERE user=? ORDER BY store",t.user)
        return SecurityOverview(stores.map {store(it.getValue("id"))},
            if(isOwner)rows("SELECT id,login,name,enabled FROM users ORDER BY name").map {AccountSummary(it.getValue("id"),it.getValue("login"),it.getValue("name"),it.getValue("enabled")=="1")} else emptyList(),
            if(isOwner)rows("SELECT id,name FROM roles ORDER BY name").map {RoleSummary(it.getValue("id"),it.getValue("name"),rights(it.getValue("id")))} else emptyList(),
            if(isOwner)rows("SELECT id,at,actor,store,event,target,reason,before_state,after_state FROM security_events ORDER BY rowid DESC LIMIT 30").map {
                SecurityEvent(it.getValue("id"),it.getValue("at"),it.getValue("actor"),it.getValue("store"),it.getValue("event"),
                    it.getValue("target"),it.getValue("reason"),it.getValue("before_state"),it.getValue("after_state"))
            } else emptyList(),
            if(isOwner)rows("SELECT user,store,role FROM memberships ORDER BY user,store").map {MembershipSummary(it.getValue("user"),it.getValue("store"),it.getValue("role"))} else emptyList(),
            if(isOwner)row("SELECT expires_at,COALESCE(used_at,'') used_at FROM owner_recovery WHERE user=?",t.user)?.let {
                if(it.getValue("used_at").isBlank())it.getValue("expires_at").toLong() else null
            } else null,
            if(isOwner)rows("SELECT * FROM employee_profiles").associate {it.getValue("user") to employeeProfile(it).let { profile ->
                // Volet « Employés Bento & Salaires » : pièces et contacts
                // multiples joints à la fiche (repli : la pièce et le
                // contact historiques, quand les nouvelles tables sont
                // encore vides pour cette personne).
                profile.copy(idDocuments=idDocumentsOf(it.getValue("user"),profile),
                    emergencyContacts=emergencyContactsOf(it.getValue("user"),profile))
            }} else emptyMap())
    }
    /** VF-8 (Master §10-02) : lecture d'une ligne de fiche employé. */
    private fun employeeProfile(r: Map<String,String>): EmployeeProfile = EmployeeProfile(r.getValue("user"),
        r["photo_path"].orEmpty(),r["address"].orEmpty(),r["city"].orEmpty(),r["phone"].orEmpty(),r["id_type"].orEmpty(),r["id_number"].orEmpty(),
        r["id_expiry"].orEmpty(),r["contract_type"].orEmpty(),r["hire_date"].orEmpty(),r["emergency_name"].orEmpty(),
        r["emergency_phone"].orEmpty(),r["notes"].orEmpty(),r["email"].orEmpty(),
        r["gross_monthly"]?.toLongOrNull() ?: 0L,r["charges_monthly"]?.toLongOrNull() ?: 0L,
        r["job_title"].orEmpty(),r["trial_end"].orEmpty())
    /**
     * Modification n° 4 — salaires : total mensuel des coûts de personnel
     * de la boutique (salaire brut + charges de chaque employé). Seuls les
     * comptes ACTIFS rattachés à la boutique comptent : un employé désactivé
     * (setEnabled) ou retiré de la boutique (setAccess, plus de rattachement)
     * sort immédiatement du total ; un compte supprimé n'existe plus en base
     * et ne compte donc plus non plus. Montants à 0 ou vides = 0, ignorés
     * dans la somme. Lecture réservée aux profils qui voient les coûts
     * (cost.read) ; c'est ce total que LocalCommerce reprend, via le
     * fournisseur branché dans MainActivity, pour la ligne automatique
     * « Salaires & charges de personnel » et le coefficient K.
     */
    @Synchronized fun employeeSalaryMonthlyTotal(token: String,storeId: String): Long {
        val t=ticket(token);authorize(token,t.store,"cost.read")
        check(storeId==t.store) {"STORE_FORBIDDEN"}
        return rows("SELECT COALESCE(SUM(p.gross_monthly+p.charges_monthly),0) total FROM employee_profiles p JOIN users u ON u.id=p.user JOIN memberships m ON m.user=u.id AND m.store=? WHERE u.enabled=1",storeId)
            .firstOrNull()?.get("total")?.toLongOrNull() ?: 0L
    }
    private fun employeeProfileOf(uid: String): EmployeeProfile =
        row("SELECT * FROM employee_profiles WHERE user=?",uid)?.let {employeeProfile(it)} ?: EmployeeProfile(uid)
    // ---- Volet « Employés Bento & Salaires » : pièces d'identité et
    // contacts d'urgence multiples ----
    // Les pièces et les contacts vivent dans leurs propres tables ; les
    // colonnes historiques (pièce unique, contact unique) restent le
    // miroir de la première pièce et du premier contact. Les justificatifs
    // réutilisent le coffre chiffré existant (vault.seal, fichiers
    // noBackupFilesDir/employee-docs, 20 max, 2 Mo) : un justificatif est
    // un fichier du coffre, référencé par son identifiant dans
    // employee_id_documents.document_id — aucun nouveau stockage.
    private fun idDocumentRow(r: Map<String,String>): EmployeeIdDocument = EmployeeIdDocument(
        r.getValue("id"),r.getValue("type"),r.getValue("type_label"),r.getValue("number"),
        r["issue_date"].orEmpty(),r["expiry_date"].orEmpty(),r["document_id"].orEmpty(),r["mime"].orEmpty(),r["added_at"].orEmpty())
    private fun emergencyContactRow(r: Map<String,String>): EmployeeEmergencyContact = EmployeeEmergencyContact(
        r.getValue("id"),r.getValue("name"),r.getValue("relation"),r.getValue("phone"),r["sort_order"]?.toIntOrNull() ?: 0)
    private fun idDocumentsOf(uid: String,profile: EmployeeProfile?=null): List<EmployeeIdDocument> {
        val docs=rows("SELECT * FROM employee_id_documents WHERE user=? ORDER BY added_at,id",uid).map(::idDocumentRow)
        if(docs.isNotEmpty())return docs
        // Repli : la pièce historique (colonnes legacy), quand les
        // nouvelles tables sont encore vides pour cette personne (fiche
        // remplie avant le volet, ou écrite par l'ancien appel
        // updateEmployeeProfile qui ne connaît que la pièce unique).
        val p=profile ?: employeeProfileOf(uid)
        if(p.idType.isBlank() && p.idNumber.isBlank() && p.idExpiry.isBlank())return emptyList()
        return listOf(EmployeeIdDocument("$uid:doc1",p.idType,p.idType,p.idNumber,"",p.idExpiry))
    }
    private fun emergencyContactsOf(uid: String,profile: EmployeeProfile?=null): List<EmployeeEmergencyContact> {
        val contacts=rows("SELECT * FROM employee_emergency_contacts WHERE user=? ORDER BY sort_order,id",uid).map(::emergencyContactRow)
        if(contacts.isNotEmpty())return contacts
        val p=profile ?: employeeProfileOf(uid)
        if(p.emergencyName.isBlank() && p.emergencyPhone.isBlank())return emptyList()
        return listOf(EmployeeEmergencyContact("$uid:ec1",p.emergencyName,"",p.emergencyPhone,0))
    }
    /** Première écriture dans les nouvelles tables : la pièce et le
     * contact historiques (colonnes legacy) y sont recopiés une fois,
     * pour ne pas les perdre quand le repli de lecture disparaît. */
    private fun migrateLegacyEmployeeData(uid: String) {
        val p=employeeProfileOf(uid)
        if(row("SELECT id FROM employee_id_documents WHERE user=? LIMIT 1",uid)==null &&
            (p.idType.isNotBlank() || p.idNumber.isNotBlank() || p.idExpiry.isNotBlank()))
            write("INSERT OR IGNORE INTO employee_id_documents(id,user,type,type_label,number,issue_date,expiry_date,document_id,mime,added_at) VALUES(?,?,?,?,?,?,?,?,?,?)",
                "$uid:doc1",uid,p.idType,p.idType,p.idNumber,"",p.idExpiry,"","", "")
        if(row("SELECT id FROM employee_emergency_contacts WHERE user=? LIMIT 1",uid)==null &&
            (p.emergencyName.isNotBlank() || p.emergencyPhone.isNotBlank()))
            write("INSERT OR IGNORE INTO employee_emergency_contacts(id,user,name,relation,phone,sort_order) VALUES(?,?,?,?,?,?)",
                "$uid:ec1",uid,p.emergencyName,"",p.emergencyPhone,0)
    }
    /** Miroir legacy : les colonnes historiques de employee_profiles
     * reflètent toujours la première pièce et le premier contact (les
     * anciennes lectures continuent de les voir). Lecture directe des
     * tables, sans le repli — sinon une pièce retirée reviendrait. */
    private fun refreshEmployeeLegacyMirror(uid: String) {
        val docs=rows("SELECT * FROM employee_id_documents WHERE user=? ORDER BY added_at,id",uid).map(::idDocumentRow)
        val contacts=rows("SELECT * FROM employee_emergency_contacts WHERE user=? ORDER BY sort_order,id",uid).map(::emergencyContactRow)
        val first=docs.firstOrNull();val contact=contacts.firstOrNull()
        write("UPDATE employee_profiles SET id_type=?,id_number=?,id_expiry=?,emergency_name=?,emergency_phone=? WHERE user=?",
            first?.type.orEmpty(),first?.number.orEmpty(),first?.expiryDate.orEmpty(),contact?.name.orEmpty(),contact?.phone.orEmpty(),uid)
    }
    @Synchronized fun employeeIdDocuments(token: String,uid: String): List<EmployeeIdDocument> {
        owner(token,false);require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        return idDocumentsOf(uid)
    }
    @Synchronized fun employeeEmergencyContacts(token: String,uid: String): List<EmployeeEmergencyContact> {
        owner(token,false);require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        return emergencyContactsOf(uid)
    }
    /** Fichiers du coffre importés avant le volet (ancien panneau « pièces »
     * sans détail) : visibles pour être rattachés à une pièce (compléter)
     * ou retirés — ils ne sont jamais perdus silencieusement. */
    @Synchronized fun employeeLegacyDocuments(token: String,uid: String): List<String> {
        owner(token,false);require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        val referenced=rows("SELECT document_id FROM employee_id_documents WHERE user=? AND document_id<>''",uid).map {it.getValue("document_id")!!}.toSet()
        val list=employeeDocs(uid)
        return (0 until list.length()).map {list.getString(it)}.filterNot {it in referenced}
    }
    private val employeeIdDocMaxBytes=2*1024*1024
    /** Scelle un justificatif (JPEG ou PDF) dans le coffre existant et
     * l'inscrit dans l'index des documents de la personne ; ne fait
     * qu'écrire le fichier — l'appelant tient la transaction. */
    private fun sealEmployeeIdDocumentFile(uid: String,bytes: ByteArray,mime: String): String {
        require(mime in setOf("image/jpeg","application/pdf")) {"EMPLOYEE_DOCUMENT_TYPE"}
        require(bytes.size in 4..employeeIdDocMaxBytes) {"EMPLOYEE_DOCUMENT_SIZE"}
        val isJpeg=bytes[0]==0xff.toByte() && bytes[1]==0xd8.toByte()
        val isPdf=bytes.size>=4 && bytes[0]==0x25.toByte() && bytes[1]==0x50.toByte() && bytes[2]==0x44.toByte() && bytes[3]==0x46.toByte()
        require(isJpeg || isPdf) {"EMPLOYEE_DOCUMENT_TYPE"}
        val list=employeeDocs(uid);require(list.length()<20) {"EMPLOYEE_DOCUMENT_LIMIT"}
        val id=newId();val file=employeeDocFile(id)
        try {file.writeText(vault.seal(bytes,"employee-document:$uid:$id"))}
        catch(e: Throwable) {file.delete();throw e}
        return id
    }
    private fun registerEmployeeDocumentFile(uid: String,documentId: String) {
        val list=employeeDocs(uid)
        write("INSERT OR REPLACE INTO settings VALUES(?,?)",employeeDocIndex(uid),list.put(documentId).toString())
    }
    private fun unregisterEmployeeDocumentFile(uid: String,documentId: String) {
        if(documentId.isBlank())return
        val list=employeeDocs(uid)
        val kept=JSONArray((0 until list.length()).map {list.getString(it)}.filterNot {it==documentId})
        write("INSERT OR REPLACE INTO settings VALUES(?,?)",employeeDocIndex(uid),kept.toString())
        employeeDocFile(documentId).delete()
    }
    private fun cleanIdDocFields(type: String,typeLabel: String,number: String,issueDate: String,expiryDate: String): Array<String> {
        val cleanType=type.trim().also {require(it in AccessPolicy.employeeIdDocTypes) {"EMPLOYEE_ID_DOCUMENT_INVALID"}}
        val cleanLabel=if(cleanType=="Autre pièce") nonblank(typeLabel).also {require(it.length<=100) {"EMPLOYEE_ID_DOCUMENT_INVALID"}} else cleanType
        val cleanNumber=number.trim().also {require(it.isNotBlank() && it.length<=100) {"EMPLOYEE_ID_DOCUMENT_INVALID"}}
        fun date(value: String): String {val v=value.trim();if(v.isNotBlank())try {java.time.LocalDate.parse(v)} catch(error: Exception) {throw IllegalArgumentException("EMPLOYEE_DATE_INVALID")};return v}
        val cleanIssue=date(issueDate);val cleanExpiry=date(expiryDate)
        if(cleanIssue.isNotBlank() && cleanExpiry.isNotBlank())
            require(!java.time.LocalDate.parse(cleanExpiry).isBefore(java.time.LocalDate.parse(cleanIssue))) {"EMPLOYEE_ID_DOCUMENT_INVALID"}
        return arrayOf(cleanType,cleanLabel,cleanNumber,cleanIssue,cleanExpiry)
    }
    @Synchronized fun addEmployeeIdDocument(token: String,uid: String,type: String,typeLabel: String,number: String,
        issueDate: String,expiryDate: String,bytes: ByteArray?,mime: String?,reason: String): String {
        val t=owner(token)
        require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        val clean=cleanIdDocFields(type,typeLabel,number,issueDate,expiryDate)
        val why=reason.trim().ifBlank {"Pièce d'identité ajoutée"}
        val id=newId()
        val documentId=if(bytes!=null) sealEmployeeIdDocumentFile(uid,bytes,mime ?: "image/jpeg") else ""
        val storedMime=if(bytes!=null) (mime ?: "image/jpeg") else ""
        try {
            tx {
                migrateLegacyEmployeeData(uid)
                if(documentId.isNotBlank())registerEmployeeDocumentFile(uid,documentId)
                write("INSERT INTO employee_id_documents(id,user,type,type_label,number,issue_date,expiry_date,document_id,mime,added_at) VALUES(?,?,?,?,?,?,?,?,?,?)",
                    id,uid,clean[0],clean[1],clean[2],clean[3],clean[4],documentId,storedMime,Instant.now().toString())
                refreshEmployeeLegacyMirror(uid)
                event(t.user,t.store,"EMPLOYEE_ID_DOCUMENT_ADDED",uid,why,
                    json(),json("document" to id,"type" to clean[1],"number" to clean[2]))
            }
        } catch(e: Throwable) {if(documentId.isNotBlank())employeeDocFile(documentId).delete();throw e}
        return id
    }
    @Synchronized fun updateEmployeeIdDocument(token: String,uid: String,docId: String,type: String,typeLabel: String,number: String,
        issueDate: String,expiryDate: String,bytes: ByteArray?,mime: String?,reason: String) {
        val t=owner(token)
        val old=row("SELECT * FROM employee_id_documents WHERE id=? AND user=?",docId,uid)?.let(::idDocumentRow) ?: error("INVALID_DOCUMENT")
        val clean=cleanIdDocFields(type,typeLabel,number,issueDate,expiryDate)
        val why=reason.trim().ifBlank {"Pièce d'identité modifiée"}
        val newDocumentId=if(bytes!=null) sealEmployeeIdDocumentFile(uid,bytes,mime ?: "image/jpeg") else old.documentId
        val newMime=if(bytes!=null) (mime ?: "image/jpeg") else old.mime
        try {
            tx {
                migrateLegacyEmployeeData(uid)
                if(bytes!=null) {
                    if(old.documentId.isNotBlank())unregisterEmployeeDocumentFile(uid,old.documentId)
                    registerEmployeeDocumentFile(uid,newDocumentId)
                }
                write("UPDATE employee_id_documents SET type=?,type_label=?,number=?,issue_date=?,expiry_date=?,document_id=?,mime=? WHERE id=? AND user=?",
                    clean[0],clean[1],clean[2],clean[3],clean[4],newDocumentId,newMime,docId,uid)
                refreshEmployeeLegacyMirror(uid)
                event(t.user,t.store,"EMPLOYEE_ID_DOCUMENT_UPDATED",uid,why,
                    json("type" to old.typeLabel,"number" to old.number),
                    json("type" to clean[1],"number" to clean[2]))
            }
        } catch(e: Throwable) {if(bytes!=null)employeeDocFile(newDocumentId).delete();throw e}
    }
    @Synchronized fun removeEmployeeIdDocument(token: String,uid: String,docId: String,reason: String) {
        val t=owner(token)
        val old=row("SELECT * FROM employee_id_documents WHERE id=? AND user=?",docId,uid)?.let(::idDocumentRow) ?: error("INVALID_DOCUMENT")
        val why=reason.trim().ifBlank {"Pièce d'identité retirée"}
        tx {
            write("DELETE FROM employee_id_documents WHERE id=? AND user=?",docId,uid)
            if(old.documentId.isNotBlank())unregisterEmployeeDocumentFile(uid,old.documentId)
            refreshEmployeeLegacyMirror(uid)
            event(t.user,t.store,"EMPLOYEE_ID_DOCUMENT_REMOVED",uid,why,
                json("document" to docId,"type" to old.typeLabel,"number" to old.number),json())
        }
    }
    @Synchronized fun saveEmployeeEmergencyContacts(token: String,uid: String,contacts: List<EmployeeEmergencyContact>,reason: String) {
        val t=owner(token)
        require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        require(contacts.size<=10) {"EMPLOYEE_EMERGENCY_INVALID"}
        val clean=contacts.mapIndexed { index,c ->
            require(c.name.trim().isNotBlank() && c.name.trim().length<=200) {"EMPLOYEE_EMERGENCY_INVALID"}
            require(c.phone.trim().length<=100 && c.relation.trim().length<=100) {"EMPLOYEE_EMERGENCY_INVALID"}
            EmployeeEmergencyContact(c.id.ifBlank {newId()},c.name.trim(),c.relation.trim(),c.phone.trim(),index)
        }
        val why=reason.trim().ifBlank {"Contacts d'urgence mis à jour"}
        tx {
            migrateLegacyEmployeeData(uid)
            write("DELETE FROM employee_emergency_contacts WHERE user=?",uid)
            clean.forEach {c -> write("INSERT INTO employee_emergency_contacts(id,user,name,relation,phone,sort_order) VALUES(?,?,?,?,?,?)",c.id,uid,c.name,c.relation,c.phone,c.sortOrder)}
            refreshEmployeeLegacyMirror(uid)
            event(t.user,t.store,"EMPLOYEE_EMERGENCY_CONTACTS_UPDATED",uid,why,json(),json("contacts" to clean.size))
        }
    }
    /**
     * Volet « Employés Bento & Salaires » : détail des salaires pour la
     * boîte ⓘ de la ligne « Salaires & charges de personnel » — un objet
     * par salarié actif de la boutique avec un salaire renseigné (nom,
     * fonction dédiée sinon titre du profil d'accès, brut, charges,
     * total). Le propriétaire y figure comme « Propriétaire » quand il
     * s'est versé un salaire (voir setOwnerSalary) : le total de la boîte
     * égale salaryMonthlyTotal. Lecture réservée aux profils qui voient
     * les coûts (cost.read), comme le total.
     */
    @Synchronized fun employeeSalaryBreakdown(token: String,storeId: String): JSONArray {
        val t=ticket(token);authorize(token,t.store,"cost.read")
        check(storeId==t.store) {"STORE_FORBIDDEN"}
        val result=JSONArray()
        rows("SELECT u.id,u.name,COALESCE(p.job_title,'') job_title,COALESCE(ro.name,'') role_name,p.gross_monthly,p.charges_monthly FROM employee_profiles p JOIN users u ON u.id=p.user JOIN memberships m ON m.user=u.id AND m.store=? LEFT JOIN roles ro ON ro.id=m.role WHERE u.enabled=1 AND (p.gross_monthly>0 OR p.charges_monthly>0) ORDER BY u.name",storeId).forEach {r ->
            val gross=r["gross_monthly"]?.toLongOrNull() ?: 0L
            val charges=r["charges_monthly"]?.toLongOrNull() ?: 0L
            val function=r["job_title"].orEmpty().ifBlank {r["role_name"].orEmpty()}
            result.put(org.json.JSONObject().put("user",r.getValue("id")).put("name",r.getValue("name"))
                .put("function",function).put("gross",gross).put("charges",charges).put("total",gross+charges))
        }
        return result
    }
    /**
     * Volet « Employés Bento & Salaires » : salaire que le propriétaire
     * se verse (champ facultatif de la fiche établissement). C'est le
     * salaire brut mensuel de la fiche employé du propriétaire lui-même :
     * il entre donc dans le total « Salaires & charges de personnel »
     * par le circuit habituel (employeeSalaryMonthlyTotal), sans nouveau
     * stockage ni double comptage possible — le même montant ne se
     * saisit pas à deux endroits. 0 = non renseigné (le total utilise
     * simplement les salaires connus). Jamais bloquant : la fiche
     * établissement s'enregistre avec ou sans ce champ. Propriétaire
     * uniquement, journalisé.
     */
    @Synchronized fun setOwnerSalary(token: String,storeId: String,grossMonthly: Long,reason: String) {
        val t=owner(token)
        require(row("SELECT store FROM memberships WHERE user=? AND store=?",t.user,storeId)!=null) {"STORE_FORBIDDEN"}
        val clean=bounded(grossMonthly)
        val why=reason.trim().ifBlank {"Salaire du propriétaire mis à jour"}
        tx {
            val before=employeeProfileOf(t.user)
            write("INSERT OR REPLACE INTO employee_profiles(user,photo_path,address,city,phone,id_type,id_number,id_expiry,contract_type,hire_date,emergency_name,emergency_phone,notes,email,gross_monthly,charges_monthly,job_title,trial_end) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                t.user,before.photoPath,before.address,before.city,before.phone,before.idType,before.idNumber,before.idExpiry,before.contractType,before.hireDate,before.emergencyName,before.emergencyPhone,before.notes,before.email,clean,before.chargesMonthly,before.jobTitle,before.trialEnd)
            event(t.user,t.store,"EMPLOYEE_SALARY_UPDATED",t.user,why,
                json("grossMonthly" to before.grossMonthly,"chargesMonthly" to before.chargesMonthly),
                json("grossMonthly" to clean,"chargesMonthly" to before.chargesMonthly))
        }
    }
    /**
     * Volet « Employés Bento & Salaires » : renommer un compte (nom
     * complet de la fiche employé). Le nom vit sur le compte, pas sur la
     * fiche. La révision de session n'est pas touchée : un renommage ne
     * déconnecte personne. Le compte propriétaire est protégé, comme
     * pour les autres actions sensibles sur les comptes.
     */
    @Synchronized fun renameUser(token: String,uid: String,name: String,reason: String) {
        val t=owner(token);require(uid!=t.user) {"OWNER_IMMUTABLE"}
        require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        val clean=nonblank(name)
        tx {
            val before=row("SELECT name FROM users WHERE id=?",uid)?.get("name").orEmpty()
            write("UPDATE users SET name=? WHERE id=?",clean,uid)
            event(t.user,t.store,"USER_RENAMED",uid,nonblank(reason),json("name" to before),json("name" to clean))
        }
    }
    @Synchronized fun switchStore(token: String,sid: String): AccessSession {
        val t=ticket(token);val uid=t.user
        // The owner also has explicit membership; no wildcard tenant access.
        check(row("SELECT role FROM memberships WHERE user=? AND store=?",uid,sid)!=null) {"STORE_FORBIDDEN"}
        event(uid,sid,"STORE_SWITCHED",sid,"Changement de contexte local");approvals.forget(token);tickets.remove(token);return issue(uid,sid)
    }
    @Synchronized fun addStore(token: String,name: String,code: String,sector: Int=0,
        address: String="",city: String="",phone: String="",
        /** Modification n° 8 — établissement : courriel, NIU et site
         * internet, facultatifs à la création comme à la modification. */
        email: String="",niu: String="",website: String="") {
        val t=owner(token);require(sector in 0..4) {"SECTOR_INVALID"}
        // LIC-002/003: a new store can only be created in a covered trade.
        check(sector in currentCoverage()) {"LICENSE_SECTOR_NOT_COVERED"}
        val sid=newId();val c=store(t.store).company
        tx {write("INSERT INTO stores VALUES(?,?,?,?,?)",sid,c,nonblank(name),AccessPolicy.storeCode(code),sector);saveStoreProfile(sid,address,city,phone,email,niu,website);write("INSERT INTO memberships VALUES(?,?,?)",t.user,sid,"OWNER");event(t.user,t.store,"STORE_CREATED",sid,"Création établissement")}
    }
    /**
     * VF-5 — logo de l'établissement. L'image normalisée (JPEG, transmise en
     * octets par l'écran) est écrite dans les fichiers de l'application
     * (dossier store-logos/, un fichier par établissement) ; la base ne
     * garde que le chemin relatif. Propriétaire uniquement, journalisé.
     * Le fichier est écrit AVANT la transaction : si l'enregistrement
     * échoue, l'ancien logo reste référencé et le nouveau fichier est
     * supprimé. Après une restauration sur un autre appareil, le chemin
     * peut ne rien désigner : les affichages tolèrent un fichier absent.
     */
    @Synchronized fun setStoreLogo(token: String,storeId: String,image: ByteArray) {
        val t=owner(token);val target=store(storeId)
        require(target.company==store(t.store).company) {"STORE_FORBIDDEN"}
        require(image.size in 1..2*1024*1024) {"STORE_LOGO_SIZE"}
        val dir=java.io.File(appContext.filesDir,"store-logos").apply {mkdirs()}
        val file=java.io.File(dir,"$storeId.jpg")
        val tmp=java.io.File(dir,"$storeId.jpg.tmp")
        tmp.writeBytes(image)
        check(tmp.renameTo(file)) {"STORE_LOGO_WRITE_FAILED"}
        try {
            tx {
                val current=row("SELECT * FROM store_profiles WHERE store=?",storeId)
                // Modification n° 8 — établissement : le logo ne touche
                // qu'au logo ; courriel, NIU et site sont repris tels quels,
                // sinon un changement de logo les effacerait.
                write("INSERT OR REPLACE INTO store_profiles(store,address,city,phone,logo_path,email,niu,website) VALUES(?,?,?,?,?,?,?,?)",storeId,
                    current?.get("address").orEmpty(),current?.get("city").orEmpty(),current?.get("phone").orEmpty(),"store-logos/$storeId.jpg",
                    current?.get("email").orEmpty(),current?.get("niu").orEmpty(),current?.get("website").orEmpty())
                event(t.user,t.store,"STORE_LOGO_UPDATED",storeId,"Logo de l’établissement mis à jour")
            }
        } catch(error: Throwable) {file.delete();throw error}
    }
    /**
     * VF-8 (Master §10-02) : fiche employé détaillée. Tous les champs sont
     * facultatifs ; les dates, quand elles sont remplies, doivent être des
     * dates réelles (format ISO du moteur, présentées JJ-MM-AAAA à
     * l'écran). Propriétaire uniquement, journalisé avec avant/après —
     * même patron que la fiche établissement (VF-5). La photo se pose par
     * [setEmployeePhoto] et n'est jamais touchée par cette mise à jour.
     */
    @Synchronized fun updateEmployeeProfile(token: String,uid: String,address: String,city: String,
        idType: String,idNumber: String,idExpiry: String,contractType: String,hireDate: String,
        emergencyName: String,emergencyPhone: String,notes: String,reason: String,
        /** Modification n° 8 — établissement : courriel facultatif de la
         * personne (paramètre final avec défaut : les anciens appelants
         * restent valides et laissent le courriel inchangé). */
        email: String="",
        /** Modification n° 4 — salaires : salaire brut mensuel et charges
         * patronales mensuelles, en FCFA ; 0 = non renseigné. Paramètres
         * finaux, null = inchangés (les anciens appelants restent valides
         * et ne touchent pas aux montants déjà enregistrés) ; une valeur
         * explicite, 0 compris, remplace le montant précédent. */
        grossMonthly: Long?=null,chargesMonthly: Long?=null,
        /** Volet « Employés Bento & Salaires » : fonction dédiée (liste
         * préchargée + saisie libre, distincte du titre du profil
         * d'accès) et fin de la période d'essai (ISO, vide = pas d'essai
         * en cours). Paramètres finaux avec défaut : les anciens appelants
         * restent valides et laissent ces champs inchangés. La fin
         * d'essai, quand elle est renseignée, doit être une date réelle
         * postérieure ou égale à la date d'embauche. */
        jobTitle: String?=null,trialEnd: String?=null,
        /** Volet « Employés Bento & Salaires » : téléphone de la personne
         * (même convention null = inchangé). */
        phone: String?=null) {
        val t=owner(token)
        require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        fun field(value: String): String {val v=value.trim();require(v.length<=500) {"EMPLOYEE_PROFILE_INVALID"};return v}
        fun date(value: String): String {val v=field(value);if(v.isNotBlank())try {java.time.LocalDate.parse(v)} catch(error: Exception) {throw IllegalArgumentException("EMPLOYEE_DATE_INVALID")};return v}
        val cleanAddress=field(address);val cleanCity=field(city);val cleanIdType=field(idType);val cleanIdNumber=field(idNumber)
        val cleanIdExpiry=date(idExpiry);val cleanContract=field(contractType);val cleanHire=date(hireDate)
        val cleanEmergencyName=field(emergencyName);val cleanEmergencyPhone=field(emergencyPhone);val cleanNotes=field(notes)
        val cleanEmail=AccessPolicy.optionalEmail(email)
        tx {
            val before=employeeProfileOf(uid)
            // Modification n° 4 — salaires : null = montant conservé tel
            // quel ; une valeur explicite (0 compris) le remplace, bornée.
            val cleanGross=grossMonthly?.let(::bounded) ?: before.grossMonthly
            val cleanCharges=chargesMonthly?.let(::bounded) ?: before.chargesMonthly
            // Volet « Employés Bento & Salaires » : null = champ conservé
            // tel quel ; une valeur explicite (vide compris) le remplace.
            val cleanJobTitle=jobTitle?.trim()?.also {require(it.length<=100) {"EMPLOYEE_PROFILE_INVALID"}} ?: before.jobTitle
            val cleanTrialEnd=trialEnd?.let(::date) ?: before.trialEnd
            val cleanPhone=phone?.trim()?.also {require(it.length<=100) {"EMPLOYEE_PROFILE_INVALID"}} ?: before.phone
            if(cleanTrialEnd.isNotBlank() && cleanHire.isNotBlank())
                require(!java.time.LocalDate.parse(cleanTrialEnd).isBefore(java.time.LocalDate.parse(cleanHire))) {"EMPLOYEE_TRIAL_INVALID"}
            write("INSERT OR REPLACE INTO employee_profiles(user,photo_path,address,city,phone,id_type,id_number,id_expiry,contract_type,hire_date,emergency_name,emergency_phone,notes,email,gross_monthly,charges_monthly,job_title,trial_end) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                uid,before.photoPath,cleanAddress,cleanCity,cleanPhone,cleanIdType,cleanIdNumber,cleanIdExpiry,cleanContract,cleanHire,cleanEmergencyName,cleanEmergencyPhone,cleanNotes,cleanEmail,cleanGross,cleanCharges,cleanJobTitle,cleanTrialEnd)
            event(t.user,t.store,"EMPLOYEE_PROFILE_UPDATED",uid,nonblank(reason),
                json("address" to before.address,"city" to before.city,"phone" to before.phone,"idType" to before.idType,"idNumber" to before.idNumber,"idExpiry" to before.idExpiry,"contract" to before.contractType,"hireDate" to before.hireDate,"emergencyName" to before.emergencyName,"emergencyPhone" to before.emergencyPhone,"notes" to before.notes,"email" to before.email,"grossMonthly" to before.grossMonthly,"chargesMonthly" to before.chargesMonthly,"jobTitle" to before.jobTitle,"trialEnd" to before.trialEnd),
                json("address" to cleanAddress,"city" to cleanCity,"phone" to cleanPhone,"idType" to cleanIdType,"idNumber" to cleanIdNumber,"idExpiry" to cleanIdExpiry,"contract" to cleanContract,"hireDate" to cleanHire,"emergencyName" to cleanEmergencyName,"emergencyPhone" to cleanEmergencyPhone,"notes" to cleanNotes,"email" to cleanEmail,"grossMonthly" to cleanGross,"chargesMonthly" to cleanCharges,"jobTitle" to cleanJobTitle,"trialEnd" to cleanTrialEnd))
        }
    }
    /**
     * VF-8 (Master §10-02) : photo de l'employé — même mécanisme que le
     * logo d'établissement : fichier de l'application (dossier
     * employee-photos/, un fichier par personne), chemin relatif en base,
     * écriture avant transaction, propriétaire uniquement, journalisé.
     * Un fichier absent après restauration est toléré à l'affichage.
     */
    @Synchronized fun setEmployeePhoto(token: String,uid: String,image: ByteArray) {
        val t=owner(token)
        require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        require(image.size in 1..2*1024*1024) {"EMPLOYEE_PHOTO_SIZE"}
        val dir=java.io.File(appContext.filesDir,"employee-photos").apply {mkdirs()}
        val previous=employeeProfileOf(uid).photoPath
        val imageName="${newId()}.jpg"
        val file=java.io.File(dir,imageName)
        val tmp=java.io.File(dir,"$imageName.tmp")
        tmp.writeBytes(image)
        check(tmp.renameTo(file)) {"EMPLOYEE_PHOTO_WRITE_FAILED"}
        try {
            tx {
                val current=employeeProfileOf(uid)
                // Modification n° 8 — établissement : la photo ne touche
                // qu'à la photo ; le courriel est repris tel quel.
                // Modification n° 4 — salaires : idem pour le salaire brut
                // et les charges, sinon poser une photo les remettrait à 0.
                // Volet « Employés Bento & Salaires » : idem pour la
                // fonction dédiée et la fin de période d'essai.
                write("INSERT OR REPLACE INTO employee_profiles(user,photo_path,address,city,phone,id_type,id_number,id_expiry,contract_type,hire_date,emergency_name,emergency_phone,notes,email,gross_monthly,charges_monthly,job_title,trial_end) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    uid,"employee-photos/$imageName",current.address,current.city,current.phone,current.idType,current.idNumber,current.idExpiry,current.contractType,current.hireDate,current.emergencyName,current.emergencyPhone,current.notes,current.email,current.grossMonthly,current.chargesMonthly,current.jobTitle,current.trialEnd)
                event(t.user,t.store,"EMPLOYEE_PHOTO_UPDATED",uid,"Photo de l’employé mise à jour")
            }
        } catch(error: Throwable) {file.delete();throw error}
        if(previous.matches(Regex("employee-photos/[A-Za-z0-9_-]+[.]jpg")))java.io.File(appContext.filesDir,previous).delete()
    }
    @Synchronized fun removeEmployeePhoto(token:String,uid:String) {
        val t=owner(token)
        val old=employeeProfileOf(uid).photoPath
        if(old.isBlank())return
        tx {
            write("UPDATE employee_profiles SET photo_path='' WHERE user=?",uid)
            event(t.user,t.store,"EMPLOYEE_PHOTO_REMOVED",uid,"Portrait retiré")
        }
        if(old.matches(Regex("employee-photos/[A-Za-z0-9_-]+[.]jpg")))java.io.File(appContext.filesDir,old).delete()
    }
    // ---- Modification n° 8 — établissement : documents de la boutique ----
    // Même patron que les pièces d'identité des employés : contenu chiffré
    // par le coffre (vault.seal, jamais en clair sur le disque), fichiers
    // dans noBackupFilesDir/store-docs/<id>.enc, métadonnées (catégorie,
    // nom, type, taille, date) en base dans settings sous « store-docs:<id
    // d'établissement> ». Les documents restent EN PERMANENCE dans
    // l'application : aucun nettoyage, aucune expiration. Limites comme
    // pour les pièces d'employé : 20 documents, 2 Mo chacun. Types
    // acceptés : images (JPEG/PNG/WebP), PDF, texte brut et CSV — une
    // photo comme un fichier. Propriétaire uniquement, journalisé.
    private val storeDocumentMaxCount=20
    private val storeDocumentMaxBytes=2*1024*1024
    private val storeDocumentMimes=setOf("image/jpeg","image/png","image/webp","application/pdf","text/plain","text/csv")
    private fun storeDocIndex(storeId: String)="store-docs:$storeId"
    private fun storeDocList(storeId: String)=JSONArray(row("SELECT value FROM settings WHERE key=?",storeDocIndex(storeId))?.get("value") ?: "[]")
    private fun storeDocJson(docs: List<StoreDocument>): JSONArray = JSONArray().also { array ->
        docs.forEach { d -> array.put(org.json.JSONObject().put("id",d.id).put("category",d.category).put("name",d.name).put("mime",d.mime).put("size",d.size).put("at",d.addedAt)) }
    }
    private fun storeDocumentsParsed(storeId: String): List<StoreDocument> =
        storeDocList(storeId).objects().map { o -> StoreDocument(o.optString("id"),o.optString("category"),o.optString("name"),o.optString("mime"),o.optLong("size"),o.optString("at")) }
    private fun storeDocFile(id: String): java.io.File {
        require(id.matches(Regex("[A-Za-z0-9_-]{1,80}"))) {"INVALID_DOCUMENT"}
        return java.io.File(java.io.File(appContext.noBackupFilesDir,"store-docs").apply {mkdirs()},"$id.enc")
    }
    @Synchronized fun storeDocuments(token: String,storeId: String): List<StoreDocument> {
        owner(token,false);return storeDocumentsParsed(storeId)
    }
    @Synchronized fun addStoreDocument(token: String,storeId: String,bytes: ByteArray,category: String,name: String,mime: String): String {
        val t=owner(token)
        require(store(storeId).company==store(t.store).company) {"STORE_FORBIDDEN"}
        val cleanCategory=category.trim().also {require(it.isNotBlank() && it.length<=100) {"INVALID_DOCUMENT"}}
        val cleanName=name.trim().takeIf {it.isNotBlank()}?.also {require(it.length<=200) {"INVALID_DOCUMENT"}} ?: "Document"
        require(mime in storeDocumentMimes) {"INVALID_DOCUMENT"}
        require(bytes.size in 4..storeDocumentMaxBytes) {"STORE_DOCUMENT_SIZE"}
        val list=storeDocList(storeId);require(list.length()<storeDocumentMaxCount) {"STORE_DOCUMENT_LIMIT"}
        val id=newId();val file=storeDocFile(id)
        try {
            file.writeText(vault.seal(bytes,"store-document:$storeId:$id"))
            tx {
                val entry=org.json.JSONObject().put("id",id).put("category",cleanCategory).put("name",cleanName).put("mime",mime).put("size",bytes.size).put("at",Instant.now().toString())
                write("INSERT OR REPLACE INTO settings VALUES(?,?)",storeDocIndex(storeId),list.put(entry).toString())
                event(t.user,t.store,"STORE_DOCUMENT_ADDED",storeId,"Document de l’établissement ajouté",json(),json("document" to id,"category" to cleanCategory,"name" to cleanName))
            }
        } catch(e: Throwable) {file.delete();throw e}
        return id
    }
    @Synchronized fun viewStoreDocument(token: String,storeId: String,id: String): ByteArray {
        owner(token);require(storeDocumentsParsed(storeId).any {it.id==id}) {"INVALID_DOCUMENT"}
        return vault.open(storeDocFile(id).readText(),"store-document:$storeId:$id")
    }
    @Synchronized fun removeStoreDocument(token: String,storeId: String,id: String) {
        val t=owner(token);val docs=storeDocumentsParsed(storeId);val doc=docs.firstOrNull {it.id==id} ?: error("INVALID_DOCUMENT")
        tx {
            write("INSERT OR REPLACE INTO settings VALUES(?,?)",storeDocIndex(storeId),storeDocJson(docs.filterNot {it.id==id}).toString())
            event(t.user,t.store,"STORE_DOCUMENT_REMOVED",storeId,"Document de l’établissement retiré",json("document" to id,"category" to doc.category,"name" to doc.name),json())
        }
        storeDocFile(id).delete()
    }
    private fun employeeDocIndex(uid:String)="employee-docs:$uid"
    private fun employeeDocs(uid:String)=JSONArray(row("SELECT value FROM settings WHERE key=?",employeeDocIndex(uid))?.get("value") ?: "[]")
    private fun employeeDocFile(id:String):java.io.File {
        require(id.matches(Regex("[A-Za-z0-9_-]{1,80}"))) {"INVALID_DOCUMENT"}
        return java.io.File(java.io.File(appContext.noBackupFilesDir,"employee-docs").apply {mkdirs()},"$id.enc")
    }
    @Synchronized fun employeeDocuments(token:String,uid:String):List<String> {
        owner(token,false);val list=employeeDocs(uid)
        return List(list.length()){list.getString(it)}
    }
    @Synchronized fun addEmployeeDocument(token:String,uid:String,bytes:ByteArray) {
        val t=owner(token);require(row("SELECT id FROM users WHERE id=?",uid)!=null){"USER_UNKNOWN"}
        require(bytes.size in 4..2*1024*1024){"INVALID_DOCUMENT"}
        require(bytes[0]==0xff.toByte() && bytes[1]==0xd8.toByte()){ "INVALID_DOCUMENT" }
        val list=employeeDocs(uid);require(list.length()<20){"EMPLOYEE_DOCUMENT_LIMIT"}
        val id=newId();val file=employeeDocFile(id)
        try {
            file.writeText(vault.seal(bytes,"employee-document:$uid:$id"))
            tx {
                write("INSERT OR REPLACE INTO settings VALUES(?,?)",employeeDocIndex(uid),list.put(id).toString())
                event(t.user,t.store,"EMPLOYEE_DOCUMENT_ADDED",uid,"Pièce ajoutée",json(),json("document" to id))
            }
        } catch(e:Throwable){file.delete();throw e}
    }
    @Synchronized fun viewEmployeeDocument(token:String,uid:String,id:String):ByteArray {
        owner(token);require(id in employeeDocuments(token,uid)){"INVALID_DOCUMENT"}
        return vault.open(employeeDocFile(id).readText(),"employee-document:$uid:$id")
    }
    @Synchronized fun removeEmployeeDocument(token:String,uid:String,id:String) {
        val t=owner(token);val docs=employeeDocuments(token,uid);require(id in docs){"INVALID_DOCUMENT"}
        tx {
            write("INSERT OR REPLACE INTO settings VALUES(?,?)",employeeDocIndex(uid),JSONArray(docs.filterNot {it==id}).toString())
            event(t.user,t.store,"EMPLOYEE_DOCUMENT_REMOVED",uid,"Pièce retirée",json("document" to id),json())
        }
        employeeDocFile(id).delete()
    }
    @Synchronized fun addUser(token: String,name: String,login: String,password: CharArray,store: String,role: String,individualRights:Set<String>?=null,
        /** Titre du profil à la carte (plan BoutiK-V1, modification 5) :
         * nom du rôle individuel ; vide = « Personnalisé ». Paramètre
         * final avec défaut : les anciens appelants restent valides. */
        individualTitle: String="") {
        try {
            val t=owner(token);require(role!="OWNER" && !role.startsWith("CUSTOM-PERSONAL-")) {"OWNER_IMMUTABLE"}
            if(individualRights==null)rights(role) else AccessPolicy.grants(individualRights)
            AccessPolicy.password(password)
            require(this.store(store).company==this.store(t.store).company) {"STORE_FORBIDDEN"}
            val uid=newId();val salt=PasswordHasher.salt();val hash=PasswordHasher.derive(password,salt)
            val verifier=try {vault.seal(hash,uid)} finally {hash.fill(0)}
            tx {write("INSERT INTO users(id,login,name,enabled,must_change,salt,verifier,iterations) VALUES(?,?,?,1,1,?,?,?)",uid,AccessPolicy.login(login),nonblank(name),salt,verifier,PasswordHasher.ITERATIONS)
                val assigned=if(individualRights==null)role else writeIndividualRole(uid,store,individualRights,individualTitle)
                write("INSERT INTO memberships VALUES(?,?,?)",uid,store,assigned)
                event(t.user,store,"USER_CREATED",uid,"Mot de passe temporaire à changer",json(),json("role" to assigned,"permissions" to JSONArray(rights(assigned).sorted())))
            }
        } finally {password.fill('\u0000')}
    }
    private fun personalRoleId(uid:String,sid:String)="CUSTOM-PERSONAL-$uid:$sid"
    /**
     * Titre du profil à la carte (plan BoutiK-V1, modification 5) : le
     * nom du rôle individuel EST le titre saisi (« Gérant », …) ; vide
     * = « Personnalisé », le nom historique. La mise à jour réécrit le
     * nom en même temps que les droits : renommer le titre seul, droits
     * repris tels quels, ne touche donc pas aux droits. Les profils
     * standards et les profils réutilisables (saveRole) ne passent pas
     * par ici et gardent leur nom propre.
     */
    private fun writeIndividualRole(uid:String,sid:String,permissions:Set<String>,title:String=""):String {
        AccessPolicy.grants(permissions)
        val id=personalRoleId(uid,sid)
        val values=JSONArray(permissions.sorted()).toString()
        val name=title.trim().takeIf {it.isNotBlank()}?.take(100) ?: "Personnalisé"
        if(row("SELECT id FROM roles WHERE id=?",id)==null)write("INSERT INTO roles VALUES(?,?,?)",id,name,values)
        else write("UPDATE roles SET name=?,permissions=? WHERE id=?",name,values,id)
        return id
    }
    @Synchronized fun setAccess(token: String,uid: String,sid: String,role: String?,reason: String,individualRights:Set<String>?=null,
        /** Titre du profil à la carte (plan BoutiK-V1, modification 5) :
         * voir addUser — renommer le titre ne touche pas aux droits
         * quand les droits repris sont ceux déjà enregistrés. */
        individualTitle: String="") {
        val t=owner(token);require(uid!=t.user) {"OWNER_IMMUTABLE"}
        require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        require(store(sid).company==store(t.store).company) {"STORE_FORBIDDEN"}
        if(individualRights!=null)AccessPolicy.grants(individualRights)
        else if(role!=null) {require(role!="OWNER" && !role.startsWith("CUSTOM-PERSONAL-")) {"OWNER_IMMUTABLE"};rights(role)}
        val previous=row("SELECT role FROM memberships WHERE user=? AND store=?",uid,sid)?.get("role")
        val before=previous?.let {JSONArray(rights(it).sorted())}
        tx {
            val assigned=if(individualRights==null)role else writeIndividualRole(uid,sid,individualRights,individualTitle)
            if(assigned==null)write("DELETE FROM memberships WHERE user=? AND store=?",uid,sid)
            else write("INSERT OR REPLACE INTO memberships VALUES(?,?,?)",uid,sid,assigned)
            write("UPDATE users SET revision=revision+1 WHERE id=?",uid);event(t.user,sid,"ACCESS_CHANGED",uid,nonblank(reason),
                json("store" to sid,"role" to previous,"permissions" to before),json("store" to sid,"role" to assigned,"permissions" to assigned?.let {JSONArray(rights(it).sorted())}))
        }
        tickets.revokeUser(uid)
    }
    @Synchronized fun setEnabled(token: String,uid: String,enabled: Boolean,reason: String) {
        val t=owner(token);require(uid!=t.user) {"OWNER_IMMUTABLE"}
        require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
        val previous=row("SELECT enabled FROM users WHERE id=?",uid)?.get("enabled")=="1"
        tx {write("UPDATE users SET enabled=?,revision=revision+1 WHERE id=?",if(enabled)1 else 0,uid)
            event(t.user,t.store,"USER_STATUS",uid,nonblank(reason),json("enabled" to previous),json("enabled" to enabled))}
        tickets.revokeUser(uid)
    }
    @Synchronized fun saveRole(token: String,id: String?,name: String,permissions: Set<String>,reason: String) {
        val t=owner(token);AccessPolicy.grants(permissions);val rid=id ?: "CUSTOM-${newId()}"
        require(rid.startsWith("CUSTOM-") && !rid.startsWith("CUSTOM-PERSONAL-")) {"STANDARD_ROLE_IMMUTABLE"}
        val previous=row("SELECT name,permissions FROM roles WHERE id=?",rid)
        tx {
            if(row("SELECT id FROM roles WHERE id=?",rid)==null)write("INSERT INTO roles VALUES(?,?,?)",rid,nonblank(name),JSONArray(permissions.sorted()).toString())
            else write("UPDATE roles SET name=?,permissions=? WHERE id=?",nonblank(name),JSONArray(permissions.sorted()).toString(),rid)
            write("UPDATE users SET revision=revision+1 WHERE id IN (SELECT user FROM memberships WHERE role=?)",rid)
            event(t.user,t.store,"ROLE_CHANGED",rid,nonblank(reason),
                json("name" to previous?.get("name"),"permissions" to previous?.get("permissions")?.let {JSONArray(it)}),
                json("name" to name.trim(),"permissions" to JSONArray(permissions.sorted())))
        }
        tickets.revokeExcept(t.user)
    }
    @Synchronized fun changePassword(token: String,current: CharArray,next: CharArray,pin: CharArray?=null) {
        try {
            val t=ticket(token);AccessPolicy.password(next)
            val user=row("SELECT * FROM users WHERE id=?",t.user) ?: error("SESSION_INVALID")
            require(verifyPassword(user,current)) {"LOGIN_INVALID"}
            require(!current.contentEquals(next)) {"PASSWORD_UNCHANGED"}
            if(pin!=null) {
                check(user.getValue("must_change")=="1") {"PASSWORD_CHANGE_REQUIRED"}
                AccessPolicy.pin(pin)
            }
            tx {
                replacePassword(t.user,next,false)
                event(t.user,t.store,"PASSWORD_CHANGED",t.user,"Changement personnel")
                if(pin!=null) {
                    val salt=PasswordHasher.salt();val hash=PasswordHasher.derive(pin,salt)
                    val encrypted=try {vault.seal(hash,t.user+":pin")} finally {hash.fill(0)}
                    write("UPDATE users SET pin_salt=?,pin_verifier=? WHERE id=?",salt,encrypted,t.user)
                    event(t.user,t.store,"PERSONAL_PIN_CHANGED",t.user,"PIN créé lors de la première connexion")
                }
            }
        } finally {current.fill('\u0000');next.fill('\u0000');pin?.fill('\u0000')}
    }
    private fun replacePassword(uid: String,password: CharArray,temporary: Boolean) {
        val salt=PasswordHasher.salt();val hash=PasswordHasher.derive(password,salt)
        val encrypted=try {vault.seal(hash,uid)} finally {hash.fill(0)}
        write("UPDATE users SET salt=?,verifier=?,iterations=?,must_change=?,failures=0,locked_until=0,pin_salt=NULL,pin_verifier=NULL,revision=revision+1 WHERE id=?",
            salt,encrypted,PasswordHasher.ITERATIONS,if(temporary)1 else 0,uid)
        tickets.revokeUser(uid)
    }
    @Synchronized fun resetUserPassword(token: String,uid: String,ownerPassword: CharArray,temporary: CharArray,reason: String) {
        try {
            val t=owner(token,requireFresh=false);require(uid!=t.user) {"OWNER_IMMUTABLE"};AccessPolicy.password(temporary);nonblank(reason)
            require(row("SELECT id FROM users WHERE id=?",uid)!=null) {"USER_UNKNOWN"}
            require(verifyPassword(row("SELECT * FROM users WHERE id=?",t.user),ownerPassword)) {"LOGIN_INVALID"}
            tx {replacePassword(uid,temporary,true);event(t.user,t.store,"PASSWORD_RESET",uid,reason)}
        } finally {ownerPassword.fill('\u0000');temporary.fill('\u0000')}
    }
    @Synchronized fun updateStore(token: String,id: String,name: String,code: String,sector: Int,reason: String,
        address: String?=null,city: String?=null,phone: String?=null,
        /** Modification n° 8 — établissement : courriel, NIU et site
         * internet, même convention que VF-5 (null = inchangé, "" = effacé). */
        email: String?=null,niu: String?=null,website: String?=null) {
        val t=owner(token);val previous=store(id)
        require(previous.company==store(t.store).company) {"STORE_FORBIDDEN"}
        require(sector in 0..4) {"SECTOR_INVALID"}
        tx {
            write("UPDATE stores SET name=?,code=?,sector=? WHERE id=?",nonblank(name),AccessPolicy.storeCode(code),sector,id)
            // VF-5: profile fields follow the null = unchanged, "" = cleared convention.
            saveStoreProfile(id,address,city,phone,email,niu,website)
            event(t.user,t.store,"STORE_UPDATED",id,nonblank(reason),
                json("name" to previous.name,"code" to previous.code,"sector" to previous.sector,"address" to previous.address,"city" to previous.city,"phone" to previous.phone,"email" to previous.email,"niu" to previous.niu,"website" to previous.website),
                json("name" to name.trim(),"code" to AccessPolicy.storeCode(code),"sector" to sector,"address" to (address?.trim() ?: previous.address),"city" to (city?.trim() ?: previous.city),"phone" to (phone?.trim() ?: previous.phone),"email" to (email?.let {AccessPolicy.optionalEmail(it)} ?: previous.email),"niu" to (niu?.trim() ?: previous.niu),"website" to (website?.trim() ?: previous.website)))
        }
    }
    @Synchronized fun setPersonalPin(token: String,currentPassword: CharArray,pin: CharArray) {
        try {
            val t=ticket(token);authorize(token,t.store,"");AccessPolicy.pin(pin)
            val user=row("SELECT * FROM users WHERE id=?",t.user) ?: error("SESSION_INVALID")
            check(user.getValue("must_change")=="0") {"PASSWORD_CHANGE_REQUIRED"}
            require(verifyPassword(user,currentPassword)) {"LOGIN_INVALID"}
            val salt=PasswordHasher.salt();val hash=PasswordHasher.derive(pin,salt)
            val encrypted=try {vault.seal(hash,t.user+":pin")} finally {hash.fill(0)}
            tx {
                write("UPDATE users SET pin_salt=?,pin_verifier=?,revision=revision+1 WHERE id=?",salt,encrypted,t.user)
                event(t.user,t.store,"PERSONAL_PIN_CHANGED",t.user,"PIN créé personnellement après réauthentification")
            }
            tickets.revokeUser(t.user)
        } finally {currentPassword.fill('\u0000');pin.fill('\u0000')}
    }
    // ---- USR-002 (reliquat) : déverrouillage biométrique facultatif ----
    // The record lives in this encrypted database (settings), one per
    // user: whose PIN is sealed, its verifier fingerprint at arming
    // time, and the sealed PIN itself (sealed by the biometric-bound
    // Keystore key, see BiometricGate — this repository never sees the
    // key, only the opaque blob). Biometrics unlock the lock screen
    // ONLY: the decrypted PIN goes through the ordinary PIN login, so
    // throttling, lockouts and journals are shared, never bypassed.
    private fun biometricKey(userId: String)="biometric:$userId"
    private fun biometricRecord(userId: String): BiometricPolicy.Record? =
        row("SELECT value FROM settings WHERE key=?",biometricKey(userId))?.get("value")?.let {BiometricPolicy.decodeRecord(it)}
    /** Pre-login read (like configured()): the lock screen must know
     * whether this identifier has an armed unlock before any session. */
    /**
     * Modification n° 3 : l'écran de connexion s'ouvre sur le PIN ; pour un
     * identifiant sans PIN (installations anciennes), il doit retomber sur
     * le mot de passe. Lecture seule, aucun événement, aucun compteur touché.
     */
    @Synchronized fun loginHasPin(login: String): Boolean {
        val normalized=runCatching {AccessPolicy.login(login)}.getOrDefault("")
        if(normalized.isEmpty())return false
        return row("SELECT pin_verifier FROM users WHERE login=?",normalized)?.get("pin_verifier")!=null
    }
    @Synchronized fun biometricRecordForLogin(login: String): BiometricPolicy.Record? {
        val normalized=runCatching {AccessPolicy.login(login)}.getOrDefault("")
        if(normalized.isEmpty())return null
        val uid=row("SELECT id FROM users WHERE login=?",normalized)?.get("id") ?: return null
        return biometricRecord(uid)?.takeIf {it.userId==uid}
    }
    /**
     * Arming, step 1: the merchant confirms his CURRENT PIN (verified
     * through the shared throttled path, like any PIN presentation).
     * Returns the fingerprint the sealed PIN must be bound to; the
     * caller seals the PIN under the biometric Keystore key, then
     * calls completeBiometricArm with the blob.
     */
    @Synchronized fun prepareBiometricArm(token: String,pin: CharArray): String {
        try {
            val t=ticket(token);authorize(token,t.store,"")
            val user=row("SELECT * FROM users WHERE id=?",t.user) ?: error("SESSION_INVALID")
            check(user.getValue("must_change")=="0") {"PASSWORD_CHANGE_REQUIRED"}
            val verifier=user["pin_verifier"]?.takeIf {it.isNotBlank()} ?: error("BIOMETRIC_PIN_REQUIRED")
            require(verifyPassword(user,pin,usePin=true)) {"LOGIN_INVALID"}
            return BiometricPolicy.pinFingerprint(verifier)
        } finally {pin.fill('\u0000')}
    }
    /** Arming, step 2: stores the sealed PIN, bound to the PIN verifier
     * still in force — if the PIN moved between the two steps, refuse. */
    @Synchronized fun completeBiometricArm(token: String,blob: String,fingerprint: String) {
        val t=ticket(token);authorize(token,t.store,"")
        val user=row("SELECT * FROM users WHERE id=?",t.user) ?: error("SESSION_INVALID")
        val verifier=user["pin_verifier"]?.takeIf {it.isNotBlank()} ?: error("BIOMETRIC_PIN_REQUIRED")
        val sealed=blob.filter { !it.isWhitespace() }
        require(sealed.isNotBlank() && sealed.length<=4096) {"BIOMETRIC_FORMAT"}
        check(BiometricPolicy.pinFingerprint(verifier)==fingerprint) {"BIOMETRIC_PIN_CHANGED"}
        val record=BiometricPolicy.Record(t.user,user.getValue("login"),fingerprint,sealed)
        tx {
            write("INSERT OR REPLACE INTO settings VALUES(?,?)",biometricKey(t.user),BiometricPolicy.encodeRecord(record))
            event(t.user,t.store,"BIOMETRIC_ARMED",t.user,"Déverrouillage par empreinte ou visage activé")
        }
    }
    /** Armed AND still bound to the current PIN (a stale record whose
     * PIN changed reads as not armed; it is dropped at the next
     * biometric login attempt, with its journal entry). */
    @Synchronized fun biometricArmed(token: String): Boolean {
        val t=ticket(token);authorize(token,t.store,"")
        val record=biometricRecord(t.user) ?: return false
        val verifier=row("SELECT pin_verifier FROM users WHERE id=?",t.user)?.get("pin_verifier")
        return BiometricPolicy.fingerprintMatches(record,verifier)
    }
    /** Disarming erases the record (and with it the sealed PIN); the
     * caller also deletes the Keystore key. */
    @Synchronized fun disarmBiometric(token: String) {
        val t=ticket(token);authorize(token,t.store,"")
        tx {
            write("DELETE FROM settings WHERE key=?",biometricKey(t.user))
            event(t.user,t.store,"BIOMETRIC_DISARMED",t.user,"Déverrouillage par empreinte ou visage désactivé")
        }
    }
    /**
     * Biometric login: the PIN decrypted by the biometric-bound key is
     * presented to the ORDINARY PIN login (same verification, same
     * failure counters, same LOGIN event), plus a distinct
     * BIOMETRIC_UNLOCK event. Before that, the record's fingerprint is
     * compared to the current PIN verifier: a PIN changed since arming
     * makes the sealed PIN stale — the record is dropped and explained,
     * WITHOUT burning one of the shared PIN attempts.
     */
    @Synchronized fun biometricLogin(login: String,pin: CharArray): AccessSession {
        val record=biometricRecordForLogin(login)
        if(record==null) {pin.fill('\u0000');error("BIOMETRIC_NOT_ARMED")}
        val normalized=runCatching {AccessPolicy.login(login)}.getOrDefault("")
        val user=row("SELECT * FROM users WHERE login=?",normalized)
        val verifier=user?.get("pin_verifier")?.takeIf {it.isNotBlank()}
        if(user==null || verifier==null || BiometricPolicy.pinFingerprint(verifier)!=record.fingerprint) {
            pin.fill('\u0000')
            if(user!=null)tx {
                write("DELETE FROM settings WHERE key=?",biometricKey(user.getValue("id")))
                event(user.getValue("id"),"","BIOMETRIC_INVALIDATED",user.getValue("id"),
                    "PIN modifié depuis l’activation de l’empreinte ; empreinte désactivée")
            }
            error("BIOMETRIC_PIN_CHANGED")
        }
        val session=login(login,pin,usePin=true)
        event(session.user,session.store.id,"BIOMETRIC_UNLOCK",session.user,"Déverrouillage par empreinte ou visage")
        return session
    }
    /**
     * Pre-login cleanup for the case the lock screen discovers first:
     * the Keystore key was permanently invalidated (new fingerprint or
     * face enrolled). Dropping the record only removes a convenience —
     * the PIN stays required — so no session is needed to do it.
     */
    @Synchronized fun invalidateBiometric(login: String) {
        val normalized=runCatching {AccessPolicy.login(login)}.getOrDefault("")
        if(normalized.isEmpty())return
        val uid=row("SELECT id FROM users WHERE login=?",normalized)?.get("id") ?: return
        if(biometricRecord(uid)==null)return
        tx {
            write("DELETE FROM settings WHERE key=?",biometricKey(uid))
            event(uid,"","BIOMETRIC_INVALIDATED",uid,"Clé biométrique invalidée sur l’appareil ; retour au PIN")
        }
    }
    // A code recovers a forgotten password on this device, not a lost Keystore key.
    // Issuance requires owner reauthentication. Only its digest is persisted.
    @Synchronized fun rotateOwnerRecovery(token: String,currentPassword: CharArray): CharArray {
        var code: CharArray?=null
        try {
            val t=owner(token,requireFresh=false)
            require(verifyPassword(row("SELECT * FROM users WHERE id=?",t.user),currentPassword)) {"LOGIN_INVALID"}
            code=RecoveryCode.generate()
            val digest=RecoveryCode.digest(t.user,code)
            val encoded=try {java.util.Base64.getEncoder().encodeToString(digest)} finally {digest.fill(0)}
            val now=System.currentTimeMillis();val expiry=Math.addExact(now,365L*24*60*60*1000)
            tx {
                write("INSERT OR REPLACE INTO owner_recovery(user,digest,created_at,expires_at,used_at,failures,locked_until) VALUES(?,?,?,?,NULL,0,0)",t.user,encoded,now,expiry)
                event(t.user,t.store,"OWNER_RECOVERY_ROTATED",t.user,"Nouveau code hors ligne ; ancien code invalidé",after=json("expiresAt" to expiry))
            }
            return code
        } catch(error: Exception) {code?.fill('\u0000');throw error}
        finally {currentPassword.fill('\u0000')}
    }
    @Synchronized fun recoverOwner(code: CharArray,newPassword: CharArray) {
        try {
            AccessPolicy.password(newPassword)
            val uid=row("SELECT value FROM settings WHERE key='owner'")?.get("value") ?: error("RECOVERY_INVALID")
            val recovery=row("SELECT digest,created_at,expires_at,COALESCE(used_at,'') used_at,failures,locked_until FROM owner_recovery WHERE user=?",uid)
            val now=System.currentTimeMillis()
            if(recovery!=null && recovery.getValue("locked_until").toLong()>now)error("RECOVERY_WAIT")
            val actual=runCatching {RecoveryCode.digest(uid,code)}.getOrElse {ByteArray(32)}
            val expected=if(recovery==null)ByteArray(32) else java.util.Base64.getDecoder().decode(recovery.getValue("digest"))
            val valid=try {
                RecoveryCode.matches(actual,expected) && recovery!=null && recovery.getValue("used_at").isBlank() &&
                    now>=recovery.getValue("created_at").toLong() && now<recovery.getValue("expires_at").toLong()
            } finally {actual.fill(0);expected.fill(0)}
            if(!valid) {
                if(recovery!=null)tx {
                    val count=recovery.getValue("failures").toInt()+1
                    write("UPDATE owner_recovery SET failures=?,locked_until=? WHERE user=?",if(count>=5)0 else count,if(count>=5)now+300_000 else 0,uid)
                    event("anonymous","","OWNER_RECOVERY_FAILED",uid,"Récupération refusée")
                }
                error("RECOVERY_INVALID")
            }
            // Refuse to create a replacement device key: that would strand other accounts.
            vault.requireExistingKey()
            val sid=row("SELECT store FROM memberships WHERE user=? ORDER BY store LIMIT 1",uid)?.get("store") ?: error("RECOVERY_INVALID")
            tx {
                replacePassword(uid,newPassword,false)
                write("UPDATE owner_recovery SET used_at=?,failures=0,locked_until=0 WHERE user=?",now,uid)
                event(uid,sid,"OWNER_RECOVERED",uid,"Code hors ligne consommé ; toutes les sessions invalidées")
            }
            approvals.clear();tickets.clear() // no automatic login; normal login must follow
        } finally {code.fill('\u0000');newPassword.fill('\u0000')}
    }
    // ---- LIC-001/002/003: trial, signed licences, cumulative coverage ----
    private fun trialStartedAt(): Long? =
        row("SELECT value FROM settings WHERE key='trial_started_at'")?.get("value")?.toLongOrNull()
    /**
     * Installations configured before licences existed have no trial start:
     * their trial starts at the first licence read after the update (never
     * in the past), so nobody loses trial days to the upgrade itself.
     */
    private fun ensureTrialStarted(): Long? {
        trialStartedAt()?.let {return it}
        if(!configured())return null
        val now=System.currentTimeMillis()
        write("INSERT OR IGNORE INTO settings VALUES('trial_started_at',?)",now.toString())
        return trialStartedAt() ?: now
    }
    private fun licenseRecords(): List<LicenseRecord> =
        rows("SELECT * FROM licenses ORDER BY expires_at").map {r ->
            LicenseRecord(r.getValue("id"),r.getValue("holder"),
                r.getValue("sectors").split(",").map {it.trim().toInt()}.toSet(),
                r.getValue("issued_at").toLong(),r.getValue("expires_at").toLong(),r.getValue("activated_at").toLong())
        }
    private fun licensePayloads(): List<LicensePayload> = licenseRecords().map {it.toPayload()}
    private fun currentCoverage(now: Long=System.currentTimeMillis()): Set<Int> =
        LicensePolicy.coveredSectors(now,ensureTrialStarted(),licensePayloads())
    private fun buildLicenseState(currentSector: Int,now: Long): LicenseState {
        val trial=ensureTrialStarted();val records=licenseRecords()
        val covered=LicensePolicy.coveredSectors(now,trial,records.map {it.toPayload()})
        return LicenseState(trial,trial?.let {LicensePolicy.trialExpiresAt(it)},
            LicensePolicy.trialActive(now,trial),LicensePolicy.trialDaysRemaining(now,trial),
            records,covered,currentSector,currentSector in covered)
    }
    /** Licence situation readable by any signed-in account of the company. */
    @Synchronized fun licenseState(token: String): LicenseState {
        val t=ticket(token);authorize(token,t.store,"")
        return buildLicenseState(store(t.store).sector,System.currentTimeMillis())
    }
    /**
     * Activation is owner-only (fresh reauthentication, like every sensitive
     * owner action) and fully journaled: accepted licences with their scope,
     * refused codes with the refusal code — never the code itself in clear
     * in the event reason beyond its identifier once verified.
     */
    @Synchronized fun activateLicense(token: String,code: String): LicenseState {
        val t=owner(token);val now=System.currentTimeMillis()
        val payload=try {LicensePolicy.decodeAndVerify(code)} catch(error: Exception) {
            event(t.user,t.store,"LICENSE_ACTIVATION_REJECTED","license","Code de licence refusé : ${error.message}")
            throw error
        }
        if(row("SELECT id FROM licenses WHERE id=?",payload.id)!=null) {
            event(t.user,t.store,"LICENSE_ACTIVATION_REJECTED",payload.id,"Licence déjà activée sur cet espace")
            error("LICENSE_ALREADY_ACTIVE")
        }
        if(payload.expiresAtMs<=now) {
            event(t.user,t.store,"LICENSE_ACTIVATION_REJECTED",payload.id,"Licence déjà expirée à l’activation")
            error("LICENSE_ALREADY_EXPIRED")
        }
        tx {
            write("INSERT INTO licenses VALUES(?,?,?,?,?,?,?,?)",payload.id,payload.holder,
                payload.sectors.sorted().joinToString(","),payload.issuedAtMs,payload.expiresAtMs,
                code.filter { !it.isWhitespace() },now,t.user)
            event(t.user,t.store,"LICENSE_ACTIVATED",payload.id,"Licence activée pour ${payload.holder}",
                after=json("sectors" to payload.sectors.sorted().joinToString(","),"expiresAt" to payload.expiresAtMs))
        }
        return buildLicenseState(store(t.store).sector,now)
    }
    /**
     * The LIC-003 gate, called by the commerce repository before a gated
     * command executes in [storeId]: the store's trade must be covered by
     * the running trial or an unexpired licence. Session validity itself is
     * checked by the caller's authorizer chain, as for the other scopes.
     */
    @Synchronized fun requireStoreSectorLicensed(storeId: String) {
        val sector=store(storeId).sector
        if(sector !in currentCoverage())error("LICENSE_EXPIRED")
    }
    /**
     * The licence alert fact of one store (ALT-001/KIND_LICENSE), computed
     * from this repository because coverage lives here: expired trade, or
     * coverage ending within seven days. Null when nothing is worth saying.
     */
    @Synchronized fun licenseAlertFact(storeId: String): AlertFact? {
        val sector=store(storeId).sector;val now=System.currentTimeMillis()
        val trial=ensureTrialStarted();val payloads=licensePayloads()
        val trade=sectorNames[sector.coerceIn(0,4)]
        val until=LicensePolicy.coverageUntil(now,sector,trial,payloads)
        if(until==null) {
            val lastEnd=LicensePolicy.lastCoverageEnd(now,sector,trial,payloads)
            return AlertFact("license",AlertPolicy.KIND_LICENSE,"Licence expirée pour « $trade »",
                "La consultation reste possible ; renouvelez la licence pour reprendre les opérations.",
                "expired:$sector:${lastEnd ?: 0}")
        }
        val remainingMs=until-now
        if(remainingMs>7L*24*3_600_000L)return null
        val days=((remainingMs+24L*3_600_000L-1)/(24L*3_600_000L)).toInt()
        val trialEnd=trial?.let {LicensePolicy.trialExpiresAt(it)}
        val title=if(trialEnd!=null && until==trialEnd && LicensePolicy.trialActive(now,trial))
            "Essai bientôt terminé" else "Licence à renouveler bientôt"
        return AlertFact("license",AlertPolicy.KIND_LICENSE,title,
            "Plus que $days jour(s) pour « $trade » : pensez à renouveler pour ne pas interrompre les opérations.",
            "until:$sector:$until")
    }
    /**
     * VF-8 (USR-002.7) : alerte du propriétaire quand les échecs de
     * connexion se répètent (au moins [AlertPolicy.AUTH_FAILURE_THRESHOLD]
     * dans les dernières 24 heures, toutes boutiques confondues — c'est la
     * sécurité de l'entreprise qui est visée). La signature porte l'instant
     * du dernier échec : une alerte marquée traitée ne réapparaît que si de
     * NOUVEAUX échecs surviennent, jamais par le simple glissement de la
     * fenêtre de 24 heures.
     */
    @Synchronized fun authAlertFact(storeId: String): AlertFact? {
        val since=Instant.now().minus(24,java.time.temporal.ChronoUnit.HOURS).toString()
        val failures=rows("SELECT at FROM security_events WHERE event='CREDENTIAL_FAILED' AND at>=? ORDER BY at DESC",since)
        if(failures.size<AlertPolicy.AUTH_FAILURE_THRESHOLD)return null
        val last=failures.first().getValue("at")
        return AlertFact("auth-failures",AlertPolicy.KIND_AUTH_FAILURES,"Échecs de connexion répétés",
            "${failures.size} échecs de connexion dans les dernières 24 heures. Si ce n'est ni vous ni votre équipe, quelqu'un essaie peut-être les codes : jetez un œil au journal de sécurité.",
            "auth:$last")
    }
    /** VF-8 (Master §6) : codes lisibles (CODE3) de toutes les boutiques de l'entreprise, pour les références de transfert. */
    @Synchronized fun companyStoreCodes(token: String): Map<String,String> {
        val t=ticket(token);val company=store(t.store).company
        return rows("SELECT id,code FROM stores WHERE company=?",company).associate {it.getValue("id") to it.getValue("code")}
    }
    // ---- BKP-001: online encrypted copy, company label, backup audit trail ----
    /** Same live-connection sqlcipher_export as the commerce database; owner only. */
    @Synchronized fun exportCopy(token: String,target: java.io.File,passphrase: String): org.json.JSONObject {
        owner(token,requireFresh=false)
        target.parentFile?.mkdirs()
        listOf("","-wal","-shm","-journal").forEach {java.io.File(target.path+it).delete()}
        val version=db.rawQuery("PRAGMA user_version",emptyArray<String>()).use {check(it.moveToFirst());it.getLong(0)}
        val autoVacuum=db.rawQuery("PRAGMA auto_vacuum",emptyArray<String>()).use {check(it.moveToFirst());it.getLong(0)}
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
    @Synchronized fun companyLabel(token: String): String {
        val t=ticket(token);authorize(token,t.store,"")
        return row("SELECT c.name company FROM companies c JOIN stores s ON s.company=c.id WHERE s.id=?",t.store)?.get("company") ?: ""
    }
    @Synchronized fun logBackupEvent(token: String,action: String,reason: String) {
        val t=owner(token,requireFresh=false)
        event(t.user,t.store,action,"backup",nonblank(reason))
    }
    @Synchronized override fun close() {approvals.clear();tickets.clear();synchronized(helperLock) {helperInstance?.close();helperInstance=null}}
}
