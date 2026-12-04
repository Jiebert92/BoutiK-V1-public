package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.security.KeyStore
import java.util.UUID

/** Supplied device tests: require Android Keystore and real SQLite. Not executed by Python. */
class SecurityRepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: SecurityRepository
    private lateinit var name: String
    private lateinit var alias: String
    private val ownerPassword="test-owner-phrase-2026"
    private val temporary="test-temporary-phrase"
    private val personal="test-personal-phrase"
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext()
        name="access-test-${UUID.randomUUID()}.db";alias="access-test-${UUID.randomUUID()}"
        repo=SecurityRepository(context,name,CredentialVault(alias))
        repo.setup("Entreprise test","Magasin A","AAA","Propriétaire","owner",ownerPassword.toCharArray(),"legacy-store","legacy-owner",true,0)
    }
    @After fun cleanup() {
        repo.close();TestDatabaseFiles.delete(context,name)
        KeyStore.getInstance("AndroidKeyStore").apply {load(null);if(containsAlias(alias))deleteEntry(alias)}
    }
    private fun owner()=repo.login("owner",ownerPassword.toCharArray()).also {repo.reauthenticateOwner(it.token,ownerPassword.toCharArray())}
    private fun failWith(message: String,work: ()->Unit) {
        try {work();fail("Expected $message")} catch(error: Exception) {assertEquals(message,error.message)}
    }
    private fun createEmployee(owner: AccessSession): AccountSummary {
        repo.addUser(owner.token,"Employé test","employee",temporary.toCharArray(),owner.store.id,"EMPLOYEE")
        return repo.overview(owner.token).users.first {it.login=="employee"}
    }
    private fun employee(owner: AccessSession): AccessSession {
        createEmployee(owner)
        val first=repo.login("employee",temporary.toCharArray())
        repo.changePassword(first.token,temporary.toCharArray(),personal.toCharArray())
        return repo.login("employee",personal.toCharArray())
    }
    @Test fun legacyIdsRetainedAndPasswordWiped() {
        val password=ownerPassword.toCharArray();val session=repo.login("OWNER",password)
        assertEquals("legacy-owner",session.user);assertEquals("legacy-store",session.store.id)
        assertTrue(password.all {it=='\u0000'})
    }
    @Test fun setupCannotBeRepeated() {
        failWith("ALREADY_CONFIGURED") {repo.setup("Other","Other","BBB","Other","other",ownerPassword.toCharArray(),null,null,false)}
    }
    @Test fun temporaryPasswordBlocksCommerceUntilChanged() {
        val owner=owner();createEmployee(owner);val first=repo.login("employee",temporary.toCharArray())
        assertTrue(first.mustChange)
        failWith("PASSWORD_CHANGE_REQUIRED") {repo.authorize(first.token,first.store.id,"stock.read")}
        repo.changePassword(first.token,temporary.toCharArray(),personal.toCharArray())
        val current=repo.login("employee",personal.toCharArray());assertFalse(current.mustChange)
        repo.authorize(current.token,current.store.id,"stock.read")
    }
    @Test fun employeeCannotSellOrAdminister() {
        val owner=owner();val employee=employee(owner)
        failWith("PERMISSION_DENIED") {repo.authorize(employee.token,employee.store.id,"sale.validate")}
        failWith("OWNER_REQUIRED") {repo.addStore(employee.token,"Interdit","BAD")}
        assertTrue(repo.overview(employee.token).users.isEmpty())
    }
    @Test fun storeSwitchRequiresExplicitMembership() {
        val owner=owner();val employee=employee(owner)
        repo.addStore(owner.token,"Magasin B","BBB",2)
        val other=repo.overview(owner.token).stores.first {it.id!=owner.store.id}
        failWith("STORE_FORBIDDEN") {repo.switchStore(employee.token,other.id)}
        failWith("STORE_FORBIDDEN") {repo.authorize(employee.token,other.id,"stock.read")}
    }
    @Test fun accessRevocationInvalidatesSession() {
        val owner=owner();val employee=employee(owner)
        repo.setAccess(owner.token,employee.user,employee.store.id,null,"Retrait de test")
        failWith("SESSION_INVALID") {repo.authorize(employee.token,employee.store.id,"stock.read")}
        failWith("NO_STORE_ACCESS") {repo.login("employee",personal.toCharArray())}
    }
    @Test fun disablingUserInvalidatesSession() {
        val owner=owner();val employee=employee(owner)
        repo.setEnabled(owner.token,employee.user,false,"Désactivation de test")
        failWith("SESSION_INVALID") {repo.authorize(employee.token,employee.store.id,"stock.read")}
        failWith("LOGIN_INVALID") {repo.login("employee",personal.toCharArray())}
    }
    @Test fun editingCustomRolePreservesGrantButRevokesSession() {
        val owner=owner();val user=createEmployee(owner)
        repo.saveRole(owner.token,null,"Lecture",setOf("stock.read"),"Création de test")
        val role=repo.overview(owner.token).roles.first {it.name=="Lecture"}
        repo.setAccess(owner.token,user.id,owner.store.id,role.id,"Attribution de test")
        val first=repo.login("employee",temporary.toCharArray())
        repo.changePassword(first.token,temporary.toCharArray(),personal.toCharArray())
        val current=repo.login("employee",personal.toCharArray())
        repo.saveRole(owner.token,role.id,"Lecture factures",setOf("sale.read"),"Modification de test")
        failWith("SESSION_INVALID") {repo.authorize(current.token,current.store.id,"stock.read")}
        val next=repo.login("employee",personal.toCharArray())
        repo.authorize(next.token,next.store.id,"sale.read")
        failWith("PERMISSION_DENIED") {repo.authorize(next.token,next.store.id,"stock.read")}
    }
    @Test fun fiveBadAttemptsLockPasswordChangeToo() {
        val owner=owner()
        repeat(5) {failWith("LOGIN_INVALID") {repo.changePassword(owner.token,"incorrect-test".toCharArray(),personal.toCharArray())}}
        failWith("LOGIN_TEMPORARILY_LOCKED") {repo.login("owner",ownerPassword.toCharArray())}
    }
    @Test fun ownerResetRequiresReauthenticationAndRevokesTarget() {
        val owner=owner();val employee=employee(owner)
        failWith("LOGIN_INVALID") {repo.resetUserPassword(owner.token,employee.user,"incorrect-test".toCharArray(),temporary.toCharArray(),"Test")}
        repo.resetUserPassword(owner.token,employee.user,ownerPassword.toCharArray(),temporary.toCharArray(),"Réinitialisation de test")
        failWith("SESSION_INVALID") {repo.authorize(employee.token,employee.store.id,"stock.read")}
        val next=repo.login("employee",temporary.toCharArray());assertTrue(next.mustChange)
    }
    @Test fun ownerAndStandardRolesCannotBeDemoted() {
        val owner=owner()
        failWith("OWNER_IMMUTABLE") {repo.setEnabled(owner.token,owner.user,false,"Test")}
        failWith("OWNER_IMMUTABLE") {repo.setAccess(owner.token,owner.user,owner.store.id,"EMPLOYEE","Test")}
        failWith("STANDARD_ROLE_IMMUTABLE") {repo.saveRole(owner.token,"OWNER","Autre",emptySet(),"Test")}
    }
    @Test fun renameKeepsStoreIdentityAndAudit() {
        val owner=owner()
        repo.updateStore(owner.token,owner.store.id,"Nouveau nom","NEW",3,"Correction de test")
        val current=repo.currentSession(owner.token)
        assertEquals(owner.store.id,current.store.id);assertEquals("Nouveau nom",current.store.name)
        assertEquals(3,current.store.sector)
        assertTrue(repo.overview(owner.token).events.any {it.event=="STORE_UPDATED"})
    }
    @Test fun commerceCommandIsDeniedAfterAccountRevocation() {
        val owner=owner();val employee=employee(owner)
        repo.setAccess(owner.token,employee.user,employee.store.id,"MANAGER","Test de contrôle transactionnel")
        val session=repo.login("employee",personal.toCharArray())
        val commerceName="commerce-test-${UUID.randomUUID()}.db"
        val actor=LocalActor(session.user,session.role,"device-test",session.store.id,session.rights)
        val commerce=LocalCommerce(context,actor,commerceName,
            authorizer={repo.authorize(session.token,session.store.id,it)},
            transactionBoundary=repo.commandBoundary(session.token,session.store.id) {true})
        try {
            commerce.addProduct(newId(),"allowed-product","Produit test","unité",100)
            repo.setEnabled(owner.token,session.user,false,"Révocation de test")
            failWith("SESSION_INVALID") {commerce.addProduct(newId(),"denied-product","Interdit","unité",100)}
            val db=TestDatabaseFiles.open(context,commerceName)
            try {
                db.rawQuery("SELECT COUNT(*) FROM products WHERE id='denied-product'",null).use {c -> c.moveToFirst();assertEquals(0,c.getInt(0))}
                db.rawQuery("SELECT COUNT(*) FROM products WHERE id='allowed-product'",null).use {c -> c.moveToFirst();assertEquals(1,c.getInt(0))}
            } finally {db.close()}
        } finally {commerce.close();TestDatabaseFiles.delete(context,commerceName)}
    }
    @Test fun accessChangeKeepsStructuredBeforeAfter() {
        val owner=owner();val user=createEmployee(owner)
        repo.setAccess(owner.token,user.id,owner.store.id,"SELLER","Changement de test")
        val event=repo.overview(owner.token).events.first {it.event=="ACCESS_CHANGED"}
        assertEquals("EMPLOYEE",org.json.JSONObject(event.before).getString("role"))
        assertEquals("SELLER",org.json.JSONObject(event.after).getString("role"))
        assertEquals(owner.user,event.actor)
        assertFalse(event.before.contains("verifier"));assertFalse(event.after.contains("salt"))
    }
    @Test fun ownerRecoveryIsSingleUseAndDoesNotAutoLogin() {
        val owner=owner();val code=repo.rotateOwnerRecovery(owner.token,ownerPassword.toCharArray())
        val replay=code.copyOf();val replacement="recovered-owner-test-phrase".toCharArray()
        repo.recoverOwner(code,replacement)
        assertTrue(code.all {it=='\u0000'});assertTrue(replacement.all {it=='\u0000'})
        failWith("SESSION_INVALID") {repo.authorize(owner.token,owner.store.id,"stock.read")}
        failWith("LOGIN_INVALID") {repo.login("owner",ownerPassword.toCharArray())}
        val current=repo.login("owner","recovered-owner-test-phrase".toCharArray())
        assertEquals(owner.user,current.user)
        failWith("RECOVERY_INVALID") {repo.recoverOwner(replay,"another-owner-test-phrase".toCharArray())}
    }
    @Test fun incorrectRecoveryDoesNotChangePassword() {
        val owner=owner();val code=repo.rotateOwnerRecovery(owner.token,ownerPassword.toCharArray())
        try {
            failWith("RECOVERY_INVALID") {repo.recoverOwner("invalid-test-code".toCharArray(),personal.toCharArray())}
            assertEquals(owner.user,repo.login("owner",ownerPassword.toCharArray()).user)
        } finally {code.fill('\u0000')}
    }
    @Test fun recoveryRotationInvalidatesOldCode() {
        val owner=owner();val old=repo.rotateOwnerRecovery(owner.token,ownerPassword.toCharArray())
        val current=repo.rotateOwnerRecovery(owner.token,ownerPassword.toCharArray())
        try {
            failWith("RECOVERY_INVALID") {repo.recoverOwner(old,personal.toCharArray())}
            repo.recoverOwner(current,personal.toCharArray())
            assertEquals(owner.user,repo.login("owner",personal.toCharArray()).user)
        } finally {old.fill('\u0000');current.fill('\u0000')}
    }
    @Test fun employeeCannotIssueOwnerRecoveryCode() {
        val owner=owner();val employee=employee(owner)
        failWith("OWNER_REQUIRED") {repo.rotateOwnerRecovery(employee.token,personal.toCharArray())}
    }
    @Test fun recoveryRefusesLostKeystoreWithoutConsumingCode() {
        val owner=owner();val code=repo.rotateOwnerRecovery(owner.token,ownerPassword.toCharArray())
        KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry(alias)}
        failWith("KEY_UNAVAILABLE") {repo.recoverOwner(code,personal.toCharArray())}
        val db=TestDatabaseFiles.open(context,name)
        try {
            db.rawQuery("SELECT used_at FROM owner_recovery",null).use {c ->assertTrue(c.moveToFirst());assertTrue(c.isNull(0))}
        } finally {db.close()}
    }
    @Test fun fiveBadRecoveryAttemptsDoNotLockNormalLogin() {
        val owner=owner();val code=repo.rotateOwnerRecovery(owner.token,ownerPassword.toCharArray())
        try {
            repeat(5) {failWith("RECOVERY_INVALID") {repo.recoverOwner("invalid-test-code".toCharArray(),personal.toCharArray())}}
            failWith("RECOVERY_WAIT") {repo.recoverOwner(code.copyOf(),personal.toCharArray())}
            assertEquals(owner.user,repo.login("owner",ownerPassword.toCharArray()).user)
        } finally {code.fill('\u0000')}
    }
    @Test fun personalPinCanLoginButCannotReauthenticateOwner() {
        val owner=owner();val employee=employee(owner)
        repo.setPersonalPin(employee.token,personal.toCharArray(),"482957".toCharArray())
        failWith("SESSION_INVALID") {repo.authorize(employee.token,employee.store.id,"stock.read")}
        val current=repo.login("employee","482957".toCharArray(),usePin=true)
        assertTrue(current.pinConfigured);repo.authorize(current.token,current.store.id,"stock.read")
        failWith("OWNER_REQUIRED") {repo.reauthenticateOwner(current.token,personal.toCharArray())}
    }
    @Test fun pinAndPasswordShareFailedAttemptLimit() {
        val owner=owner();repo.setPersonalPin(owner.token,ownerPassword.toCharArray(),"482957".toCharArray())
        repeat(3) {failWith("LOGIN_INVALID") {repo.login("owner","583916".toCharArray(),usePin=true)}}
        repeat(2) {failWith("LOGIN_INVALID") {repo.login("owner","incorrect-test".toCharArray())}}
        failWith("LOGIN_TEMPORARILY_LOCKED") {repo.login("owner",ownerPassword.toCharArray())}
    }
    @Test fun passwordResetDisablesPreviousPin() {
        val owner=owner();val employee=employee(owner)
        repo.setPersonalPin(employee.token,personal.toCharArray(),"482957".toCharArray())
        repo.resetUserPassword(owner.token,employee.user,ownerPassword.toCharArray(),temporary.toCharArray(),"Test")
        failWith("LOGIN_INVALID") {repo.login("employee","482957".toCharArray(),usePin=true)}
        assertTrue(repo.login("employee",temporary.toCharArray()).mustChange)
    }
    @Test fun weakPersonalPinIsRejected() {
        val owner=owner()
        failWith("PIN_WEAK") {repo.setPersonalPin(owner.token,ownerPassword.toCharArray(),"123456".toCharArray())}
        assertFalse(repo.currentSession(owner.token).pinConfigured)
    }
    @Test fun sensitiveAdministrationRequiresExplicitReauthentication() {
        val session=repo.login("owner",ownerPassword.toCharArray())
        failWith("REAUTH_REQUIRED") {repo.addStore(session.token,"Interdit avant confirmation","BBB")}
        repo.reauthenticateOwner(session.token,ownerPassword.toCharArray())
        repo.addStore(session.token,"Autorisé après confirmation","BBB")
        assertEquals(2,repo.overview(session.token).stores.size)
    }
    @Test fun failedReauthenticationRevokesPreviousApproval() {
        val session=owner()
        failWith("LOGIN_INVALID") {repo.reauthenticateOwner(session.token,"incorrect-test".toCharArray())}
        failWith("REAUTH_REQUIRED") {repo.addStore(session.token,"Interdit","BBB")}
    }
}
