package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.security.KeyStore
import java.util.UUID

/**
 * VF-8 (Master §10-02) : fiche employé détaillée — compléments facultatifs
 * (adresse, pièce d'identité, contrat, embauche, contact d'urgence, notes)
 * et photo, éditables par le propriétaire, journalisés, dates validées.
 * (Compilé ici ; exécuté sur appareil, Keystore requis.)
 */
class EmployeeProfileRepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: SecurityRepository
    private lateinit var name: String
    private lateinit var alias: String
    private val ownerPassword="test-owner-phrase-2026"
    private val temporary="test-temporary-phrase"
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext()
        name="access-employee-${UUID.randomUUID()}.db";alias="access-employee-${UUID.randomUUID()}"
        repo=SecurityRepository(context,name,CredentialVault(alias))
        repo.setup("Entreprise test","Magasin A","AAA","Propriétaire","owner",ownerPassword.toCharArray(),"legacy-store","legacy-owner",true,0)
    }
    @After fun cleanup() {
        repo.close();TestDatabaseFiles.delete(context,name)
        KeyStore.getInstance("AndroidKeyStore").apply {load(null);if(containsAlias(alias))deleteEntry(alias)}
    }
    private fun owner()=repo.login("owner",ownerPassword.toCharArray()).also {repo.reauthenticateOwner(it.token,ownerPassword.toCharArray())}
    private fun employeeId(owner: AccessSession): String {
        repo.addUser(owner.token,"Employé test","employee",temporary.toCharArray(),owner.store.id,"EMPLOYEE")
        return repo.overview(owner.token).users.first {it.login=="employee"}.id
    }

    @Test fun profileRoundTripsThroughOverview() {
        val owner=owner();val uid=employeeId(owner)
        // Avant toute saisie : fiche vide mais présente par défaut.
        assertEquals(EmployeeProfile(uid),repo.overview(owner.token).employeeProfiles[uid] ?: EmployeeProfile(uid))
        repo.updateEmployeeProfile(owner.token,uid,"Rue des Jardins","Douala","Carte d'identité","123456789","2030-05-17",
            "CDI","2024-02-01","Marie Test","+237 690 00 00 00","Permis B","Complétion de la fiche")
        val profile=repo.overview(owner.token).employeeProfiles.getValue(uid)
        assertEquals("Rue des Jardins",profile.address);assertEquals("Douala",profile.city)
        assertEquals("Carte d'identité",profile.idType);assertEquals("123456789",profile.idNumber)
        assertEquals("2030-05-17",profile.idExpiry);assertEquals("CDI",profile.contractType)
        assertEquals("2024-02-01",profile.hireDate);assertEquals("Marie Test",profile.emergencyName)
        assertEquals("+237 690 00 00 00",profile.emergencyPhone);assertEquals("Permis B",profile.notes)
        // La photo se pose sans écraser les champs, et inversement.
        repo.setEmployeePhoto(owner.token,uid,byteArrayOf(1,2,3))
        val withPhoto=repo.overview(owner.token).employeeProfiles.getValue(uid)
        assertEquals("employee-photos/$uid.jpg",withPhoto.photoPath);assertEquals("Douala",withPhoto.city)
        repo.updateEmployeeProfile(owner.token,uid,"Rue des Jardins","Yaoundé","Carte d'identité","123456789","2030-05-17",
            "CDI","2024-02-01","Marie Test","+237 690 00 00 00","Permis B","Changement de ville")
        val after=repo.overview(owner.token).employeeProfiles.getValue(uid)
        assertEquals("Yaoundé",after.city);assertEquals("employee-photos/$uid.jpg",after.photoPath)
        // Le journal garde la trace des deux gestes.
        val events=repo.overview(owner.token).events.map {it.event}
        assertTrue(events.contains("EMPLOYEE_PROFILE_UPDATED"));assertTrue(events.contains("EMPLOYEE_PHOTO_UPDATED"))
    }

    @Test fun impossibleDatesAreRejected() {
        val owner=owner();val uid=employeeId(owner)
        try {
            repo.updateEmployeeProfile(owner.token,uid,"","","","","2026-02-30","","","","","","Date impossible")
            fail("EMPLOYEE_DATE_INVALID attendu")
        } catch(error: Exception) {assertEquals("EMPLOYEE_DATE_INVALID",error.message)}
        try {
            repo.updateEmployeeProfile(owner.token,uid,"","","","","","",  "17/05/2030","","","","Date au mauvais format")
            fail("EMPLOYEE_DATE_INVALID attendu")
        } catch(error: Exception) {assertEquals("EMPLOYEE_DATE_INVALID",error.message)}
    }
}
