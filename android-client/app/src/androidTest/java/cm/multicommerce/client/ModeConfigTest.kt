package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

/**
 * MOD-001/MOD-002 against a fresh repository: a store starts Standard,
 * unlocked, with nothing carved; owner changes persist per store and are
 * journaled; the lock refuses mode and carved changes until the owner
 * unlocks; a user without mode.manage cannot change anything.
 * (Compiles here; executed on device.)
 */
@RunWith(AndroidJUnit4::class)
class ModeConfigTest {
    private lateinit var context: Context
    private lateinit var repo: LocalCommerce
    private lateinit var name: String
    private val owner = LocalActor("mode-owner", "OWNER", "device-1", "store", AccessPolicy.permissions)

    @Before fun setup() {
        context = ApplicationProvider.getApplicationContext()
        name = "modes-${newId()}.db"
        repo = LocalCommerce(context, owner, name)
    }
    @After fun cleanup() { repo.close(); TestDatabaseFiles.delete(context, name) }

    private fun events(): List<String> =
        repo.modeConfig().getJSONArray("history").let { array ->
            (0 until array.length()).map { array.getJSONObject(it).getString("event") }
        }

    @Test fun freshStoreIsStandardUnlockedWithNothingCarved() {
        val config = repo.modeConfig()
        assertEquals("STANDARD", config.getString("mode"))
        assertFalse(config.getBoolean("locked"))
        assertEquals(0, config.getJSONArray("carved").length())
    }

    @Test fun switchAndCarvePersistAndAreJournaled() {
        repo.setDisplayMode("mode-1", "EXPERT", "Passage en mode Expert")
        repo.setCarvedCapabilities("mode-2", listOf(ModePolicy.HISTORY_AUDIT, ModePolicy.BACKUP_RESTORE), "Sélection mise à jour")
        val config = repo.modeConfig()
        assertEquals("EXPERT", config.getString("mode"))
        val carved = (0 until config.getJSONArray("carved").length()).map { config.getJSONArray("carved").getString(it) }
        assertEquals(listOf(ModePolicy.BACKUP_RESTORE, ModePolicy.HISTORY_AUDIT), carved)
        assertTrue(events().containsAll(listOf("MODE_SWITCHED", "MODE_CARVED_UPDATED")))
        // The permanent audit journal carries the same events (browseAudit).
        val journal = repo.browseAudit("store-mode")
        val entries = journal.getJSONArray("entries")
        val journalEvents = (0 until entries.length()).map { entries.getJSONObject(it).getString("event") }
        assertTrue(journalEvents.containsAll(listOf("MODE_SWITCHED", "MODE_CARVED_UPDATED")))
    }

    @Test fun lockRefusesChangesUntilOwnerUnlocks() {
        repo.setModeLock("lock-1", true, "Configuration verrouillée")
        assertTrue(repo.modeConfig().getBoolean("locked"))
        val switchFailure = runCatching { repo.setDisplayMode("mode-x", "EXPERT", "Bascule") }.exceptionOrNull()
        assertEquals("MODE_CONFIG_LOCKED", switchFailure?.message)
        val carveFailure = runCatching { repo.setCarvedCapabilities("mode-y", listOf(ModePolicy.HISTORY_AUDIT), "Sélection") }.exceptionOrNull()
        assertEquals("MODE_CONFIG_LOCKED", carveFailure?.message)
        // Reversible by the authorized person: unlock, then the switch works.
        repo.setModeLock("lock-2", false, "Configuration déverrouillée")
        repo.setDisplayMode("mode-z", "EXPERT", "Passage en mode Expert")
        assertEquals("EXPERT", repo.modeConfig().getString("mode"))
        assertTrue(events().containsAll(listOf("MODE_LOCKED", "MODE_UNLOCKED")))
    }

    @Test fun configurationIsPerStoreAndOwnerOnly() {
        repo.setDisplayMode("mode-1", "EXPERT", "Passage en mode Expert")
        val otherStore = LocalCommerce(context, owner.copy(store = "other-store"), name)
        try {
            assertEquals("STANDARD", otherStore.modeConfig().getString("mode"))
        } finally { otherStore.close() }
        val seller = LocalCommerce(context,
            LocalActor("mode-seller", "SELLER", "device-1", "store", AccessPolicy.roles.getValue("SELLER")), name)
        try {
            // Reading is open (the interface filters itself)…
            assertEquals("EXPERT", seller.modeConfig().getString("mode"))
            // …but changing is owner-only.
            val failure = runCatching { seller.setDisplayMode("mode-9", "STANDARD", "Bascule") }.exceptionOrNull()
            assertEquals("PERMISSION_DENIED", failure?.message)
        } finally { seller.close() }
        assertEquals("EXPERT", repo.modeConfig().getString("mode"))
    }
}
