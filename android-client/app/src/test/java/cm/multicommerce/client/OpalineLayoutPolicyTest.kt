package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Test

// T11 — the tablet deployment policies are pure: below 600 dp the phone
// presentations are untouched; from 600 dp forms deploy and settings
// open into two columns; master-detail needs the expanded width and a
// readable font scale.
class OpalineLayoutPolicyTest {
    @Test fun phoneKeepsPagedForms() {
        assertEquals(OpalineFormLayout.PAGED,opalineFormLayout(390))
        assertEquals(OpalineFormLayout.PAGED,opalineFormLayout(599))
    }
    @Test fun tabletDeploysForms() {
        assertEquals(OpalineFormLayout.DEPLOYED,opalineFormLayout(600))
        assertEquals(OpalineFormLayout.DEPLOYED,opalineFormLayout(1180))
    }
    @Test fun settingsLayoutsFollowWidth() {
        assertEquals(OpalineSettingsLayout.SINGLE,opalineSettingsLayout(390,1.0f))
        assertEquals(OpalineSettingsLayout.SINGLE,opalineSettingsLayout(599,1.0f))
        assertEquals(OpalineSettingsLayout.TWO_COLUMNS,opalineSettingsLayout(600,1.0f))
        assertEquals(OpalineSettingsLayout.TWO_COLUMNS,opalineSettingsLayout(800,1.0f))
        assertEquals(OpalineSettingsLayout.MASTER_DETAIL,opalineSettingsLayout(1180,1.0f))
    }
    @Test fun largeTextFallsBackToColumns() {
        // At a very large font scale the master-detail gives way to the
        // two-column deployment, like every other expanded presentation.
        assertEquals(OpalineSettingsLayout.TWO_COLUMNS,opalineSettingsLayout(1180,1.5f))
        assertEquals(OpalineSettingsLayout.TWO_COLUMNS,opalineSettingsLayout(1180,2.0f))
    }
}
