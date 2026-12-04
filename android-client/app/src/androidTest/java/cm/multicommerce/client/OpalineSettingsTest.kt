package cm.multicommerce.client
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
class OpalineSettingsTest {
 @get:Rule val rule=createComposeRule()
 @Test fun referenceSectionsExist() {
  // T11: OpalineSettings owns its scrolling (the page is bounded in the
  // viewport), so the test no longer wraps it in a scroll column.
  rule.setContent {
   CompositionLocalProvider(LocalOpalineWindowWidth provides 390.dp) {
    MaterialTheme(colorScheme=opalineScheme(0,false)) {
     OpalineSettings("Magasin test",0,0,false,{},{})
    }
   }
  }
  for(i in 0..3)rule.onNodeWithTag("settings-section-$i").assertExists()
 }
 @Test fun themeChoiceCallsExistingCallback() {
  var chosen=-1
  rule.setContent {
   CompositionLocalProvider(LocalOpalineWindowWidth provides 1180.dp) {
    MaterialTheme(colorScheme=opalineScheme(0,false)) {
     OpalineSettings("Magasin test",0,0,false,{chosen=it},{})
    }
   }
  }
  // T11: at this width the settings are master-detail — open the
  // "Apparence" section from the left list, then pick the appearance.
  rule.onNodeWithTag("settings-nav-1").performClick()
  rule.onNodeWithText("Lagon").performScrollTo().performClick()
  rule.runOnIdle { org.junit.Assert.assertEquals(1,chosen) }
 }
}
