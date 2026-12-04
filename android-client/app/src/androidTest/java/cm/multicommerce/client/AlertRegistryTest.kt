package cm.multicommerce.client

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

/**
 * ALT-001/DSH-001 end-to-end against a fresh repository: the cash-closed
 * alert is born ACTIVE, transitions are persisted and journaled, reading
 * never changes a status, an ended episode drops its registry row, and the
 * owner dashboard aggregates the store. (Compiles here; executed on device.)
 */
@RunWith(AndroidJUnit4::class)
class AlertRegistryTest {
    private lateinit var context: Context
    private lateinit var repo: LocalCommerce
    private lateinit var name: String
    private val actor = LocalActor("alert-owner", "OWNER", "store-1", "ALR", localPermissions)

    @Before fun setup() {
        context = ApplicationProvider.getApplicationContext()
        name = "alerts-${newId()}.db"
        repo = LocalCommerce(context, actor, name, dashboardAuthorizer = { _, _ -> })
    }
    @After fun cleanup() { repo.close(); TestDatabaseFiles.delete(context, name) }

    private fun alerts(): List<JSONObject> {
        val entries = repo.alertsView().getJSONArray("alerts")
        return (0 until entries.length()).map { entries.getJSONObject(it) }
    }
    private fun cashAlert() = alerts().firstOrNull { it.getString("key") == "cash" }

    @Test fun cashClosedAlertIsBornActiveAndImmediate() {
        val alert = cashAlert()
        assertNotNull("cash alert expected on a fresh repository", alert)
        assertEquals("ACTIVE", alert!!.getString("status"))
        assertEquals("IMMEDIATE", alert.getString("level"))
        assertEquals("CASH_CLOSED", alert.getString("kind"))
    }

    @Test fun readingNeverChangesTheStatus() {
        repo.alertsView(); repo.alertsView()
        assertEquals("ACTIVE", cashAlert()!!.getString("status"))
    }

    @Test fun lifecycleIsPersistedAndJournaled() {
        repo.setAlertStatus("take-1", "cash", "IN_PROGRESS", "Prise en charge")
        assertEquals("IN_PROGRESS", cashAlert()!!.getString("status"))
        repo.setAlertStatus("done-1", "cash", "DONE", "Marquée traitée")
        val done = cashAlert()!!
        assertEquals("DONE", done.getString("status"))
        assertEquals("alert-owner", done.getString("updatedBy"))
        // The journal keeps the trace (who, when) of both transitions.
        assertEquals(1, repo.browseAudit("ALERT_IN_PROGRESS").getJSONArray("entries").length())
        assertEquals(1, repo.browseAudit("ALERT_RESOLVED").getJSONArray("entries").length())
    }

    @Test fun forbiddenTransitionIsRejected() {
        repo.setAlertStatus("done-1", "cash", "DONE", "Marquée traitée")
        val result = runCatching { repo.setAlertStatus("bad-1", "cash", "IN_PROGRESS", "Interdit") }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("ALERT_TRANSITION_INVALID"))
        assertEquals("DONE", cashAlert()!!.getString("status"))
    }

    @Test fun treatedStaysTreatedWhileTheEpisodeContinues() {
        repo.setAlertStatus("done-1", "cash", "DONE", "Marquée traitée")
        repo.alertsView(); repo.alertsView()
        assertEquals("DONE", cashAlert()!!.getString("status"))
    }

    @Test fun endedEpisodeDropsTheRowAndReturnsActive() {
        repo.setAlertStatus("done-1", "cash", "DONE", "Marquée traitée")
        val session = repo.openCash("open-1", 1000).getString("session")
        assertNull("cash alert must disappear while the till is open", cashAlert())
        repo.closeCash("close-1", session, 1000, 0, 0, "")
        // New episode (the registry row was dropped): the alert is ACTIVE
        // again, not silently still DONE.
        assertEquals("ACTIVE", cashAlert()!!.getString("status"))
    }

    @Test fun ownerDashboardAggregatesTheStore() {
        val dashboard = repo.ownerDashboard(listOf("store-1"))
        val stores = dashboard.getJSONArray("stores")
        assertEquals(1, stores.length())
        assertEquals("store-1", stores.getJSONObject(0).getString("store"))
        assertEquals(1L, dashboard.getJSONObject("totals").getLong("alertsActive"))
    }
}
