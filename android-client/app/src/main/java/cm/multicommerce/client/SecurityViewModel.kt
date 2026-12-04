package cm.multicommerce.client

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.util.concurrent.Executors

data class AccessUiState(val loading: Boolean=true,val configured: Boolean=false,val session: AccessSession?=null,
    val overview: SecurityOverview?=null,val message: String="",val recoveryCode: CharArray?=null,
    // MODIFICATION 7 : l'offre d'activation biométrique après une connexion
    // par PIN — la session validée attend (pendingSession) tant que le
    // marchand n'a pas répondu au dialogue, qui s'affiche sur l'écran de
    // connexion lui-même (plus d'écran dédié LoginEnrollmentPanel).
    val biometricOffer: Boolean=false,val biometricOfferUser: String?=null)
private data class AccessResult(val configured: Boolean,val session: AccessSession?=null,val overview: SecurityOverview?=null,
    val recoveryCode: CharArray?=null,val notice: String="",
    val biometricOffer: Boolean=false,val biometricOfferUser: String?=null)

class SecurityViewModel(application: Application): AndroidViewModel(application) {
    val repository=SecurityRepository(application)
    val commerceStore=androidx.lifecycle.ViewModelStore()
    private val worker=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private val gate=AccessRequestGate()
    @Volatile private var activeToken: String?=null
    // MODIFICATION 7 : session validée en attente de la réponse au
    // dialogue d'activation biométrique, et copie du PIN qui vient
    // d'être validé (connexion par PIN uniquement — l'armement scelle
    // le PIN, jamais le mot de passe). Les deux vivent en mémoire
    // seulement, et sont effacés dès que l'offre est résolue (oui/non),
    // au verrouillage, ou à la destruction du ViewModel. Le PIN copié
    // ici est distinct du tableau reçu par login(), que dispatch
    // efface ; le dépôt efface aussi chaque tableau qu'on lui remet.
    private var pendingSession: AccessSession?=null
    private var pendingPin: CharArray?=null
    fun isSessionActive(token: String): Boolean = activeToken==token
    var state by mutableStateOf(AccessUiState())
        private set
    init {dispatch {AccessResult(repository.configured())}}

    // Called on main. Worker never reads/writes Compose state. Every secret has a cleanup,
    // including rejected double taps, cancelled queued tasks and failures.
    private fun dispatch(cleanup: ()->Unit={},work: ()->AccessResult) {
        val request=gate.begin()
        if(request<0) {cleanup();return}
        state=state.copy(loading=true,message="")
        worker.execute {
            if(!gate.isCurrent(request)) {cleanup();return@execute}
            val result=try {runCatching {work()}} finally {cleanup()}
            main.post {
                if(gate.finish(request)) {
                    result.fold(onSuccess={next ->
                        state.recoveryCode?.fill('\u0000')
                        if(activeToken!=next.session?.token)commerceStore.clear()
                        activeToken=next.session?.token
                        state=AccessUiState(false,next.configured,next.session,next.overview,next.notice,next.recoveryCode,next.biometricOffer,next.biometricOfferUser)
                    },onFailure={error ->
                        val expired=error.message?.startsWith("SESSION_")==true
                        if(expired) {activeToken=null;commerceStore.clear();state.recoveryCode?.fill('\u0000')}
                        state=state.copy(loading=false,message=accessError(error),
                            session=if(expired)null else state.session,overview=if(expired)null else state.overview,
                            recoveryCode=if(expired)null else state.recoveryCode)
                    })
                } else result.getOrNull()?.recoveryCode?.fill('\u0000')
            }
        }
    }
    fun initialize(company: String,shop: String,code: String,name: String,login: String,password: CharArray,
        legacyStore: String?,legacyUser: String?,confirmed: Boolean,sector: Int,pin: CharArray?=null,
        address: String="",city: String="",phone: String="",countryIso: String="",currencyCode: String="",
        /** Modification n° 8 — établissement : courriel, NIU et site
         * internet, facultatifs dès la première création. */
        email: String="",niu: String="",website: String="") {
        dispatch(cleanup={password.fill('\u0000');pin?.fill('\u0000')}) {
            // Setup wipes the array it receives: hand it a copy so the original
            // can still authenticate the throwaway session used for the PIN.
            repository.setup(company,shop,code,name,login,password.copyOf(),legacyStore,legacyUser,confirmed,sector,address,city,phone,countryIso,currencyCode,email,niu,website)
            var notice="Espace créé. Connectez-vous avec votre identifiant et votre phrase de passe."
            if(pin!=null) {
                // Same-moment PIN definition, reusing only existing repository
                // commands: open a session, set the PIN (which re-authenticates
                // with the password and revokes the session), stay signed out.
                val pinReady=runCatching {
                    val session=repository.login(login,password.copyOf())
                    repository.setPersonalPin(session.token,password.copyOf(),pin.copyOf())
                }.isSuccess
                notice=if(pinReady)"Espace créé, PIN personnel défini. Connectez-vous avec votre identifiant, par phrase de passe ou par PIN."
                    else "Espace créé. Le PIN n’a pas pu être défini ; créez-le dans Mon espace après votre connexion."
            }
            AccessResult(true,notice=notice)
        }
    }
    /**
     * Modification n° 8 : mémorise le dernier identifiant ayant RÉUSSI une
     * connexion, pour pré-remplir l'écran de connexion (on ne tape plus
     * que le PIN ou le mot de passe). Identifiant seul, sous sa forme
     * normalisée — jamais le PIN ni le mot de passe. Stockage : les
     * préférences d'affichage non chiffrées « native-risk-02 » (celles de
     * l'apparence), lues par MainActivity qui passe la valeur à
     * l'écran ; une donnée de confort non secrète n'a pas sa place dans
     * la base chiffrée. Appelé uniquement après le succès du dépôt :
     * une tentative refusée ou abandonnée n'écrit rien. Un échec
     * d'écriture ne doit jamais faire échouer une connexion réussie.
     */
    private fun rememberLogin(login: String) {
        runCatching {
            val normalized=runCatching {AccessPolicy.login(login)}.getOrDefault("")
            if(normalized.isNotEmpty())getApplication<Application>()
                .getSharedPreferences("native-risk-02",Context.MODE_PRIVATE)
                .edit().putString("last_login",normalized).apply()
        }
    }
    fun login(login: String,password: CharArray,usePin: Boolean=false) {
        dispatch(cleanup={password.fill('\u0000')}) {
            // Copie du PIN AVANT l'appel au dépôt : le dépôt efface le
            // tableau qu'il reçoit, comme dispatch efface l'original.
            // La copie n'est conservée que si l'offre d'activation
            // s'applique ; sinon elle est effacée aussitôt.
            val pinCopy=if(usePin)password.copyOf() else null
            val session=repository.login(login,password,usePin)
            rememberLogin(login)
            // MODIFICATION 7 : connexion par PIN réussie, biométrie
            // forte disponible sur l'appareil, PIN configuré et pas
            // encore armé — la session attend et l'écran de connexion
            // propose l'activation par un simple dialogue (plus
            // d'écran dédié). Une connexion par mot de passe ne peut
            // pas armer sans redemander le PIN : aucune offre dans ce
            // cas, l'activation reste possible dans Mon compte.
            val offer=usePin && !session.mustChange && session.pinConfigured
                && BiometricGate.availability(getApplication())==BiometricPolicy.Availability.AVAILABLE
                && runCatching {repository.biometricArmed(session.token)}.getOrDefault(false)==false
            if(offer) {
                pendingSession=session
                pendingPin=pinCopy
                AccessResult(true,biometricOffer=true,biometricOfferUser=session.user)
            } else {
                pinCopy?.fill('\u0000')
                AccessResult(true,session,repository.overview(session.token))
            }
        }
    }
    /**
     * MODIFICATION 7 : armement depuis le dialogue de première
     * connexion — le PIN vient d'être validé à l'instant, il n'est
     * pas redemandé. Étape 1 : vérifie le PIN retenu auprès du
     * dépôt (chemin partagé, comme dans Mon compte) et rend
     * l'empreinte à sceller plus une copie du PIN pour le scellement ;
     * l'appelant efface cette copie après le scellement (ou l'échec).
     */
    fun preparePendingBiometricArm(onResult: (String?,CharArray?,Throwable?)->Unit) {
        val session=pendingSession ?: run {onResult(null,null,IllegalStateException("SESSION_INVALID"));return}
        val pin=pendingPin ?: run {onResult(null,null,IllegalStateException("SESSION_INVALID"));return}
        pendingPin=null
        worker.execute {
            val result=runCatching {repository.prepareBiometricArm(session.token,pin.copyOf())}
            main.post {onResult(result.getOrNull(),pin,result.exceptionOrNull())}
        }
    }
    /** MODIFICATION 7 : armement depuis le dialogue, étape 2 — stocke
     * le PIN scellé, lié au vérificateur de PIN en vigueur. */
    fun completePendingBiometricArm(blob: String,fingerprint: String,onResult: (Throwable?)->Unit) {
        val session=pendingSession ?: run {onResult(IllegalStateException("SESSION_INVALID"));return}
        worker.execute {
            val result=runCatching {repository.completeBiometricArm(session.token,blob,fingerprint)}
            main.post {onResult(result.exceptionOrNull())}
        }
    }
    /**
     * MODIFICATION 7 : l'offre est résolue (activation terminée ou
     * refusée, dialogue fermé) — la session en attente devient la
     * session active et l'accueil s'ouvre. Le PIN retenu est effacé.
     */
    fun publishPendingSession() {
        val pending=pendingSession ?: return
        pendingSession=null
        pendingPin?.fill('\u0000');pendingPin=null
        state=state.copy(biometricOffer=false,biometricOfferUser=null)
        dispatch {AccessResult(true,pending,repository.overview(pending.token))}
    }
    fun lock() {
        state.recoveryCode?.fill('\u0000')
        activeToken=null // deny queued commerce immediately, without blocking the main thread
        commerceStore.clear()
        pendingSession=null
        pendingPin?.fill('\u0000');pendingPin=null
        val generation=gate.cancel()
        state=state.copy(session=null,overview=null,loading=false,message="",recoveryCode=null,biometricOffer=false,biometricOfferUser=null)
        worker.execute {
            repository.lockAll()
            val configured=runCatching {repository.configured()}
            main.post {if(gate.isCurrent(generation))configured.onSuccess {state=state.copy(configured=it)}}
        }
    }
    // BKP-001: file-level backup work runs on this ViewModel's worker, so it
    // is serialized with every other repository call; the result is reported
    // by callback instead of through the access UI state.
    fun executeBackup(work: ()->Unit,onDone: (Throwable?)->Unit) {
        worker.execute {
            val error=runCatching(work).exceptionOrNull()
            main.post {onDone(error)}
        }
    }
    // LIC-001/002: licence reads and activation run on the same worker as
    // every other repository call and report by callback (the settings
    // panel keeps its own local state, like the backup panel).
    fun loadLicenseState(onResult: (LicenseState?,Throwable?)->Unit) {
        val session=state.session ?: run {onResult(null,IllegalStateException("SESSION_INVALID"));return}
        worker.execute {
            val result=runCatching {repository.licenseState(session.token)}
            main.post {onResult(result.getOrNull(),result.exceptionOrNull())}
        }
    }
    fun activateLicense(code: String,ownerPassword: CharArray,onResult: (LicenseState?,Throwable?)->Unit) {
        val session=state.session ?: run {ownerPassword.fill('\u0000');onResult(null,IllegalStateException("SESSION_INVALID"));return}
        worker.execute {
            // reauthenticateOwner wipes the password array itself.
            val result=runCatching {
                repository.reauthenticateOwner(session.token,ownerPassword)
                repository.activateLicense(session.token,code)
            }
            main.post {onResult(result.getOrNull(),result.exceptionOrNull())}
        }
    }
    // USR-002 (reliquat): biometric unlock plumbing. Reads and arming
    // steps run on the same worker as every other repository call and
    // report by callback (the screens keep their own local state, like
    // the licence panel); the biometric LOGIN goes through dispatch,
    // exactly like a typed-PIN login, so the session state, the
    // commerce store invalidation and the error translation are the
    // ordinary ones. The repository wipes every PIN array it receives.
    /** Modification n° 2 : relit le pays / la monnaie enregistrés pour alimenter LocaleSettingsHolder au lancement. */
    fun loadLocale(onResult: (String,String)->Unit) {
        worker.execute {
            val result=runCatching {repository.savedLocale()}
            main.post {result.getOrNull()?.let {(iso,currency) -> onResult(iso,currency)}}
        }
    }
    /** Modification n° 3 : l'identifiant saisi a-t-il un PIN personnel ? (repli propre sur le mot de passe sinon). */
    fun loadLoginHasPin(login: String,onResult: (Boolean)->Unit) {
        worker.execute {
            val result=runCatching {repository.loginHasPin(login)}
            main.post {onResult(result.getOrDefault(false))}
        }
    }
    fun loadBiometricRecord(login: String,onResult: (BiometricPolicy.Record?)->Unit) {
        worker.execute {
            val result=runCatching {repository.biometricRecordForLogin(login)}
            main.post {onResult(result.getOrNull())}
        }
    }
    fun prepareBiometricArm(pin: CharArray,onResult: (String?,Throwable?)->Unit) {
        val session=state.session ?: run {pin.fill('\u0000');onResult(null,IllegalStateException("SESSION_INVALID"));return}
        worker.execute {
            val result=runCatching {repository.prepareBiometricArm(session.token,pin)}
            main.post {onResult(result.getOrNull(),result.exceptionOrNull())}
        }
    }
    fun completeBiometricArm(blob: String,fingerprint: String,expectedToken:String,onResult: (Throwable?)->Unit) {
        val session=state.session?.takeIf {it.token==expectedToken} ?: run {onResult(IllegalStateException("SESSION_INVALID"));return}
        worker.execute {
            val result=runCatching {repository.completeBiometricArm(session.token,blob,fingerprint)}
            main.post {onResult(result.exceptionOrNull())}
        }
    }
    fun loadBiometricArmed(onResult: (Boolean)->Unit) {
        val session=state.session ?: run {onResult(false);return}
        worker.execute {
            val result=runCatching {repository.biometricArmed(session.token)}
            main.post {onResult(result.getOrDefault(false))}
        }
    }
    fun disarmBiometric(onResult: (Throwable?)->Unit) {
        val session=state.session ?: run {onResult(IllegalStateException("SESSION_INVALID"));return}
        worker.execute {
            val result=runCatching {repository.disarmBiometric(session.token)}
            main.post {onResult(result.exceptionOrNull())}
        }
    }
    fun invalidateBiometric(login: String) {
        worker.execute {runCatching {repository.invalidateBiometric(login)}}
    }
    fun biometricLogin(login: String,pin: CharArray) {
        dispatch(cleanup={pin.fill('\u0000')}) {
            val session=repository.biometricLogin(login,pin.copyOf())
            // Modification n° 8 : la biométrie connaît l'identifiant de
            // son compte (celui du champ, déjà résolu par l'écran) — une
            // ouverture réussie le mémorise comme les autres voies.
            rememberLogin(login)
            AccessResult(true,session,repository.overview(session.token))
        }
    }
    fun refresh() {
        val session=state.session ?: return
        dispatch {AccessResult(true,session,repository.overview(session.token))}
    }
    fun switchStore(id: String) {
        val session=state.session ?: return
        dispatch {
            val next=repository.switchStore(session.token,id)
            AccessResult(true,next,repository.overview(next.token))
        }
    }
    fun updateCountry(iso: String,currency: String,onSaved: ()->Unit) {
        val session=state.session ?: return
        dispatch {
            repository.updateLocale(session.token,iso,currency)
            val current=repository.currentSession(session.token)
            main.post {if(isSessionActive(current.token)) {LocaleSettingsHolder.apply(iso,currency);onSaved()}}
            AccessResult(true,current,repository.overview(current.token))
        }
    }
    fun <T> readEmployeeData(work:(SecurityRepository,String)->T,done:(Result<T>)->Unit) {
        val token=state.session?.token ?: return
        worker.execute {
            val result=runCatching {work(repository,token)}
            main.post {
                if(state.session?.token==token)done(result)
                else (result.getOrNull() as? ByteArray)?.fill(0)
            }
        }
    }
    fun mutate(cleanup: ()->Unit={},work: (SecurityRepository,String)->Unit) {
        val session=state.session
        if(session==null) {cleanup();return}
        dispatch(cleanup) {
            work(repository,session.token)
            val current=repository.currentSession(session.token)
            AccessResult(true,current,repository.overview(current.token))
        }
    }
    fun password(current: CharArray,next: CharArray,pin: CharArray?=null) {
        val cleanup={current.fill('\u0000');next.fill('\u0000');pin?.fill('\u0000');Unit}
        val session=state.session
        if(session==null) {cleanup();return}
        dispatch(cleanup=cleanup) {
            repository.changePassword(session.token,current,next,pin)
            AccessResult(true,notice=if(pin==null)"" else "Mot de passe et NIP enregistrés. Reconnectez-vous avec l’un des deux.")
        }
    }
    fun personalPin(current: CharArray,pin: CharArray) {
        val session=state.session
        if(session==null) {current.fill('\u0000');pin.fill('\u0000');return}
        dispatch(cleanup={current.fill('\u0000');pin.fill('\u0000')}) {
            repository.setPersonalPin(session.token,current,pin)
            AccessResult(true,notice="PIN enregistré. Reconnectez-vous avec votre identifiant et votre PIN.")
        }
    }
    fun rotateRecovery(password: CharArray) {
        val session=state.session
        if(session==null) {password.fill('\u0000');return}
        dispatch(cleanup={password.fill('\u0000')}) {
            val code=repository.rotateOwnerRecovery(session.token,password)
            try {AccessResult(true,session,repository.overview(session.token),code)}
            catch(error: Exception) {code.fill('\u0000');throw error}
        }
    }
    fun dismissRecovery() {
        state.recoveryCode?.fill('\u0000')
        state=state.copy(recoveryCode=null)
    }
    fun recover(code: CharArray,password: CharArray) {
        dispatch(cleanup={code.fill('\u0000');password.fill('\u0000')}) {
            repository.recoverOwner(code,password)
            AccessResult(true,notice="Mot de passe remplacé. Connectez-vous puis créez un nouveau code de secours.")
        }
    }
    override fun onCleared() {
        state.recoveryCode?.fill('\u0000')
        pendingSession=null
        pendingPin?.fill('\u0000');pendingPin=null
        activeToken=null
        commerceStore.clear()
        gate.close()
        worker.execute {repository.close()}
        worker.shutdown()
    }
}
fun accessError(error: Throwable): String=when {
    error.message=="LEDGER_CURRENCY_LOCKED" -> "La monnaie comptable ne peut pas être changée sans migration des montants historiques."
    error.message?.startsWith("DATABASE_")==true -> "La base ne peut pas être ouverte en sécurité. Vos fichiers sont conservés. Ne désinstallez pas l’application ; contactez le support."
    error.message=="REAUTH_REQUIRED" -> "Confirmez votre mot de passe propriétaire pour cette action sensible."
    error.message=="PIN_FORMAT" -> "Le PIN doit contenir de 6 à 12 chiffres."
    error.message=="EMPLOYEE_DATE_INVALID" -> "Une date de la fiche n'existe pas : vérifiez le jour, le mois et l'année (format JJ-MM-AAAA)."
    // Volet « Employés Bento & Salaires » : messages précis pour les
    // pièces d'identité, les contacts d'urgence et la période d'essai.
    error.message=="EMPLOYEE_DOCUMENT_LIMIT" -> "Limite de 20 pièces d'identité atteinte pour cet employé : retirez-en une avant d’en ajouter."
    error.message=="EMPLOYEE_ID_DOCUMENT_INVALID" -> "La pièce d’identité est incomplète : vérifiez le type, le numéro et les dates (délivrance avant expiration)."
    error.message=="EMPLOYEE_EMERGENCY_INVALID" -> "Un contact d’urgence est incomplet : nom, lien et téléphone sont requis pour chaque contact."
    error.message=="EMPLOYEE_TRIAL_INVALID" -> "La fin de période d’essai doit être postérieure ou égale à la date d’embauche."
    error.message=="EMPLOYEE_DOCUMENT_SIZE" -> "Justificatif trop volumineux : 2 Mo maximum par pièce."
    error.message=="EMPLOYEE_DOCUMENT_TYPE" -> "Justificatif refusé : image JPEG ou PDF uniquement."
    // Modification n° 3 — fiche employé : le motif vide (nonblank) et un
    // champ trop long arrivaient jusqu'ici en message générique. Le motif
    // est le seul champ obligatoire de la fiche employé ; pour une
    // création (personne, établissement, profil), un nom vide donne le
    // même code — le message couvre les deux cas.
    error.message=="INVALID_TEXT" -> "Un champ obligatoire est vide : écris le motif de la modification (champ « Motif », en haut de la fiche). Pour une création, vérifie aussi le nom."
    error.message=="EMPLOYEE_PROFILE_INVALID" -> "Un champ de la fiche employé dépasse 500 caractères : raccourcis-le et réessaie."
    error.message=="EMAIL_FORMAT" -> "Cette adresse courriel n’est pas valable : vérifiez-la (exemple : boutique@exemple.com)."
    error.message=="STORE_PROFILE_INVALID" -> "Un champ de la fiche établissement est trop long : raccourcissez-le."
    error.message=="STORE_DOCUMENT_LIMIT" -> "Limite de 20 documents atteinte pour cet établissement : retirez-en un avant d’en ajouter."
    error.message=="STORE_DOCUMENT_SIZE" -> "Document trop volumineux : 2 Mo maximum par document."
    error.message=="PIN_WEAK" -> "Évitez les chiffres identiques et les suites simples."
    error.message=="RECOVERY_INVALID" -> "Code de secours incorrect, expiré ou déjà utilisé. Aucun mot de passe n’a été modifié."
    error.message=="RECOVERY_WAIT" -> "Trop d’essais de récupération. Réessayez dans quelques minutes."
    error.message=="PASSWORD_UNCHANGED" -> "Choisissez une phrase de passe différente de l’ancienne."
    error.message=="KEY_UNAVAILABLE" -> "La clé de cet appareil est indisponible. Ne réinitialisez pas l’application ; conservez les données et contactez le support."
    error.message=="USER_UNKNOWN" -> "Ce compte n’existe plus. Actualisez la liste."
    error.message=="PASSWORD_LENGTH" -> "Choisissez une phrase de passe de 6 à 128 caractères."
    error.message=="LOGIN_FORMAT" -> "Identifiant : 3 à 48 lettres sans accent, chiffres, point, tiret ou soulignement."
    error.message=="STORE_CODE_FORMAT" -> "Le code doit contenir exactement 3 lettres ou chiffres."
    error.message=="LOGIN_TEMPORARILY_LOCKED" -> "Trop d’essais. Réessayez dans quelques minutes."
    error.message=="LOGIN_INVALID" -> "Identifiant ou code d’accès incorrect."
    error.message?.startsWith("SESSION_")==true -> "Session verrouillée. Reconnectez-vous."
    error.message=="NO_STORE_ACCESS" -> "Aucun établissement autorisé. Contactez le propriétaire."
    error.message=="DEVICE_CONFIRM_REQUIRED" -> "Confirmez d’abord le verrouillage de cet appareil."
    error.message=="OWNER_IMMUTABLE" -> "Le compte propriétaire est protégé."
    error.message=="OWNER_REQUIRED" || error.message=="PERMISSION_DENIED" -> "Votre profil n’autorise pas cette action."
    error.message=="LICENSE_SECTOR_NOT_COVERED" -> "Ce métier n’est couvert ni par l’essai ni par une licence active. Activez une licence pour ce métier dans Réglages → Licence & Administrateur avant de créer un établissement."
    error.message=="LICENSE_EXPIRED" -> "Licence expirée pour ce métier : la consultation reste possible, renouvelez pour reprendre les opérations."
    error.message=="LICENSE_ALREADY_ACTIVE" -> "Cette licence est déjà activée sur cet espace."
    error.message=="LICENSE_ALREADY_EXPIRED" -> "Cette licence est déjà expirée : demandez un code de renouvellement."
    error.message=="LICENSE_SIGNATURE_INVALID" -> "Ce code n’est pas authentique : sa signature ne correspond pas. Vérifiez le code reçu ou contactez l’émetteur."
    error.message=="LICENSE_FORMAT_INVALID" -> "Ce code n’est pas reconnu comme un code de licence. Copiez le code complet, sans le modifier."
    error.message=="BIOMETRIC_PIN_REQUIRED" -> "Créez d’abord votre PIN personnel : l’empreinte le déverrouille."
    error.message=="BIOMETRIC_NOT_ARMED" -> "L’empreinte n’est pas activée pour ce compte. Connectez-vous par PIN."
    error.message=="BIOMETRIC_PIN_CHANGED" -> "Votre PIN a changé depuis l’activation de l’empreinte. Connectez-vous par PIN, puis réactivez l’empreinte dans Mon compte."
    error.message=="BIOMETRIC_FORMAT" -> "L’activation de l’empreinte n’a pas pu être enregistrée. Réessayez."
    error.message?.contains("UNIQUE")==true -> "Cet identifiant ou ce code existe déjà."
    else -> "Action non effectuée. Vérifiez les champs. Si le problème persiste, conservez vos données et contactez le support."
}
