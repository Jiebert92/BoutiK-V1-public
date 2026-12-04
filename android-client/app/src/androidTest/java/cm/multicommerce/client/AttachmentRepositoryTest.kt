package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.KeyStore
import java.util.UUID

/**
 * VF-5 — mécanisme unique d'attaches photo et fiche boutique complète.
 * Tests fournis, compilés, non exécutés dans cet environnement (pas
 * d'appareil) : ils suivent les patrons des suites existantes.
 */
@RunWith(AndroidJUnit4::class)
class AttachmentRepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: LocalCommerce
    private lateinit var name: String
    // Jeu complet des droits (comme SectorRepositoryTest) : localPermissions
    // ne contient pas cost.write/cost.read, nécessaires au justificatif.
    private val actor=LocalActor("photo-owner","OWNER","device","store",AccessPolicy.permissions)
    private val jpeg=byteArrayOf(0xFF.toByte(),0xD8.toByte(),0x10,0x20,0x30)
    private fun hash(bytes: ByteArray)=java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
    private fun writePhoto(id: String): String {
        val relative="photos/store/$id.jpg"
        File(context.filesDir,relative).apply {parentFile?.mkdirs();writeBytes(jpeg)}
        return relative
    }
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext()
        name="photo-${newId()}.db"
        repo=LocalCommerce(context,actor,name)
        repo.createFamily("fam-op","family","sku-1","Chemise wax","pièce",0,null,null,null,null)
    }
    @After fun cleanup() {repo.close();TestDatabaseFiles.delete(context,name)}

    @Test fun productPhotoIsReferencedAndReadable() {
        val path=writePhoto("photo-1")
        repo.attachPhoto("op-1","photo-1","PRODUCT","sku-1",null,"Photo du produit",path,hash(jpeg))
        val rows=repo.catalogView().catalogRows("attachments")
        assertEquals(1,rows.size);assertEquals("photo-1",rows.single().getString("id"))
        assertEquals(path to hash(jpeg),repo.attachmentPhoto("photo-1"))
        assertArrayEquals(jpeg,repo.sectorPhoto("photo-1"))
        // La tuile de vente connaît la photo du produit.
        repo.addSupply("sup-op","sup-1","lot-1","sku-1","Fournisseur","F-1","10","pièce",10000,null)
        assertEquals(path,repo.snapshot().stock.single {it.id=="sup-1"}.photoPath)
    }

    @Test fun attachRefusesBadPathAndUnknownTarget() {
        val path=writePhoto("photo-2")
        assertThrows(IllegalStateException::class.java) {
            repo.attachPhoto("op-2","photo-2","PRODUCT","sku-1",null,"x","photos/autre/photo-2.jpg",hash(jpeg)) }
        assertThrows(IllegalStateException::class.java) {
            repo.attachPhoto("op-3","photo-2","SUPPLIER","inconnu",null,"x",path,hash(jpeg)) }
        assertThrows(IllegalStateException::class.java) {
            repo.attachPhoto("op-4","photo-2","PRODUCT","sku-1",null,"x",path,"pas-une-empreinte") }
        assertTrue(repo.catalogView().catalogRows("attachments").isEmpty())
    }

    @Test fun chargeJustificatifFollowsCostRight() {
        repo.addCostSource("cost-op","charge-1","DEP-TEST","OPERATING","Électricité",5000,"2026-11-01","2026-11-30",null,"Charge test")
        val path=writePhoto("photo-3")
        repo.attachPhoto("op-5","photo-3","CHARGE","charge-1",null,"Facture électricité",path,hash(jpeg))
        assertEquals("CHARGE",repo.costView().catalogRows("attachments").single().getString("entity"))
    }

    @Test fun sectorEntryPointDelegatesToTheGenericTable() {
        val result=repo.attachSectorPhoto("op-6","photo-4","sku-1",null,"Photo article",jpeg.copyOf())
        assertEquals("photo-4",result.getString("photo"))
        // Le fichier existe, la référence est dans la table générique, et la
        // vue sectorielle fusionne la photo avec les historiques.
        assertTrue(File(context.filesDir,"photos/store/photo-4.jpg").isFile)
        assertEquals(1,repo.catalogView().catalogRows("attachments").size)
        val merged=repo.sectorView().catalogRows("photos").single {it.getString("id")=="photo-4"}
        assertEquals("photos/store/photo-4.jpg",merged.getString("path"))
        assertArrayEquals(jpeg,repo.sectorPhoto("photo-4"))
    }

    @Test fun missingFileAfterRestoreIsToleratedByReads() {
        val path=writePhoto("photo-5")
        repo.attachPhoto("op-7","photo-5","PRODUCT","sku-1",null,"Photo",path,hash(jpeg))
        // Simulation d'une restauration sur un autre appareil : la référence
        // survit, le fichier non. La lecture signale l'absence proprement.
        File(context.filesDir,path).delete()
        val error=runCatching {repo.sectorPhoto("photo-5")}.exceptionOrNull()
        assertEquals("ATTACHMENT_FILE_MISSING",error?.message)
        assertEquals(1,repo.catalogView().catalogRows("attachments").size)
    }
}

/** VF-5 — fiche boutique : profil complet et logo, côté base des accès. */
class StoreProfileRepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: SecurityRepository
    private lateinit var name: String
    private lateinit var alias: String
    private val ownerPassword="test-owner-phrase-2026"
    @Before fun setup() {
        context=ApplicationProvider.getApplicationContext()
        name="access-profile-${UUID.randomUUID()}.db";alias="access-profile-${UUID.randomUUID()}"
        repo=SecurityRepository(context,name,CredentialVault(alias))
        repo.setup("Entreprise test","Magasin A","AAA","Propriétaire","owner",ownerPassword.toCharArray(),null,null,false,0,
            address="Rue de la Paix",city="Douala",phone="+237 690 00 00 00")
    }
    @After fun cleanup() {
        repo.close();TestDatabaseFiles.delete(context,name)
        KeyStore.getInstance("AndroidKeyStore").apply {load(null);if(containsAlias(alias))deleteEntry(alias)}
    }
    private fun owner()=repo.login("owner",ownerPassword.toCharArray()).also {repo.reauthenticateOwner(it.token,ownerPassword.toCharArray())}

    @Test fun setupCarriesTheStoreProfile() {
        val session=owner()
        assertEquals("Rue de la Paix",session.store.address)
        assertEquals("Douala",session.store.city)
        assertEquals("+237 690 00 00 00",session.store.phone)
        assertEquals("",session.store.logoPath)
    }

    @Test fun addAndUpdateStoreProfileFields() {
        val session=owner()
        repo.addStore(session.token,"Magasin B","BBB",1,address="Avenue Kennedy",city="Yaoundé",phone="")
        val created=repo.overview(session.token).stores.first {it.code=="BBB"}
        assertEquals("Avenue Kennedy",created.address);assertEquals("Yaoundé",created.city);assertEquals("",created.phone)
        // null = inchangé, "" = effacé.
        repo.updateStore(session.token,created.id,"Magasin B","BBB",1,"Compléter la fiche",phone="+237 650 00 00 00")
        var updated=repo.overview(session.token).stores.first {it.id==created.id}
        assertEquals("Avenue Kennedy",updated.address);assertEquals("+237 650 00 00 00",updated.phone)
        repo.updateStore(session.token,created.id,"Magasin B","BBB",1,"Effacer l'adresse",address="")
        updated=repo.overview(session.token).stores.first {it.id==created.id}
        assertEquals("",updated.address);assertEquals("+237 650 00 00 00",updated.phone)
    }

    @Test fun logoIsAReferencedFileNeverABlob() {
        val session=owner()
        val jpeg=byteArrayOf(0xFF.toByte(),0xD8.toByte(),0x42)
        repo.setStoreLogo(session.token,session.store.id,jpeg)
        val store=repo.overview(session.token).stores.first {it.id==session.store.id}
        assertEquals("store-logos/${session.store.id}.jpg",store.logoPath)
        assertArrayEquals(jpeg,File(context.filesDir,store.logoPath).readBytes())
    }
}
