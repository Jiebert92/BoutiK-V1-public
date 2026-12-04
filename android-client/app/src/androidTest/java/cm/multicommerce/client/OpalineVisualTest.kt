package cm.multicommerce.client

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import java.io.File

// Run on a phone and on portrait/landscape tablet emulators. Not executed at delivery.
class OpalineVisualTest {
    @get:Rule val rule = createComposeRule()
    private fun emptyState() = LocalSnapshot(products=emptyList(),stock=emptyList(),invoices=emptyList(),
        audit=emptyList(),cash=null,expected=null,draft=null,customers=emptyList(),receivables=emptyList(),paymentReceipts=emptyList())

    @Test fun actionsAreVisibleAndNavigate() {
        var destination = -1
        rule.setContent {
            MaterialTheme(colorScheme=opalineScheme(0,false)) {
                OpalineShell(0,0,false,"Magasin test",0,{destination=it}) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        OpalineHome(emptyState(),"Herbert",0,0,false,{destination=it})
                    }
                }
            }
        }
        listOf(1,16,2,7).forEach { page ->
            rule.onNodeWithTag("quick-$page").assertIsDisplayed().performClick()
            rule.runOnIdle { org.junit.Assert.assertEquals(page,destination) }
        }
    }

    @Test fun captureSixAppearancesInBothModes() {
        var appearance by mutableIntStateOf(0)
        var dark by mutableStateOf(false)
        rule.setContent {
            MaterialTheme(colorScheme=opalineScheme(appearance,dark)) {
                OpalineShell(0,appearance,dark,"Magasin test",0,{}) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        OpalineHome(emptyState(),"Herbert",0,appearance,dark,{})
                    }
                }
            }
        }
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val dir=File(context.filesDir,"opaline-visual").apply { mkdirs() }
        for(i in 0..5) for(d in listOf(false,true)) {
            rule.runOnIdle { appearance=i;dark=d }
            rule.waitForIdle()
            rule.onNodeWithTag("home-hero").assertIsDisplayed()
            val config=context.resources.configuration
            val output=File(dir,"${config.screenWidthDp}x${config.screenHeightDp}-$i-${if(d)"dark" else "light"}.png")
            output.outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
        }
    }
}
