package cm.multicommerce.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.PrivateKey

/**
 * Multi-Commerce — Administration (LIC-001, second application of the
 * product). An operator tool: one operator account, the project's licence
 * signing key sealed under the operator password, licence generation and
 * the journal of issued licences. Nothing else — no Client business data.
 *
 * The application is not tied to a device; the lock is the operator
 * password. Generating requires an unlocked SIGNING session (password
 * entered again inside the app), which locks manually and when the
 * activity is destroyed: the private key then exists nowhere in clear.
 */
class MainActivity : ComponentActivity() {
    private lateinit var controller: AdminController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = AdminController(AdminStore(applicationContext))
        setContent { AdminRoot(controller) }
    }

    override fun onDestroy() {
        if (::controller.isInitialized) controller.lockSigning()
        super.onDestroy()
    }
}

class AdminController(val store: AdminStore) {
    var state by mutableStateOf(store.load())
        private set
    var sessionLogin by mutableStateOf<String?>(null)
        private set
    var signingKey by mutableStateOf<PrivateKey?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    val operator get() = state.operator
    val hasKey get() = state.signingKey != null
    val signingUnlocked get() = signingKey != null

    private fun run(work: () -> Unit, done: () -> Unit = {}, fail: (Throwable) -> Unit = {}) {
        busy = true
        CoroutineScope(Dispatchers.Default).launch {
            try {
                work()
                withContext(Dispatchers.Main) { busy = false; done() }
            } catch (e: Throwable) {
                withContext(Dispatchers.Main) { busy = false; fail(e) }
            }
        }
    }

    fun createOperator(login: String, password: CharArray, fail: (Throwable) -> Unit, done: () -> Unit) = run({
        val fresh = store.load()
        store.createOperator(fresh, login, password)
        state = fresh
        sessionLogin = login
    }, done, fail)

    fun login(password: CharArray, fail: (Throwable) -> Unit, done: () -> Unit) = run({
        val fresh = store.load()
        check(store.verifyPassword(fresh, password)) { "PASSWORD_INVALID" }
        state = fresh
        sessionLogin = fresh.operator!!.login
    }, done, fail)

    fun logout() {
        lockSigning()
        sessionLogin = null
    }

    fun lockSigning() {
        signingKey = null
    }

    /** Verifies the password, then imports + seals the signing key file under it. */
    fun importKey(fileBytes: ByteArray, password: CharArray, fail: (Throwable) -> Unit, done: () -> Unit) = run({
        val fresh = store.load()
        check(store.verifyPassword(fresh, password)) { "PASSWORD_INVALID" }
        store.importSigningKey(fresh, fileBytes, password, System.currentTimeMillis())
        state = fresh
    }, done, fail)

    fun unlockSigning(password: CharArray, fail: (Throwable) -> Unit, done: () -> Unit) = run({
        val fresh = store.load()
        val key = store.unlockSigningKey(fresh, password)
        state = fresh
        signingKey = key
    }, done, fail)

    fun generate(holder: String, sectors: Set<Int>, durationDays: Long, fail: (Throwable) -> Unit, done: (IssuedLicense) -> Unit) {
        val key = signingKey ?: run { fail(IllegalStateException("SIGNING_LOCKED")); return }
        var issued: IssuedLicense? = null
        run({
            val now = System.currentTimeMillis()
            val result = LicenseIssuer.issue(
                id = LicenseIssuer.newLicenseId(now), holder = holder, sectors = sectors,
                issuedAtMs = now, expiresAtMs = now + durationDays * 24L * 3_600_000L, privateKey = key)
            val fresh = store.load()
            store.addToJournal(fresh, result, now)
            state = fresh
            issued = result
        }, { issued?.let(done) }, fail)
    }

    fun changePassword(oldPassword: CharArray, newPassword: CharArray, fail: (Throwable) -> Unit, done: () -> Unit) = run({
        val fresh = store.load()
        store.changePassword(fresh, oldPassword, newPassword)
        state = fresh
    }, done, fail)

    fun saveAppearance(appearance: Int, themeMode: String) {
        val fresh = store.load()
        fresh.appearance = appearance
        fresh.themeMode = themeMode
        store.save(fresh)
        state = fresh
    }

    fun journalCode(entry: AdminStore.JournalEntry): String = store.journalCode(entry)
}

@Composable fun AdminRoot(controller: AdminController) {
    val state = controller.state
    val dark = when (state.themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = opalineScheme(state.appearance, dark)) {
        when {
            state.operator == null -> SetupScreen(controller)
            controller.sessionLogin == null -> LoginScreen(controller)
            else -> HomeScreen(controller)
        }
    }
}
