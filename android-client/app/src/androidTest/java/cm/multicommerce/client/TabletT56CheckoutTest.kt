package cm.multicommerce.client

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TabletT56CheckoutTest {
    @get:Rule val compose=createComposeRule()

    @Test fun wideTabletExposesOneFixedCheckoutAndInvokesTheSharedAction() {
        val smallest=mutableStateOf(800)
        val width=mutableStateOf(1000)
        val enabled=mutableStateOf(false)
        var calls=0
        compose.setContent {
            val config=Configuration(LocalConfiguration.current).apply {smallestScreenWidthDp=smallest.value}
            CompositionLocalProvider(LocalConfiguration provides config,
                LocalDensity provides Density(LocalDensity.current.density,1f),
                LocalOpalineWindowWidth provides width.value.dp,
                LocalOpalineWindowHeight provides 680.dp) {
                MaterialTheme {
                    Column(Modifier.fillMaxSize()) {
                        OpalineSaleWorkspace(cartCount=1,checkoutLabel="Encaisser 500",checkoutEnabled=enabled.value,
                            onCheckout={calls++},catalog={Text("Article")},basket={Text("Panier")})
                    }
                }
            }
        }
        compose.onAllNodesWithTag("tablet-checkout").assertCountEquals(1)
        compose.onNodeWithTag("tablet-checkout").assertIsNotEnabled()
        compose.runOnIdle {enabled.value=true}
        compose.onNodeWithTag("tablet-checkout").performClick()
        compose.runOnIdle {assertEquals(1,calls);width.value=650}
        compose.onNodeWithTag("sale-compact").assertExists()
        compose.onNodeWithTag("tablet-checkout").assertDoesNotExist()
        compose.runOnIdle {smallest.value=390;width.value=1000}
        compose.onNodeWithTag("tablet-checkout").assertDoesNotExist()
        compose.runOnIdle {assertEquals(1,calls)}
    }
}
