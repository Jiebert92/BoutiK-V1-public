package cm.multicommerce.client
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
class OpalineDialogTest {
    @get:Rule val rule=createComposeRule()
    @Test fun closeButtonDismissesWindow() {
        rule.setContent {
            var dialogVisible by remember { mutableStateOf(true) }
            MaterialTheme(colorScheme=opalineScheme(0,false)) {
                if(dialogVisible)OpalineDialog(onDismissRequest={dialogVisible=false},title={Text("Fenêtre de test")},
                    text={Text("Contenu")},confirmButton={TextButton(onClick={dialogVisible=false}){Text("Terminer")}})
            }
        }
        rule.onNodeWithTag("opaline-dialog").assertIsDisplayed()
        rule.onNodeWithContentDescription("Fermer la fenêtre").performClick()
        rule.onNodeWithTag("opaline-dialog").assertDoesNotExist()
    }
    @Test fun fieldAcceptsTextInThemedWindow() {
        rule.setContent {
            var value by remember { mutableStateOf("") }
            MaterialTheme(colorScheme=opalineScheme(4,true)) {
                OpalineDialog(onDismissRequest={},title={Text("Recherche")},
                    text={OpalineField(value,{value=it},"Nom")},confirmButton={Text("Valider")})
            }
        }
        rule.onNodeWithText("Nom").performTextInput("Produit test")
        rule.onNodeWithText("Produit test").assertIsDisplayed()
    }
}
