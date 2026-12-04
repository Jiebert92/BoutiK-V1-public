package cm.multicommerce.client
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
class ViewportB56Test {
 @get:Rule val compose=createComposeRule()
 @Test fun zoomStateRestoresWithoutMovingWorld(){
  val restore=StateRestorationTester(compose)
  restore.setContent {MaterialTheme {FloorViewport("room-a",200.dp,0.5,0.5){w,h ->Text("world:${w.value}:${h.value}")}}}
  compose.onNodeWithTag("floor-zoom-in").performClick()
  compose.onNodeWithTag("floor-zoom-level").assertTextEquals("125 %")
  compose.onNodeWithText("world:960.0:720.0").assertExists()
  restore.emulateSavedInstanceStateRestore()
  compose.onNodeWithTag("floor-zoom-level").assertTextEquals("125 %")
 }
 @Test fun zoomRemainsBounded(){
  compose.setContent {MaterialTheme {FloorViewport("room-a",200.dp,null,null){_,_ ->Text("room")}}}
  repeat(10){compose.onNodeWithTag("floor-zoom-in").performClick()}
  compose.onNodeWithTag("floor-zoom-level").assertTextEquals("300 %")
  compose.onNodeWithTag("floor-zoom-in").assertIsNotEnabled()
 }
}
