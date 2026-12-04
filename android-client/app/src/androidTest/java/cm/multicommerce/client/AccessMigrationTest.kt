package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

/** Actual SQLiteOpenHelper upgrade, supplied but not executed in this environment. */
class AccessMigrationTest {
    @Test fun versionOneUpgradePreservesAccountsAndEvents() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val name="access-migration-${UUID.randomUUID()}.db"
        val old=context.openOrCreateDatabase(name,0,null)
        try {
            val suffix=",before_state TEXT NOT NULL DEFAULT '{}',after_state TEXT NOT NULL DEFAULT '{}'"
            val current=context.assets.open("access_schema.sql").bufferedReader().use {it.readText()}
            check(current.contains(suffix))
            current.replace(suffix,"").replace(",pin_salt TEXT,pin_verifier TEXT","").lineSequence().filter {it.isNotBlank() && !it.startsWith("CREATE TABLE owner_recovery") && !it.startsWith("CREATE TABLE store_profiles") && !it.startsWith("CREATE TABLE employee_profiles") && !it.startsWith("CREATE TABLE employee_id_documents") && !it.startsWith("CREATE TABLE employee_emergency_contacts")}.forEach {old.execSQL(it)}
            old.execSQL("INSERT INTO companies VALUES('co','Entreprise test')")
            old.execSQL("INSERT INTO stores VALUES('s','co','Magasin test','TST',0)")
            old.execSQL("INSERT INTO roles VALUES('OWNER','Propriétaire','[]')")
            old.execSQL("INSERT INTO users(id,login,name,enabled,salt,verifier,iterations) VALUES('u','owner','Test',1,'salt-test','verifier-test',600000)")
            old.execSQL("INSERT INTO memberships VALUES('u','s','OWNER')")
            old.execSQL("INSERT INTO settings VALUES('owner','u')")
            old.execSQL("INSERT INTO security_events VALUES('old','now','u','s','LOGIN','u','Connexion')")
            old.version=1
        } finally {old.close()}
        val helper=AccessDb(context,name)
        try {
            val db=helper.writableDatabase;assertEquals(10,db.version)
            // VF-5: the store-profile detail table arrives with migration 5→6.
            db.rawQuery("SELECT COUNT(*) FROM store_profiles",null).use {c -> assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0))}
            // VF-8: the employee-profile detail table arrives with migration 6→7.
            db.rawQuery("SELECT COUNT(*) FROM employee_profiles",null).use {c -> assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0))}
            // Volet « Employés Bento & Salaires » : les tables pièces et
            // contacts multiples arrivent avec la migration 9→10.
            db.rawQuery("SELECT COUNT(*) FROM employee_id_documents",null).use {c -> assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0))}
            db.rawQuery("SELECT COUNT(*) FROM employee_emergency_contacts",null).use {c -> assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0))}
            db.rawQuery("SELECT login,verifier FROM users WHERE id='u'",null).use {c ->
                assertTrue(c.moveToFirst());assertEquals("owner",c.getString(0));assertEquals("verifier-test",c.getString(1))
            }
            db.rawQuery("SELECT before_state,after_state FROM security_events WHERE id='old'",null).use {c ->
                assertTrue(c.moveToFirst());assertEquals("{}",c.getString(0));assertEquals("{}",c.getString(1))
            }
            try {db.execSQL("DELETE FROM security_events");fail("Immutable event expected")}
            catch(expected: android.database.sqlite.SQLiteException) {assertTrue(expected.message.orEmpty().contains("IMMUTABLE_SECURITY_EVENT"))}
        } finally {helper.close();TestDatabaseFiles.delete(context,name)}
    }
}
